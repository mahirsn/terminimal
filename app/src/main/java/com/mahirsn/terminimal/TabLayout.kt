package com.mahirsn.terminimal

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal data class TabLayout(val body: Dp, val showPrompt: Boolean)

internal fun tabLayout(viewport: Dp, title: Dp, count: Int): TabLayout {
    val target = Metrics.target
    val maxBody = (viewport - target).coerceIn(target, 220.dp)
    val plain = title + 14.dp
    val withPrompt = plain + Metrics.inlineIcon + 6.dp
    val showPrompt = withPrompt <= maxBody &&
        (count == 1 || (withPrompt + target) * 2 <= viewport)
    val preferred = if (showPrompt) withPrompt else plain
    val half = (viewport / 2 - target - 0.5.dp).coerceIn(target, 76.dp)
    val minimum = if (count > 1) half else target
    val body = if (preferred + target * 2 > viewport) maxBody else preferred
    return TabLayout(body.coerceIn(minimum, maxBody), showPrompt)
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
