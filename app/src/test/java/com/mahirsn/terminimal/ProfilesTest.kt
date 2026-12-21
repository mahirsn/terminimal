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
        for (tone in Tone.builtIn) {
            val p = tone.palette
            assertEquals(16, p.ansi.distinct().size)
            assertTrue(contrast(Color(p.foreground), Color(p.background)) >= 7f)
            assertTrue(contrast(Color(p.selectionText), Color(p.selectionBackground)) >= 7f)
            assertTrue(contrast(Color(p.cursor), Color(p.background)) >= 3f)
            assertTrue(p.ansi.all { (it ushr 24) == 255 })
        }
    }

    @Test fun importedThemesLoadAndRoundTrip() {
        assertTrue(Tone.imported.size >= 60)
        assertEquals("Catppuccin Mocha", Tone.find("Mocha")!!.title)
        assertTrue(Tone.find("Mocha") in Tone.entries)
        assertEquals(Tone.entries.size, Tone.entries.map { it.name }.toSet().size)
        for (tone in Tone.entries) assertSame(tone, Tone.find(tone.name))
        val flexoki = Tone.entries.first { it.title == "Flexoki Dark" }
        assertEquals(0xff100f0f.toInt(), flexoki.palette.background)
        assertEquals(0xffd14d41.toInt(), flexoki.palette.ansi[1])
        assertNull(Tone.parse("Broken|100f0f"))
        assertNull(Tone.parse("Bad|zz0f0f" + "|100f0f".repeat(18)))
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

    @Test fun customKeysSurviveTheRoundTrip() {
        val key = Shortcut.custom("ll", "ls -la\r")
        assertEquals(key, Shortcut.find(key.id))
        assertFalse(key.id.contains(',') || key.id.contains(';'))
        val profile = ShortcutProfile().add(listOf(key, Shortcut.Esc))
        assertEquals(profile.groups, ShortcutProfile.decode(profile.encode()))
        assertEquals("\u001b[A\r\u0003\u007f\t^", Shortcut.unescape("\\e[A\\r^c^?\\t\\^"))
        assertEquals("\u00e9", Shortcut.unescape("\\xe9"))
        assertNull(Shortcut.unescape("\\q"))
        assertNull(Shortcut.unescape(""))
        assertNull(Shortcut.find("Key:!!"))
    }

    @Test fun releasesMatchTheBuildVersion() {
        assertEquals(2_003_004L, releaseCode("v2.3.4"))
        assertNull(releaseCode("v2.3"))
        assertNull(releaseCode("nightly"))
        val names = listOf("terminimal-arm64-v8a.apk", "terminimal-universal.apk", "terminimal-x86.apk")
        assertEquals("terminimal-x86.apk", pickAsset(names, "x86"))
        assertEquals("terminimal-universal.apk", pickAsset(names, "armeabi-v7a"))
        assertEquals("Features\n•  Faster tabs", releaseNotes("### Features\n- Faster tabs\n\n### Downloads\n- x"))
    }

    @Test fun panelRowsAlwaysFillTheirColumns() {
        val rows = packKeys(ShortcutProfile().keys + Shortcut.find("TmuxSplit")!!)
        assertEquals(ShortcutProfile().keys.size + 1, rows.sumOf { it.size })
        assertTrue(rows.dropLast(1).all { row -> row.sumOf { it.second } == KEY_COLUMNS })
        assertTrue(rows.last().sumOf { it.second } <= KEY_COLUMNS)
        assertTrue(packKeys(emptyList()).isEmpty())
        assertEquals("shift+tab", Shortcut.ShiftTab.caption)
        assertEquals("ctrl+B, %", Shortcut.find("TmuxSplit")!!.caption)
        assertEquals("pgUp", Shortcut.PgUp.caption)
        assertEquals("ctrl+C", Shortcut.find("CtrlC")!!.caption)
    }

    @Test fun snippetsAndHistoryParse() {
        val all = listOf(Snippet("Logs", "tail -f a.log\necho ş"), Snippet("", "ls"))
        assertEquals(all, Snippet.decode(Snippet.encode(all)))
        assertTrue(Snippet.decode(null).isEmpty())
        assertTrue(Snippet.decode("not base64!").isEmpty())
        assertEquals(listOf("ls", "cd /tmp"), History.parse("ls\n#1700000000\ncd /tmp\n\nls\n"))
        val root = java.nio.file.Files.createTempDirectory("history").toFile()
        assertTrue(History.read(root, root).isEmpty())
        java.io.File(root, ".bash_history").writeText("one\ntwo\n")
        assertEquals(listOf("two", "one"), History.read(root, root))
        assertTrue(History.read(java.io.File(root, "guest"), root).isEmpty())
        root.deleteRecursively()
    }
}
