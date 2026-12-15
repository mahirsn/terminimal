package com.mahirsn.terminimal

import android.content.SharedPreferences
import com.mahirsn.terminimal.terminal.Cursor

internal data class Defaults(
    val appearance: Appearance = Appearance(),
    val keys: ShortcutProfile = ShortcutProfile()
) {
    fun store(prefs: SharedPreferences) {
        prefs.edit()
            .putString("tone", appearance.tone.name)
            .putString("face", appearance.face.name)
            .putInt("size", appearance.size)
            .putString("cursor", appearance.cursor.name)
            .remove("controls")
            .putBoolean("visible", keys.visible)
            .putString("row", keys.row.joinToString(",") { it.name })
            .putString("panel", keys.panel.joinToString(",") { it.name })
            .apply()
    }

    companion object {
        fun read(prefs: SharedPreferences): Defaults {
            val keys = ShortcutProfile()
            return Defaults(
                Appearance(
                    Tone.entries.find { it.name == prefs.getString("tone", null) } ?: Tone.Night,
                    Face.entries.find { it.name == prefs.getString("face", null) } ?: Face.System,
                    prefs.getInt("size", 14).coerceIn(Appearance.MIN_SIZE, Appearance.MAX_SIZE),
                    Cursor.entries.find { it.name == prefs.getString("cursor", null) } ?: Cursor.Bar
                ),
                ShortcutProfile(
                    ShortcutProfile.parse(prefs.getString("row", null), keys.row),
                    ShortcutProfile.parse(prefs.getString("panel", null), keys.panel),
                    prefs.getBoolean("visible", true)
                )
            )
        }
    }
}
