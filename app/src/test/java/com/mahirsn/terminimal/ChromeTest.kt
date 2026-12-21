package com.mahirsn.terminimal

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChromeTest {
    @Test fun everyThemeKeepsChromeLegible() {
        for (tone in Tone.entries) for (c in listOf(chromeFor(tone), sessionChrome(tone))) {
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

    @Test fun sessionSurfacesFollowTheTheme() {
        val c = sessionChrome(Tone.find("theme:Night Owl")!!)
        assertTrue(c.bar.blue > c.bar.red + .05f)
        assertTrue(c.panel.blue > c.panel.red + .05f)
        assertTrue(sessionChrome(Tone.find("theme:Flexoki Light")!!).light)
    }

    @Test fun surfacesAreNeutralGrays() {
        val c = chromeFor(Tone.Night)
        for ((actual, expected) in listOf(c.bar to 0xff2c2c2c, c.panel to 0xff1e1e1e, c.card to 0xff383838, c.field to 0xff1e1e1e)) {
            val e = Color(expected)
            assertEquals(e.red, actual.red, .04f)
            assertEquals(e.green, actual.green, .04f)
            assertEquals(e.blue, actual.blue, .04f)
        }
    }
}
