package com.mahirsn.terminimal

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
    val screenTitle = Type.action.merge(ui).copy(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
    val groupTitle = Type.action.merge(ui).copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal)
    val boldTitle = Type.action.merge(ui).copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
    val sectionTitle = Type.action.merge(ui).copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold)
    val cardTitle = Type.action.merge(ui).copy(fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal)
    val cardCaption = Type.body.copy(fontSize = 14.sp, lineHeight = 19.sp, color = muted)
    val row = Type.action.merge(ui).copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal)
    val nav = Type.key.copy(fontSize = 14.sp, lineHeight = 18.sp)

    val controls = ControlColors(
        session = bar, shortcut = panel, button = card, selected = selected,
        primary = text, secondary = muted, accent = accent, border = raised,
        focus = if (light) Color(0xff354661) else Color(0xffb4c6e4), pressed = raised, once = selected,
        locked = accent, destructive = danger, light = light
    )
}

internal object ChromeShape {
    val card = RoundedCornerShape(12.dp)
    val tile = RoundedCornerShape(10.dp)
    val group = RoundedCornerShape(24.dp)
    val panel = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    val fab = RoundedCornerShape(16.dp)
    val menu = RoundedCornerShape(16.dp)
    val chip = RoundedCornerShape(8.dp)
}

internal fun resolveChrome(seed: Color, base: Color): ChromePalette {
    val hue = Hue(seed)
    if (base.luminance() > .5f) {
        return ChromePalette(
            bar = Color(0xfff5f5f5),
            panel = Color(0xffffffff),
            card = Color(0xffebebeb),
            raised = Color(0xffdddddd),
            field = Color(0xffe6e6e6),
            selected = hue.tint(.89f, .05f, Color(0xffd5e3f7)),
            text = Color(0xff1e1e1e),
            muted = Color(0xff666666),
            accent = hue.tint(.52f, .16f, Color(0xff1b67c7)),
            onAccent = Color.White,
            danger = Color(0xffb3261e),
            light = true
        )
    }
    val accent = hue.tint(.64f, .17f, Color(0xff2091f6))
    return ChromePalette(
        bar = Color(0xff2c2c2c),
        panel = Color(0xff1e1e1e),
        card = Color(0xff383838),
        raised = Color(0xff474747),
        field = Color(0xff1e1e1e),
        selected = hue.tint(.37f, .079f, Color(0xff1e3c64)),
        text = Color.White,
        muted = Color(0xffababab),
        accent = accent,
        onAccent = if (contrast(Color.White, accent) >= 3f) Color.White else Color(0xff10131c),
        danger = Color(0xfff27a7c),
        light = false
    )
}

internal fun chromeFor(tone: Tone) = resolveChrome(Color(tone.palette.cursor), Color(tone.palette.background))

internal val LocalChrome = staticCompositionLocalOf { chromeFor(Tone.Night) }

internal val Chrome: ChromePalette
    @Composable @ReadOnlyComposable get() = LocalChrome.current
