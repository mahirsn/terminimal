package com.mahirsn.terminimal

import com.mahirsn.terminimal.packages.Packages
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StorageTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun relocationKeepsTheActivityManagerClass() {
        val script = "AM_APK_PATH=\"/data/data/com.termux/files/usr/libexec/termux-am/am.apk\"\n" +
            "exec /system/bin/app_process / com.termux.termuxam.Am \"\$@\"\n"
        val out = Packages.relocate(script.toByteArray(), "tm.mahirsn").decodeToString()
        assertTrue(out.contains("/data/data/tm.mahirsn/files/usr/libexec/termux-am/am.apk"))
        assertTrue(out.contains(" com.termux.termuxam.Am "))
        assertFalse(out.contains("tm.mahirsn.termuxam"))
        assertEquals(
            "-a tm.mahirsn.app.reload_style tm.mahirsn",
            Packages.relocate("-a com.termux.app.reload_style com.termux".toByteArray(), "tm.mahirsn").decodeToString()
        )
    }

    @Test
    fun setupStorageAsksTheAppThroughARequestFile() {
        val script = "#!/bin/bash\n" +
            "case x in *) ;; esac\n\n" +
            "am broadcast --user \"\$TERMUX__USER_ID\" \\\n" +
            "\t-a \"tm.mahirsn.app.reload_style\" \\\n" +
            "\t--es \"tm.mahirsn.app.reload_style\" \"storage\" \\\n" +
            "\t \"tm.mahirsn\" > /dev/null\n"
        val out = Packages.requestStorage(script, "/data/data/tm.mahirsn/files/.terminimal")
        assertEquals(
            "#!/bin/bash\ncase x in *) ;; esac\n\n" +
                "mkdir -p \"/data/data/tm.mahirsn/files/.terminimal\" && : > \"/data/data/tm.mahirsn/files/.terminimal/storage-request\"\n",
            out
        )
        assertEquals(out, Packages.requestStorage(out, "/data/data/tm.mahirsn/files/.terminimal"))
    }

    @Test
    fun linksPointIntoSharedStorage() {
        val home = temp.newFolder("home")
        val shared = temp.newFolder("shared")
        val downloads = temp.newFolder("shared", "Download")
        val targets = listOf("shared" to shared, "downloads" to downloads)
        assertFalse(Storage.linked(home, targets))
        assertTrue(Storage.link(home, targets).isEmpty())
        assertTrue(Storage.linked(home, targets))
        File(home, "storage/shared/note.txt").writeText("hello")
        assertEquals("hello", File(shared, "note.txt").readText())
    }

    @Test
    fun rebuildingNeverDeletesThroughLinks() {
        val home = temp.newFolder("home")
        val shared = temp.newFolder("shared")
        val old = temp.newFolder("old")
        File(shared, "keep.txt").writeText("data")
        File(old, "keep.txt").writeText("data")
        val dir = File(home, "storage").apply { mkdirs() }
        Files.createSymbolicLink(File(dir, "shared").toPath(), old.toPath())
        Files.createSymbolicLink(File(dir, "gone").toPath(), File(temp.root, "missing").toPath())
        File(dir, "mine.txt").writeText("user file")

        val kept = Storage.link(home, listOf("shared" to shared))

        assertEquals(listOf("mine.txt"), kept)
        assertTrue(File(old, "keep.txt").isFile)
        assertTrue(File(shared, "keep.txt").isFile)
        assertFalse(Files.exists(File(dir, "gone").toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS))
        assertEquals("user file", File(dir, "mine.txt").readText())
        assertTrue(Storage.linked(home, listOf("shared" to shared)))
    }
}
