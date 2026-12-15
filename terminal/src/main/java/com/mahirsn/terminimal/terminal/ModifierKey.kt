package com.mahirsn.terminimal.terminal

enum class KeyState { Off, Once, Locked }

class ModifierKey(private val doubleTapMillis: Long) {
    var state = KeyState.Off
        private set

    private var lastTap = 0L

    fun tap(now: Long) {
        state = when (state) {
            KeyState.Off -> KeyState.Once
            KeyState.Once -> if (now - lastTap <= doubleTapMillis) KeyState.Locked else KeyState.Off
            KeyState.Locked -> KeyState.Off
        }
        lastTap = now
    }

    internal fun consume(): Boolean {
        val active = state != KeyState.Off
        if (state == KeyState.Once) state = KeyState.Off
        return active
    }
}
