package com.mahirsn.terminimal

import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import com.mahirsn.terminimal.terminal.Cursor
import com.mahirsn.terminimal.terminal.TerminalPalette
import java.io.File

internal enum class Face(val title: String, private val font: Int = 0) {
    System("System mono"),
    JetBrains("JetBrains Mono", R.font.jetbrains_mono),
    Plex("IBM Plex Mono", R.font.ibm_plex_mono),
    Anonymous("Anonymous Pro", R.font.anonymous_pro),
    Azeret("Azeret Mono", R.font.azeret_mono),
    Cascadia("Cascadia Code", R.font.cascadia_code),
    CascadiaMono("Cascadia Mono", R.font.cascadia_mono),
    CourierPrime("Courier Prime", R.font.courier_prime),
    Cousine("Cousine", R.font.cousine),
    DejaVu("DejaVu Sans Mono", R.font.dejavu_sans_mono),
    DM("DM Mono", R.font.dm_mono),
    FiraCode("Fira Code", R.font.fira_code),
    Fira("Fira Mono", R.font.fira_mono),
    Fragment("Fragment Mono", R.font.fragment_mono),
    Geist("Geist Mono", R.font.geist_mono),
    Hack("Hack", R.font.hack),
    Inconsolata("Inconsolata", R.font.inconsolata),
    Martian("Martian Mono", R.font.martian_mono),
    Argon("Monaspace Argon", R.font.monaspace_argon),
    Krypton("Monaspace Krypton", R.font.monaspace_krypton),
    Neon("Monaspace Neon", R.font.monaspace_neon),
    Radon("Monaspace Radon", R.font.monaspace_radon),
    Xenon("Monaspace Xenon", R.font.monaspace_xenon),
    Noto("Noto Sans Mono", R.font.noto_sans_mono),
    Oxygen("Oxygen Mono", R.font.oxygen_mono),
    PT("PT Mono", R.font.pt_mono),
    RedHat("Red Hat Mono", R.font.red_hat_mono),
    Roboto("Roboto Mono", R.font.roboto_mono),
    ShareTech("Share Tech Mono", R.font.share_tech_mono),
    Sometype("Sometype Mono", R.font.sometype_mono),
    SourceCode("Source Code Pro", R.font.source_code_pro),
    Space("Space Mono", R.font.space_mono),
    Ubuntu("Ubuntu Mono", R.font.ubuntu_mono),
    Victor("Victor Mono", R.font.victor_mono);

    fun load(context: Context): Typeface = runCatching {
        val main = if (font == 0) family(Font.Builder(File(SYSTEM_MONO)))
        else family(Font.Builder(context.resources, font))
        Typeface.CustomFallbackBuilder(main)
            .addCustomFallback(family(Font.Builder(context.resources, R.font.nerd_symbols)))
            .setSystemFallback("monospace")
            .build()
    }.getOrElse { if (font == 0) Typeface.MONOSPACE else context.resources.getFont(font) }

    private fun family(font: Font.Builder) = FontFamily.Builder(font.build()).build()

    private companion object {
        const val SYSTEM_MONO = "/system/fonts/DroidSansMono.ttf"
    }
}

private fun opaque(rgb: Int) = rgb or 0xff000000.toInt()

internal class Tone(val name: String, val title: String, val palette: TerminalPalette) {
    override fun equals(other: Any?) = other is Tone && other.name == name
    override fun hashCode() = name.hashCode()
    override fun toString() = name

    companion object {
        private const val IMPORTED = "theme:"

        private fun of(name: String, title: String, seed: Int, background: Int, foreground: Int, ramp: String) = Tone(
            name, title,
            TerminalPalette(opaque(background), opaque(foreground), opaque(seed), ramp.split(' ').map { opaque(it.toInt(16)) })
        )

        val Night = of("Night", "Night", 0x4f9cf9, 0x1a1b26, 0xc0caf5,
            "15161e f7768e 9ece6a e0af68 7aa2f7 bb9af7 7dcfff a9b1d6 414868 ff8ea1 b4e384 ffc777 8db3ff c8a8ff 9ddcff c0caf5")
        val Mint = of("Mint", "Mint", 0x8ee5c7, 0x101218, 0xe3e8f1,
            "282d38 ff818b 8ee5b5 e9c674 83baff d0a6ff 72d4df c8cfde 75829b ff9da9 a4f4d2 ffdf98 a5d0ff eac4ff 95edf2 f4f7fb")
        val Iris = of("Iris", "Iris", 0xbba9ff, 0x19172a, 0xeeeaff,
            "332d4a ff839f 9bdfaf f1c37b 95b5ff c39cff 83dbe9 d8cee9 958cae ffaac4 a8f0ce ffe39c b2ceff e6bbff aaf2ff f8f5ff")
        val Amber = of("Amber", "Amber", 0xffc27b, 0x211a16, 0xf6ead7,
            "40322a ff8668 c2dc88 f7c175 93bcea e79fbd 88d7c7 ddc9ae a89483 ffae90 d8eda7 ffe6a3 bbdcff ffbcd2 a1f4dc fff5df")
        val Tide = of("Tide", "Tide", 0x82cfff, 0x0e1b28, 0xe0efff,
            "1f3448 ff8790 75dba3 f1cb70 78b7ff caa7fc 69d9e0 b8d6f2 7f99ad ffa99e a3f1c5 ffe4a3 abd7ff e0beff a1f9ff edf8ff")
        val Rose = of("Rose", "Rose", 0xffa2bd, 0x241820, 0xffe7ee,
            "422735 ff8b95 9fdaaf f8cc84 a0bcf5 f09ed3 7ad5d6 e6c8d4 a78797 ffafbe b6efbd ffe2aa b8daff f7c1e7 97ede2 fff4f9")
        val Graphite = of("Graphite", "Graphite", 0xc3cbd4, 0x101112, 0xe5e7ea,
            "303235 e68787 96cc9c ddbe79 8baadc c59edb 85c6c2 c3c6cb 858a91 f3a7a7 b8e4af f4d494 b2cbf2 e5b9ec a6dedf f5f6f7")
        val Paper = of("Paper", "Paper", 0x005a83, 0xf6f8fc, 0x182838,
            "24313f ab3040 167048 895600 2159a6 804099 006973 c3cbd6 596676 c52339 007848 a45d00 004cbd 8738ad 00737b e4e9f0")
        val Linen = of("Linen", "Linen", 0x95451c, 0xfff7e8, 0x34281d,
            "352c26 a2352d 47641e 8c520e 325b95 824582 066768 d6c8b9 74634f bc2f21 466e0a a45200 195cae 97428b 007273 f5ebd8")
        val Frost = of("Frost", "Frost", 0x5142ab, 0xf5f3ff, 0x25233c,
            "2a2541 ad334c 196b51 835508 374eb8 853c9a 006575 cac7e1 676381 c22049 007859 995200 2c4bda 9628ae 007282 e8e5f7")
        val Mocha = of("Mocha", "Catppuccin Mocha", 0xcba6f7, 0x1e1e2e, 0xcdd6f4,
            "45475a f38ba8 a6e3a1 f9e2af 89b4fa f5c2e7 94e2d5 bac2de 585b70 f37799 89d88b ebd391 74a8fc f2aede 6bd7ca a6adc8")
        val Macchiato = of("Macchiato", "Catppuccin Macchiato", 0xc6a0f6, 0x24273a, 0xcad3f5,
            "494d64 ed8796 a6da95 eed49f 8aadf4 f5bde6 8bd5ca b8c0e0 5b6078 ec7486 8ccf7f e1c682 78a1f6 f2a9dd 63cbc0 a5adcb")
        val Frappe = of("Frappe", "Catppuccin Frappé", 0xca9ee6, 0x303446, 0xc6d0f5,
            "51576d e78284 a6d189 e5c890 8caaee f4b8e4 81c8be b5bfe2 626880 e67172 8ec772 d9ba73 7b9ef0 f2a4db 5abfb5 a5adce")
        val Latte = of("Latte", "Catppuccin Latte", 0x8839ef, 0xeff1f5, 0x4c4f69,
            "5c5f77 d20f39 40a02b df8e1d 1e66f5 ea76cb 179299 acb0be 6c6f85 de293e 49af3d eea02d 456eff fe85d8 2d9fa8 bcc0cc")
        val Dracula = of("Dracula", "Dracula", 0xbd93f9, 0x282a36, 0xf8f8f2,
            "21222c ff5555 50fa7b f1fa8c bd93f9 ff79c6 8be9fd f8f8f2 6272a4 ff6e6e 69ff94 ffffa5 d6acff ff92df a4ffff ffffff")
        val Nord = of("Nord", "Nord", 0x88c0d0, 0x2e3440, 0xd8dee9,
            "3b4252 bf616a a3be8c ebcb8b 81a1c1 b48ead 88c0d0 e5e9f0 4c566a c5727a b1c89d efd49f 8fabc8 be9db8 8fbcbb eceff4")
        val Gruvbox = of("Gruvbox", "Gruvbox", 0xfabd2f, 0x282828, 0xebdbb2,
            "3c3836 cc241d 98971a d79921 458588 b16286 689d6a a89984 928374 fb4934 b8bb26 fabd2f 83a598 d3869b 8ec07c ebdbb2")
        val RosePine = of("RosePine", "Rosé Pine", 0xc4a7e7, 0x191724, 0xe0def4,
            "26233a eb6f92 31748f f6c177 9ccfd8 c4a7e7 ebbcba e0def4 6e6a86 f083a2 3d8aa8 f8cd8f afd8df cfb8ec f0cbc9 f2f0fb")
        val Kanagawa = of("Kanagawa", "Kanagawa", 0x7e9cd8, 0x1f1f28, 0xdcd7ba,
            "16161d c34043 76946a c0a36e 7e9cd8 957fb8 6a9589 c8c093 727169 e82424 98bb6c e6c384 7fb4ca 938aa9 7aa89f dcd7ba")
        val Everforest = of("Everforest", "Everforest", 0xa7c080, 0x2d353b, 0xd3c6aa,
            "475258 e67e80 a7c080 dbbc7f 7fbbb3 d699b6 83c092 d3c6aa 859289 ea9192 b4ca93 e2c895 92c6bf deabc2 96cba3 e2d8c2")
        val GitHub = of("GitHub", "GitHub Dark", 0x58a6ff, 0x0d1117, 0xe6edf3,
            "484f58 ff7b72 3fb950 d29922 58a6ff bc8cff 39c5cf b1bac4 6e7681 ffa198 56d364 e3b341 79c0ff d2a8ff 56d4dd ffffff")

        val builtIn = listOf(Night, Mint, Iris, Amber, Tide, Rose, Graphite, Paper, Linen, Frost, Mocha, Macchiato, Frappe, Latte, Dracula, Nord, Gruvbox, RosePine, Kanagawa, Everforest, GitHub)

        val imported: List<Tone> by lazy {
            val titles = builtIn.map { it.title.lowercase() }.toSet()
            Tone::class.java.classLoader?.getResourceAsStream("themes.txt")?.bufferedReader()?.useLines { lines ->
                lines.mapNotNull(::parse).filter { it.title.lowercase() !in titles }.toList()
            }.orEmpty()
        }

        val entries: List<Tone> by lazy { builtIn + imported }

        fun find(name: String?): Tone? = name?.let { id -> builtIn.find { it.name == id } ?: imported.find { it.name == id } }

        internal fun parse(line: String): Tone? {
            val parts = line.split('|')
            if (parts.size != 20 || parts[0].isBlank()) return null
            val colors = parts.drop(1).map { part -> part.takeIf { it.length == 6 }?.toIntOrNull(16) ?: return null }
            return Tone(
                IMPORTED + parts[0], parts[0],
                TerminalPalette(opaque(colors[0]), opaque(colors[1]), opaque(colors[2]), colors.drop(3).map(::opaque))
            )
        }
    }
}

internal data class Appearance(
    val tone: Tone = Tone.Night,
    val face: Face = Face.System,
    val size: Int = 14,
    val cursor: Cursor = Cursor.Bar
) {
    init { require(size in MIN_SIZE..MAX_SIZE) }
    companion object {
        const val MIN_SIZE = 5
        const val MAX_SIZE = 24
    }
}
