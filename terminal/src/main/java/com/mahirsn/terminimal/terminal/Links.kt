package com.mahirsn.terminimal.terminal

object Links {
    private val url = Regex("""(?:https?|ftp|file)://[^\s<>"'`]+""")
    private val position = Regex("""(?::\d+){1,2}:?$""")
    private const val trailing = ".,;:!?)]}>'\"`"
    private const val leading = "([{<'\"`"

    fun at(line: String, column: Int): String? {
        if (column !in line.indices || line[column].isWhitespace()) return null
        url.findAll(line).forEach { match ->
            val text = match.value.trimEnd { it in trailing }
            if (column in match.range.first until match.range.first + text.length) return text
        }
        var start = column
        while (start > 0 && !line[start - 1].isWhitespace()) start--
        var end = column + 1
        while (end < line.length && !line[end].isWhitespace()) end++
        val word = line.substring(start, end).trimStart { it in leading }.trimEnd { it in trailing }
            .replace(position, "").trimEnd { it in trailing }
        return word.ifEmpty { null }
    }
}
