package com.mahirsn.terminimal

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
internal class ChromePalette(
    val bar: Color, val panel: Color, val card: Color, val raised: Color, val field: Color,
    val selected: Color, val text: Color, val muted: Color, val accent: Color, val onAccent: Color,
    val danger: Color, val light: Boolean
) {
    private val ui = TextStyle(color = text)
    private fun style(size: Int, line: Int, weight: FontWeight, color: Color = text) =
        Type.action.merge(ui).copy(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, color = color)
    val screenTitle = style(22, 28, FontWeight.Bold)
    val groupTitle = style(15, 20, FontWeight.Medium)
    val boldTitle = style(18, 24, FontWeight.Bold)
    val cardTitle = style(15, 20, FontWeight.Medium)
    val cardCaption = style(13, 17, FontWeight.Normal, muted).copy(letterSpacing = .2.sp)
    val row = style(15, 20, FontWeight.Medium)
    val nav = Type.key.copy(fontSize = 12.sp, lineHeight = 16.sp)

    val controls = ControlColors(
        session = bar, shortcut = panel, button = card, selected = selected,
        primary = text, secondary = muted, accent = accent, border = raised,
        focus = if (light) Color(0xff354661) else Color(0xffb4c6e4), pressed = raised, once = selected,
        locked = accent, destructive = danger, light = light
    )
}

internal object ChromeShape {
    val card = RoundedCornerShape(16.dp)
    val tile = RoundedCornerShape(12.dp)
    val group = RoundedCornerShape(24.dp)
    val panel = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val fab = RoundedCornerShape(16.dp)
    val menu = RoundedCornerShape(20.dp)
    val chip = RoundedCornerShape(10.dp)
}

internal val homeChrome = ChromePalette(
    bar = Color(0xff282b3d), panel = Color(0xff1d2033), card = Color(0xff32364a), raised = Color(0xff3e4257),
    field = Color(0xff141729), selected = Color(0xff1e3c64), text = Color.White, muted = Color(0xffa3a6b8),
    accent = Color(0xff2091f6), onAccent = Color.White, danger = Color(0xfff27a7c), light = false
)

private fun reach(from: Color, to: Color, surfaces: List<Color>, ratio: Float): Color =
    (0..20).map { lerp(from, to, it / 20f) }.firstOrNull { color -> surfaces.all { contrast(color, it) >= ratio } } ?: to

internal fun sessionChrome(tone: Tone): ChromePalette {
    val base = Color(tone.palette.background)
    val ink = Color(tone.palette.foreground)
    val light = contrast(Color.Black, base) > contrast(Color.White, base)
    val pole = if (light) Color.Black else Color.White
    val lift = if (contrast(pole, lerp(base, pole, .2f)) >= 6f) ink else if (light) Color.White else Color.Black
    val bar = base
    val panel = lerp(base, lift, .03f)
    val card = lerp(base, lift, .1f)
    val raised = lerp(base, lift, .18f)
    val surfaces = listOf(bar, panel, card, raised)
    val accent = reach(Color(tone.palette.cursor), pole, surfaces, 3.1f)
    val selected = listOf(.3f, .22f, .15f, .08f).map { lerp(panel, accent, it) }
        .firstOrNull { contrast(pole, it) >= 4.6f } ?: panel
    return ChromePalette(
        bar = bar, panel = panel, card = card, raised = raised, field = panel, selected = selected,
        text = reach(ink, pole, surfaces + selected, 4.6f),
        muted = reach(lerp(ink, base, .4f), pole, surfaces, 4.6f),
        accent = accent,
        onAccent = if (contrast(Color.White, accent) >= 3f) Color.White else Color(0xff10131c),
        danger = reach(if (light) Color(0xffb3261e) else Color(0xfff27a7c), pole, surfaces, 3.1f),
        light = light
    )
}

internal val LocalChrome = staticCompositionLocalOf { homeChrome }

internal val Chrome: ChromePalette
    @Composable @ReadOnlyComposable get() = LocalChrome.current
