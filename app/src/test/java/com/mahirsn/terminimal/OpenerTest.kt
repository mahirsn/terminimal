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
        assertEquals(File(deep, "a.zip"), Opener.resolve("a.zip", listOf(deep, home), home, null))
        assertEquals(File(home, "a.zip"), Opener.resolve("~/a.zip", listOf(deep), home, null))
        assertNull(Opener.resolve("missing.png", listOf(deep, home), home, null))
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
