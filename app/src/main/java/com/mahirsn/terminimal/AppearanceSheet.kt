package com.mahirsn.terminimal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.mahirsn.terminimal.terminal.Cursor
import com.mahirsn.terminimal.terminal.TerminalPalette

@Composable
private fun Face.family(): FontFamily {
    val context = LocalContext.current
    return remember(this, context) { FontFamily(load(context)) }
}

internal fun appearanceOf(service: ShellService, tab: ShellService.Tab?) = tab?.appearance ?: service.defaults.appearance

private fun ShellService.apply(tab: ShellService.Tab?, next: Appearance) {
    if (tab == null) save(defaults.copy(appearance = next)) else tab.appearance = next
}

@Composable
internal fun AppearanceSheet(service: ShellService, dismiss: () -> Unit, tab: ShellService.Tab? = null) {
    val current = appearanceOf(service, tab)
    val chrome = remember(current.tone, tab == null) { if (tab == null) homeChrome else sessionChrome(current.tone) }
    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        CompositionLocalProvider(LocalChrome provides chrome, LocalColors provides chrome.controls) {
            BoxWithConstraints(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                val compact = maxWidth < 600.dp
                Column(
                    Modifier.widthIn(max = 640.dp).fillMaxWidth().then(if (compact) Modifier.fillMaxHeight() else Modifier.heightIn(max = 570.dp))
                        .background(Chrome.panel, ChromeShape.group)
                ) {
                    Box(Modifier.fillMaxWidth().height(66.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                        Control(dismiss, Modifier.align(Alignment.CenterStart), label = "Close") {
                            ControlIcon(Glyph.Close, Chrome.text, Modifier.size(20.dp))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            BasicText("Terminal theme & font", Modifier.semantics { heading() }, style = Chrome.boldTitle)
                            if (tab != null) BasicText(scope(tab), style = Chrome.cardCaption, maxLines = 1)
                        }
                        if (tab != null) MakeDefault(service, tab, Modifier.align(Alignment.CenterEnd))
                    }
                    LazyVerticalGrid(
                        if (compact) GridCells.Adaptive(96.dp) else GridCells.Fixed(5),
                        Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (compact) {
                                    Stepper(current) { service.apply(tab, it) }
                                    FontPicker(current, Modifier.fillMaxWidth()) { service.apply(tab, it) }
                                } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    Stepper(current) { service.apply(tab, it) }
                                    FontPicker(current, Modifier.weight(1f)) { service.apply(tab, it) }
                                }
                                CursorPicker(current) { service.apply(tab, it) }
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                        items(Tone.entries, key = { it.name }) { tone ->
                            ThemeCard(tone, tone == current.tone) { service.apply(tab, current.copy(tone = tone)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppearancePanel(service: ShellService, tab: ShellService.Tab, modifier: Modifier = Modifier) {
    val current = appearanceOf(service, tab)
    Column(modifier.background(Chrome.panel, ChromeShape.group)) {
        Row(Modifier.fillMaxWidth().height(60.dp).padding(start = 15.dp, end = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                BasicText("Appearance", style = Chrome.row.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                BasicText(scope(tab), style = Chrome.cardCaption, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            MakeDefault(service, tab)
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(start = 15.dp, end = 15.dp, bottom = 16.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BasicText("Font size", Modifier.weight(1f), style = Chrome.row.copy(color = Chrome.muted))
                        Stepper(current) { service.apply(tab, it) }
                    }
                    FontPicker(current, Modifier.fillMaxWidth()) { service.apply(tab, it) }
                    CursorPicker(current) { service.apply(tab, it) }
                    BasicText("Themes", Modifier.padding(top = 8.dp).semantics { heading() },
                        style = Chrome.row.copy(color = Chrome.muted, fontWeight = FontWeight.Bold))
                }
            }
            items(Tone.entries, key = { it.name }) { tone ->
                ThemeRow(tone, tone == current.tone) { service.apply(tab, current.copy(tone = tone)) }
            }
        }
    }
}

private fun scope(tab: ShellService.Tab) = if (tab.appearance == null) "${tab.label} · default" else "${tab.label} only"

@Composable
private fun MakeDefault(service: ShellService, tab: ShellService.Tab, modifier: Modifier = Modifier) {
    val own = tab.appearance ?: return
    Control({
        service.save(service.defaults.copy(appearance = own))
        service.tabs.filter { it.appearance == own }.forEach { it.appearance = null }
    }, modifier, label = "Make default", fill = Chrome.raised, shape = ChromeShape.chip, inset = 8.dp) {
        BasicText("Make default", Modifier.padding(horizontal = 12.dp), style = Chrome.nav.copy(color = Chrome.text))
    }
}

@Composable
private fun Stepper(current: Appearance, apply: (Appearance) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Control(
            { if (current.size > Appearance.MIN_SIZE) apply(current.copy(size = current.size - 1)) },
            Modifier.size(40.dp), minSize = 40.dp, label = "Decrease font size", fill = Chrome.raised, shape = ChromeShape.chip, inset = 0.dp
        ) { Box(Modifier.size(14.dp, 2.dp).background(Chrome.text)) }
        Box(
            Modifier.size(50.dp, 40.dp).border(1.dp, Chrome.raised, ChromeShape.chip),
            contentAlignment = Alignment.Center
        ) { BasicText("${current.size}", style = Chrome.row.copy(textAlign = TextAlign.Center)) }
        Control(
            { if (current.size < Appearance.MAX_SIZE) apply(current.copy(size = current.size + 1)) },
            Modifier.size(40.dp), minSize = 40.dp, label = "Increase font size", fill = Chrome.raised, shape = ChromeShape.chip, inset = 0.dp
        ) { ControlIcon(Glyph.Add, Chrome.text, Modifier.size(20.dp)) }
    }
}

@Composable
private fun FontPicker(current: Appearance, modifier: Modifier, apply: (Appearance) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var width by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    Box(modifier.onSizeChanged { width = it.width }) {
        Control(
            { open = !open }, Modifier.fillMaxWidth().height(40.dp), label = "Font: ${current.face.title}",
            shape = ChromeShape.chip, inset = 0.dp, minSize = 40.dp
        ) {
            Row(
                Modifier.fillMaxSize().border(1.dp, Chrome.raised, ChromeShape.chip).padding(start = 10.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText(
                    current.face.title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = Chrome.row.copy(fontFamily = current.face.family())
                )
                ControlIcon(if (open) Glyph.Up else Glyph.Down, Chrome.muted, Modifier.size(16.dp))
            }
        }
        if (open) Popup(
            offset = IntOffset(0, with(density) { 42.dp.roundToPx() }),
            onDismissRequest = { open = false },
            properties = PopupProperties(focusable = true)
        ) {
            Column(
                Modifier.width(with(density) { width.toDp() }).heightIn(max = 420.dp)
                    .shadow(8.dp, ChromeShape.menu).background(Chrome.card, ChromeShape.menu)
                    .verticalScroll(rememberScrollState()).padding(vertical = 6.dp)
            ) {
                Face.entries.forEach { face ->
                    val checked = face == current.face
                    Control(
                        { apply(current.copy(face = face)); open = false },
                        Modifier.fillMaxWidth().height(48.dp).semantics { selected = checked },
                        role = Role.RadioButton, label = face.title, shape = RoundedCornerShape(0.dp), inset = 0.dp,
                        fill = if (checked) Chrome.raised else Color.Transparent
                    ) {
                        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            BasicText(
                                face.title, Modifier.weight(1f), maxLines = 1,
                                style = Chrome.row.copy(fontFamily = face.family(), color = if (checked) Chrome.text else Chrome.muted)
                            )
                            if (checked) ControlIcon(Glyph.Check, Chrome.accent, Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CursorPicker(current: Appearance, apply: (Appearance) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BasicText("Cursor", Modifier.weight(1f), style = Chrome.row.copy(color = Chrome.muted))
        Cursor.entries.forEach { shape ->
            val active = current.cursor == shape
            Control(
                { apply(current.copy(cursor = shape)) }, Modifier.semantics { selected = active },
                role = Role.RadioButton, label = shape.title, minSize = 40.dp,
                fill = if (active) Chrome.selected else Color.Transparent, shape = ChromeShape.chip, inset = 2.dp
            ) {
                Box(Modifier.size(12.dp, 18.dp), contentAlignment = Alignment.BottomCenter) {
                    val width = if (shape == Cursor.Bar) 2.dp else 11.dp
                    val height = if (shape == Cursor.Underline) 2.dp else 17.dp
                    Box(Modifier.size(width, height).background(if (active) Chrome.accent else Chrome.muted))
                }
            }
        }
    }
}

@Composable
private fun ThemeThumb(p: TerminalPalette, modifier: Modifier) {
    val base = Color(p.background)
    val ink = Color(p.foreground)
    val band = lerp(base, ink, .45f)
    Canvas(modifier.background(base, ChromeShape.chip)) {
        val x = size.width / 102f
        val y = size.height / 66f
        fun bar(left: Float, top: Float, width: Float, height: Float, color: Color, round: Float = height / 2) = drawRoundRect(
            color, Offset(left * x, top * y), Size(width * x, height * y), CornerRadius(round * y, round * y)
        )
        bar(8f, 10f, 86f, 7f, ink)
        bar(5f, 22f, 92f, 12f, band, 3f)
        bar(8f, 25f, 45f, 6f, ink)
        bar(59f, 25f, 35f, 6f, ink)
        bar(8f, 39f, 21f, 7f, Color(p.ansi[2]))
        bar(33f, 39f, 22f, 7f, ink)
        bar(59f, 39f, 13f, 7f, ink)
        bar(76f, 38f, 5f, 9f, Color(p.cursor), 0f)
    }
}

@Composable
private fun ThemeCard(tone: Tone, checked: Boolean, select: () -> Unit) {
    Control(
        select, Modifier.fillMaxWidth().semantics { selected = checked }, role = Role.RadioButton, label = tone.title,
        shape = ChromeShape.tile, inset = 0.dp, fill = if (checked) Chrome.bar else Color.Transparent
    ) {
        Column(
            Modifier.fillMaxWidth().border(1.5.dp, if (checked) Chrome.accent else Color.Transparent, ChromeShape.tile)
                .padding(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ThemeThumb(tone.palette, Modifier.fillMaxWidth().aspectRatio(102f / 66f).border(1.dp, Chrome.card, ChromeShape.chip))
            BasicText(
                tone.title, Modifier.padding(start = 4.dp, end = 4.dp, top = 9.dp, bottom = 9.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = Chrome.cardCaption.copy(color = if (checked) Chrome.accent else Chrome.muted, textAlign = TextAlign.Center)
            )
        }
    }
}

@Composable
private fun ThemeRow(tone: Tone, checked: Boolean, select: () -> Unit) {
    Control(
        select, Modifier.fillMaxWidth().semantics { selected = checked }, role = Role.RadioButton, label = tone.title,
        shape = ChromeShape.chip, inset = 0.dp, fill = if (checked) Chrome.card else Color.Transparent
    ) {
        Row(Modifier.fillMaxWidth().padding(5.dp), verticalAlignment = Alignment.CenterVertically) {
            ThemeThumb(tone.palette, Modifier.size(72.dp, 47.dp).border(1.dp, Chrome.card, ChromeShape.chip))
            BasicText(
                tone.title, Modifier.weight(1f).padding(start = 20.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = Chrome.cardCaption.copy(color = if (checked) Chrome.text else Chrome.muted)
            )
        }
    }
}
