package com.mahirsn.terminimal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.mahirsn.terminimal.terminal.Cursor
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.*
import com.mahirsn.terminimal.terminal.KeyState
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w384dp-h850dp-450dpi")
class ControlProofTest {
    private fun input(view: View, x: Float, y: Float, to: Float = x) {
        val start = SystemClock.uptimeMillis()
        fun dispatch(action: Int, at: Float) {
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, at, y, 0)
            view.dispatchTouchEvent(event)
            event.recycle()
        }
        dispatch(MotionEvent.ACTION_DOWN, x)
        if (x != to) repeat(12) {
            shadowOf(Looper.getMainLooper()).idleFor(22, TimeUnit.MILLISECONDS)
            dispatch(MotionEvent.ACTION_MOVE, x + (to - x) * (it + 1) / 12)
        }
        dispatch(MotionEvent.ACTION_UP, to)
        settle()
    }

    private fun settle() {
        shadowOf(Looper.getMainLooper()).idleFor(700, TimeUnit.MILLISECONDS)
    }

    private fun capture(view: View, name: String, height: Int = view.height) {
        assertTrue("Empty view: $name", view.width > 0 && height > 0)
        val frame = Bitmap.createBitmap(view.width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(frame))
        val file = File("build/reports/control-proofs/$name.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use { frame.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("Empty frame: $name", file.length() > 1800)
        frame.recycle()
    }

    @Test fun controlsAndSessionLifecycle() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val host = activity.get()
        val service = Robolectric.buildService(ShellService::class.java).create()
        val shell = service.get()
        shell.open()
        val a = shell.active!!
        var closing: ShellService.Tab? = null
        val sent = mutableListOf<Int>()
        var panel by mutableStateOf(false)
        var ime by mutableStateOf(false)
        var ctrl by mutableStateOf(KeyState.Off)
        var dialog by mutableStateOf("")
        host.setContent {
            val tab = shell.active!!
            val colors = controlColors(shell.defaults.appearance.tone)
            val keys = shell.defaults.keys
            val alt = if (panel) KeyState.Locked else KeyState.Off
            CompositionLocalProvider(LocalColors provides colors) {
                Column {
                    SessionBar(shell, tab, ime, {}, WindowInsets(0), {}, { closing = it }, {})
                    ShortcutBar(keys.row, panel, ctrl, alt, WindowInsets(0), {}, { sent.add(it) })
                    if (panel) ExpandedKeys(keys.panel, ctrl, alt, 288.dp, WindowInsets(0), {}, {})
                }
                when (dialog) {
                    "menu" -> SessionMenu(tab, shell, false, {}, {})
                    "appearance" -> AppearanceSheet(shell, {})
                    "keys" -> KeyEditor(tab, shell, false, {})
                    "close" -> CloseDialog(tab.label, {}, {})
                }
            }
        }
        val view = host.findViewById<View>(android.R.id.content)
        fun bars(label: String) {
            settle()
            capture(view, label, (96 * host.resources.displayMetrics.density).toInt())
        }
        bars("one")
        ime = true
        bars("ime-action")
        ime = false
        panel = true
        settle()
        capture(view, "panel", (384 * host.resources.displayMetrics.density).toInt())
        panel = false
        ctrl = KeyState.Once
        bars("once")
        ctrl = KeyState.Locked
        bars("locked")
        ctrl = KeyState.Off
        shell.save(shell.defaults.copy(appearance = Appearance(tone = Tone.Iris)))
        a.label = "Shell 2"
        shell.duplicate(a)
        val b = shell.active!!
        assertNotEquals(a.label, b.label)
        a.label = "Shell 1"
        assertNotSame(a.session, b.session)
        assertEquals(Tone.Iris, shell.defaults.appearance.tone)
        bars("two")
        input(view, 402f, 67f)
        assertSame("Inactive close must target shell A", a, closing)
        assertSame(b, shell.active)
        closing = null
        input(view, 224f, 67f)
        assertSame(a, shell.active)
        input(view, 535f, 67f)
        assertSame(b, shell.active)
        input(view, 340f, 202f)
        assertEquals(listOf(KeyEvent.KEYCODE_CTRL_LEFT), sent)
        input(view, 935f, 202f, 96f)
        assertEquals("Drag must not send a key", 1, sent.size)
        bars("scrolled-keys")
        input(view, 100f, 202f, 980f)
        shell.move(b, -1)
        assertSame(b, shell.tabs.first())
        shell.close(a)
        assertSame(b, shell.active)
        repeat(3) { shell.open() }
        bars("four")
        for (x in 135..137) {
            input(view, x.toFloat(), 67f)
            assertNull("Hidden close at $x", closing)
        }
        input(view, 402f, 67f)
        assertSame(shell.tabs[2], closing)
        closing = null
        val selected = shell.active
        input(view, 398f, 67f, 794f)
        assertNull("Drag across close must cancel", closing)
        assertSame(selected, shell.active)
        bars("scrolled-tabs")
        input(view, 790f, 67f, 150f)
        assertNull(closing)
        assertSame(selected, shell.active)
        shell.active!!.label = "Long session title with a wide suffix"
        bars("long")
        shell.active!!.label = "Workspace"
        for (name in listOf("menu", "appearance", "keys", "close")) {
            dialog = name
            settle()
            capture(ShadowDialog.getLatestDialog().window!!.decorView, name)
            dialog = ""
            settle()
        }
        activity.pause().stop().destroy()
        shell.tabs.toList().forEach(shell::close)
        assertNull(shell.active)
        service.destroy()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w850dp-h384dp-land-450dpi")
    fun landscapeRows() = layoutProof("landscape")

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h800dp-450dpi")
    fun narrowRows() = layoutProof("narrow")

    private fun layoutProof(name: String) {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val host = controller.get()
        val service = Robolectric.buildService(ShellService::class.java).create()
        val shell = service.get()
        repeat(3) { shell.open() }
        val view = host.findViewById<View>(android.R.id.content)
        var scale by mutableFloatStateOf(1f)
        var sessionHeight = 0
        var shortcutHeight = 0
        host.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, scale),
                LocalColors provides controlColors(Tone.Tide)
            ) {
                Column {
                    Column(Modifier.onSizeChanged { sessionHeight = it.height }) {
                        SessionBar(shell, shell.active!!, false, {}, WindowInsets(0), {}, {}, {})
                    }
                    Column(Modifier.onSizeChanged { shortcutHeight = it.height }) {
                        ShortcutBar(shell.defaults.keys.row, false, KeyState.Locked, KeyState.Once,
                            WindowInsets(0), {}, {})
                    }
                }
            }
        }
        for (fontScale in listOf(1f, 1.3f, 2f)) {
            scale = fontScale
            settle()
            val target = (host.resources.displayMetrics.density * 48).toInt()
            assertTrue(sessionHeight >= target && shortcutHeight >= target)
            if (fontScale == 1f) assertEquals(2 * target, sessionHeight + shortcutHeight)
            capture(view, "$name-$fontScale", sessionHeight + shortcutHeight)
        }
        controller.pause().stop().destroy()
        service.destroy()
    }

    @Test fun appearanceDraftAndStoredDefaults() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val host = controller.get()
        val service = Robolectric.buildService(ShellService::class.java).create()
        val shell = service.get()
        shell.open()
        val tab = shell.active!!
        var showing by mutableStateOf(true)
        host.setContent {
            if (showing) AppearanceSheet(shell) { showing = false }
        }
        settle()
        val view = ShadowDialog.getLatestDialog().window!!.decorView
        fun fromBottom(dialog: View, x: Float, dp: Int) {
            input(dialog, x, dialog.height - dp * host.resources.displayMetrics.density)
        }
        fromBottom(view, 535f, 194)
        capture(view, "themes")
        fromBottom(view, 855f, 440)
        fromBottom(view, 310f, 146)
        capture(view, "fonts")
        fromBottom(view, 310f, 146)
        fromBottom(view, 940f, 98)
        fromBottom(view, 800f, 50)
        assertEquals("Only the sample changes before Save", Appearance(), shell.defaults.appearance)
        capture(view, "iris-plex-preview")
        input(view, 921f, 120f)
        val chosen = Appearance(Tone.Iris, Face.Plex, 15, Cursor.Block)
        assertEquals(chosen, shell.defaults.appearance)
        shell.open()
        assertEquals(chosen, shell.defaults.appearance)
        shell.select(tab)
        assertEquals(chosen, shell.defaults.appearance)
        showing = true
        settle()
        val second = ShadowDialog.getLatestDialog().window!!.decorView
        fromBottom(second, 535f, 194)
        fromBottom(second, 535f, 288)
        capture(second, "paper-preview")
        input(second, 116f, 120f)
        assertEquals("Dismiss discards edits", chosen, shell.defaults.appearance)
        val prefs = host.getSharedPreferences("terminal", 0)
        prefs.edit().putString("controls", "Rose").apply()
        assertEquals(chosen, Defaults.read(prefs).appearance)
        val changed = Defaults(Appearance(Tone.Amber), ShortcutProfile(visible = false))
        shell.save(changed)
        assertEquals(changed, Defaults.read(prefs))
        assertFalse(prefs.contains("controls"))
        controller.pause().stop().destroy()
        service.destroy()
    }

    @Test fun keyEditorAppliesOnlyTheSelectedScope() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val host = controller.get()
        val service = Robolectric.buildService(ShellService::class.java).create()
        val shell = service.get()
        shell.open()
        val tab = shell.active!!
        val defaults = shell.defaults.keys
        var showing by mutableStateOf(true)
        host.setContent {
            CompositionLocalProvider(LocalColors provides controlColors(Tone.Mint)) {
                if (showing) KeyEditor(tab, shell, false) { showing = false }
            }
        }
        settle()
        val view = ShadowDialog.getLatestDialog().window!!.decorView
        fun bottom(view: View, x: Float, dp: Int) {
            input(view, x, view.height - dp * host.resources.displayMetrics.density)
        }
        bottom(view, 920f, 50)
        bottom(view, 920f, 98)
        input(view, 144f, 515f)
        assertNull(tab.keys)
        input(view, 920f, 110f)
        assertEquals(defaults.copy(visible = false, row = defaults.row.drop(1)), tab.keys)
        assertEquals(defaults, shell.defaults.keys)
        shell.duplicate(tab)
        assertEquals(tab.keys, shell.active!!.keys)
        shell.open()
        assertNull(shell.active!!.keys)
        showing = true
        settle()
        val editor = ShadowDialog.getLatestDialog().window!!.decorView
        bottom(editor, 920f, 50)
        bottom(editor, 150f, 146)
        capture(editor, "add-keys")
        input(editor, 920f, 110f)
        assertNull("Restoring shared keys removes only this override", tab.keys)
        assertEquals(defaults, shell.defaults.keys)
        showing = true
        settle()
        val shared = ShadowDialog.getLatestDialog().window!!.decorView
        bottom(shared, 920f, 98)
        input(shared, 920f, 110f)
        assertEquals(defaults.copy(visible = false), shell.defaults.keys)
        assertNull(tab.keys)
        controller.pause().stop().destroy()
        service.destroy()
    }
}
