package com.mahirsn.terminimal

import androidx.compose.ui.graphics.Color
import com.mahirsn.terminimal.terminal.Cursor
import org.junit.Assert.*
import org.junit.Test

class ProfilesTest {
    @Test fun catalogKeysAreUniqueAndGroupsRoundTrip() {
        val ids = Shortcut.catalog.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ShortcutProfile.DEFAULT.all { it.size in 1..ShortcutProfile.GROUP_SIZE })
        val profile = ShortcutProfile()
        assertEquals(profile.groups, ShortcutProfile.decode(profile.encode()))
        assertNull(ShortcutProfile.decode("unknown;;"))
        assertEquals(listOf(listOf(Shortcut.Esc, Shortcut.Tab)), ShortcutProfile.decode("Esc,Tab,Esc"))
        assertEquals(
            listOf(listOf(Shortcut.Esc, Shortcut.Ctrl, Shortcut.Alt, Shortcut.Left), listOf(Shortcut.function(12))),
            ShortcutProfile.legacy("Esc,Ctrl,Alt,Left,F12")
        )
        assertEquals("\u0003", (Shortcut.find("CtrlC")!!.send as Send.Text).text)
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

    @Test fun editingGroupsKeepsTheRest() {
        val defaults = Defaults()
        val local = defaults.appearance.copy(tone = Tone.Rose, cursor = Cursor.Block, size = 18)
        assertEquals(Tone.Night, defaults.appearance.tone)
        assertNotEquals(local, defaults.appearance)
        val keys = defaults.keys
        val moved = keys.move(keys.groups.lastIndex, 0)
        assertEquals(keys.groups.last(), moved.groups.first())
        assertEquals(keys.groups.toSet(), moved.groups.toSet())
        assertEquals(keys, keys.move(0, 99))
        val replaced = keys.replace(1, listOf(Shortcut.function(1), Shortcut.function(2), Shortcut.function(3), Shortcut.function(4), Shortcut.function(5)))
        assertEquals(ShortcutProfile.GROUP_SIZE, replaced.groups[1].size)
        assertEquals(keys.groups.size - 1, keys.remove(0).groups.size)
        assertEquals(keys.groups.size + 1, keys.add(listOf(Shortcut.Paste)).groups.size)
    }
}
