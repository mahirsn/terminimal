package com.mahirsn.terminimal

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

private val rowHeight = 64.dp
private val rowGap = 8.dp

@Composable
internal fun KeyEditor(tab: ShellService.Tab?, service: ShellService, dismiss: () -> Unit) {
    var specific by remember(tab) { mutableStateOf(tab?.keys != null) }
    val profile = (if (specific) tab?.keys else null) ?: service.defaults.keys
    var editing by remember { mutableStateOf<Int?>(null) }
    var adding by remember { mutableStateOf(false) }
    fun commit(next: ShortcutProfile) {
        if (specific && tab != null) tab.keys = next
        else service.save(service.defaults.copy(keys = next))
    }
    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        CompositionLocalProvider(LocalColors provides Chrome.controls) {
            Box(Modifier.fillMaxSize().background(Chrome.panel).windowInsetsPadding(WindowInsets.safeDrawing)) {
                val index = editing
                if (adding || index != null) {
                    BackHandler { editing = null; adding = false }
                    GroupEditor(
                        initial = index?.let { profile.groups.getOrNull(it) } ?: emptyList(),
                        title = if (index == null) "New group" else "Edit group",
                        back = { editing = null; adding = false }
                    ) { group ->
                        commit(if (index == null) profile.add(group) else profile.replace(index, group))
                        editing = null
                        adding = false
                    }
                } else {
                    Groups(
                        profile, tab != null, specific, dismiss,
                        reset = { commit(profile.copy(groups = ShortcutProfile.DEFAULT)) },
                        change = ::commit,
                        edit = { editing = it },
                        add = { adding = true },
                        scope = {
                            if (tab != null) {
                                tab.keys = if (specific) null else service.defaults.keys
                                specific = !specific
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(title: String, back: () -> Unit, backGlyph: Glyph, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Control(back, label = if (backGlyph == Glyph.Close) "Close" else "Back") {
            ControlIcon(backGlyph, Chrome.text, Modifier.size(if (backGlyph == Glyph.Close) 22.dp else 26.dp))
        }
        BasicText(title, Modifier.weight(1f).padding(start = 6.dp), style = Chrome.screenTitle.copy(fontSize = 20.sp))
        actions()
    }
}

@Composable
private fun KeyCap(item: Shortcut?, modifier: Modifier = Modifier, selected: Boolean = false) {
    val shape = Metrics.keyShape
    Box(
        modifier.height(40.dp).widthIn(min = 44.dp)
            .background(if (item == null) Chrome.field else Chrome.raised, shape)
            .then(if (selected) Modifier.border(2.dp, Chrome.accent, shape) else Modifier)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            item == null -> Unit
            item.glyph != null -> ControlIcon(item.glyph, Chrome.text, Modifier.size(Metrics.icon))
            else -> BasicText(item.label, style = Type.key.copy(color = Chrome.text), maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun Groups(
    profile: ShortcutProfile, perSession: Boolean, specific: Boolean, dismiss: () -> Unit,
    reset: () -> Unit, change: (ShortcutProfile) -> Unit, edit: (Int) -> Unit, add: () -> Unit, scope: () -> Unit
) {
    val density = LocalDensity.current
    val step = with(density) { (rowHeight + rowGap).toPx() }
    var dragging by remember { mutableStateOf<Int?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val current by rememberUpdatedState(profile)
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Header("Shortcut keys", dismiss, Glyph.Close) {
                Control(reset, label = "Reset to default") {
                    ControlIcon(Glyph.Undo, Chrome.text, Modifier.size(22.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState(), enabled = dragging == null)
                    .padding(start = 16.dp, end = 16.dp, bottom = 96.dp)
            ) {
                BasicText(
                    "Keys appear on the bar in these groups. Tap a group to change it, drag ≡ to reorder.",
                    Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    style = Chrome.cardCaption.copy(textAlign = TextAlign.Center)
                )
                Column(verticalArrangement = Arrangement.spacedBy(rowGap)) {
                    profile.groups.forEachIndexed { index, group ->
                        key(group) {
                            val position by rememberUpdatedState(index)
                            val lifted = dragging == index
                            Row(
                                Modifier.fillMaxWidth().height(rowHeight)
                                    .graphicsLayer {
                                        translationY = if (lifted) offset else 0f
                                        shadowElevation = if (lifted) 12f else 0f
                                        shape = ChromeShape.card
                                        clip = lifted
                                    }
                                    .background(if (lifted) Chrome.raised else Chrome.card, ChromeShape.card),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Control(
                                    { if (profile.groups.size > 1) change(profile.remove(index)) },
                                    label = "Remove group ${index + 1}"
                                ) {
                                    ControlIcon(Glyph.Trash, if (profile.groups.size > 1) Chrome.muted else Chrome.raised,
                                        Modifier.size(20.dp))
                                }
                                Control(
                                    { edit(index) }, Modifier.weight(1f).fillMaxHeight(),
                                    label = "Edit group ${index + 1}: " + group.joinToString { it.label },
                                    inset = 0.dp, shape = ChromeShape.card
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        group.forEach { KeyCap(it) }
                                    }
                                }
                                Box(
                                    Modifier.size(Metrics.target).pointerInput(Unit) {
                                        detectDragGestures(
                                            onDragStart = { dragging = position; offset = 0f },
                                            onDragEnd = { dragging = null; offset = 0f },
                                            onDragCancel = { dragging = null; offset = 0f }
                                        ) { pointer, amount ->
                                            pointer.consume()
                                            val from = dragging ?: return@detectDragGestures
                                            offset += amount.y
                                            val shift = (offset / step).roundToInt()
                                            val to = (from + shift).coerceIn(0, current.groups.lastIndex)
                                            if (to != from) {
                                                change(current.move(from, to))
                                                dragging = to
                                                offset -= (to - from) * step
                                            }
                                        }
                                    }.semantics { contentDescription = "Reorder group ${index + 1}" },
                                    contentAlignment = Alignment.Center
                                ) {
                                    ControlIcon(Glyph.Handle, Chrome.muted, Modifier.size(22.dp))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Column(Modifier.fillMaxWidth().background(Chrome.card, ChromeShape.card)) {
                    Toggle("Show key bar", profile.visible) { change(profile.copy(visible = !profile.visible)) }
                    if (perSession) {
                        Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(Chrome.raised))
                        Toggle("Only this session", specific, scope)
                    }
                }
            }
        }
        Control(
            add, Modifier.align(Alignment.BottomEnd).padding(20.dp).size(56.dp),
            label = "New group", fill = Chrome.accent, shape = ChromeShape.fab, inset = 0.dp, inverted = true
        ) {
            ControlIcon(Glyph.Add, Chrome.onAccent, Modifier.size(26.dp))
        }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, toggle: () -> Unit) {
    Control(
        toggle, Modifier.fillMaxWidth().semantics { toggleableState = ToggleableState(checked) },
        role = Role.Switch, shape = ChromeShape.card, inset = 0.dp
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicText(label, Modifier.weight(1f), style = Chrome.row)
            Box(
                Modifier.size(44.dp, 26.dp).background(if (checked) Chrome.accent else Chrome.raised, CircleShape).padding(3.dp),
                contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                Box(Modifier.size(20.dp).background(if (checked) Chrome.onAccent else Chrome.muted, CircleShape))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupEditor(initial: List<Shortcut>, title: String, back: () -> Unit, save: (List<Shortcut>) -> Unit) {
    val slots = remember { mutableStateListOf<Shortcut?>().apply { repeat(ShortcutProfile.GROUP_SIZE) { add(initial.getOrNull(it)) } } }
    var cursor by remember { mutableIntStateOf(slots.indexOfFirst { it == null }.takeIf { it >= 0 } ?: 0) }
    val chosen = slots.filterNotNull()
    Column(Modifier.fillMaxSize()) {
        Header(title, back, Glyph.Back) {
            Control({ if (chosen.isNotEmpty()) save(chosen) }, label = "Save group") {
                ControlIcon(Glyph.Check, if (chosen.isNotEmpty()) Chrome.accent else Chrome.raised, Modifier.size(24.dp))
            }
        }
        Row(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().background(Chrome.card, ChromeShape.card).padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            slots.forEachIndexed { index, item ->
                Control(
                    {
                        if (item != null && cursor == index) slots[index] = null
                        cursor = index
                    },
                    label = item?.let { "Slot ${index + 1}: ${it.label}, tap again to clear" } ?: "Empty slot ${index + 1}",
                    inset = 0.dp, minSize = 44.dp
                ) { KeyCap(item, Modifier.widthIn(min = 52.dp), selected = cursor == index) }
            }
        }
        BasicText(
            "Pick keys for the highlighted slot. Tap a filled slot twice to clear it.",
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            style = Chrome.cardCaption.copy(textAlign = TextAlign.Center)
        )
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
        ) {
            Category.entries.forEach { category ->
                BasicText(
                    category.title, Modifier.padding(top = 14.dp, bottom = 8.dp).semantics { heading() },
                    style = Chrome.cardCaption
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Shortcut.catalog.filter { it.category == category }.forEach { item ->
                        val used = item in slots
                        Control(
                            {
                                if (used) {
                                    slots[slots.indexOf(item)] = null
                                } else {
                                    slots[cursor] = item
                                    val next = (1..ShortcutProfile.GROUP_SIZE).map { (cursor + it) % ShortcutProfile.GROUP_SIZE }
                                        .firstOrNull { slots[it] == null }
                                    if (next != null) cursor = next
                                }
                            },
                            label = item.label, inset = 0.dp, minSize = 40.dp
                        ) { KeyCap(item, selected = used) }
                    }
                }
            }
        }
    }
}
