package com.mahirsn.terminimal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalThemeTest {
    @Test fun allToneTransitionsPreserveContrast() {
        val palettes = Tone.entries.map { resolveColors(Color(it.palette.cursor), Color(it.palette.background)) } +
            listOf(Color.Gray, Color.Red, Color.Green, Color.Blue).map { resolveColors(it) }
        for (from in palettes) for (to in palettes) for (step in 0..16) {
            val t = if (from.light != to.light) 0f else step / 16f
            val surfaces = listOf(
                lerp(from.session, to.session, t), lerp(from.shortcut, to.shortcut, t),
                lerp(from.button, to.button, t), from.pressed,
                lerp(from.selected, to.selected, t),
                lerp(from.once, to.once, t)
            )
            val accent = lerp(from.accent, to.accent, t)
            val locked = lerp(from.locked, to.locked, t)
            val ink = lerp(from.session, to.session, t)
            assertTrue(contrast(ink, locked) >= 4.5f)
            assertTrue(contrast(ink, accent) >= 4.5f)
            assertTrue(contrast(locked, lerp(from.once, to.once, t)) >= 3f)
            for (surface in surfaces) {
                assertTrue(contrast(from.primary, surface) >= 4.5f)
                assertTrue(contrast(from.secondary, surface) >= 4.5f)
                assertTrue(contrast(accent, surface) >= 3f)
                assertTrue(contrast(from.focus, surface) >= 3f)
            }
        }
    }
}
