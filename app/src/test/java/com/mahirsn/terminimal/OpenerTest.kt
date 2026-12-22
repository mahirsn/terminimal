package com.mahirsn.terminimal

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OpenerTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun relativePathsUseTheDeepestWorkingDirectoryFirst() {
        val home = temp.newFolder("home")
        val deep = temp.newFolder("home", "project")
        File(deep, "a.zip").writeText("zip")
        File(home, "a.zip").writeText("other")
        assertEquals(File(deep, "a.zip"), Opener.resolve("a.zip", listOf(deep.path, home.path), home, null))
        assertEquals(File(home, "a.zip"), Opener.resolve("~/a.zip", listOf(deep.path), home, null))
        assertNull(Opener.resolve("missing.png", listOf(deep.path, home.path), home, null))
    }

    @Test
    fun otherMentionsAndDownloadsAreTriedForBareNames() {
        val home = temp.newFolder("home")
        val out = temp.newFolder("out")
        val downloads = temp.newFolder("downloads")
        File(downloads, "app.apk").writeText("downloaded")
        fun find(vararg paths: String) = Opener.find(paths.toList(), listOf(home.path), home, null, downloads)
        assertEquals(File(downloads, "app.apk"), find("app.apk"))
        assertNull(find("missing.apk"))
        assertNull(find("build/app.apk"))
        File(out, "app.apk").writeText("built")
        assertEquals(File(out, "app.apk"), find("app.apk", "${out.path}/app.apk"))
        assertEquals(File(out, "app.apk"), find(out.path, "${out.path}/app.apk"))
        assertEquals(out, find(out.path))
    }

    @Test
    fun guestPathsMapIntoTheRootFilesystem() {
        val rootfs = temp.newFolder("rootfs")
        File(rootfs, "root").mkdirs()
        File(rootfs, "root/cat.png").writeText("png")
        File(rootfs, "etc").mkdirs()
        val home = temp.newFolder("home")
        assertEquals(File(rootfs, "root/cat.png").canonicalFile, Opener.resolve("~/cat.png", emptyList(), home, rootfs)?.canonicalFile)
        assertEquals(File(rootfs, "root/cat.png").canonicalFile, Opener.resolve("/root/cat.png", emptyList(), home, rootfs)?.canonicalFile)
        assertEquals(File(rootfs, "root/cat.png").canonicalFile, Opener.resolve("cat.png", listOf("/srv", "/root"), home, rootfs)?.canonicalFile)
    }

    @Test
    fun guestShellsReportTheirWorkingDirectory() {
        val rootfs = temp.newFolder("guest")
        File(rootfs, "tmp").mkdirs()
        val pid = File("/proc/self").canonicalFile.name.toInt()
        File(rootfs, "tmp/${Opener.CWD_PREFIX}$pid").writeText("/srv/data\n")
        assertEquals(listOf("/srv/data"), Opener.guestCwds(pid, rootfs))
        assertEquals("PROMPT_COMMAND=printf %s \"\$PWD\" > /tmp/.terminimal-cwd-\$\$ 2>/dev/null; history -a 2>/dev/null", Opener.REPORT_CWD)
    }

    @Test
    fun arrowAndDeleteKeysRepeatButOthersDoNot() {
        assertTrue(Shortcut.Left.repeats)
        assertTrue(Shortcut.Backspace.repeats)
        assertFalse(Shortcut.Enter.repeats)
        assertFalse(Shortcut.Ctrl.repeats)
        assertFalse(Shortcut.Esc.repeats)
    }
}
