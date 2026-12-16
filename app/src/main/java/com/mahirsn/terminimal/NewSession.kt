package com.mahirsn.terminimal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mahirsn.terminimal.linux.Distro
import com.mahirsn.terminimal.linux.ImageRef
import com.mahirsn.terminimal.linux.presets

private enum class NewPage { Main, Catalog, Manage }

@Composable
internal fun NewSessionSheet(service: ShellService, dismiss: () -> Unit) {
    var page by remember { mutableStateOf(NewPage.Main) }
    var removing by remember { mutableStateOf<Distro?>(null) }
    when (page) {
        NewPage.Main -> Sheet("New session", dismiss) {
            OptionRow("Android shell", "sh", icon = Glyph.Android) { service.open(); dismiss() }
            InstallCard(service) { distro -> service.open(distro); dismiss() }
            if (service.distros.isNotEmpty()) {
                SectionTitle("Linux")
                service.distros.forEach { distro ->
                    OptionRow(distro.name, distro.image, icon = distroGlyph(distro.image)) { service.open(distro); dismiss() }
                }
            }
            Divider()
            OptionRow("Install a distribution", icon = Glyph.Add, navigate = true) { page = NewPage.Catalog }
            if (service.distros.isNotEmpty()) {
                OptionRow("Manage distributions", icon = Glyph.Rename, navigate = true) { page = NewPage.Manage }
            }
        }
        NewPage.Catalog -> Catalog(service, dismiss) { page = NewPage.Main }
        NewPage.Manage -> Sheet("Distributions", { page = NewPage.Main }) {
            service.distros.forEach { distro ->
                OptionRow("Remove ${distro.name}", distro.image, danger = true, icon = Glyph.Close) { removing = distro }
            }
            LaunchedEffect(service.distros.isEmpty()) { if (service.distros.isEmpty()) page = NewPage.Main }
        }
    }
    removing?.let { distro ->
        Sheet("Remove ${distro.name}?", { removing = null }) {
            val c = LocalColors.current
            BasicText("Its files and every open session in it will be deleted.",
                style = Type.body.copy(color = c.secondary))
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
                Control({ removing = null }) {
                    BasicText("Cancel", Modifier.padding(horizontal = 12.dp), style = Type.action.copy(color = c.primary))
                }
                Control({ service.remove(distro); removing = null }, fill = c.button, inset = 3.dp) {
                    BasicText("Remove", Modifier.padding(horizontal = 14.dp), style = Type.action.copy(color = c.destructive))
                }
            }
        }
    }
}

@Composable
private fun Catalog(service: ShellService, dismiss: () -> Unit, back: () -> Unit) {
    val c = LocalColors.current
    var custom by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val busy = service.install?.let { it.error == null && it.finished == null } == true
    fun start(name: String, image: String) {
        val ref = runCatching { ImageRef.parse(image) }
        ref.exceptionOrNull()?.let { error = it.message; return }
        service.install(name, ref.getOrThrow())
        back()
    }
    Sheet("Install a distribution", back) {
        if (busy) BasicText("Another install is running.", Modifier.padding(vertical = 6.dp),
            style = Type.body.copy(color = c.secondary))
        SectionTitle("Popular")
        presets.forEach { preset ->
            OptionRow(preset.name, preset.note, icon = distroGlyph(preset.image)) { if (!busy) start(preset.name, preset.image) }
        }
        SectionTitle("Any container image")
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                custom, { custom = it.trim(); error = null },
                Modifier.weight(1f).padding(vertical = 8.dp).background(c.button, Metrics.tabShape).padding(14.dp),
                singleLine = true, textStyle = Type.action.copy(color = c.primary), cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { if (!busy && custom.isNotEmpty()) start(customName(custom), custom) }),
                decorationBox = { field ->
                    if (custom.isEmpty()) BasicText("e.g. debian:bookworm",
                        style = Type.action.copy(color = c.secondary))
                    field()
                }
            )
            Spacer(Modifier.width(8.dp))
            Control({ if (!busy && custom.isNotEmpty()) start(customName(custom), custom) }, fill = c.button, inset = 3.dp) {
                BasicText("Install", Modifier.padding(horizontal = 14.dp), style = Type.action.copy(color = c.accent))
            }
        }
        error?.let { BasicText(it, style = Type.body.copy(color = c.destructive)) }
        BasicText("Images run under PRoot as root inside the app. Downloads come straight from the registry.",
            Modifier.padding(top = 10.dp), style = Type.body.copy(color = c.secondary))
    }
}

private fun customName(image: String) =
    image.substringAfterLast('/').substringBefore(':').substringBefore('@').replaceFirstChar { it.uppercase() }

@Composable
private fun InstallCard(service: ShellService, open: (Distro) -> Unit) {
    val state = service.install ?: return
    val c = LocalColors.current
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp).background(c.button, Metrics.tabShape).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                BasicText(state.name, style = Type.action.copy(color = c.primary))
                val detail = when {
                    state.error != null -> state.error
                    state.total > 0 -> "${state.stage} · ${mb(state.done)} of ${mb(state.total)}"
                    else -> state.stage
                }
                BasicText(detail, style = Type.body.copy(color = if (state.error != null) c.destructive else c.secondary))
            }
            when {
                state.finished != null -> Control({ service.dismissInstall(); open(state.finished) }, fill = c.selected, inset = 3.dp) {
                    BasicText("Open", Modifier.padding(horizontal = 14.dp), style = Type.action.copy(color = c.accent))
                }
                state.error != null -> Control(service::dismissInstall) {
                    BasicText("Dismiss", Modifier.padding(horizontal = 12.dp), style = Type.action.copy(color = c.primary))
                }
                else -> Control(service::cancelInstall) {
                    BasicText("Cancel", Modifier.padding(horizontal = 12.dp), style = Type.action.copy(color = c.primary))
                }
            }
        }
        if (state.error == null && state.finished == null) {
            val fraction = if (state.total > 0) (state.done.toFloat() / state.total).coerceIn(0f, 1f) else null
            Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(4.dp).background(c.border, Metrics.keyShape)
                .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction ?: 0f, 0f..1f) }) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fraction ?: 0.15f).background(c.accent, Metrics.keyShape))
            }
        }
    }
}

private fun mb(bytes: Long) = "%.1f MB".format(bytes / 1_048_576.0)
