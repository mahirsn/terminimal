package com.mahirsn.terminimal.terminal

import com.termux.terminal.TextStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class PaletteTest {
    @Test fun applyAndResetAreLocalToTheDestinationEmulator() {
        val defaults = IntArray(TextStyle.NUM_INDEXED_COLORS) { it }
        val left = defaults.clone()
        val right = defaults.clone()
        val p = TerminalPalette(-3, -2, -1, List(16) { it + 100 })
        p.writeTo(left)
        assertEquals(-1, left[TextStyle.COLOR_INDEX_CURSOR])
        assertEquals(-3, left[TextStyle.COLOR_INDEX_BACKGROUND])
        assertEquals(-2, left[TextStyle.COLOR_INDEX_FOREGROUND])
        assertEquals(115, left[15])
        assertEquals(16, left[16])
        assertEquals(15, right[15])
        left[1] = 919
        left[2] = defaults[2]
        p.writeTo(left, defaults)
        assertEquals(919, left[1])
        assertEquals(102, left[2])
    }
}
