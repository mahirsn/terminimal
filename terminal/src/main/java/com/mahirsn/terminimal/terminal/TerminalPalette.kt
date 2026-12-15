package com.mahirsn.terminimal.terminal

import com.termux.terminal.TerminalEmulator
import com.termux.terminal.TextStyle

enum class Cursor(val title: String, internal val style: Int) {
    Bar("Bar", TerminalEmulator.TERMINAL_CURSOR_STYLE_BAR),
    Block("Block", TerminalEmulator.TERMINAL_CURSOR_STYLE_BLOCK),
    Underline("Line", TerminalEmulator.TERMINAL_CURSOR_STYLE_UNDERLINE)
}

data class TerminalPalette(
    val background: Int,
    val foreground: Int,
    val cursor: Int,
    val ansi: List<Int>
) {
    init { require(ansi.size == 16) }

    val selectionBackground get() = foreground
    val selectionText get() = background

    internal fun writeTo(colors: IntArray, resetDefaults: IntArray? = null) {
        fun update(slot: Int, value: Int) {
            if (resetDefaults == null || colors[slot] == resetDefaults[slot]) colors[slot] = value
        }
        ansi.forEachIndexed(::update)
        update(TextStyle.COLOR_INDEX_FOREGROUND, foreground)
        update(TextStyle.COLOR_INDEX_BACKGROUND, background)
        update(TextStyle.COLOR_INDEX_CURSOR, cursor)
    }
}
