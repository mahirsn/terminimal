package com.mahirsn.terminimal

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sqrt

internal object Metrics {
    const val repeatDelayMs = 400L
    const val repeatEveryMs = 45L
    val target = 48.dp
    val icon = 20.dp
    val inlineIcon = 18.dp
    val buttonSize = 30.dp
    val buttonIcon = 16.dp
    val buttonShape = RoundedCornerShape(9.dp)
    val shortcutShape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
    val tabShape = RoundedCornerShape(9.dp)
    val keyShape = RoundedCornerShape(5.dp)
    val tabInset = 8.dp
    val keyInset = 9.dp
    val mark = 2.dp
    const val feedbackMs = 100
    const val transitionMs = 150
}

internal object Type {
    @OptIn(ExperimentalTextApi::class)
    val family = FontFamily(listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map {
        Font(R.font.figtree, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    })
    private val ui = TextStyle(fontFamily = family)
    val session = ui.copy(fontSize = 14.sp, lineHeight = 20.sp)
    val key = ui.copy(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
    val body = session
    val action = ui.copy(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
}

@Immutable
internal data class ControlColors(
    val session: Color,
    val shortcut: Color,
    val button: Color,
    val selected: Color,
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val border: Color,
    val focus: Color,
    val pressed: Color,
    val once: Color,
    val locked: Color,
    val destructive: Color,
    val light: Boolean = false
)

internal val LocalColors = staticCompositionLocalOf<ControlColors> { error("Missing terminal theme") }
internal val terminalBackground = Color(Tone.Mint.palette.background)

internal class Hue(seed: Color) {
    private val lab = seed.convert(ColorSpaces.Oklab)
    private val radius = sqrt(lab.green * lab.green + lab.blue * lab.blue)

    fun tint(lightness: Float, chroma: Float, fallback: Color): Color {
        if (radius < 0.008f) return fallback
        var scale = chroma / radius
        repeat(8) {
            val labColor = Color(lightness, lab.green * scale, lab.blue * scale, 1f, ColorSpaces.Oklab)
            val rgb = labColor.convert(ColorSpaces.LinearExtendedSrgb)
            if (rgb.red in 0f..1f && rgb.green in 0f..1f && rgb.blue in 0f..1f) {
                return rgb.convert(ColorSpaces.Srgb)
            }
            scale *= 0.8f
        }
        return fallback
    }
}

internal fun resolveColors(seed: Color, base: Color = terminalBackground): ControlColors {
    val hue = Hue(seed)
    val neutral = Hue(base)
    if (base.luminance() > .5f) {
        return ControlColors(
            session = neutral.tint(.946f, .012f, Color(0xffeef1f7)),
            shortcut = neutral.tint(.978f, .008f, Color(0xfffafbff)),
            button = neutral.tint(.895f, .018f, Color(0xffdde2ed)),
            selected = hue.tint(.875f, .047f, Color(0xffd2dfef)),
            primary = Color(0xff171d28),
            secondary = Color(0xff323d50),
            accent = hue.tint(.385f, .098f, Color(0xff204863)),
            border = Color(0xffc3cad6),
            focus = Color(0xff354661),
            pressed = Color(0xffc5d0de),
            once = hue.tint(.83f, .042f, Color(0xffc2d0e3)),
            locked = hue.tint(.395f, .082f, Color(0xff254664)),
            destructive = Color(0xff9b2536),
            light = true
        )
    }
    val session = neutral.tint(.225f, .017f, Color(0xff192026))
    val shortcut = neutral.tint(.262f, .02f, Color(0xff23262f))
    val selected = neutral.tint(.379f, .028f, Color(0xff3e4151))
    val locked = hue.tint(.865f, .068f, Color(0xffade6d9))
    val accent = hue.tint(.82f, .082f, Color(0xff8bd3c3))
    return ControlColors(
        session, shortcut,
        button = neutral.tint(.302f, .02f, Color(0xff2a303b)),
        selected = selected,
        primary = Color(0xffe9edf2),
        secondary = Color(0xffc3cdd9),
        accent = accent,
        border = Color(0xff303745),
        focus = Color(0xffa1b2c2),
        pressed = Color(0xff404959),
        once = hue.tint(.396f, .036f, Color(0xff374d4b)),
        locked = locked,
        destructive = Color(0xffffadaa)
    )
}

internal fun contrast(a: Color, b: Color): Float {
    val x = a.luminance()
    val y = b.luminance()
    return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
}

@Composable
internal fun controlColors(owner: Tone): ControlColors {
    val colors = remember(owner) { resolveColors(Color(owner.palette.cursor), Color(owner.palette.background)) }
    @Composable fun tint(target: Color): Color {
        val current by animateColorAsState(target, tween(Metrics.transitionMs), label = "Control tint")
        return current
    }
    return key(colors.light) {
        colors.copy(
            session = tint(colors.session), shortcut = tint(colors.shortcut), button = tint(colors.button),
            selected = tint(colors.selected), accent = tint(colors.accent),
            once = tint(colors.once), locked = tint(colors.locked)
        )
    }
}
