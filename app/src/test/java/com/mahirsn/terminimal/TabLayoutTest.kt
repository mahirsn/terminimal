package com.mahirsn.terminimal

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabLayoutTest {
    @Test fun landscapeImeLeavesRoomForTheCaret() {
        val width = sessionWidth(2392, 1080 - 695, 135)
        assertEquals(1196, width)
        assertTrue(1080 - 695 - 112 - 135 >= 2 * 50 + 24)
        assertEquals(1196, sessionWidth(2392, 1035, 135))
        assertEquals(1280, sessionWidth(2560, 1504, 102))
        assertEquals(1600, sessionWidth(1600, 2464, 102))
        assertEquals(1080, sessionWidth(1080, 1458, 135))
        for (w in 1080..2400) {
            val sessions = sessionWidth(w, 385, 135)
            assertTrue(sessions >= 675 && w - sessions >= 405)
        }
    }

    @Test fun aClippedCloseHasNoAction() {
        val tab = TabSpan(0, 336)
        for (offset in 0..336) {
            assertEquals(offset <= 66, tab.closeVisible(offset, 675, 135))
        }
        assertFalse(tab.closeVisible(333, 675, 135))
        assertFalse(TabSpan(340, 676).closeVisible(0, 675, 135))
        assertTrue(TabSpan(339, 675).closeVisible(0, 675, 135))
    }

    @Test fun roundedTabFitsAndPreservesBothTargets() {
        for (dpi in listOf(160, 213, 240, 280, 320, 360, 400, 420, 440, 450, 480, 560, 640)) {
            with(Density(dpi / 160f)) {
                val target = Metrics.target.roundToPx()
                for (width in listOf(360, 384, 640, 800)) {
                    val strip = width.dp.roundToPx() - 3 * target
                    for (title in listOf(10, 43, 44, 58, 88, 300)) {
                        for (count in 1..4) {
                            val tab = tabLayout(strip.toDp(), title.dp.roundToPx().toDp(), count)
                            val total = (tab.body + Metrics.target).roundToPx()
                            assertTrue(total - target >= target)
                            assertTrue(total <= strip)
                            if (title <= 44 && count == 2) assertTrue(2 * total <= strip)
                        }
                    }
                }
            }
        }
    }

    @Test fun twoShortTitlesFitAndThreeScrollOnPhones() {
        for (width in listOf(360, 384)) {
            val viewport = width.dp - Metrics.target * 3
            val pair = tabLayout(viewport, 44.dp, 2)
            assertTrue(pair.body >= Metrics.target)
            assertTrue((pair.body + Metrics.target) * 2 <= viewport)
            assertEquals(pair, tabLayout(viewport, 44.dp, 3))
            assertEquals(pair, tabLayout(viewport, 44.dp, 4))
            assertTrue((pair.body + Metrics.target) * 3 > viewport)
        }
    }

    @Test fun longTitlesLeaveRoomForCloseAndCanBeRevealed() {
        for (width in listOf(96, 144, 216, 240, 680)) {
            for (title in listOf(10, 44, 58, 88, 300)) {
                val tab = tabLayout(width.dp, title.dp, 1)
                assertTrue(tab.body >= Metrics.target)
                assertTrue(tab.body + Metrics.target <= width.dp)
                if (width >= 144) assertTrue(tab.showPrompt)
            }
        }
    }

    @Test fun shortTabsDoNotExposeOrphanCloseAtTheEnd() {
        for (width in listOf(216, 240)) {
            val tab = tabLayout(width.dp, 44.dp, 4)
            val gap = width.dp - (tab.body + Metrics.target) * 2
            assertTrue(gap in 0.dp..1.dp)
        }
    }

    @Test fun promptFitsOnSingleSessionAndWideDisplays() {
        assertTrue(tabLayout(216.dp, 44.dp, 1).showPrompt)
        assertTrue(tabLayout(680.dp, 44.dp, 4).showPrompt)
    }

    @Test fun everyTabKeepsItsIconOnPhones() {
        for (width in listOf(360, 384, 411)) {
            val viewport = width.dp - Metrics.target * 3
            for (title in listOf(10, 44, 58, 88, 300)) {
                for (count in 1..6) assertTrue(tabLayout(viewport, title.dp, count).showPrompt)
            }
        }
    }
}
