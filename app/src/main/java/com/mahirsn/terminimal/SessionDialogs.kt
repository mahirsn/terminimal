package com.mahirsn.terminimal

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun Sheet(
    title: String, dismiss: () -> Unit, action: String? = null, apply: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalColors.current
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
            Column(Modifier.widthIn(max = 480.dp).fillMaxWidth()
                .background(c.session, RoundedCornerShape(20.dp)).padding(vertical = 6.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Control(dismiss, label = "Dismiss") {
                        ControlIcon(Glyph.Close, c.secondary, Modifier.size(18.dp))
                    }
                    BasicText(title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = Type.action.copy(color = c.primary, fontSize = 17.sp))
                    if (action != null && apply != null) {
                        Control(apply) {
                            BasicText(action, Modifier.padding(horizontal = 14.dp), style = Type.action.copy(color = c.accent))
                        }
                    }
                }
                Divider()
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp), content = content)
            }
        }
    }
}

@Composable
internal fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(LocalColors.current.border))
}

@Composable
internal fun SectionTitle(title: String) {
    BasicText(title, Modifier.padding(top = 14.dp, bottom = 6.dp),
        style = Type.key.copy(color = LocalColors.current.secondary))
}

@Composable
internal fun OptionRow(
    title: String, value: String = "", danger: Boolean = false, icon: Glyph? = null,
    navigate: Boolean = false, onClick: () -> Unit
) {
    val c = LocalColors.current
    Control(onClick, Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                ControlIcon(icon, if (danger) c.destructive else c.secondary, Modifier.size(19.dp))
                Spacer(Modifier.width(12.dp))
            }
            BasicText(title, Modifier.weight(1f), style = Type.action.copy(color = if (danger) c.destructive else c.primary))
            if (value.isNotEmpty()) {
                BasicText(value, Modifier.widthIn(max = 140.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = Type.body.copy(color = c.secondary))
            }
            if (navigate) {
                Spacer(Modifier.width(6.dp))
                ControlIcon(Glyph.Forward, c.secondary, Modifier.size(15.dp))
            }
        }
    }
}

@Composable
internal fun Choice(title: String, checked: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalColors.current
    Control(onClick, modifier.semantics { selected = checked }, role = Role.RadioButton,
        fill = if (checked) c.selected else Color.Transparent, inset = 4.dp) {
        BasicText(title, Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            style = Type.key.copy(color = if (checked) c.accent else c.secondary))
        if (checked) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp)
            .size(14.dp, 2.dp).background(c.accent, Metrics.keyShape))
    }
}

@Composable
internal fun Confirm(
    title: String, message: String, action: String, dismiss: () -> Unit, destructive: Boolean = true, confirm: () -> Unit
) {
    val c = LocalColors.current
    Dialog(onDismissRequest = dismiss) {
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth()
            .background(c.session, RoundedCornerShape(24.dp)).padding(start = 24.dp, end = 12.dp, top = 22.dp, bottom = 10.dp)) {
            BasicText(title, Modifier.padding(end = 12.dp),
                style = Type.action.copy(color = c.primary, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(10.dp))
            BasicText(message, Modifier.padding(end = 12.dp), style = Type.body.copy(color = c.secondary, fontSize = 15.sp, lineHeight = 21.sp))
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Control(dismiss, inset = 4.dp) {
                    BasicText("Cancel", Modifier.padding(horizontal = 12.dp), style = Type.action.copy(color = c.primary))
                }
                Control(confirm, inset = 4.dp) {
                    BasicText(action, Modifier.padding(horizontal = 12.dp),
                        style = Type.action.copy(color = if (destructive) c.destructive else c.accent, fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }
}

@Composable
internal fun CloseDialog(title: String, dismiss: () -> Unit, close: () -> Unit) {
    Confirm("Close $title?", "The shell and the command running in it will stop.", "Close", dismiss, confirm = close)
}

private enum class Page { Menu, Rename, Appearance, Keys }

@Composable
internal fun SessionMenu(
    tab: ShellService.Tab, service: ShellService, editPanel: Boolean, dismiss: () -> Unit, close: () -> Unit
) {
    var page by remember(tab) { mutableStateOf(if (editPanel) Page.Keys else Page.Menu) }
    when (page) {
        Page.Menu -> Sheet(tab.label, dismiss) {
            val index = service.tabs.indexOf(tab)
            OptionRow("Appearance", icon = Glyph.Appearance, navigate = true) { page = Page.Appearance }
            OptionRow("Shortcut keys", icon = Glyph.Grid, navigate = true) {
                page = Page.Keys
            }
            Divider()
            OptionRow("Rename", icon = Glyph.Rename, navigate = true) { page = Page.Rename }
            OptionRow("Duplicate", icon = Glyph.Duplicate) {
                service.duplicate(tab)
                dismiss()
            }
            if (index > 0) OptionRow("Move left", icon = Glyph.Left) { service.move(tab, -1); dismiss() }
            if (index in 0 until service.tabs.lastIndex) OptionRow("Move right", icon = Glyph.Right) { service.move(tab, 1); dismiss() }
            Divider()
            OptionRow("Close session", danger = true, icon = Glyph.Close, onClick = close)
        }
        Page.Rename -> Rename(tab, service, dismiss)
        Page.Appearance -> AppearanceSheet(service, dismiss)
        Page.Keys -> KeyEditor(tab, service, editPanel, dismiss)
    }
}

@Composable
private fun Rename(tab: ShellService.Tab, service: ShellService, dismiss: () -> Unit) {
    val c = LocalColors.current
    var text by remember { mutableStateOf(tab.label) }
    val focus = remember { FocusRequester() }
    val valid = text.isNotBlank() && service.tabs.none { it !== tab && it.label == text.trim() }
    Sheet("Rename session", dismiss, if (valid) "Save" else null, {
        if (valid) {
            tab.label = text.trim()
            dismiss()
        }
    }) {
        BasicTextField(
            text, { if (it.length <= 64 && it.none(Char::isISOControl)) text = it },
            Modifier.fillMaxWidth().focusRequester(focus).padding(vertical = 8.dp)
                .background(c.button, Metrics.tabShape).padding(14.dp),
            singleLine = true, textStyle = Type.action.copy(color = c.primary),
            cursorBrush = SolidColor(c.accent)
        )
        if (!valid) BasicText("Enter a unique name.", style = Type.body.copy(color = c.destructive))
        LaunchedEffect(Unit) { focus.requestFocus() }
    }
}
