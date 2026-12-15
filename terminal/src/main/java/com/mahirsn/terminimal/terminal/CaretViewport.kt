package com.mahirsn.terminimal.terminal

internal fun caretOffset(height: Int, line: Int, lead: Int, row: Int, previous: Int): Int {
    if (height <= 0 || line <= 0) return 0
    val maxOffset = (lead + 4 * line - height).coerceAtLeast(0)
    val top = lead + row * line
    val bottom = top + line
    return previous.coerceIn((bottom - height).coerceAtMost(top), top).coerceIn(0, maxOffset)
}
