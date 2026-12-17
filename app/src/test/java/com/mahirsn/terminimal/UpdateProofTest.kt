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
class UpdateProofTest {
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

    @Test fun updateDialogShowsTheReleaseNotes() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val host = controller.get()
        val updater = Updater(host)
        updater.state = UpdateState.Available(
            Release("v0.2.0", 2_000, releaseNotes("### Features\n- Custom shortcut keys\n- Automatic releases\n\n### Fixes\n- Tab icons"), "", 0)
        )
        updater.prompt = true
        host.setContent {
            CompositionLocalProvider(LocalChrome provides chromeFor(Tone.Night)) {
                CompositionLocalProvider(LocalColors provides chromeFor(Tone.Night).controls) {
                    UpdateDialog(updater) {}
                }
            }
        }
        settle()
        capture(ShadowDialog.getLatestDialog().window!!.decorView, "update")
        controller.pause().stop().destroy()
    }
}
