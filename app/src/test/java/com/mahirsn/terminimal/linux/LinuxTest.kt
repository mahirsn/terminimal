package com.mahirsn.terminimal.linux

import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files
import java.util.zip.GZIPOutputStream

class ImageRefTest {
    @Test fun dockerHubShortNames() {
        assertEquals(ImageRef(ImageRef.DOCKER_HUB, "library/ubuntu", "24.04"), ImageRef.parse("ubuntu:24.04"))
        assertEquals(ImageRef(ImageRef.DOCKER_HUB, "library/alpine", "latest"), ImageRef.parse("alpine"))
        assertEquals(ImageRef(ImageRef.DOCKER_HUB, "kalilinux/kali-rolling", "latest"), ImageRef.parse("kalilinux/kali-rolling"))
        assertEquals(ImageRef(ImageRef.DOCKER_HUB, "library/debian", "trixie"), ImageRef.parse("docker.io/debian:trixie"))
        assertEquals("ubuntu:24.04", ImageRef.parse("ubuntu:24.04").toString())
    }

    @Test fun otherRegistriesAndDigests() {
        assertEquals(ImageRef("ghcr.io", "owner/tool", "v1"), ImageRef.parse("ghcr.io/owner/tool:v1"))
        assertEquals(ImageRef("localhost:5000", "img", "latest"), ImageRef.parse("localhost:5000/img"))
        val digest = "sha256:" + "a".repeat(64)
        assertEquals(digest, ImageRef.parse("alpine@$digest").tag)
    }

    @Test fun rejectsInvalidNames() {
        for (bad in listOf("", "Ubuntu", "a b", "ubuntu:", "../x", "alpine@sha256:short")) {
            assertThrows(bad, IllegalArgumentException::class.java) { ImageRef.parse(bad) }
        }
    }
}

class RootfsTest {
    @get:Rule val temp = TemporaryFolder()

    private fun layer(vararg entries: Pair<TarArchiveEntry, String?>): File {
        val file = temp.newFile()
        TarArchiveOutputStream(GZIPOutputStream(file.outputStream())).use { tar ->
            tar.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
            for ((entry, body) in entries) {
                val bytes = body?.toByteArray()
                if (bytes != null) entry.size = bytes.size.toLong()
                tar.putArchiveEntry(entry)
                bytes?.let(tar::write)
                tar.closeArchiveEntry()
            }
        }
        return file
    }

    private fun file(name: String, body: String, mode: Int = 0b110_100_100) =
        TarArchiveEntry(name).apply { this.mode = mode } to body
    private fun dir(name: String) = TarArchiveEntry("$name/") to null
    private fun symlink(name: String, target: String) =
        TarArchiveEntry(name, TarArchiveEntry.LF_SYMLINK).apply { linkName = target } to null
    private fun hardlink(name: String, target: String) =
        TarArchiveEntry(name, TarArchiveEntry.LF_LINK).apply { linkName = target } to null

    @Test fun extractsFilesLinksAndModes() {
        val root = temp.newFolder("root")
        Rootfs(root).apply(layer(
            dir("usr"), dir("usr/bin"), symlink("bin", "usr/bin"),
            file("usr/bin/tool", "#!/bin/sh\n", 0b111_101_101), hardlink("usr/bin/copy", "usr/bin/tool"),
            file("etc/shadow", "secret", 0)
        ))
        assertTrue(Files.isSymbolicLink(File(root, "bin").toPath()))
        assertTrue(File(root, "usr/bin/tool").canExecute())
        assertEquals("#!/bin/sh\n", File(root, "usr/bin/copy").readText())
        assertTrue(File(root, "etc/shadow").canWrite())
    }

    @Test fun neverWritesOutsideTheRoot() {
        val parent = temp.newFolder("parent")
        val root = File(parent, "root").apply { mkdirs() }
        Rootfs(root).apply(layer(
            file("../escape", "x"),
            file("/abs/../../escape2", "x"),
            symlink("up", "../../.."),
            file("up/escape3", "x"),
            symlink("abs", "/"),
            file("abs/etc/landed", "inside"),
        ))
        assertFalse(File(parent, "escape").exists())
        assertFalse(File(parent, "escape2").exists())
        assertFalse(File(parent, "escape3").exists())
        assertEquals("x", File(root, "escape3").readText())
        assertEquals("inside", File(root, "etc/landed").readText())
        assertEquals("/", Files.readSymbolicLink(File(root, "abs").toPath()).toString())
    }

    @Test fun appliesWhiteouts() {
        val root = temp.newFolder("root")
        val fs = Rootfs(root)
        fs.apply(layer(file("a/keep", "1"), file("a/drop", "2"), file("b/old", "3"), file("c", "4")))
        fs.apply(layer(file("a/.wh.drop", ""), file("b/.wh..wh..opq", ""), file("b/new", "5"), file(".wh.c", "")))
        assertTrue(File(root, "a/keep").exists())
        assertFalse(File(root, "a/drop").exists())
        assertFalse(File(root, "b/old").exists())
        assertEquals("5", File(root, "b/new").readText())
        assertFalse(File(root, "c").exists())
    }

    @Test fun cleanNames() {
        assertEquals("a/b", Rootfs.clean("./a//b/"))
        assertEquals(null, Rootfs.clean("../a"))
        assertEquals(null, Rootfs.clean("./"))
        assertEquals("b", Rootfs.clean("a/../b"))
    }
}
