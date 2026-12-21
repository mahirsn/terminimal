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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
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
    val chrome = remember(current.tone, tab == null) { if (tab == null) chromeFor(current.tone) else sessionChrome(current.tone) }
    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        CompositionLocalProvider(LocalChrome provides chrome, LocalColors provides chrome.controls) {
            BoxWithConstraints(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                val compact = maxWidth < 600.dp
                Column(
                    Modifier.widthIn(max = 1000.dp).fillMaxWidth().fillMaxHeight(if (compact) 1f else .92f)
                        .background(Chrome.panel, ChromeShape.group)
                ) {
                    Box(Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Control(dismiss, Modifier.align(Alignment.CenterStart), label = "Close") {
                            ControlIcon(Glyph.Close, Chrome.text, Modifier.size(20.dp))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            BasicText("Terminal theme & font", Modifier.semantics { heading() }, style = Chrome.boldTitle.copy(fontSize = 20.sp))
                            if (tab != null) BasicText(scope(tab), style = Chrome.cardCaption, maxLines = 1)
                        }
                        if (tab != null) MakeDefault(service, tab, Modifier.align(Alignment.CenterEnd))
                    }
                    LazyVerticalGrid(
                        GridCells.Adaptive(if (compact) 104.dp else 150.dp),
                        Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (compact) {
                                    Stepper(current) { service.apply(tab, it) }
                                    FontPicker(current, Modifier.fillMaxWidth()) { service.apply(tab, it) }
                                } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
internal fun AppearancePanel(service: ShellService, tab: ShellService.Tab, close: () -> Unit, modifier: Modifier = Modifier) {
    val current = appearanceOf(service, tab)
    Column(modifier.background(Chrome.panel)) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Control(close, label = "Close appearance") {
                ControlIcon(Glyph.Close, Chrome.text, Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f).padding(start = 6.dp)) {
                BasicText("Appearance", style = Chrome.boldTitle, maxLines = 1)
                BasicText(scope(tab), style = Chrome.cardCaption, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            MakeDefault(service, tab)
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BasicText("Font size", Modifier.weight(1f), style = Chrome.row.copy(color = Chrome.muted))
                        Stepper(current) { service.apply(tab, it) }
                    }
                    FontPicker(current, Modifier.fillMaxWidth()) { service.apply(tab, it) }
                    CursorPicker(current) { service.apply(tab, it) }
                    BasicText("Themes", Modifier.padding(top = 12.dp, bottom = 4.dp).semantics { heading() },
                        style = Chrome.boldTitle.copy(color = Chrome.muted))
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
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Control(
            { if (current.size > Appearance.MIN_SIZE) apply(current.copy(size = current.size - 1)) },
            Modifier.size(48.dp), label = "Decrease font size", fill = Chrome.raised, shape = ChromeShape.chip, inset = 0.dp
        ) { Box(Modifier.size(14.dp, 2.dp).background(Chrome.text)) }
        Box(
            Modifier.size(56.dp, 48.dp).border(1.dp, Chrome.raised, ChromeShape.chip),
            contentAlignment = Alignment.Center
        ) { BasicText("${current.size}", style = Chrome.row.copy(textAlign = TextAlign.Center)) }
        Control(
            { if (current.size < Appearance.MAX_SIZE) apply(current.copy(size = current.size + 1)) },
            Modifier.size(48.dp), label = "Increase font size", fill = Chrome.raised, shape = ChromeShape.chip, inset = 0.dp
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
            { open = !open }, Modifier.fillMaxWidth().height(48.dp), label = "Font: ${current.face.title}",
            shape = ChromeShape.chip, inset = 0.dp
        ) {
            Row(
                Modifier.fillMaxSize().border(1.dp, Chrome.raised, ChromeShape.chip).padding(start = 16.dp, end = 12.dp),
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
            offset = IntOffset(0, with(density) { 52.dp.roundToPx() }),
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
                role = Role.RadioButton, label = shape.title,
                fill = if (active) Chrome.selected else Color.Transparent, shape = ChromeShape.chip, inset = 6.dp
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
    Column(
        modifier.background(Color(p.background), ChromeShape.tile).padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
    ) {
        val bar = Modifier.height(5.dp)
        Box(bar.fillMaxWidth().background(Color(p.foreground), CircleShape))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(bar.weight(3f).background(Color(p.ansi[4]), CircleShape))
            Box(bar.weight(2f).background(Color(p.ansi[5]), CircleShape))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(bar.weight(1f).background(Color(p.ansi[2]), CircleShape))
            Box(bar.weight(1f).background(Color(p.foreground), CircleShape))
            Box(bar.weight(.6f).background(Color(p.ansi[3]), CircleShape))
            Box(Modifier.size(4.dp, 10.dp).background(Color(p.cursor)))
            Spacer(Modifier.weight(.4f))
        }
    }
}

@Composable
private fun ThemeCard(tone: Tone, checked: Boolean, select: () -> Unit) {
    Control(
        select, Modifier.fillMaxWidth().semantics { selected = checked }, role = Role.RadioButton, label = tone.title,
        shape = ChromeShape.card, inset = 0.dp
    ) {
        Column(
            Modifier.fillMaxWidth().border(2.dp, if (checked) Chrome.accent else Color.Transparent, ChromeShape.card)
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ThemeThumb(tone.palette, Modifier.fillMaxWidth().aspectRatio(1.6f).border(1.dp, Chrome.raised, ChromeShape.tile))
            BasicText(
                tone.title, Modifier.padding(top = 8.dp, bottom = 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = Chrome.row.copy(fontSize = 15.sp, color = if (checked) Chrome.accent else Chrome.text, textAlign = TextAlign.Center)
            )
        }
    }
}

@Composable
private fun ThemeRow(tone: Tone, checked: Boolean, select: () -> Unit) {
    Control(
        select, Modifier.fillMaxWidth().semantics { selected = checked }, role = Role.RadioButton, label = tone.title,
        shape = ChromeShape.card, inset = 0.dp, fill = if (checked) Chrome.card else Color.Transparent
    ) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ThemeThumb(tone.palette, Modifier.size(80.dp, 52.dp).border(1.dp, Chrome.raised, ChromeShape.tile))
            BasicText(
                tone.title, Modifier.weight(1f).padding(start = 16.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = Chrome.row.copy(color = if (checked) Chrome.text else Chrome.muted)
            )
            if (checked) ControlIcon(Glyph.Check, Chrome.accent, Modifier.size(18.dp))
        }
    }
}
