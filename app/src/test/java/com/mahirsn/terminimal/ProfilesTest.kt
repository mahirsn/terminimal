package com.mahirsn.terminimal

import androidx.compose.ui.graphics.Color
import com.mahirsn.terminimal.terminal.Cursor
import org.junit.Assert.*
import org.junit.Test

class ProfilesTest {
    @Test fun panelPreservesEveryKeyAndKeepsFunctionKeysTogether() {
        val keys = Shortcut.entries.toList()
        for (count in 1..12) {
            val rows = panelRows(keys, count)
            assertTrue(rows.all { it.size in 1..count })
            assertEquals(keys, rows.flatten())
            assertEquals(keys.reversed().chunked(count), panelRows(keys.reversed(), count))
            assertTrue(rows.filter { it.any { k -> k in Shortcut.F1..Shortcut.F12 } }
                .all { it.all { k -> k in Shortcut.F1..Shortcut.F12 } })
        }
    }

    @Test fun everyThemeProvidesCompleteReadableTerminalColors() {
        for (tone in Tone.entries) {
            val p = tone.palette
            assertEquals(16, p.ansi.distinct().size)
            assertTrue(contrast(Color(p.foreground), Color(p.background)) >= 7f)
            assertTrue(contrast(Color(p.selectionText), Color(p.selectionBackground)) >= 7f)
            assertTrue(contrast(Color(p.cursor), Color(p.background)) >= 3f)
            assertTrue(p.ansi.all { (it ushr 24) == 255 })
        }
    }

    @Test fun editingSessionSettingsLeavesTheDefaultsIntact() {
        val defaults = Defaults()
        val local = defaults.appearance.copy(tone = Tone.Rose, cursor = Cursor.Block, size = 18)
        assertEquals(Tone.Night, defaults.appearance.tone)
        assertNotEquals(local, defaults.appearance)
        val edited = defaults.keys.replace(true, listOf(Shortcut.F12) + defaults.keys.panel)
        assertEquals(Shortcut.F12, edited.panel.first())
        assertEquals(defaults.keys.row, edited.row)
        assertEquals(defaults.keys.panel.toSet(), edited.panel.toSet())
        assertEquals(defaults.keys.panel.size, edited.panel.size)
        assertEquals(edited, edited.replace(false, emptyList()))
        assertEquals(edited.panel, ShortcutProfile.parse(edited.panel.joinToString(",") { it.name }, emptyList()))
        assertEquals(edited.row, ShortcutProfile.parse("unknown", edited.row))
    }
}
