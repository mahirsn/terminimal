package com.mahirsn.terminimal.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinksTest {
    private fun at(line: String, word: String) = Links.at(line, line.indexOf(word) + 1)

    @Test
    fun findsUrlsWithoutTrailingPunctuation() {
        val line = "See (https://github.com/mahirsn/terminimal/releases). Thanks"
        assertEquals("https://github.com/mahirsn/terminimal/releases", at(line, "github"))
        assertEquals("Thanks", at(line, "Thanks"))
    }

    @Test
    fun findsFilesInListingsAndCompilerOutput() {
        assertEquals("photo.jpg", at("archive.zip  notes.txt  photo.jpg", "photo"))
        assertEquals("archive.zip", at("archive.zip  notes.txt  photo.jpg", "archive"))
        assertEquals("src/main.c", at("src/main.c:42:7: error: expected ';'", "main"))
        assertEquals("/sdcard/Download/a.pdf", at("saved to '/sdcard/Download/a.pdf'", "Download"))
        assertEquals("~/storage/dcim", at("cd ~/storage/dcim", "storage"))
    }

    @Test
    fun ignoresSpacesAndOutOfRange() {
        assertNull(Links.at("one two", 3))
        assertNull(Links.at("one", 9))
        assertNull(Links.at("", 0))
    }

    @Test
    fun joinsPathsThatAProgramWrappedItself() {
        val rows = listOf("  saved to", "  /tmp/build/outputs/rel", "  ease/app-arm64.apk (6 MB)", "  done")
        val path = "/tmp/build/outputs/release/app-arm64.apk"
        assertEquals(path, Links.wrapped(rows, 1, 8, 24))
        assertEquals(path, Links.wrapped(rows, 2, 10, 24))
        assertNull(Links.wrapped(rows, 0, 3, 24))
        assertNull(Links.wrapped(rows, 1, 8, 80))
    }

    @Test
    fun findsTheFullPathOfABareName() {
        val text = "wrote `/tmp/a/app.apk`.\nsee https://example.com/app.apk\ncp /tmp/a/app.apk '/sdcard/Download/app.apk'\napp.apk"
        assertEquals(listOf("/sdcard/Download/app.apk", "/tmp/a/app.apk"), Links.mentions(text, "app.apk"))
        assertEquals(emptyList<String>(), Links.mentions(text, "other.apk"))
        assertEquals(emptyList<String>(), Links.mentions(text, "folder/"))
    }
}
