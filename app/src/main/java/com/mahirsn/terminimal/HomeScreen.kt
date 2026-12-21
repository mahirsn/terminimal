package com.mahirsn.terminimal

import android.app.Activity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.activity.compose.BackHandler
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.draw.scale
import kotlinx.coroutines.launch
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.mahirsn.terminimal.linux.Distro
import com.mahirsn.terminimal.linux.ImageRef
import com.mahirsn.terminimal.linux.Preset
import com.mahirsn.terminimal.linux.presets

internal enum class Section(val title: String, val glyph: Glyph, val rail: Boolean, val bottom: Boolean) {
    Hosts("Hosts", Glyph.Server, rail = true, bottom = true),
    Connections("Connections", Glyph.Prompt, rail = false, bottom = true),
    Linux("Linux", Glyph.Linux, rail = true, bottom = false),
    Snippets("Snippets", Glyph.Snippet, rail = true, bottom = true),
    Settings("Settings", Glyph.Gear, rail = true, bottom = true),
}

private fun localDetail(service: ShellService): String {
    val setup = service.setup
    return when {
        setup?.error != null -> "Package setup failed: ${setup.error}"
        setup != null -> "Setting up packages, ${(setup.fraction * 100).toInt()}%"
        service.packagesReady -> "local, bash with pkg"
        else -> "local, /system/bin/sh"
    }
}

private data class Target(val distro: Distro?) {
    val title get() = distro?.name ?: "Android shell"
    val detail get() = distro?.let { "local, ${it.image}" } ?: "local, /system/bin/sh"
}

private val brands = mapOf(
    "ubuntu" to 0xffe95420, "debian" to 0xffc70036, "alpine" to 0xff0d597f, "fedora" to 0xff294172,
    "archlinux" to 0xff1793d1, "kali" to 0xff367bf0, "opensuse" to 0xff5a9a1e,
)

private val androidBrand = Color(0xff00784e)

private fun brand(image: String, fallback: Color): Color {
    val name = image.substringAfterLast('/').substringBefore(':')
    return brands.entries.firstOrNull { name.startsWith(it.key) || image.contains(it.key) }
        ?.let { Color(it.value) } ?: fallback
}

@Composable
internal fun HomeScreen(service: ShellService, enterTerminal: () -> Unit) {
    var section by rememberSaveable { mutableStateOf(Section.Hosts) }
    var appearance by remember { mutableStateOf(false) }
    var shortcuts by remember { mutableStateOf(false) }
    val start: (Distro?) -> Unit = { distro ->
        if (distro == null) service.open() else service.open(distro)
        enterTerminal()
    }
    val resume: (ShellService.Tab) -> Unit = { service.select(it); enterTerminal() }
    BoxWithConstraints(Modifier.fillMaxSize().background(Chrome.bar)) {
        val wide = maxWidth >= 600.dp
        val page: @Composable (Section) -> Unit = { current ->
            when (current) {
                Section.Hosts -> HostsPage(service, wide, start, resume) { section = Section.Linux }
                Section.Connections -> ConnectionsPage(service, resume, start) { section = Section.Linux }
                Section.Linux -> LinuxPage(service, wide, start, back = if (wide) null else ({ section = Section.Hosts }))
                Section.Snippets -> SnippetsPage(service, wide)
                Section.Settings -> SettingsPage(service, wide, { appearance = true }) { shortcuts = true }
            }
        }
        if (wide) {
            val shown = if (section.rail) section else Section.Hosts
            Column(Modifier.fillMaxSize()) {
                TopBar(service, resume, start, browseLinux = { section = Section.Linux })
                Row(
                    Modifier.fillMaxSize().clip(ChromeShape.panel).background(Chrome.panel)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                ) {
                    Rail(shown) { section = it }
                    Crossfade(shown, Modifier.weight(1f).fillMaxHeight(), tween(Metrics.transitionMs), label = "Section") { page(it) }
                }
            }
        } else {
            val tab = if (section == Section.Linux) Section.Hosts else section
            Column(Modifier.fillMaxSize().background(Chrome.panel)) {
                Crossfade(section, Modifier.weight(1f).fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
                    tween(Metrics.transitionMs), label = "Section") { page(it) }
                BottomBar(tab) { section = it }
            }
        }
    }
    if (appearance) AppearanceSheet(service, { appearance = false })
    if (shortcuts) KeyEditor(null, service) { shortcuts = false }
}

@Composable
internal fun TopBar(
    service: ShellService, resume: (ShellService.Tab) -> Unit, start: (Distro?) -> Unit, browseLinux: () -> Unit,
    home: (() -> Unit)? = null, style: ((ShellService.Tab) -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    var menu by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf<ShellService.Tab?>(null) }
    Row(
        Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(start = 15.dp, end = 15.dp, bottom = 5.dp).height(40.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val brand: @Composable () -> Unit = {
                Row(
                    Modifier.height(30.dp).background(if (home == null) Chrome.raised else Chrome.card, ChromeShape.chip).padding(start = 6.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BrandMark(20.dp)
                    Spacer(Modifier.width(8.dp))
                    BasicText("Terminimal", style = Chrome.row.copy(fontSize = 15.sp, color = if (home == null) Chrome.text else Chrome.muted))
                }
            }
            if (home == null) brand()
            else Control(home, label = "Home", inset = 0.dp, minSize = 30.dp, shape = ChromeShape.chip) { brand() }
            Row(
                Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                service.tabs.forEach { tab ->
                    val current = tab === service.active && home != null
                    key(tab.id) { SessionChip(tab, current, { resume(tab) }, style?.let { { it(tab) } }) { closing = tab } }
                }
            }
            Box {
                Control({ menu = true }, label = "New connection", inset = 0.dp, minSize = 40.dp) {
                    ControlIcon(Glyph.Add, Chrome.text, Modifier.size(20.dp))
                }
                if (menu) {
                    Menu(Alignment.TopStart, DpOffset(0.dp, 44.dp), { menu = false },
                        listOf(MenuItem("New local terminal", Glyph.Android) { start(null) }) +
                            service.distros.map { MenuItem("New ${it.name} terminal", distroGlyph(it.image)) { start(it) } } +
                            MenuItem("Install a Linux distribution", Glyph.Download, action = browseLinux))
                }
            }
            Spacer(Modifier.weight(.001f))
        }
        actions()
    }
    closing?.takeIf { it in service.tabs }?.let { tab ->
        CloseDialog(tab.label, dismiss = { closing = null }) { closing = null; service.close(tab) }
    }
}

@Composable
private fun SessionChip(tab: ShellService.Tab, current: Boolean, open: () -> Unit, style: (() -> Unit)?, close: () -> Unit) {
    Row(
        Modifier.height(30.dp).clip(ChromeShape.chip).background(if (current) Chrome.raised else Chrome.card),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val tint = if (tab.failed) Chrome.danger else if (current) Chrome.text else Chrome.muted
        Control(open, Modifier.height(30.dp).semantics { selected = current }, role = Role.Tab, label = "Open ${tab.label}",
            inset = 0.dp, minSize = 30.dp, onLongClick = style) {
            Row(Modifier.padding(start = if (current) 9.dp else 5.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                val glyph = tab.distro?.let { distroGlyph(it.image) } ?: Glyph.Android
                if (current) ControlIcon(glyph, tint, Modifier.size(15.dp))
                else Box(
                    Modifier.size(20.dp).background(tab.distro?.let { brand(it.image, Chrome.accent) } ?: androidBrand, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) { ControlIcon(glyph, Color.White, Modifier.size(13.dp)) }
                Spacer(Modifier.width(8.dp))
                BasicText(tab.label, Modifier.widthIn(max = 160.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = Chrome.row.copy(fontSize = 15.sp, color = tint))
            }
        }
        Control(close, Modifier.size(34.dp, 30.dp), label = "Close ${tab.label}", inset = 0.dp, minSize = 30.dp) {
            ControlIcon(Glyph.Close, Chrome.muted, Modifier.size(13.dp).offset(x = (-2).dp))
        }
    }
}

@Composable
private fun Rail(current: Section, select: (Section) -> Unit) {
    Column(
        Modifier.width(80.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(top = 23.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Section.entries.filter { it.rail }.forEach { NavItem(it, it == current, Modifier) { select(it) } }
    }
}

@Composable
private fun BottomBar(current: Section, select: (Section) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Chrome.bar)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(top = 12.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        Section.entries.filter { it.bottom }.forEach { NavItem(it, it == current, Modifier.weight(1f)) { select(it) } }
    }
}

@Composable
private fun NavItem(section: Section, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Control(onClick, modifier.semantics { selected = active }, role = Role.Tab, label = section.title, inset = 0.dp) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(52.dp, 33.dp).background(if (active) Chrome.selected else Color.Transparent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                ControlIcon(section.glyph, if (active) Chrome.text else Chrome.muted, Modifier.size(19.dp))
            }
            Spacer(Modifier.height(6.dp))
            BasicText(section.title, style = Chrome.nav.copy(
                color = if (active) Chrome.text else Chrome.muted,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
            ))
        }
    }
}

@Composable
internal fun BrandMark(size: Dp) {
    val shape = RoundedCornerShape(size * .26f)
    Box(Modifier.size(size).clip(shape).background(colorResource(R.color.launcher_background), shape)) {
        Image(painterResource(R.drawable.cat_mark), null, Modifier.fillMaxSize().scale(1.5f))
    }
}

private class MenuItem(val title: String, val glyph: Glyph, val danger: Boolean = false, val action: () -> Unit)

@Composable
private fun Menu(alignment: Alignment, offset: DpOffset, dismiss: () -> Unit, items: List<MenuItem>) {
    val shift = with(LocalDensity.current) { IntOffset(offset.x.roundToPx(), offset.y.roundToPx()) }
    val chrome = LocalChrome.current
    Popup(alignment, shift, onDismissRequest = dismiss, properties = PopupProperties(focusable = true)) {
        CompositionLocalProvider(LocalChrome provides chrome, LocalColors provides chrome.controls) {
            Column(
                Modifier.width(IntrinsicSize.Max).widthIn(min = 220.dp, max = 320.dp)
                    .shadow(12.dp, ChromeShape.menu).background(Chrome.card, ChromeShape.menu).padding(vertical = 8.dp)
            ) {
                items.forEach { item ->
                    Control({ dismiss(); item.action() }, Modifier.fillMaxWidth(), inset = 0.dp, shape = RoundedCornerShape(0.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            ControlIcon(item.glyph, if (item.danger) Chrome.danger else Chrome.muted, Modifier.size(18.dp))
                            Spacer(Modifier.width(14.dp))
                            BasicText(item.title, style = Chrome.row.copy(color = if (item.danger) Chrome.danger else Chrome.text), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Fab(items: List<MenuItem>) {
    var open by remember { mutableStateOf(false) }
    Box {
        Control({ open = true }, Modifier.size(56.dp).shadow(6.dp, ChromeShape.fab), label = "Add", fill = Chrome.accent,
            shape = ChromeShape.fab, inset = 0.dp) {
            ControlIcon(Glyph.Add, Chrome.onAccent, Modifier.size(24.dp))
        }
        if (open) Menu(Alignment.BottomEnd, DpOffset(0.dp, (-68).dp), { open = false }, items)
    }
}

@Composable
private fun Field(
    value: String, onValue: (String) -> Unit, hint: String, modifier: Modifier = Modifier,
    leading: Glyph? = Glyph.Search, mono: Boolean = false, action: String? = null,
    focus: FocusRequester? = null, onAction: () -> Unit = {}
) {
    val style = Chrome.row.copy(fontFamily = if (mono) FontFamily.Monospace else Type.family)
    Row(
        modifier.heightIn(min = 48.dp).background(Chrome.field, CircleShape).padding(start = 20.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            ControlIcon(leading, Chrome.text, Modifier.size(20.dp))
            Spacer(Modifier.width(16.dp))
        }
        BasicTextField(
            value, onValue, Modifier.weight(1f).padding(vertical = 12.dp).then(if (focus != null) Modifier.focusRequester(focus) else Modifier), singleLine = true,
            textStyle = style, cursorBrush = SolidColor(Chrome.accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false,
                keyboardType = KeyboardType.Uri, imeAction = if (action != null) ImeAction.Go else ImeAction.Search),
            keyboardActions = KeyboardActions(onGo = { onAction() }),
            decorationBox = { field ->
                if (value.isEmpty()) BasicText(hint, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = style.copy(color = Chrome.muted))
                field()
            }
        )
        if (action != null) {
            Control(onAction, inset = 0.dp) {
                BasicText(action, Modifier.padding(horizontal = 14.dp),
                    style = Chrome.row.copy(color = if (value.isEmpty()) Chrome.muted else Chrome.accent, fontWeight = FontWeight.Medium))
            }
        } else Spacer(Modifier.width(14.dp))
    }
}

@Composable
private fun Tile(color: Color, glyph: Glyph, size: Dp = 40.dp, ink: Color = Color.White) {
    Box(Modifier.size(size).background(color, ChromeShape.tile), contentAlignment = Alignment.Center) {
        ControlIcon(glyph, ink, Modifier.size(size * .54f))
    }
}

@Composable
private fun TargetTile(target: Target, size: Dp = 40.dp) {
    val distro = target.distro
    if (distro == null) Tile(androidBrand, Glyph.Android, size = size)
    else Tile(brand(distro.image, Chrome.accent), distroGlyph(distro.image), size = size)
}

@Composable
private fun CardAction(glyph: Glyph, label: String, onClick: () -> Unit) {
    Control(onClick, Modifier.size(40.dp), label = label, inset = 0.dp, minSize = 40.dp) {
        ControlIcon(glyph, Chrome.muted, Modifier.size(18.dp))
    }
}

@Composable
private fun HostCard(
    tile: @Composable () -> Unit, title: String, detail: String, modifier: Modifier = Modifier,
    fill: Color = Chrome.card, label: String? = null, onLongClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)?
) {
    val body: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 11.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            tile()
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                BasicText(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = Chrome.cardTitle)
                Spacer(Modifier.height(3.dp))
                BasicText(detail, maxLines = 1, overflow = TextOverflow.Ellipsis, style = Chrome.cardCaption)
            }
            trailing?.invoke()
        }
    }
    if (onClick == null) {
        Box(modifier.clip(ChromeShape.card).background(fill)) { body() }
    } else {
        Control(onClick, modifier.clip(ChromeShape.card), label = label, fill = fill, shape = ChromeShape.card,
            inset = 0.dp, onLongClick = onLongClick, longLabel = "More actions") { body() }
    }
}

@Composable
private fun <T> Grid(items: List<T>, item: @Composable (T, Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = ((maxWidth + 10.dp) / (290.dp + 10.dp)).toInt().coerceIn(1, 3)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { item(it, Modifier.weight(1f)) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun GroupTitle(title: String) {
    BasicText(title, Modifier.padding(top = 26.dp, bottom = 13.dp).semantics { heading() }, style = Chrome.groupTitle)
}

@Composable
private fun SearchBar(query: String, change: (String) -> Unit, hint: String, close: () -> Unit) {
    val focus = remember { FocusRequester() }
    BackHandler(onBack = close)
    Row(
        Modifier.fillMaxWidth().height(64.dp).padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Field(query, change, hint, Modifier.weight(1f), focus = focus)
        Control(close, label = "Close search", inset = 0.dp) {
            BasicText("Cancel", Modifier.padding(horizontal = 12.dp), style = Chrome.row.copy(color = Chrome.accent))
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
private fun TitleBar(title: String, back: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Box(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp)) {
        if (back != null) {
            Control(back, Modifier.align(Alignment.CenterStart), label = "Back", inset = 0.dp) {
                ControlIcon(Glyph.Left, Chrome.text, Modifier.size(24.dp))
            }
        }
        BasicText(title, Modifier.align(Alignment.Center).semantics { heading() }, style = Chrome.screenTitle)
        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

@Composable
private fun GroupPanel(title: String, subtitle: String?, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Chrome.bar, ChromeShape.group).padding(16.dp)) {
        BasicText(title, Modifier.padding(start = 4.dp).semantics { heading() }, style = Chrome.boldTitle)
        if (subtitle != null) {
            Spacer(Modifier.height(8.dp))
            BasicText(subtitle, Modifier.padding(start = 4.dp), style = Chrome.row.copy(color = Chrome.muted))
        }
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun Scroll(padding: PaddingValues, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding), content = content)
}

private fun pagePadding(wide: Boolean) =
    if (wide) PaddingValues(start = 10.dp, end = 10.dp, top = 23.dp, bottom = 96.dp)
    else PaddingValues(start = 12.dp, end = 12.dp, top = 0.dp, bottom = 96.dp)

@Composable
private fun HostsPage(
    service: ShellService, wide: Boolean, start: (Distro?) -> Unit, resume: (ShellService.Tab) -> Unit, browseLinux: () -> Unit
) {
    var closing by remember { mutableStateOf<ShellService.Tab?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var actions by remember { mutableStateOf<Distro?>(null) }
    var removing by remember { mutableStateOf<Distro?>(null) }
    val q = query.trim()
    val targets = (listOf(Target(null)) + service.distros.map { Target(it) }).filter {
        q.isEmpty() || it.title.contains(q, true) || it.detail.contains(q, true)
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (!wide) {
                if (searching) {
                    SearchBar(query, { query = it }, "Search hosts") { searching = false; query = "" }
                } else {
                    TitleBar("Hosts") {
                        Control({ searching = true }, label = "Search", inset = 0.dp) {
                            ControlIcon(Glyph.Search, Chrome.text, Modifier.size(22.dp))
                        }
                    }
                }
            }
            Scroll(pagePadding(wide)) {
                if (wide) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Field(query, { query = it }, "Search hosts", Modifier.widthIn(max = 300.dp).fillMaxWidth())
                    }
                }
                val open = service.tabs.filter { q.isEmpty() || it.label.contains(q, true) }
                if (open.isNotEmpty() && !wide) {
                    GroupTitle("Open sessions")
                    Grid(open) { tab, modifier ->
                        key(tab.id) {
                            HostCard({ TargetTile(Target(tab.distro)) }, tab.label,
                                if (tab.failed) "Exited with an error" else if (tab === service.active) "Running · current" else "Running",
                                modifier, label = "Open ${tab.label}",
                                trailing = { CardAction(Glyph.Close, "Close ${tab.label}") { closing = tab } }) { resume(tab) }
                        }
                    }
                }
                closing?.takeIf { it in service.tabs }?.let { tab ->
                    CloseDialog(tab.label, dismiss = { closing = null }) { closing = null; service.close(tab) }
                }
                GroupTitle("Hosts")
                Grid(targets) { target, modifier ->
                    val distro = target.distro
                    Box(modifier) {
                        HostCard({ TargetTile(target) }, target.title, if (target.distro == null) localDetail(service) else target.detail, Modifier.fillMaxWidth(),
                            label = "New ${target.title} session",
                            onLongClick = distro?.let { { actions = it } }) { start(distro) }
                        if (distro != null && actions == distro) {
                            Menu(Alignment.TopEnd, DpOffset(0.dp, 62.dp), { actions = null }, listOf(
                                MenuItem("New session", Glyph.Prompt) { start(distro) },
                                MenuItem("Remove", Glyph.Trash, danger = true) { removing = distro },
                            ))
                        }
                    }
                }
                if (targets.isEmpty()) {
                    BasicText("No hosts match “$q”", Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                        style = Chrome.row.copy(color = Chrome.muted))
                }
                if (service.distros.isEmpty() && q.isEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    HostCard({ Tile(Chrome.accent, Glyph.Download, ink = Chrome.onAccent) }, "Add a Linux distribution",
                        "Ubuntu, Debian, Alpine, Fedora or any container image", Modifier.fillMaxWidth(),
                        fill = Chrome.bar, onClick = browseLinux)
                }
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp)) {
            Fab(listOf(
                MenuItem("New local terminal", Glyph.Android) { start(null) },
                MenuItem("Install a Linux distribution", Glyph.Download, action = browseLinux),
            ))
        }
    }
    removing?.let { distro -> RemoveDialog(service, distro) { removing = null } }
}

@Composable
private fun SnippetsPage(service: ShellService, wide: Boolean) {
    var query by rememberSaveable { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Snippet?>(null) }
    val q = query.trim()
    val shown = service.snippets.filter { it.matches(q) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (!wide) TitleBar("Snippets")
            if (service.snippets.isEmpty()) {
                Empty(Glyph.Snippet, "Create your first snippet",
                    "Save the commands you type often and run them from any session with one tap.", Modifier.fillMaxSize())
            } else Scroll(pagePadding(wide)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Field(query, { query = it }, "Search snippets", (if (wide) Modifier.widthIn(max = 300.dp) else Modifier).fillMaxWidth())
                }
                GroupTitle("Snippets")
                Grid(shown) { snippet, modifier ->
                    HostCard({ Tile(Chrome.accent, Glyph.Snippet, ink = Chrome.onAccent) }, snippet.title, snippet.preview, modifier,
                        label = "Edit ${snippet.title}") { editing = snippet }
                }
                if (shown.isEmpty()) BasicText("No snippets match “$q”", Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                    style = Chrome.row.copy(color = Chrome.muted))
            }
        }
        Control({ adding = true }, Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp).size(56.dp).shadow(6.dp, ChromeShape.fab),
            label = "New snippet", fill = Chrome.accent, shape = ChromeShape.fab, inset = 0.dp) {
            ControlIcon(Glyph.Add, Chrome.onAccent, Modifier.size(24.dp))
        }
    }
    if (adding) SnippetEditor(service, null) { adding = false }
    editing?.let { SnippetEditor(service, it) { editing = null } }
}

@Composable
private fun RemoveDialog(service: ShellService, distro: Distro, dismiss: () -> Unit) {
    Confirm("Remove ${distro.name}?", "Its files and every session running in it will be deleted.", "Remove", dismiss) {
        service.remove(distro); dismiss()
    }
}

@Composable
private fun ConnectionsPage(
    service: ShellService, resume: (ShellService.Tab) -> Unit, start: (Distro?) -> Unit, browseLinux: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var closing by remember { mutableStateOf<ShellService.Tab?>(null) }
    val q = query.trim()
    Column(Modifier.fillMaxSize()) {
        TitleBar("Connections")
        Scroll(PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp)) {
            Field(query, { query = it }, "Search sessions", Modifier.fillMaxWidth(), leading = null)
            Spacer(Modifier.height(28.dp))
            val tabs = service.tabs.filter { q.isEmpty() || it.label.contains(q, true) }
            GroupPanel("Open sessions", if (service.tabs.isEmpty()) "Sessions keep running in the background" else "Return to a running session") {
                if (tabs.isEmpty()) {
                    BasicText(if (q.isEmpty()) "No sessions yet" else "No sessions match “$q”",
                        Modifier.padding(4.dp), style = Chrome.cardCaption)
                }
                tabs.forEach { tab ->
                    key(tab.id) {
                        HostCard({ TargetTile(Target(tab.distro), 34.dp) }, tab.label,
                            if (tab.failed) "Exited with an error" else if (tab === service.active) "Running · current" else "Running",
                            Modifier.fillMaxWidth(), label = "Open ${tab.label}",
                            trailing = { CardAction(Glyph.Close, "Close ${tab.label}") { closing = tab } }) { resume(tab) }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
            GroupPanel("Ways to connect", "Start a shell on this device, or in a Linux distribution that runs inside the app.") {
                HostCard({ TargetTile(Target(null), 34.dp) }, "Local", localDetail(service).removePrefix("local, "), Modifier.fillMaxWidth()) { start(null) }
                service.distros.forEach { distro ->
                    HostCard({ TargetTile(Target(distro), 34.dp) }, distro.name, distro.image, Modifier.fillMaxWidth()) { start(distro) }
                }
                HostCard({ Tile(Chrome.raised, Glyph.Linux, size = 34.dp, ink = Chrome.text) }, "Linux distributions",
                    "Install Ubuntu, Debian, Alpine and more", Modifier.fillMaxWidth(), onClick = browseLinux)
            }
        }
    }
    closing?.takeIf { it in service.tabs }?.let { tab ->
        CloseDialog(tab.label, dismiss = { closing = null }) { closing = null; service.close(tab) }
    }
}

@Composable
private fun LinuxPage(service: ShellService, wide: Boolean, start: (Distro?) -> Unit, back: (() -> Unit)?) {
    var removing by remember { mutableStateOf<Distro?>(null) }
    var custom by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val busy = service.install?.let { it.error == null && it.finished == null } == true
    fun install(name: String, image: String) {
        if (busy || image.isBlank()) return
        val ref = runCatching { ImageRef.parse(image) }
        ref.exceptionOrNull()?.let { error = it.message; return }
        error = null
        service.install(name, ref.getOrThrow())
    }
    Column(Modifier.fillMaxSize()) {
        if (!wide) TitleBar("Linux", back)
        Scroll(pagePadding(wide)) {
            service.install?.let { state ->
                GroupTitle(if (state.finished != null) "Ready" else if (state.error != null) "Install failed" else "Installing")
                InstallCard(state, open = { distro -> service.dismissInstall(); start(distro) },
                    dismiss = service::dismissInstall, cancel = service::cancelInstall)
            }
            if (service.distros.isNotEmpty()) {
                GroupTitle("Installed")
                Grid(service.distros) { distro, modifier ->
                    HostCard({ TargetTile(Target(distro)) }, distro.name, distro.image, modifier,
                        label = "New ${distro.name} session",
                        trailing = { CardAction(Glyph.Trash, "Remove ${distro.name}") { removing = distro } }) { start(distro) }
                }
            }
            GroupTitle("Available")
            Grid(presets) { preset: Preset, modifier ->
                val installed = service.distros.any { it.image == ImageRef.parse(preset.image).toString() }
                HostCard({ Tile(brand(preset.image, Chrome.accent), distroGlyph(preset.image)) }, preset.name, preset.note,
                    modifier, label = "Install ${preset.name}",
                    trailing = {
                        BasicText(if (installed) "Installed" else "Install", Modifier.padding(start = 8.dp, end = 10.dp),
                            style = Chrome.row.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium,
                                color = if (installed || busy) Chrome.muted else Chrome.accent))
                    },
                    onClick = if (busy) null else ({ install(preset.name, preset.image) }))
            }
            GroupTitle("Any container image")
            Field(custom, { custom = it.trim(); error = null }, "debian:bookworm", Modifier.fillMaxWidth(),
                leading = Glyph.Download, mono = true, action = "Install") { install(imageName(custom), custom) }
            error?.let {
                BasicText(it, Modifier.padding(start = 20.dp, top = 10.dp), style = Chrome.cardCaption.copy(color = Chrome.danger))
            }
            BasicText("Pulled from Docker Hub or any OCI registry and checked against its SHA-256 digest.",
                Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp), style = Chrome.cardCaption)
        }
    }
    removing?.let { distro -> RemoveDialog(service, distro) { removing = null } }
}

@Composable
private fun InstallCard(state: ShellService.Install, open: (Distro) -> Unit, dismiss: () -> Unit, cancel: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(ChromeShape.card).background(Chrome.card)) {
        HostCard({ Tile(brand(state.name.lowercase(), Chrome.accent), distroGlyph(state.name)) }, state.name, when {
            state.error != null -> state.error
            state.total > 0 -> "${state.stage} · ${mb(state.done)} of ${mb(state.total)}"
            else -> state.stage
        }, Modifier.fillMaxWidth(), trailing = {
            val finished = state.finished
            val (text, color) = when {
                finished != null -> "Open" to Chrome.accent
                state.error != null -> "Dismiss" to Chrome.text
                else -> "Cancel" to Chrome.text
            }
            Control({ if (finished != null) open(finished) else if (state.error != null) dismiss() else cancel() }, inset = 0.dp) {
                BasicText(text, Modifier.padding(horizontal = 12.dp), style = Chrome.row.copy(color = color, fontWeight = FontWeight.Medium))
            }
        }, onClick = null)
        if (state.error == null && state.finished == null) {
            val fraction = if (state.total > 0) (state.done.toFloat() / state.total).coerceIn(0f, 1f) else .12f
            Box(Modifier.padding(start = 64.dp, end = 16.dp, bottom = 14.dp).fillMaxWidth().height(4.dp).background(Chrome.field, CircleShape)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(Chrome.accent, CircleShape))
            }
        }
    }
}

@Composable
private fun SettingsPage(service: ShellService, wide: Boolean, appearance: () -> Unit, keys: () -> Unit) {
    val current = service.defaults.appearance
    val links = LocalUriHandler.current
    val activity = LocalContext.current as? Activity
    val updater = LocalUpdater.current
    val scope = rememberCoroutineScope()
    val repo = "https://github.com/mahirsn/terminimal"
    Column(Modifier.fillMaxSize()) {
        if (!wide) TitleBar("Settings")
        Scroll(PaddingValues(top = if (wide) 14.dp else 0.dp, bottom = 32.dp)) {
            Column(Modifier.fillMaxWidth()) {
                SettingsGroup("Terminal", buildList {
                    add { SettingLink("Appearance", "${current.tone.title} · ${current.face.title} ${current.size}", appearance) }
                    val profile = service.defaults.keys
                    add { SettingLink("Shortcut keys", if (profile.visible) "${profile.groups.size} groups" else "Hidden", keys) }
                    val notify = service.defaults.notify
                    add { SettingSwitch("Keep sessions running", notify) { service.save(service.defaults.copy(notify = !notify)) } }
                    add {
                        SettingSwitch("Shared storage", service.storageGranted, service.storageNote) {
                            when {
                                !service.storageGranted -> { service.requestStorageLinks(); activity?.let(Storage::request) }
                                !service.storageLinked -> service.requestStorageLinks()
                                else -> activity?.let(Storage::request)
                            }
                        }
                    }
                })
                Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(1.dp).background(Chrome.raised))
                SettingsGroup("About", buildList {
                    if (updater != null) add {
                        SettingLink("Updates", updateValue(updater)) {
                            if (updater.state is UpdateState.Available) updater.prompt = true
                            else scope.launch { updater.start() }
                        }
                    }
                    add { SettingLink("Source code", "GitHub") { links.openUri(repo) } }
                    add { SettingLink("Release notes") { links.openUri("$repo/releases") } }
                    add { SettingLink("Report a problem") { links.openUri("$repo/issues/new") } }
                    add { SettingLink("Sponsor") { links.openUri("https://github.com/sponsors/mahirsn") } }
                    add { SettingLink("Licenses") { links.openUri("$repo/blob/main/THIRD_PARTY.md") } }
                })
                BasicText(
                    listOfNotNull("Terminimal", updater?.version).joinToString(" ") + "\nFree and open source. No ads, no account.",
                    Modifier.fillMaxWidth().padding(top = 28.dp),
                    style = Chrome.cardCaption.copy(textAlign = TextAlign.Center)
                )
            }
        }
    }
}

private val settingInset = 24.dp

@Composable
private fun SettingsGroup(title: String, rows: List<@Composable () -> Unit>) {
    BasicText(
        title, Modifier.padding(start = settingInset, top = 25.dp, bottom = 11.dp).semantics { heading() },
        style = Chrome.boldTitle
    )
    rows.forEach { it() }
}

@Composable
private fun SettingText(title: String, value: String?, modifier: Modifier) {
    Column(modifier) {
        BasicText(title, style = Chrome.row)
        if (value != null) BasicText(value, Modifier.padding(top = 1.dp), style = Chrome.cardCaption)
    }
}

@Composable
private fun SettingLink(title: String, value: String? = null, onClick: () -> Unit) {
    Control(onClick, Modifier.fillMaxWidth(), label = title, inset = 0.dp, shape = RoundedCornerShape(0.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(start = settingInset, end = 28.dp), verticalAlignment = Alignment.CenterVertically) {
            SettingText(title, value, Modifier.weight(1f))
            ControlIcon(Glyph.Forward, Chrome.muted, Modifier.padding(start = 12.dp).size(20.dp))
        }
    }
}

@Composable
private fun SettingSwitch(title: String, checked: Boolean, note: String? = null, toggle: () -> Unit) {
    Control(
        toggle, Modifier.fillMaxWidth().semantics { toggleableState = ToggleableState(checked) },
        label = title, role = Role.Switch, inset = 0.dp, shape = RoundedCornerShape(0.dp)
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(start = settingInset, end = 28.dp), verticalAlignment = Alignment.CenterVertically) {
            SettingText(title, note, Modifier.weight(1f))
            val fill by animateColorAsState(if (checked) Chrome.accent else Chrome.raised, tween(Metrics.transitionMs), label = "Switch")
            val shift by animateDpAsState(if (checked) 18.dp else 0.dp, tween(Metrics.transitionMs), label = "Thumb")
            Box(Modifier.padding(start = 12.dp).size(44.dp, 26.dp).background(fill, CircleShape).padding(3.dp)) {
                Box(Modifier.offset(x = shift).size(20.dp).background(if (checked) Chrome.onAccent else Chrome.muted, CircleShape))
            }
        }
    }
}

private fun imageName(image: String) =
    image.substringAfterLast('/').substringBefore(':').substringBefore('@').replaceFirstChar { it.uppercase() }

private fun mb(bytes: Long) = "%.1f MB".format(bytes / 1_048_576.0)
