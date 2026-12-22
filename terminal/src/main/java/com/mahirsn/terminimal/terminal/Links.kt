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
        return clean(line.substring(start, end)).ifEmpty { null }
    }

    fun isUrl(target: String) = "://" in target && !target.startsWith("file://", ignoreCase = true)

    fun wrapped(rows: List<String>, row: Int, column: Int, width: Int): String? {
        val text = rows.getOrNull(row) ?: return null
        if (column !in text.indices || text[column].isWhitespace()) return null
        fun full(index: Int) = rows[index].trimEnd().length >= width - WRAP_MARGIN
        var start = column
        while (start > 0 && !text[start - 1].isWhitespace()) start--
        var end = column + 1
        while (end < text.length && !text[end].isWhitespace()) end++
        val parts = ArrayDeque(listOf(text.substring(start, end)))
        var first = row
        var leads = text.substring(0, start).isBlank()
        while (leads && first > 0 && full(first - 1) && parts.size < WRAP_ROWS) {
            val above = rows[--first].trimEnd()
            val part = above.takeLastWhile { !it.isWhitespace() }
            parts.addFirst(part)
            leads = above.dropLast(part.length).isBlank()
        }
        var last = row
        var trails = text.substring(end).isBlank()
        while (trails && last < rows.lastIndex && full(last) && parts.size < WRAP_ROWS) {
            val below = rows[++last].trim()
            val part = below.takeWhile { !it.isWhitespace() }
            if (part.isEmpty()) break
            parts.addLast(part)
            trails = part.length == below.length
        }
        return if (parts.size == 1) null else clean(parts.joinToString("")).ifEmpty { null }
    }

    fun mentions(text: String, word: String): List<String> {
        val name = word.substringAfterLast('/')
        if (name.isEmpty()) return emptyList()
        return text.splitToSequence(' ', '\t', '\n').filter { name in it }.map(::clean)
            .filter { it.endsWith("/$name") && it != word && !isUrl(it) }
            .toList().asReversed().distinct().take(MENTIONS)
    }

    private const val WRAP_MARGIN = 6
    private const val WRAP_ROWS = 6
    private const val MENTIONS = 8

    private fun clean(token: String) = token.trimStart { it in leading }.trimEnd { it in trailing }
        .replace(position, "").trimEnd { it in trailing }
}
