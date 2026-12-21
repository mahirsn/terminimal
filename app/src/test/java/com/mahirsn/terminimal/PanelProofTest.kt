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
import androidx.compose.foundation.layout.*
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
@Config(sdk = [34], qualifiers = "w1207dp-h755dp-land-320dpi")
class PanelProofTest {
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

    @Test fun sidePanelToolsAndHome() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val host = controller.get()
        val service = Robolectric.buildService(ShellService::class.java).create()
        val shell = service.get()
        shell.open()
        val tab = shell.active!!
        var tool by mutableStateOf<Tool?>(Tool.Keys)
        var dialog by mutableStateOf("")
        host.setContent {
            val chrome = if (tool == null) homeChrome else sessionChrome(Tone.entries.first { it.title == "Flexoki Dark" })
            CompositionLocalProvider(LocalChrome provides chrome, LocalColors provides chrome.controls) {
                val shown = tool
                if (shown == null) HomeScreen(shell) {}
                else key(shown) {
                    SidePanel(shell, tab, KeyState.Once, KeyState.Locked, false, {}, {}, {}, { _, _ -> },
                        Modifier.width(290.dp).fillMaxHeight(), shown)
                }
                when (dialog) {
                    "snippet" -> SnippetEditor(shell, null) {}
                    "keyboard" -> KeyEditor(tab, shell) {}
                    "themes" -> AppearanceSheet(shell, {})
                }
            }
        }
        val view = host.findViewById<View>(android.R.id.content)
        settle()
        tool = Tool.Snippets
        settle()
        capture(view, "side-snippets-empty")
        val first = Snippet("Disk usage", "du -sh *")
        shell.saveSnippet(null, first)
        shell.saveSnippet(null, Snippet("", "git status\ngit log -3"))
        shell.saveSnippet(first, first.copy(name = "Disk"))
        val prefs = host.getSharedPreferences("terminal", 0)
        assertEquals(shell.snippets, Snippet.decode(prefs.getString("snippets", null)))
        assertEquals(listOf("Disk", "git status"), shell.snippets.map { it.title })
        for (item in Tool.entries) {
            tool = item
            settle()
            capture(view, "side-${item.name.lowercase()}")
        }
        tool = null
        settle()
        capture(view, "home-wide")
        for (name in listOf("snippet", "keyboard", "themes")) {
            dialog = name
            settle()
            capture(ShadowDialog.getLatestDialog().window!!.decorView, "wide-$name")
            dialog = ""
            settle()
        }
        shell.showSide(false)
        assertEquals(false, shell.side)
        shell.removeSnippet(shell.snippets.first())
        assertEquals(1, shell.snippets.size)
        controller.pause().stop().destroy()
        shell.tabs.toList().forEach(shell::close)
        service.destroy()
    }
}
