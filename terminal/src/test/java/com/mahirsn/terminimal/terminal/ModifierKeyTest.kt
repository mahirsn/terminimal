package com.mahirsn.terminimal.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModifierKeyTest {
    private val key = ModifierKey(300)

    @Test fun singleTapAppliesToOneKey() {
        key.tap(0)
        assertTrue(key.consume())
        assertFalse(key.consume())
        key.tap(120)
        assertEquals(KeyState.Once, key.state)
    }

    @Test fun doubleTapLocksUntilTappedAgain() {
        key.tap(0)
        key.tap(250)
        assertTrue(key.consume())
        assertTrue(key.consume())
        assertEquals(KeyState.Locked, key.state)
        key.tap(400)
        assertFalse(key.consume())
    }

    @Test fun slowSecondTapCancels() {
        key.tap(0)
        key.tap(301)
        assertFalse(key.consume())
    }
}
