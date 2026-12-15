package com.mahirsn.terminimal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KeyEditor(tab: ShellService.Tab, service: ShellService, panel: Boolean, dismiss: () -> Unit) {
    val defaults = service.defaults.keys
    var specific by remember(tab) { mutableStateOf(tab.keys != null) }
    var draft by remember(tab) { mutableStateOf(tab.keys ?: defaults) }
    var custom by remember(tab) { mutableStateOf(tab.keys) }
    var expanded by remember { mutableStateOf(panel) }
    var adding by remember { mutableStateOf(false) }
    val keys = draft.keys(expanded)
    val c = LocalColors.current
    fun changeLayout(next: Boolean) {
        expanded = next
        adding = false
    }
    Sheet("Shortcut keys", dismiss, "Save", {
        tab.keys = draft.takeIf { specific }
        if (!specific) service.save(service.defaults.copy(keys = draft))
        dismiss()
    }) {
        Row {
            Choice("Bar", !expanded, Modifier.weight(1f)) { changeLayout(false) }
            Choice("Panel", expanded, Modifier.weight(1f)) { changeLayout(true) }
        }
        SectionTitle("Tap to remove · hold to move to front")
        FlowRow(Modifier.fillMaxWidth()) {
            keys.forEach { item ->
                key(item) {
                    Control(
                        { draft = draft.replace(expanded, keys - item) },
                        label = item.label, fill = c.button, inset = 4.dp,
                        onLongClick = { draft = draft.replace(expanded, listOf(item) + keys) },
                        longLabel = "Move to front"
                    ) { KeyLabel(item) }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (keys.size < Shortcut.entries.size) {
                Control({ adding = !adding }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ControlIcon(if (adding) Glyph.Hide else Glyph.Add, c.accent, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        BasicText(if (adding) "Hide keys" else "Add keys", style = Type.key.copy(color = c.accent))
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Control({
                draft = draft.replace(expanded, ShortcutProfile().keys(expanded))
                adding = false
            }) {
                BasicText("Reset layout", style = Type.key.copy(color = c.secondary))
            }
        }
        if (adding) {
            FlowRow(Modifier.fillMaxWidth()) {
                Shortcut.entries.filterNot { it in keys }.forEach { item ->
                    Control({
                        draft = draft.replace(expanded, keys + item)
                        if (keys.size + 1 == Shortcut.entries.size) adding = false
                    }, label = item.label) { KeyLabel(item) }
                }
            }
        }
        Divider()
        KeySwitch("Show shortcut bar", draft.visible) { draft = draft.copy(visible = !draft.visible) }
        KeySwitch("Only this session", specific) {
            if (specific) {
                custom = draft
                draft = defaults
            } else {
                draft = custom ?: draft
            }
            specific = !specific
            adding = false
        }
    }
}

@Composable
private fun KeySwitch(label: String, checked: Boolean, toggle: () -> Unit) {
    val c = LocalColors.current
    Control(toggle, Modifier.fillMaxWidth().semantics { toggleableState = ToggleableState(checked) },
        role = Role.Switch) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicText(label, Modifier.weight(1f), style = Type.body.copy(color = c.primary))
            Box(
                Modifier.size(34.dp, 20.dp).background(if (checked) c.accent else c.border, CircleShape)
                    .padding(3.dp),
                contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                Box(Modifier.size(14.dp).background(if (checked) c.session else c.primary, CircleShape))
            }
        }
    }
}

@Composable
private fun KeyLabel(item: Shortcut) {
    val color = LocalColors.current.primary
    if (item.glyph != null) ControlIcon(item.glyph, color, Modifier.size(Metrics.icon))
    else BasicText(item.label, Modifier.padding(horizontal = 6.dp), style = Type.key.copy(color = color))
}
