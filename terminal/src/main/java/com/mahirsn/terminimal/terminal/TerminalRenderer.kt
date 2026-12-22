package com.mahirsn.terminimal.terminal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import kotlin.math.ceil
import android.os.SystemClock
import android.util.TypedValue
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import com.termux.terminal.TerminalSession
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient

class TerminalRenderer(context: Context) : FrameLayout(context) {
    private val keyboard = context.getSystemService(InputMethodManager::class.java)
    private val clipboard = context.getSystemService(ClipboardManager::class.java)
    private val terminal = TerminalView(context, null)
    private var session: ShellSession? = null
    private val timeout = ViewConfiguration.getDoubleTapTimeout().toLong()
    private var control = ModifierKey(timeout)
    private var alt = ModifierKey(timeout)
    var onModifiersChanged: (KeyState, KeyState) -> Unit = { _, _ -> }
    var onZoom: (Int) -> Unit = {}
    var onOpen: (List<String>) -> Unit = {}

    private val client = object : TerminalCallbacks(), TerminalViewClient {
        override fun onSingleTapUp(event: MotionEvent) {
            val held = event.metaState and KeyEvent.META_CTRL_ON != 0
            if (held || control.state != KeyState.Off) {
                if (!held) consume(control)
                linksAt(event).ifEmpty { null }?.let { onOpen(it); return }
            }
            showKeyboard()
        }
        override fun readControlKey() = consume(control)
        override fun readAltKey() = consume(alt)
        override fun readShiftKey() = false
        override fun readFnKey() = false
        override fun onKeyDown(code: Int, event: KeyEvent, session: TerminalSession): Boolean {
            if (code != KeyEvent.KEYCODE_DEL || event.isAltPressed) return false
            if (!event.isCtrlPressed && !consume(control)) return false
            session.write("\u0017")
            return true
        }
        override fun onKeyUp(code: Int, event: KeyEvent) = false
        override fun onCodePoint(code: Int, ctrl: Boolean, session: TerminalSession) = false
        override fun onLongPress(event: MotionEvent) = false
        override fun onScale(scale: Float): Float {
            if (scale in .88f..1.12f) return scale
            onZoom(if (scale > 1f) 1 else -1)
            return 1f
        }
        override fun copyModeChanged(active: Boolean) = Unit
        override fun onEmulatorSet() { session?.emulatorReady() }
        override fun isTerminalViewSelected() = true
        override fun shouldBackButtonBeMappedToEscape() = false
        override fun shouldEnforceCharBasedInput() = false
        override fun shouldUseCtrlSpaceWorkaround() = false
    }

    init {
        terminal.setTerminalViewClient(client)
        terminal.isFocusableInTouchMode = true
        terminal.setDefaultFocusHighlightEnabled(false)
        addView(terminal, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    private var line = 0
    private var lead = 0
    private var lastFace: Typeface? = null
    private var lastSize = 0
    private var lastPalette: TerminalPalette? = null
    private var lastCursor: Cursor? = null

    fun bind(next: ShellSession, palette: TerminalPalette, cursor: Cursor, face: Typeface, sizeSp: Int) {
        val size = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sizeSp.toFloat(), resources.displayMetrics).toInt()
        val metricsChanged = lastFace != face || lastSize != size
        if (!metricsChanged && session === next && lastPalette == palette && lastCursor == cursor) return
        lastPalette = palette
        lastCursor = cursor
        if (metricsChanged) {
            lastFace = face
            lastSize = size
            terminal.mRenderer = com.termux.view.TerminalRenderer(size, face)
            line = terminal.mRenderer.fontLineSpacing
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = size.toFloat() }
            lead = line + ceil(paint.ascent()).toInt()
            requestLayout()
        }
        next.configure(palette, cursor)
        terminal.setBackgroundColor(palette.background)
        if (session === next) {
            if (metricsChanged) terminal.updateSize()
            terminal.invalidate()
            return
        }
        release()
        session = next
        next.renderer = this
        control = ModifierKey(timeout)
        alt = ModifierKey(timeout)
        onModifiersChanged(control.state, alt.state)
        terminal.attachSession(next.process)
        scrollTo(0, 0)
        followCaret()
        post { if (session === next && hasWindowFocus()) focusTerminal() }
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus) {
            post {
                if (session != null && this.hasWindowFocus() && !terminal.hasFocus()) focusTerminal()
            }
        }
    }

    private fun focusTerminal() {
        terminal.requestFocus()
        keyboard?.restartInput(terminal)
    }

    fun release() {
        if (session?.renderer === this) session?.renderer = null
        session = null
        terminal.stopTextSelectionMode()
    }

    fun showKeyboard() {
        terminal.requestFocus()
        keyboard?.showSoftInput(terminal, InputMethodManager.SHOW_IMPLICIT)
    }

    fun hideKeyboard() {
        keyboard?.hideSoftInputFromWindow(terminal.windowToken, 0)
    }

    fun sendKey(code: Int) {
        if (terminal.mEmulator == null) return
        when (code) {
            KeyEvent.KEYCODE_CTRL_LEFT -> control.tap(SystemClock.uptimeMillis())
            KeyEvent.KEYCODE_ALT_LEFT -> alt.tap(SystemClock.uptimeMillis())
            else -> {
                terminal.onKeyDown(code, KeyEvent(KeyEvent.ACTION_DOWN, code))
                terminal.onKeyUp(code, KeyEvent(KeyEvent.ACTION_UP, code))
                return
            }
        }
        onModifiersChanged(control.state, alt.state)
    }

    fun sendText(text: String) {
        val target = terminal.mTermSession ?: return
        if (text.length != 1) {
            target.write(text)
            return
        }
        var point = text[0].code
        if (consume(control)) point = when (point) {
            in 'a'.code..'z'.code -> point - 96
            in '@'.code..'_'.code -> point - 64
            '?'.code -> 127
            else -> point
        }
        target.writeCodePoint(consume(alt), point)
    }

    fun insert(text: String, run: Boolean) {
        terminal.mEmulator?.paste(text)
        if (run) terminal.mTermSession?.write("\r")
    }

    fun pasteClipboard() = paste()

    private fun linksAt(event: MotionEvent): List<String> {
        val emulator = terminal.mEmulator ?: return emptyList()
        val screen = emulator.screen
        val (column, row) = terminal.getColumnAndRow(event, true).let { it[0] to it[1] }
        val columns = emulator.mColumns
        val top = -screen.activeTranscriptRows
        if (row !in top until emulator.mRows || column !in 0 until columns) return emptyList()
        var first = row
        while (first > top && row - first < 8 && screen.getLineWrap(first - 1)) first--
        var last = row
        while (last < emulator.mRows - 1 && last - row < 8 && screen.getLineWrap(last)) last++
        val text = screen.getSelectedText(0, first, columns, last, true, false)
        val target = Links.at(text, (row - first) * columns + column) ?: return emptyList()
        if (Links.isUrl(target)) return listOf(target)
        val from = maxOf(top, row - 5)
        val rows = (from..minOf(emulator.mRows - 1, row + 5)).map { screen.getSelectedText(0, it, columns, it) }
        val joined = Links.wrapped(rows, row - from, column, columns)
        val transcript = screen.transcriptText
        return (listOfNotNull(target, joined) + listOfNotNull(joined, target).flatMap { Links.mentions(transcript, it) }).distinct()
    }

    private fun consume(key: ModifierKey): Boolean {
        val active = key.consume()
        if (active) onModifiersChanged(control.state, alt.state)
        return active
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val minimum = lead + 4 * line
        if (measuredHeight in 1 until minimum) {
            terminal.measure(MeasureSpec.makeMeasureSpec(measuredWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(minimum, MeasureSpec.EXACTLY))
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        followCaret()
    }

    private fun followCaret() {
        val row = terminal.mEmulator?.cursorRow ?: return
        val offset = caretOffset(height, line, lead, row, scrollY)
        if (scrollY != offset) scrollTo(0, offset)
    }

    internal fun refresh() {
        terminal.onScreenUpdated()
        followCaret()
    }

    internal fun copySelection(text: String) {
        if (terminal.isSelectingText && terminal.selectedText == text) {
            clipboard?.setPrimaryClip(ClipData.newPlainText("Terminal", text))
        }
    }

    internal fun paste() {
        val clip = clipboard?.primaryClip ?: return
        val text = clip.getItemAt(0).text ?: return
        terminal.mEmulator?.paste(text.toString())
    }
}
