package com.mahirsn.terminimal

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test

class ChromeTest {
    @Test fun everyThemeKeepsChromeLegible() {
        for ((tone, c) in Tone.entries.map { it.title to sessionChrome(it) } + ("Home" to homeChrome)) {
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
        assertTrue(c.bar == Color(Tone.find("theme:Night Owl")!!.palette.background))
        assertTrue(c.panel.blue > c.panel.red + .05f)
        assertTrue(sessionChrome(Tone.find("theme:Flexoki Light")!!).light)
    }
}
