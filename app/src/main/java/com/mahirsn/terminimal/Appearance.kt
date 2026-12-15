package com.mahirsn.terminimal

import android.content.Context
import android.graphics.Typeface
import com.mahirsn.terminimal.terminal.Cursor
import com.mahirsn.terminimal.terminal.TerminalPalette

internal enum class Face(val title: String, private val font: Int = 0) {
    System("System mono"),
    JetBrains("JetBrains Mono", R.font.jetbrains_mono),
    Plex("IBM Plex Mono", R.font.ibm_plex_mono);

    fun load(context: Context): Typeface =
        if (font == 0) Typeface.MONOSPACE else context.resources.getFont(font)
}

private fun opaque(rgb: Int) = rgb or 0xff000000.toInt()

internal enum class Tone(
    val title: String, val seed: Int, background: Int, foreground: Int, ramp: String
) {
    Night("Night", 0x4f9cf9, 0x1a1b26, 0xc0caf5,
        "15161e f7768e 9ece6a e0af68 7aa2f7 bb9af7 7dcfff a9b1d6 414868 ff8ea1 b4e384 ffc777 8db3ff c8a8ff 9ddcff c0caf5"),
    Mint("Mint", 0x8ee5c7, 0x101218, 0xe3e8f1,
        "282d38 ff818b 8ee5b5 e9c674 83baff d0a6ff 72d4df c8cfde 75829b ff9da9 a4f4d2 ffdf98 a5d0ff eac4ff 95edf2 f4f7fb"),
    Iris("Iris", 0xbba9ff, 0x19172a, 0xeeeaff,
        "332d4a ff839f 9bdfaf f1c37b 95b5ff c39cff 83dbe9 d8cee9 958cae ffaac4 a8f0ce ffe39c b2ceff e6bbff aaf2ff f8f5ff"),
    Amber("Amber", 0xffc27b, 0x211a16, 0xf6ead7,
        "40322a ff8668 c2dc88 f7c175 93bcea e79fbd 88d7c7 ddc9ae a89483 ffae90 d8eda7 ffe6a3 bbdcff ffbcd2 a1f4dc fff5df"),
    Tide("Tide", 0x82cfff, 0x0e1b28, 0xe0efff,
        "1f3448 ff8790 75dba3 f1cb70 78b7ff caa7fc 69d9e0 b8d6f2 7f99ad ffa99e a3f1c5 ffe4a3 abd7ff e0beff a1f9ff edf8ff"),
    Rose("Rose", 0xffa2bd, 0x241820, 0xffe7ee,
        "422735 ff8b95 9fdaaf f8cc84 a0bcf5 f09ed3 7ad5d6 e6c8d4 a78797 ffafbe b6efbd ffe2aa b8daff f7c1e7 97ede2 fff4f9"),
    Graphite("Graphite", 0xc3cbd4, 0x101112, 0xe5e7ea,
        "303235 e68787 96cc9c ddbe79 8baadc c59edb 85c6c2 c3c6cb 858a91 f3a7a7 b8e4af f4d494 b2cbf2 e5b9ec a6dedf f5f6f7"),
    Paper("Paper", 0x005a83, 0xf6f8fc, 0x182838,
        "24313f ab3040 167048 895600 2159a6 804099 006973 c3cbd6 596676 c52339 007848 a45d00 004cbd 8738ad 00737b e4e9f0"),
    Linen("Linen", 0x95451c, 0xfff7e8, 0x34281d,
        "352c26 a2352d 47641e 8c520e 325b95 824582 066768 d6c8b9 74634f bc2f21 466e0a a45200 195cae 97428b 007273 f5ebd8"),
    Frost("Frost", 0x5142ab, 0xf5f3ff, 0x25233c,
        "2a2541 ad334c 196b51 835508 374eb8 853c9a 006575 cac7e1 676381 c22049 007859 995200 2c4bda 9628ae 007282 e8e5f7");

    val palette = TerminalPalette(
        opaque(background), opaque(foreground), opaque(seed),
        ramp.split(' ').map { opaque(it.toInt(16)) }
    )
}

internal data class Appearance(
    val tone: Tone = Tone.Night,
    val face: Face = Face.System,
    val size: Int = 14,
    val cursor: Cursor = Cursor.Bar
) {
    init { require(size in MIN_SIZE..MAX_SIZE) }
    companion object {
        const val MIN_SIZE = 9
        const val MAX_SIZE = 24
    }
}
