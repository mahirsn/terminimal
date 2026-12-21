package com.mahirsn.terminimal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mahirsn.terminimal.terminal.KeyState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class Tool(val title: String, val glyph: Glyph) {
    Keys("Keys", Glyph.Grid), Snippets("Snippets", Glyph.Snippet),
    History("History", Glyph.Clock), Appearance("Appearance", Glyph.Appearance)
}

internal const val KEY_COLUMNS = 4

internal fun packKeys(keys: List<Shortcut>): List<List<Pair<Shortcut, Int>>> {
    val rows = mutableListOf<MutableList<Pair<Shortcut, Int>>>()
    var used = KEY_COLUMNS
    for (item in keys) {
        val span = if (item.glyph == null && item.caption.length > 6) 2 else 1
        if (used + span > KEY_COLUMNS) {
            rows.lastOrNull()?.let { row ->
                val (last, width) = row.last()
                row[row.lastIndex] = last to width + KEY_COLUMNS - used
            }
            rows += mutableListOf<Pair<Shortcut, Int>>()
            used = 0
        }
        rows.last() += item to span
        used += span
    }
    return rows
}

@Composable
internal fun SidePanel(
    service: ShellService, tab: ShellService.Tab, ctrl: KeyState, alt: KeyState, imeVisible: Boolean,
    toggleKeyboard: () -> Unit, customize: () -> Unit, press: (Shortcut) -> Unit, insert: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier, initial: Tool = Tool.Keys
) {
    var tool by rememberSaveable { mutableStateOf(initial) }
    Column(modifier.clip(ChromeShape.card).background(Chrome.panel)) {
        Row(
            Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Tool.entries.forEach { item ->
                val active = item == tool
                ToolButton(item.glyph, item.title, active, Modifier.semantics { selected = active }, Role.Tab) { tool = item }
            }
            Box(Modifier.size(1.dp, 16.dp).background(Chrome.raised))
            ToolButton(if (imeVisible) Glyph.KeyboardHide else Glyph.Keyboard,
                if (imeVisible) "Hide keyboard" else "Show keyboard", false, onClick = toggleKeyboard)
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when (tool) {
                Tool.Keys -> KeysTool((tab.keys ?: service.defaults.keys).keys, ctrl, alt, customize, press)
                Tool.Snippets -> SnippetsTool(service, insert)
                Tool.History -> HistoryTool(service, tab, insert)
                Tool.Appearance -> AppearancePanel(service, tab)
            }
        }
    }
}

@Composable
private fun ToolButton(glyph: Glyph, label: String, active: Boolean, modifier: Modifier = Modifier, role: Role = Role.Button, onClick: () -> Unit) {
    Control(onClick, modifier.size(44.dp, 40.dp), role = role, label = label, minSize = 40.dp, inset = 0.dp, shape = ChromeShape.chip,
        fill = if (active) lerp(Chrome.panel, Chrome.text, .28f) else Color.Transparent) {
        ControlIcon(glyph, if (active) Chrome.text else Chrome.muted, Modifier.size(20.dp))
    }
}

@Composable
private fun KeysTool(keys: List<Shortcut>, ctrl: KeyState, alt: KeyState, customize: () -> Unit, press: (Shortcut) -> Unit) {
    val rows = remember(keys) { packKeys(keys) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 8.dp, end = 8.dp, top = 5.dp, bottom = 12.dp)
    ) {
        Control(customize, Modifier.fillMaxWidth().height(40.dp), fill = Chrome.card, shape = Metrics.keyShape, inset = 5.dp, minSize = 40.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ControlIcon(Glyph.Gear, Chrome.muted, Modifier.size(16.dp))
                BasicText("Customize", style = Chrome.row.copy(color = Chrome.muted))
            }
        }
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (item, span) ->
                    PanelKey(item, ctrl, alt, Modifier.weight(span + (span - 1) * .09f), press)
                }
                val free = KEY_COLUMNS - row.sumOf { it.second }
                repeat(free) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun PanelKey(item: Shortcut, ctrl: KeyState, alt: KeyState, modifier: Modifier, press: (Shortcut) -> Unit) {
    val state = when (item) {
        Shortcut.Ctrl -> ctrl
        Shortcut.Alt -> alt
        else -> KeyState.Off
    }
    val ink = when (state) {
        KeyState.Locked -> Chrome.onAccent
        KeyState.Once -> Chrome.text
        KeyState.Off -> Chrome.muted
    }
    Control(
        { press(item) },
        modifier.height(40.dp).semantics {
            if (item.modifier) stateDescription = when (state) {
                KeyState.Once -> "Next key"
                KeyState.Locked -> "Locked"
                KeyState.Off -> "Off"
            }
        },
        label = item.label, minSize = 40.dp, inset = 5.dp, shape = Metrics.keyShape,
        fill = when (state) {
            KeyState.Locked -> Chrome.accent
            KeyState.Once -> Chrome.selected
            KeyState.Off -> Chrome.card
        },
        modifierKey = item.modifier, inverted = state == KeyState.Locked,
        onRepeat = if (item.repeats) ({ press(item) }) else null
    ) {
        if (item.glyph != null) ControlIcon(item.glyph, ink, Modifier.size(18.dp))
        else BasicText(item.caption, style = Chrome.row.copy(color = ink, fontSize = 14.sp), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun PanelSearch(query: String, change: (String) -> Unit) {
    val style = Chrome.row
    BasicTextField(
        query, change, Modifier.fillMaxWidth().semantics { contentDescription = "Search" }, singleLine = true, textStyle = style,
        cursorBrush = SolidColor(Chrome.accent),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
        decorationBox = { field ->
            Row(
                Modifier.fillMaxWidth().height(40.dp).background(Chrome.card, ChromeShape.chip).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControlIcon(Glyph.Search, Chrome.muted, Modifier.size(16.dp))
                Box(Modifier.weight(1f).padding(start = 10.dp)) {
                    if (query.isEmpty()) BasicText("Search", style = style.copy(color = Chrome.muted))
                    field()
                }
            }
        }
    )
}

@Composable
private fun SnippetsTool(service: ShellService, insert: (String, Boolean) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Snippet?>(null) }
    val shown = service.snippets.filter { it.matches(query.trim()) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 5.dp, bottom = 16.dp)) {
        if (service.snippets.isNotEmpty()) item { PanelSearch(query) { query = it }; Spacer(Modifier.height(8.dp)) }
        else item { Empty(Glyph.Snippet, "No snippets", "Save the commands you type often and run them with one tap.", Modifier.fillMaxWidth()) }
        items(shown) { snippet ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Control(
                    { insert(snippet.script, false) }, Modifier.weight(1f), label = "Insert ${snippet.title}",
                    shape = ChromeShape.chip, inset = 0.dp, onLongClick = { editing = snippet }, longLabel = "Edit"
                ) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(34.dp).background(Chrome.card, ChromeShape.chip), contentAlignment = Alignment.Center) {
                            ControlIcon(Glyph.Snippet, Chrome.text, Modifier.size(18.dp))
                        }
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            BasicText(snippet.title, style = Chrome.row.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            BasicText(snippet.preview, style = Chrome.cardCaption.copy(fontFamily = FontFamily.Monospace),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Control({ insert(snippet.script, true) }, Modifier.size(40.dp), label = "Run ${snippet.title}", minSize = 40.dp, inset = 0.dp, shape = ChromeShape.chip) {
                    ControlIcon(Glyph.Play, Chrome.accent, Modifier.size(18.dp))
                }
            }
        }
        if (shown.isEmpty() && service.snippets.isNotEmpty()) item {
            BasicText("No snippets match “${query.trim()}”", Modifier.padding(8.dp), style = Chrome.cardCaption)
        }
        item {
            Control({ adding = true }, Modifier.fillMaxWidth(), shape = ChromeShape.chip, inset = 0.dp) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    ControlIcon(Glyph.Add, Chrome.accent, Modifier.size(18.dp))
                    BasicText("Add new snippet", Modifier.padding(start = 20.dp), style = Chrome.row.copy(color = Chrome.accent))
                }
            }
        }
    }
    if (adding) SnippetEditor(service, null) { adding = false }
    editing?.let { SnippetEditor(service, it) { editing = null } }
}

@Composable
private fun HistoryTool(service: ShellService, tab: ShellService.Tab, insert: (String, Boolean) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf<String?>(null) }
    val lines by produceState<List<String>?>(null, tab) { value = withContext(Dispatchers.IO) { service.history(tab) } }
    val all = lines ?: return
    if (all.isEmpty()) {
        Empty(Glyph.Clock, "No command history", "Commands you run in this shell will appear here.", Modifier.fillMaxSize())
        return
    }
    val shown = all.filter { it.contains(query.trim(), true) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 5.dp, bottom = 16.dp)) {
        item { PanelSearch(query) { query = it }; Spacer(Modifier.height(8.dp)) }
        items(shown) { command ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Control({ insert(command, false) }, Modifier.weight(1f), label = "Insert $command", shape = ChromeShape.chip, inset = 0.dp,
                    onLongClick = { saving = command }, longLabel = "Save as snippet") {
                    BasicText(command, Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
                        style = Chrome.row.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Control({ insert(command, true) }, Modifier.size(40.dp), label = "Run $command", minSize = 40.dp, inset = 0.dp, shape = ChromeShape.chip) {
                    ControlIcon(Glyph.Play, Chrome.accent, Modifier.size(18.dp))
                }
            }
        }
        if (shown.isEmpty()) item {
            BasicText("No commands match “${query.trim()}”", Modifier.padding(8.dp), style = Chrome.cardCaption)
        }
    }
    saving?.let { SnippetEditor(service, null, it) { saving = null } }
}
