package com.mahirsn.terminimal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mahirsn.terminimal.terminal.Cursor

@Composable
private fun Face.family(): FontFamily {
    val context = LocalContext.current
    return remember(this, context) { FontFamily(load(context)) }
}

@Composable
private fun Sample(appearance: Appearance) {
    val p = appearance.tone.palette
    val type = TextStyle(fontFamily = appearance.face.family(), fontSize = appearance.size.sp, color = Color(p.foreground))
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)
        .background(Color(p.background), Metrics.tabShape).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText("home ❯ ", style = type.copy(color = Color(p.ansi[2])))
            BasicText("ls -a", style = type)
            val size = appearance.size
            val width = if (appearance.cursor == Cursor.Bar) 2.dp else (size * .6f).sp.toDpScaled()
            val height = if (appearance.cursor == Cursor.Underline) 2.dp else size.sp.toDpScaled()
            Box(Modifier.height(size.sp.toDpScaled()), contentAlignment = Alignment.BottomStart) {
                Box(Modifier.size(width, height).background(Color(p.cursor)))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText("src/  ", style = type.copy(color = Color(p.ansi[12])))
            BasicText("notes", Modifier.background(Color(p.selectionBackground)), style = type.copy(color = Color(p.selectionText)))
            BasicText("  .git", style = type.copy(color = Color(p.ansi[3])))
        }
    }
}

@Composable
private fun androidx.compose.ui.unit.TextUnit.toDpScaled() =
    with(androidx.compose.ui.platform.LocalDensity.current) { toDp() }

@Composable
private fun Themes(current: Tone, select: (Tone) -> Unit) {
    val c = LocalColors.current
    Tone.entries.chunked(3).forEach { group ->
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            group.forEach { tone ->
                val palette = tone.palette
                val checked = current == tone
                val border = if (checked) c.accent else c.border
                Control({ select(tone) }, Modifier.weight(1f).semantics { selected = checked }
                    .border(if (checked) 2.dp else 1.dp, border, Metrics.tabShape),
                    role = Role.RadioButton, inset = 2.dp) {
                    Column(Modifier.fillMaxWidth().padding(4.dp)) {
                        Column(Modifier.fillMaxWidth().background(Color(palette.background), Metrics.keyShape).padding(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BasicText("❯ ", style = Type.key.copy(color = Color(palette.cursor)))
                                BasicText("src", style = Type.key.copy(fontFamily = FontFamily.Monospace,
                                    color = Color(palette.ansi[4])), maxLines = 1)
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            BasicText(tone.title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = Type.key.copy(color = if (checked) c.accent else c.primary))
                            if (checked) ControlIcon(Glyph.Check, c.accent, Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}

private enum class Picker { Theme, Font }

@Composable
internal fun AppearanceSheet(service: ShellService, dismiss: () -> Unit) {
    var current by remember { mutableStateOf(service.defaults.appearance) }
    var picker by remember { mutableStateOf<Picker?>(null) }
    val c = controlColors(current.tone)
    CompositionLocalProvider(LocalColors provides c) {
        Sheet("Appearance", dismiss, "Save", {
            service.save(service.defaults.copy(appearance = current))
            dismiss()
        }) {
            Sample(current)
            Spacer(Modifier.height(8.dp))
            OptionRow("Theme", current.tone.title, navigate = true) {
                picker = if (picker == Picker.Theme) null else Picker.Theme
            }
            if (picker == Picker.Theme) {
                Themes(current.tone) {
                    current = current.copy(tone = it)
                    picker = null
                }
            }
            OptionRow("Font", current.face.title, navigate = true) {
                picker = if (picker == Picker.Font) null else Picker.Font
            }
            if (picker == Picker.Font) {
                Face.entries.forEach { face ->
                    Control(
                        { current = current.copy(face = face); picker = null },
                        Modifier.fillMaxWidth().semantics { selected = current.face == face }, role = Role.RadioButton,
                        inset = 2.dp, fill = if (current.face == face) c.selected else Color.Transparent
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 3.dp)) {
                                BasicText(face.title, style = Type.body.copy(fontFamily = face.family(), color = c.primary))
                                BasicText("0O 1Il  {} []  =>  ~/src", maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = Type.key.copy(fontFamily = face.family(), color = c.secondary))
                            }
                            Box(Modifier.width(30.dp), contentAlignment = Alignment.CenterEnd) {
                                if (current.face == face) ControlIcon(Glyph.Check, c.accent, Modifier.size(Metrics.inlineIcon))
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BasicText("Size", Modifier.weight(1f), style = Type.body.copy(color = c.primary))
                if (current.size > Appearance.MIN_SIZE) Control({ current = current.copy(size = current.size - 1) },
                    label = "Decrease size", fill = c.button, compactSurface = true) {
                    Box(Modifier.size(12.dp, 2.dp).background(c.primary))
                }
                BasicText("${current.size} sp", style = Type.key.copy(color = c.primary))
                if (current.size < Appearance.MAX_SIZE) Control({ current = current.copy(size = current.size + 1) },
                    label = "Increase size", fill = c.button, compactSurface = true) {
                    ControlIcon(Glyph.Add, c.primary, Modifier.size(Metrics.buttonIcon))
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BasicText("Cursor", Modifier.weight(1f), style = Type.body.copy(color = c.primary))
                Cursor.entries.forEach { shape ->
                    val active = current.cursor == shape
                    Control(
                        { current = current.copy(cursor = shape) },
                        Modifier.semantics { selected = active },
                        role = Role.RadioButton, label = shape.title, compactSurface = true,
                        fill = if (active) c.selected else Color.Transparent
                    ) {
                        Box(Modifier.size(11.dp, 16.dp), contentAlignment = Alignment.BottomCenter) {
                            val width = if (shape == Cursor.Bar) 2.dp else 10.dp
                            val height = if (shape == Cursor.Underline) 2.dp else 15.dp
                            Box(Modifier.size(width, height).background(if (active) c.accent else c.secondary))
                        }
                    }
                }
            }
        }
    }
}
