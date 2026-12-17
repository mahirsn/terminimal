package com.mahirsn.terminimal

import android.content.SharedPreferences
import com.mahirsn.terminimal.terminal.Cursor

internal data class Defaults(
    val appearance: Appearance = Appearance(),
    val keys: ShortcutProfile = ShortcutProfile(),
    val notify: Boolean = true
) {
    fun store(prefs: SharedPreferences) {
        prefs.edit()
            .putString("tone", appearance.tone.name)
            .putString("face", appearance.face.name)
            .putInt("size", appearance.size)
            .putString("cursor", appearance.cursor.name)
            .remove("controls")
            .putBoolean("visible", keys.visible)
            .putString("groups", keys.encode())
            .remove("row")
            .remove("panel")
            .putBoolean("notification", notify)
            .apply()
    }

    companion object {
        fun read(prefs: SharedPreferences): Defaults {
            return Defaults(
                Appearance(
                    Tone.entries.find { it.name == prefs.getString("tone", null) } ?: Tone.Night,
                    Face.entries.find { it.name == prefs.getString("face", null) } ?: Face.System,
                    prefs.getInt("size", 14).coerceIn(Appearance.MIN_SIZE, Appearance.MAX_SIZE),
                    Cursor.entries.find { it.name == prefs.getString("cursor", null) } ?: Cursor.Bar
                ),
                ShortcutProfile(
                    ShortcutProfile.decode(prefs.getString("groups", null))
                        ?: ShortcutProfile.legacy(prefs.getString("row", null))
                        ?: ShortcutProfile.DEFAULT,
                    prefs.getBoolean("visible", true)
                ),
                prefs.getBoolean("notification", true)
            )
        }
    }
}
