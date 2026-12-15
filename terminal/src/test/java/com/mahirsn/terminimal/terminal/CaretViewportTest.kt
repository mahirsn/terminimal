package com.mahirsn.terminimal.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CaretViewportTest {
    @Test fun cursorFollowsOutputAndReturnsToTopAfterResize() {
        for (line in listOf(30, 47, 57, 92)) {
            for (height in line..5 * line) {
                var offset = 0
                for (row in listOf(0, 1, 2, 3, 3, 1, 0)) {
                    offset = caretOffset(height, line, 9, row, offset)
                    val top = 9 + row * line - offset
                    assertTrue(top >= 0 && top + line <= height)
                }
                assertEquals(0, caretOffset(5 * line, line, 9, 3, offset))
            }
        }
    }
}
