package com.mahirsn.terminimal

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal data class TabLayout(val body: Dp, val showPrompt: Boolean)

internal fun tabLayout(viewport: Dp, title: Dp, count: Int): TabLayout {
    val target = Metrics.target
    val maxBody = (viewport - target).coerceIn(target, 220.dp)
    val icon = Metrics.inlineIcon + 6.dp
    val preferred = title + 14.dp + icon
    val half = (viewport / 2 - target - 0.5.dp).coerceIn(target, 76.dp)
    val minimum = if (count > 1) half else target
    val body = when {
        preferred + target * 2 > viewport -> maxBody
        count > 1 && (preferred + target) * 2 > viewport -> half
        else -> preferred
    }.coerceIn(minimum, maxBody)
    return TabLayout(body, body >= preferred || body >= icon + 30.dp)
}

internal data class TabSpan(val start: Int, val end: Int) {
    fun closeVisible(offset: Int, viewport: Int, target: Int): Boolean =
        end <= offset + viewport && end - target - maxOf(start, offset) >= target
}

internal fun sessionWidth(width: Int, height: Int, target: Int): Int {
    if (width < 8 * target) return width
    val wide = width >= 14 * target && width > height
    if (!wide && height >= 4 * target) return width
    val cap = if (wide) width / 2 else 8 * target
    return (width / 2).coerceIn(5 * target, minOf(cap, width - 3 * target))
}
