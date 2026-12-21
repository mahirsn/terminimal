package com.mahirsn.terminimal

import android.view.KeyEvent.*

internal sealed interface Send {
    data class Code(val code: Int) : Send
    data class Text(val text: String) : Send
    data object Paste : Send
}

internal enum class Category(val title: String) {
    Common("Common"), Modifiers("Modifiers"), Navigation("Navigation"), Tmux("Tmux"),
    Function("Function keys"), Control("Control characters"), Symbols("Symbols"), Custom("Custom keys")
}

internal data class Shortcut(
    val id: String, val label: String, val send: Send, val category: Category, val glyph: Glyph? = null
) {
    val modifier get() = this == Ctrl || this == Alt
    val caption get() = when {
        this == ShiftTab -> "shift+tab"
        category == Category.Tmux -> "ctrl+B" + label.removePrefix("^B").trim().let { if (it.isEmpty()) "" else ", $it" }
        category == Category.Control -> "ctrl+${label.drop(1)}"
        category == Category.Function || category == Category.Symbols || category == Category.Custom -> label
        else -> label.replaceFirstChar(Char::lowercase)
    }
    val repeats get() = (send as? Send.Code)?.code in setOf(
        KEYCODE_DPAD_LEFT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_UP, KEYCODE_DPAD_DOWN,
        KEYCODE_DEL, KEYCODE_FORWARD_DEL, KEYCODE_PAGE_UP, KEYCODE_PAGE_DOWN, KEYCODE_SPACE
    )

    companion object {
        private fun code(id: String, label: String, code: Int, category: Category, glyph: Glyph? = null) =
            Shortcut(id, label, Send.Code(code), category, glyph)

        val Esc = code("Esc", "Esc", KEYCODE_ESCAPE, Category.Common)
        val Tab = code("Tab", "Tab", KEYCODE_TAB, Category.Common)
        val Enter = code("Enter", "Enter", KEYCODE_ENTER, Category.Common, Glyph.Enter)
        val Backspace = code("Backspace", "Backspace", KEYCODE_DEL, Category.Common, Glyph.Backspace)
        val Insert = code("Insert", "Ins", KEYCODE_INSERT, Category.Common)
        val Delete = code("Delete", "Del", KEYCODE_FORWARD_DEL, Category.Common)
        val Paste = Shortcut("Paste", "Paste", Send.Paste, Category.Common, Glyph.Paste)
        val ShiftTab = Shortcut("ShiftTab", "⇧Tab", Send.Text("\u001b[Z"), Category.Common)
        val Space = code("Space", "Space", KEYCODE_SPACE, Category.Common)

        val Ctrl = code("Ctrl", "Ctrl", KEYCODE_CTRL_LEFT, Category.Modifiers)
        val Alt = code("Alt", "Alt", KEYCODE_ALT_LEFT, Category.Modifiers)

        val Left = code("Left", "Left", KEYCODE_DPAD_LEFT, Category.Navigation, Glyph.Left)
        val Right = code("Right", "Right", KEYCODE_DPAD_RIGHT, Category.Navigation, Glyph.Right)
        val Up = code("Up", "Up", KEYCODE_DPAD_UP, Category.Navigation, Glyph.Up)
        val Down = code("Down", "Down", KEYCODE_DPAD_DOWN, Category.Navigation, Glyph.Down)
        val Home = code("Home", "Home", KEYCODE_MOVE_HOME, Category.Navigation)
        val End = code("End", "End", KEYCODE_MOVE_END, Category.Navigation)
        val PgUp = code("PgUp", "PgUp", KEYCODE_PAGE_UP, Category.Navigation)
        val PgDn = code("PgDn", "PgDn", KEYCODE_PAGE_DOWN, Category.Navigation)

        private val tmux = listOf(
            Shortcut("TmuxPrefix", "^B", Send.Text("\u0002"), Category.Tmux)
        ) + listOf(
            "c" to "New", "d" to "Detach", "s" to "Sessions", "w" to "Windows", "n" to "Next", "p" to "Prev",
            "%" to "Split", "\"" to "Stack", "o" to "Pane", "x" to "Kill", "z" to "Zoom", "[" to "Scroll"
        ).map { (key, name) -> Shortcut("Tmux$name", "^B $key", Send.Text("\u0002$key"), Category.Tmux) }

        private val functionKeys = listOf(
            KEYCODE_F1, KEYCODE_F2, KEYCODE_F3, KEYCODE_F4, KEYCODE_F5, KEYCODE_F6,
            KEYCODE_F7, KEYCODE_F8, KEYCODE_F9, KEYCODE_F10, KEYCODE_F11, KEYCODE_F12
        ).mapIndexed { index, key -> code("F${index + 1}", "F${index + 1}", key, Category.Function) }

        private val controlKeys = (('A'..'Z') + listOf('\\', ']', '^', '_')).map { letter ->
            Shortcut("Ctrl$letter", "^$letter", Send.Text((letter.code - 64).toChar().toString()), Category.Control)
        }

        private val symbolNames = mapOf(
            '/' to "Slash", '\\' to "Backslash", '-' to "Minus", '=' to "Equals", '[' to "LeftBracket",
            ']' to "RightBracket", '`' to "Grave", '\'' to "Quote", ';' to "Semicolon"
        )
        private val symbols = "|/:-_&~+=;\$*^@%#!`<>(){}[]'\".\\?,".map { symbol ->
            Shortcut(symbolNames[symbol] ?: "Symbol${symbol.code}", symbol.toString(), Send.Text(symbol.toString()), Category.Symbols)
        }

        val catalog: List<Shortcut> = listOf(
            Esc, Tab, Enter, Backspace, Insert, Delete, Paste, ShiftTab, Space,
            Ctrl, Alt,
            Left, Right, Up, Down, Home, End, PgUp, PgDn
        ) + tmux + functionKeys + controlKeys + symbols

        private val byId = catalog.associateBy { it.id }
        private val legacy = mapOf("Backspace" to Backspace, "Insert" to Insert, "Delete" to Delete)

        private const val CUSTOM = "Key:"
        private val encoder = java.util.Base64.getUrlEncoder().withoutPadding()
        private val decoder = java.util.Base64.getUrlDecoder()

        fun custom(label: String, text: String): Shortcut {
            val id = CUSTOM + encoder.encodeToString("$label\u001f$text".toByteArray())
            return Shortcut(id, label, Send.Text(text), Category.Custom)
        }

        private fun customOf(id: String): Shortcut? {
            if (!id.startsWith(CUSTOM)) return null
            val raw = runCatching { String(decoder.decode(id.removePrefix(CUSTOM))) }.getOrNull() ?: return null
            val label = raw.substringBefore('\u001f', "")
            val text = raw.substringAfter('\u001f', "")
            return if (label.isBlank() || text.isEmpty()) null else Shortcut(id, label, Send.Text(text), Category.Custom)
        }

        fun find(id: String) = byId[id] ?: legacy[id] ?: customOf(id)

        fun unescape(input: String): String? {
            val out = StringBuilder()
            var i = 0
            while (i < input.length) {
                val c = input[i]
                when {
                    c == '^' && i + 1 < input.length -> {
                        val next = input[i + 1].uppercaseChar()
                        out.append(
                            when (next) {
                                '?' -> '\u007f'
                                in '@'..'_' -> (next.code - 64).toChar()
                                else -> return null
                            }
                        )
                        i += 2
                    }
                    c == '\\' && i + 1 < input.length -> {
                        val next = input[i + 1]
                        i += 2
                        when (next) {
                            'e', 'E' -> out.append('\u001b')
                            'n' -> out.append('\n')
                            'r' -> out.append('\r')
                            't' -> out.append('\t')
                            'b' -> out.append('\b')
                            '0' -> out.append('\u0000')
                            '\\', '^' -> out.append(next)
                            'x', 'u' -> {
                                val size = if (next == 'x') 2 else 4
                                val hex = input.substring(i, minOf(i + size, input.length))
                                out.append(hex.takeIf { it.length == size }?.toIntOrNull(16)?.toChar() ?: return null)
                                i += size
                            }
                            else -> return null
                        }
                    }
                    else -> { out.append(c); i++ }
                }
            }
            return out.toString().ifEmpty { null }
        }
        fun function(number: Int) = functionKeys[number - 1]
        fun symbol(char: Char) = symbols.first { it.label == char.toString() }
    }
}

internal data class ShortcutProfile(
    val groups: List<List<Shortcut>> = DEFAULT,
    val visible: Boolean = true
) {
    val keys get() = groups.flatten()

    fun encode() = groups.joinToString(";") { group -> group.joinToString(",") { it.id } }

    fun add(group: List<Shortcut>) = copy(groups = groups + listOf(group.take(GROUP_SIZE)))
    fun replace(index: Int, group: List<Shortcut>) =
        copy(groups = groups.mapIndexed { i, old -> if (i == index) group.take(GROUP_SIZE) else old })
    fun remove(index: Int) = copy(groups = groups.filterIndexed { i, _ -> i != index })
    fun move(from: Int, to: Int): ShortcutProfile {
        if (from !in groups.indices || to !in groups.indices || from == to) return this
        val list = groups.toMutableList()
        list.add(to, list.removeAt(from))
        return copy(groups = list)
    }

    companion object {
        const val GROUP_SIZE = 4

        val DEFAULT = listOf(
            listOf(Shortcut.Esc, Shortcut.Ctrl, Shortcut.Alt, Shortcut.Tab),
            listOf(Shortcut.Left, Shortcut.Up, Shortcut.Down, Shortcut.Right),
            listOf(Shortcut.Home, Shortcut.End, Shortcut.PgUp, Shortcut.PgDn),
            listOf(Shortcut.Paste, Shortcut.ShiftTab, Shortcut.Insert, Shortcut.Delete),
            listOf('|', '/', '-', '~').map(Shortcut::symbol),
            listOf('$', '*', '&', '=').map(Shortcut::symbol),
            (1..4).map(Shortcut::function),
            (5..8).map(Shortcut::function),
            (9..12).map(Shortcut::function)
        )

        fun decode(saved: String?): List<List<Shortcut>>? = saved
            ?.split(';')
            ?.map { group -> group.split(',').mapNotNull(Shortcut::find).distinct().take(GROUP_SIZE) }
            ?.filter { it.isNotEmpty() }
            ?.ifEmpty { null }

        fun legacy(row: String?): List<List<Shortcut>>? = row
            ?.split(',')?.mapNotNull(Shortcut::find)?.distinct()
            ?.chunked(GROUP_SIZE)?.ifEmpty { null }
    }
}
