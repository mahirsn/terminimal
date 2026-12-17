package com.mahirsn.terminimal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mahirsn.terminimal.terminal.Cursor

@Composable
private fun Face.family(): FontFamily {
    val context = LocalContext.current
    return remember(this, context) { FontFamily(load(context)) }
}

@Composable
private fun TextUnit.dp() = with(LocalDensity.current) { toDp() }

@Composable
private fun Preview(appearance: Appearance) {
    val p = appearance.tone.palette
    val type = TextStyle(
        fontFamily = appearance.face.family(), fontSize = appearance.size.sp,
        lineHeight = (appearance.size * 1.35f).sp, color = Color(p.foreground)
    )
    @Composable fun Line(vararg parts: Pair<String, Int>) = Row {
        parts.forEach { (text, color) -> BasicText(text, style = type.copy(color = Color(color)), maxLines = 1, softWrap = false) }
    }
    Column(
        Modifier.fillMaxWidth().background(Color(p.background), ChromeShape.card)
            .border(1.dp, Chrome.raised, ChromeShape.card).padding(16.dp)
    ) {
        Line("~/src" to p.ansi[4], " on " to p.foreground, "main" to p.ansi[5], " ❯ " to p.ansi[2], "git status" to p.foreground)
        Line("modified:   " to p.ansi[1], "app/Theme.kt" to p.ansi[1])
        Line("new file:   " to p.ansi[2], "docs/keys.md" to p.ansi[2])
        Line("~/src" to p.ansi[4], " ❯ " to p.ansi[2], "ls" to p.foreground)
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText("build/  ", style = type.copy(color = Color(p.ansi[12])))
            BasicText("run.sh", style = type.copy(color = Color(p.ansi[10])))
            BasicText("  ", style = type)
            BasicText("notes", Modifier.background(Color(p.selectionBackground)), style = type.copy(color = Color(p.selectionText)))
            BasicText("  .env", style = type.copy(color = Color(p.ansi[3])))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText("~/src", style = type.copy(color = Color(p.ansi[4])))
            BasicText(" ❯ ", style = type.copy(color = Color(p.ansi[2])))
            val size = appearance.size.sp.dp()
            val width = if (appearance.cursor == Cursor.Bar) 2.dp else size * .6f
            val height = if (appearance.cursor == Cursor.Underline) 2.dp else size
            Box(Modifier.height(size), contentAlignment = Alignment.BottomStart) {
                Box(Modifier.size(width, height).background(Color(p.cursor)))
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (index in 0 until 8) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(14.dp).background(Color(p.ansi[index]), CircleShape))
                    Box(Modifier.size(14.dp).background(Color(p.ansi[index + 8]), CircleShape))
                }
            }
        }
    }
}

@Composable
private fun ThemeCard(tone: Tone, checked: Boolean, modifier: Modifier, select: () -> Unit) {
    val p = tone.palette
    val border = if (checked) Chrome.accent else Chrome.raised
    Control(
        select, modifier.semantics { selected = checked }, role = Role.RadioButton, label = tone.title,
        shape = ChromeShape.card, inset = 0.dp, fill = Chrome.card
    ) {
        Column(
            Modifier.fillMaxWidth().border(if (checked) 2.dp else 1.dp, border, ChromeShape.card).padding(6.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().background(Color(p.background), ChromeShape.tile).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val mono = Type.key.copy(fontFamily = FontFamily.Monospace)
                Row {
                    BasicText("❯ ", style = mono.copy(color = Color(p.ansi[2])))
                    BasicText("ls", style = mono.copy(color = Color(p.foreground)), maxLines = 1)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (index in 1..6) Box(Modifier.size(10.dp).background(Color(p.ansi[index]), CircleShape))
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 6.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText(
                    tone.title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = Chrome.nav.copy(color = if (checked) Chrome.accent else Chrome.text)
                )
                if (checked) ControlIcon(Glyph.Check, Chrome.accent, Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun Themes(current: Tone, columns: Int, select: (Tone) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Tone.entries.chunked(columns).forEach { group ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                group.forEach { tone ->
                    ThemeCard(tone, tone == current, Modifier.weight(1f)) { select(tone) }
                }
                repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    BasicText(
        title, Modifier.padding(top = 26.dp, bottom = 10.dp).semantics { heading() },
        style = Chrome.boldTitle
    )
    Column(Modifier.fillMaxWidth().background(Chrome.card, ChromeShape.card), content = content)
}

@Composable
private fun GroupRow(title: String, last: Boolean = false, trailing: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(title, Modifier.weight(1f), style = Chrome.row)
        trailing()
    }
    if (!last) Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(Chrome.raised))
}

@Composable
private fun Segment(label: String, checked: Boolean, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    Control(
        onClick, Modifier.semantics { selected = checked }, role = Role.RadioButton, label = label,
        fill = if (checked) Chrome.selected else Color.Transparent, shape = ChromeShape.chip, inset = 6.dp,
        content = content
    )
}

@Composable
internal fun AppearanceSheet(service: ShellService, dismiss: () -> Unit) {
    var current by remember { mutableStateOf(service.defaults.appearance) }
    val chrome = remember(current.tone) { chromeFor(current.tone) }
    fun apply(next: Appearance) {
        current = next
        service.save(service.defaults.copy(appearance = next))
    }
    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        CompositionLocalProvider(LocalChrome provides chrome, LocalColors provides chrome.controls) {
            Column(Modifier.fillMaxSize().background(Chrome.panel).windowInsetsPadding(WindowInsets.safeDrawing)) {
                Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Control(dismiss, label = "Back") {
                        ControlIcon(Glyph.Back, Chrome.text, Modifier.size(26.dp))
                    }
                    BasicText("Font & colours", Modifier.padding(start = 6.dp), style = Chrome.screenTitle.copy(fontSize = 20.sp))
                }
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.TopCenter) {
                    val columns = when {
                        maxWidth >= 840.dp -> 5
                        maxWidth >= 600.dp -> 4
                        maxWidth >= 360.dp -> 3
                        else -> 2
                    }
                    Column(
                        Modifier.widthIn(max = 960.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
                    ) {
                        Preview(current)
                        Group("Text") {
                            Face.entries.forEachIndexed { index, face ->
                                val checked = current.face == face
                                Control(
                                    { apply(current.copy(face = face)) },
                                    Modifier.fillMaxWidth().semantics { selected = checked },
                                    role = Role.RadioButton, shape = RoundedCornerShape(0.dp), inset = 0.dp
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            BasicText(face.title, style = Chrome.row)
                                            BasicText(
                                                "0O 1lI {} [] => ~/src", maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                style = Chrome.cardCaption.copy(fontFamily = face.family())
                                            )
                                        }
                                        Box(
                                            Modifier.size(22.dp).border(2.dp, if (checked) Chrome.accent else Chrome.muted, CircleShape)
                                                .padding(5.dp).background(if (checked) Chrome.accent else Color.Transparent, CircleShape)
                                        )
                                    }
                                }
                                if (index < Face.entries.lastIndex) {
                                    Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(Chrome.raised))
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Column(Modifier.fillMaxWidth().background(Chrome.card, ChromeShape.card)) {
                            GroupRow("Size") {
                                Control(
                                    { if (current.size > Appearance.MIN_SIZE) apply(current.copy(size = current.size - 1)) },
                                    label = "Decrease size", fill = Chrome.raised, shape = ChromeShape.chip, inset = 8.dp
                                ) { Box(Modifier.size(12.dp, 2.dp).background(Chrome.text)) }
                                BasicText(
                                    "${current.size}", Modifier.width(40.dp),
                                    style = Chrome.row.copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                )
                                Control(
                                    { if (current.size < Appearance.MAX_SIZE) apply(current.copy(size = current.size + 1)) },
                                    label = "Increase size", fill = Chrome.raised, shape = ChromeShape.chip, inset = 8.dp
                                ) { ControlIcon(Glyph.Add, Chrome.text, Modifier.size(18.dp)) }
                            }
                            GroupRow("Cursor", last = true) {
                                Cursor.entries.forEach { shape ->
                                    val active = current.cursor == shape
                                    Segment(shape.title, active, { apply(current.copy(cursor = shape)) }) {
                                        Box(Modifier.size(12.dp, 18.dp), contentAlignment = Alignment.BottomCenter) {
                                            val width = if (shape == Cursor.Bar) 2.dp else 11.dp
                                            val height = if (shape == Cursor.Underline) 2.dp else 17.dp
                                            Box(Modifier.size(width, height).background(if (active) Chrome.accent else Chrome.muted))
                                        }
                                    }
                                }
                            }
                        }
                        BasicText(
                            "Theme", Modifier.padding(top = 26.dp, bottom = 10.dp).semantics { heading() },
                            style = Chrome.boldTitle
                        )
                        Themes(current.tone, columns) { apply(current.copy(tone = it)) }
                    }
                }
            }
        }
    }
}
