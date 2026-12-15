package com.mahirsn.terminimal

import android.view.KeyEvent.*

internal enum class Shortcut(val label: String, val code: Int, val glyph: Glyph? = null) {
    Esc("Esc", KEYCODE_ESCAPE), Tab("Tab", KEYCODE_TAB),
    Ctrl("Ctrl", KEYCODE_CTRL_LEFT), Alt("Alt", KEYCODE_ALT_LEFT),
    Left("Left", KEYCODE_DPAD_LEFT, Glyph.Left), Up("Up", KEYCODE_DPAD_UP, Glyph.Up),
    Down("Down", KEYCODE_DPAD_DOWN, Glyph.Down), Right("Right", KEYCODE_DPAD_RIGHT, Glyph.Right),
    Home("Home", KEYCODE_MOVE_HOME), End("End", KEYCODE_MOVE_END),
    PgUp("PgUp", KEYCODE_PAGE_UP), PgDn("PgDn", KEYCODE_PAGE_DOWN),
    Insert("Ins", KEYCODE_INSERT), Delete("Del", KEYCODE_FORWARD_DEL),
    F1("F1", KEYCODE_F1), F2("F2", KEYCODE_F2), F3("F3", KEYCODE_F3), F4("F4", KEYCODE_F4),
    F5("F5", KEYCODE_F5), F6("F6", KEYCODE_F6), F7("F7", KEYCODE_F7), F8("F8", KEYCODE_F8),
    F9("F9", KEYCODE_F9), F10("F10", KEYCODE_F10), F11("F11", KEYCODE_F11), F12("F12", KEYCODE_F12),
    Slash("/", KEYCODE_SLASH), Backslash("\\", KEYCODE_BACKSLASH), Minus("-", KEYCODE_MINUS),
    Equals("=", KEYCODE_EQUALS), LeftBracket("[", KEYCODE_LEFT_BRACKET), RightBracket("]", KEYCODE_RIGHT_BRACKET),
    Grave("`", KEYCODE_GRAVE), Quote("'", KEYCODE_APOSTROPHE), Semicolon(";", KEYCODE_SEMICOLON),
    Backspace("Bksp", KEYCODE_DEL), Space("Space", KEYCODE_SPACE), Enter("Enter", KEYCODE_ENTER)
}

internal data class ShortcutProfile(
    val row: List<Shortcut> = listOf(
        Shortcut.Esc, Shortcut.Ctrl, Shortcut.Alt, Shortcut.Left, Shortcut.Up, Shortcut.Down,
        Shortcut.Right, Shortcut.Tab, Shortcut.Home, Shortcut.End, Shortcut.PgUp, Shortcut.PgDn
    ),
    val panel: List<Shortcut> = Shortcut.entries.toList(),
    val visible: Boolean = true
) {
    fun keys(expanded: Boolean) = if (expanded) panel else row

    fun replace(expanded: Boolean, keys: List<Shortcut>): ShortcutProfile {
        if (keys.isEmpty()) return this
        return if (expanded) copy(panel = keys.distinct()) else copy(row = keys.distinct())
    }

    companion object {
        fun parse(saved: String?, fallback: List<Shortcut>) = saved?.split(',')
            ?.mapNotNull { name -> Shortcut.entries.find { it.name == name } }
            ?.distinct()?.ifEmpty { fallback } ?: fallback
    }
}

internal fun panelRows(keys: List<Shortcut>, columns: Int): List<List<Shortcut>> {
    if (keys != Shortcut.entries) return keys.chunked(columns)
    val groups = listOf(0, Shortcut.Home.ordinal, Shortcut.F1.ordinal, Shortcut.Slash.ordinal, keys.size)
    return groups.zipWithNext().flatMap { (start, end) ->
        val group = keys.subList(start, end)
        val width = (minOf(columns, group.size) downTo 3).firstOrNull {
            group.size % it == 0
        } ?: columns
        group.chunked(width)
    }
}
