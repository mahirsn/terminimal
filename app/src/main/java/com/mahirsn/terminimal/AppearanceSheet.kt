package com.mahirsn.terminimal

import androidx.compose.foundation.background
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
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
private fun ThemeRow(tone: Tone, checked: Boolean, modifier: Modifier, select: () -> Unit) {
    val p = tone.palette
    Control(
        select, modifier.semantics { selected = checked }, role = Role.RadioButton, label = tone.title,
        shape = ChromeShape.card, inset = 0.dp, fill = if (checked) Chrome.card else Color.Transparent
    ) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.size(72.dp, 48.dp).background(Color(p.background), ChromeShape.tile)
                    .border(1.dp, Chrome.raised, ChromeShape.tile).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(Modifier.fillMaxWidth().height(4.dp).background(Color(p.foreground), CircleShape))
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(Modifier.weight(1f).height(4.dp).background(Color(p.ansi[4]), CircleShape))
                    Box(Modifier.weight(1f).height(4.dp).background(Color(p.ansi[5]), CircleShape))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(12.dp).height(4.dp).background(Color(p.ansi[2]), CircleShape))
                    Box(Modifier.weight(1f).height(4.dp).background(Color(p.foreground), CircleShape))
                    Box(Modifier.size(3.dp, 8.dp).background(Color(p.cursor)))
                }
            }
            BasicText(
                tone.title, Modifier.weight(1f).padding(start = 16.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = Chrome.row.copy(color = if (checked) Chrome.text else Chrome.muted)
            )
            if (checked) ControlIcon(Glyph.Check, Chrome.accent, Modifier.size(18.dp))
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

internal fun appearanceOf(service: ShellService, tab: ShellService.Tab?) = tab?.appearance ?: service.defaults.appearance

@Composable
internal fun AppearanceSheet(service: ShellService, dismiss: () -> Unit, tab: ShellService.Tab? = null) {
    val current = appearanceOf(service, tab)
    val chrome = remember(current.tone) { chromeFor(current.tone) }
    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        CompositionLocalProvider(LocalChrome provides chrome, LocalColors provides chrome.controls) {
            Column(Modifier.fillMaxSize().background(Chrome.panel).windowInsetsPadding(WindowInsets.safeDrawing)) {
                AppearanceHeader(service, tab, Glyph.Back, "Back", dismiss)
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.TopCenter) {
                    val columns = when {
                        maxWidth >= 840.dp -> 5
                        maxWidth >= 600.dp -> 4
                        maxWidth >= 360.dp -> 3
                        else -> 2
                    }
                    AppearanceEditor(service, tab, columns, Modifier.widthIn(max = 960.dp).fillMaxWidth(), preview = true)
                }
            }
        }
    }
}

@Composable
internal fun AppearancePanel(service: ShellService, tab: ShellService.Tab, close: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.background(Chrome.panel)) {
        AppearanceHeader(service, tab, Glyph.Close, "Close appearance", close)
        AppearanceEditor(service, tab, 1, Modifier.fillMaxWidth().weight(1f), preview = false)
    }
}

@Composable
private fun AppearanceHeader(service: ShellService, tab: ShellService.Tab?, glyph: Glyph, label: String, close: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Control(close, label = label) {
            ControlIcon(glyph, Chrome.text, Modifier.size(if (glyph == Glyph.Back) 26.dp else 20.dp))
        }
        Column(Modifier.weight(1f).padding(start = 6.dp)) {
            BasicText("Appearance", style = Chrome.screenTitle.copy(fontSize = 20.sp), maxLines = 1)
            BasicText(
                if (tab == null) "Default for new sessions" else if (tab.appearance == null) "${tab.label} · default" else "${tab.label} only",
                style = Chrome.cardCaption, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (tab?.appearance != null) {
            val current = tab.appearance!!
            Control({
                service.save(service.defaults.copy(appearance = current))
                service.tabs.filter { it.appearance == current }.forEach { it.appearance = null }
            }, label = "Make default", fill = Chrome.raised, shape = ChromeShape.chip, inset = 8.dp) {
                BasicText("Make default", Modifier.padding(horizontal = 12.dp), style = Chrome.nav)
            }
        }
    }
}

@Composable
private fun AppearanceEditor(service: ShellService, tab: ShellService.Tab?, columns: Int, modifier: Modifier, preview: Boolean) {
    val current = appearanceOf(service, tab)
    fun apply(next: Appearance) {
        if (tab == null) service.save(service.defaults.copy(appearance = next)) else tab.appearance = next
    }
    var query by rememberSaveable { mutableStateOf("") }
    var fonts by rememberSaveable { mutableStateOf(false) }
    val themes = remember(query) {
        val q = query.trim()
        (if (q.isEmpty()) Tone.entries else Tone.entries.filter { it.title.contains(q, true) }).chunked(columns)
    }
    LazyColumn(modifier, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp)) {
        if (preview) item { Preview(current) }
        item {
            Group("Font") {
                Control(
                    { fonts = !fonts }, Modifier.fillMaxWidth(), label = "Font: ${current.face.title}",
                    shape = RoundedCornerShape(0.dp), inset = 0.dp
                ) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicText(
                            current.face.title, Modifier.weight(1f), maxLines = 1,
                            style = Chrome.row.copy(fontFamily = current.face.family())
                        )
                        ControlIcon(if (fonts) Glyph.Up else Glyph.Down, Chrome.muted, Modifier.size(18.dp))
                    }
                }
                if (fonts) Face.entries.forEach { face ->
                    val checked = current.face == face
                    Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(Chrome.raised))
                    Control(
                        { apply(current.copy(face = face)); fonts = false },
                        Modifier.fillMaxWidth().semantics { selected = checked },
                        role = Role.RadioButton, label = face.title, shape = RoundedCornerShape(0.dp), inset = 0.dp
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                BasicText(face.title, style = Chrome.row.copy(color = if (checked) Chrome.accent else Chrome.text))
                                BasicText(
                                    "0O 1lI {} [] => ~/src", maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = Chrome.cardCaption.copy(fontFamily = face.family())
                                )
                            }
                            if (checked) ControlIcon(Glyph.Check, Chrome.accent, Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        item {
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
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 26.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText("Themes", Modifier.semantics { heading() }, style = Chrome.boldTitle)
                Spacer(Modifier.width(8.dp))
                BasicText("${Tone.entries.size}", style = Chrome.cardCaption)
            }
            ThemeSearch(query) { query = it }
            Spacer(Modifier.height(10.dp))
        }
        items(themes, key = { row -> row.first().name }) { row ->
            Row(
                Modifier.fillMaxWidth().padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { tone ->
                    if (columns == 1) ThemeRow(tone, tone == current.tone, Modifier.weight(1f)) { apply(current.copy(tone = tone)) }
                    else ThemeCard(tone, tone == current.tone, Modifier.weight(1f)) { apply(current.copy(tone = tone)) }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (themes.isEmpty()) item {
            BasicText("No theme named \"${query.trim()}\"", Modifier.padding(vertical = 16.dp), style = Chrome.cardCaption)
        }
    }
}

@Composable
private fun ThemeSearch(value: String, change: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).background(Chrome.field, ChromeShape.chip).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ControlIcon(Glyph.Search, Chrome.muted, Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) BasicText("Search themes", style = Chrome.row.copy(color = Chrome.muted))
            BasicTextField(
                value, change, Modifier.fillMaxWidth(), singleLine = true,
                textStyle = Chrome.row, cursorBrush = SolidColor(Chrome.accent)
            )
        }
        if (value.isNotEmpty()) Control({ change("") }, label = "Clear search", inset = 0.dp, minSize = 36.dp) {
            ControlIcon(Glyph.Close, Chrome.muted, Modifier.size(14.dp))
        }
    }
}
