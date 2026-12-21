package com.mahirsn.terminimal.terminal

import android.content.Context
import com.termux.terminal.TerminalColors
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient
import java.io.File

data class Launch(val executable: String, val args: List<String>, val cwd: String, val env: List<String>) {
    companion object {
        fun android(context: Context): Launch {
            val home = File(context.filesDir, "home")
            check(home.isDirectory || home.mkdirs()) { "Unable to create the shell home directory" }
            return Launch(
                "/system/bin/sh", listOf("sh", "-i"), home.path,
                listOf(
                    "HOME=" + home.path,
                    "TMPDIR=" + context.cacheDir.path,
                    "PATH=/system/bin:/system/xbin",
                    "SHELL=/system/bin/sh",
                    "TERM=xterm-256color",
                    "LANG=en_US.UTF-8",
                    "ENV=" + File(home, ".mkshrc").path,
                    "PS1=\${PWD##*/} ❯ "
                )
            )
        }
    }
}

class ShellSession(val launch: Launch, onExit: (ShellSession) -> Unit) {
    private var palette: TerminalPalette? = null
    private var cursor = Cursor.Bar
    private val defaults = TerminalColors().mCurrentColors

    internal var renderer: TerminalRenderer? = null

    private val client = object : TerminalCallbacks(), TerminalSessionClient {
        override fun onTextChanged(session: TerminalSession) { renderer?.refresh() }
        override fun onColorsChanged(session: TerminalSession) {
            session.emulator?.mColors?.mCurrentColors?.let { palette?.writeTo(it, defaults) }
            renderer?.refresh()
        }
        override fun onSessionFinished(session: TerminalSession) = onExit(this@ShellSession)
        override fun onCopyTextToClipboard(session: TerminalSession, text: String) {
            renderer?.copySelection(text)
        }
        override fun onPasteTextFromClipboard(session: TerminalSession?) { renderer?.paste() }
        override fun onTitleChanged(session: TerminalSession) = Unit
        override fun onTerminalCursorStateChange(state: Boolean) = Unit
        override fun onBell(session: TerminalSession) = Unit
        override fun getTerminalCursorStyle() = cursor.style
        override fun setTerminalShellPid(session: TerminalSession, pid: Int) = Unit
    }

    internal val process = TerminalSession(
        launch.executable, launch.cwd, launch.args.toTypedArray(), launch.env.toTypedArray(), 4000, client
    )

    val exitStatus: Int get() = process.exitStatus
    val pid: Int get() = process.pid

    internal fun configure(next: TerminalPalette, shape: Cursor) {
        if (palette != next) {
            palette = next
            process.emulator?.mColors?.mCurrentColors?.let { next.writeTo(it) }
        }
        if (cursor != shape) {
            cursor = shape
            process.emulator?.setCursorStyle()
        }
    }

    internal fun emulatorReady() {
        process.emulator?.mColors?.mCurrentColors?.let { palette?.writeTo(it, defaults) }
    }

    fun close() {
        if (process.pid > 0) process.finishIfRunning()
    }
}

internal abstract class TerminalCallbacks {
    fun logError(tag: String?, message: String?) = Unit
    fun logWarn(tag: String?, message: String?) = Unit
    fun logInfo(tag: String?, message: String?) = Unit
    fun logDebug(tag: String?, message: String?) = Unit
    fun logVerbose(tag: String?, message: String?) = Unit
    fun logStackTraceWithMessage(tag: String?, message: String?, error: Exception?) = Unit
    fun logStackTrace(tag: String?, error: Exception?) = Unit
    fun hasLogLevelDebug() = false
    fun hasLogLevelVerbose() = false
}
