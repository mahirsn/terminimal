package com.mahirsn.terminimal

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChromeTest {
    @Test fun everyThemeKeepsChromeLegible() {
        for (tone in Tone.entries) {
            val c = chromeFor(tone)
            for (surface in listOf(c.bar, c.panel, c.card, c.raised, c.field, c.selected)) {
                assertTrue("$tone text", contrast(c.text, surface) >= 4.5f)
            }
            for (surface in listOf(c.bar, c.panel, c.card, c.field)) {
                assertTrue("$tone muted", contrast(c.muted, surface) >= 4.5f)
                assertTrue("$tone accent", contrast(c.accent, surface) >= 3f)
            }
            assertTrue("$tone on accent", contrast(c.onAccent, c.accent) >= 3f)
            assertTrue("$tone danger", contrast(c.danger, c.card) >= 3f)
        }
    }

    @Test fun nightMatchesTheMeasuredReference() {
        val c = chromeFor(Tone.Night)
        for ((actual, expected) in listOf(c.bar to 0xff282b3d, c.panel to 0xff1d2033, c.card to 0xff32364a, c.field to 0xff141729)) {
            val e = Color(expected)
            assertEquals(e.red, actual.red, .04f)
            assertEquals(e.green, actual.green, .04f)
            assertEquals(e.blue, actual.blue, .04f)
        }
    }
}
