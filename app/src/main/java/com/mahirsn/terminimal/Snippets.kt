package com.mahirsn.terminimal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File
import java.io.RandomAccessFile
import java.util.Base64

internal data class Snippet(val name: String, val script: String) {
    val title get() = name.ifBlank { script.lineSequence().first() }
    val preview get() = script.lineSequence().map(String::trim).filter(String::isNotEmpty).joinToString(" ; ")

    fun matches(query: String) = name.contains(query, true) || script.contains(query, true)

    companion object {
        fun encode(all: List<Snippet>): String = all.joinToString("\n") {
            Base64.getEncoder().encodeToString("${it.name}\u001f${it.script}".toByteArray())
        }

        fun decode(saved: String?): List<Snippet> = saved.orEmpty().lineSequence().mapNotNull { line ->
            val raw = runCatching { String(Base64.getDecoder().decode(line)) }.getOrNull() ?: return@mapNotNull null
            if ('\u001f' !in raw) return@mapNotNull null
            Snippet(raw.substringBefore('\u001f'), raw.substringAfter('\u001f')).takeIf { it.script.isNotBlank() }
        }.toList()
    }
}

internal object History {
    private const val WINDOW = 128 * 1024
    private const val LIMIT = 200
    private val stamp = Regex("#\\d+")

    fun read(root: File, home: File): List<String> = runCatching {
        val base = root.canonicalPath + File.separator
        listOf(".bash_history", ".ash_history").map { File(home, it) }
            .firstOrNull { it.isFile && it.canonicalPath.startsWith(base) }
            ?.let { parse(tail(it)) }
    }.getOrNull().orEmpty()

    private fun tail(file: File) = RandomAccessFile(file, "r").use { input ->
        val start = (input.length() - WINDOW).coerceAtLeast(0)
        input.seek(start)
        val bytes = ByteArray((input.length() - start).toInt())
        input.readFully(bytes)
        String(bytes).let { if (start > 0) it.substringAfter('\n') else it }
    }

    fun parse(text: String): List<String> = text.lines().asReversed().asSequence()
        .map(String::trim).filter { it.isNotEmpty() && !stamp.matches(it) }
        .distinct().take(LIMIT).toList()
}

@Composable
internal fun Window(
    title: String, dismiss: () -> Unit, leading: Glyph = Glyph.Close,
    action: @Composable () -> Unit = {}, content: @Composable ColumnScope.() -> Unit
) {
    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        WindowFrame { WindowHeader(title, dismiss, leading, action); content() }
    }
}

@Composable
internal fun WindowFrame(content: @Composable ColumnScope.() -> Unit) {
    CompositionLocalProvider(LocalColors provides Chrome.controls) {
        BoxWithConstraints(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            val compact = maxWidth < 600.dp
            Column(
                Modifier.widthIn(max = 640.dp).fillMaxWidth()
                    .then(if (compact) Modifier.fillMaxHeight() else Modifier.heightIn(max = 570.dp).fillMaxHeight())
                    .background(Chrome.panel, ChromeShape.group),
                content = content
            )
        }
    }
}

@Composable
internal fun WindowHeader(title: String, back: () -> Unit, leading: Glyph = Glyph.Close, action: @Composable () -> Unit = {}) {
    Box(Modifier.fillMaxWidth().height(66.dp).padding(horizontal = 8.dp)) {
        Control(back, Modifier.align(Alignment.CenterStart), label = if (leading == Glyph.Close) "Close" else "Back") {
            ControlIcon(leading, Chrome.text, Modifier.size(20.dp))
        }
        BasicText(title, Modifier.align(Alignment.Center).padding(horizontal = 56.dp).semantics { heading() },
            style = Chrome.boldTitle.copy(textAlign = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.align(Alignment.CenterEnd)) { action() }
    }
}

@Composable
internal fun Empty(glyph: Glyph, title: String, detail: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(60.dp).background(Chrome.card, ChromeShape.card), contentAlignment = Alignment.Center) {
            ControlIcon(glyph, Chrome.text, Modifier.size(28.dp))
        }
        BasicText(title, Modifier.padding(top = 20.dp), style = Chrome.boldTitle.copy(textAlign = TextAlign.Center))
        BasicText(detail, Modifier.padding(top = 8.dp).widthIn(max = 320.dp),
            style = Chrome.cardCaption.copy(textAlign = TextAlign.Center))
    }
}

@Composable
internal fun SnippetEditor(service: ShellService, initial: Snippet?, draft: String = "", dismiss: () -> Unit) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var script by remember { mutableStateOf(initial?.script ?: draft) }
    var removing by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val ready = script.isNotBlank()
    Window(if (initial == null) "New snippet" else "Edit snippet", dismiss, action = {
        Control({ if (ready) { service.saveSnippet(initial, Snippet(name.trim(), script.trimEnd())); dismiss() } }, label = "Save snippet") {
            ControlIcon(Glyph.Check, if (ready) Chrome.accent else Chrome.raised, Modifier.size(24.dp))
        }
    }) {
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Line("Name", name, Modifier.focusRequester(focus)) { if (it.length <= 80) name = it }
            Line("Script", script, mono = true) { if (it.length <= 16_384) script = it }
            BasicText("Tap a snippet in the side panel to put it on the command line, or press play to run it.", style = Chrome.cardCaption)
            if (initial != null) Control({ removing = true }, Modifier.fillMaxWidth().height(48.dp), fill = Chrome.card, shape = ChromeShape.chip, inset = 4.dp) {
                BasicText("Remove snippet", style = Chrome.row.copy(color = Chrome.danger))
            }
        }
    }
    if (removing && initial != null) Confirm("Remove ${initial.title}?", "The snippet will be deleted from this device.", "Remove", { removing = false }) {
        service.removeSnippet(initial)
        dismiss()
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
private fun Line(label: String, value: String, modifier: Modifier = Modifier, mono: Boolean = false, change: (String) -> Unit) {
    val style = Chrome.row.copy(fontFamily = if (mono) FontFamily.Monospace else Type.family)
    Column(Modifier.fillMaxWidth()) {
        BasicText(label, style = Chrome.cardCaption)
        BasicTextField(
            value, change, modifier.fillMaxWidth().padding(vertical = 10.dp).semantics { contentDescription = label },
            singleLine = !mono, minLines = 1, textStyle = style, cursorBrush = SolidColor(Chrome.accent),
            keyboardOptions = if (mono) KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false) else KeyboardOptions.Default
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(Chrome.raised))
    }
}
