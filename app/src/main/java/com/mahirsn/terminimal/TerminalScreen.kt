package com.mahirsn.terminimal

import androidx.activity.compose.BackHandler
import androidx.core.view.WindowCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mahirsn.terminimal.terminal.KeyState
import com.mahirsn.terminimal.terminal.TerminalRenderer

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TerminalScreen(service: ShellService, active: ShellService.Tab, onBack: () -> Unit) {
    val context = LocalContext.current
    val renderer = remember(context) { TerminalRenderer(context) }
    var ctrl by remember { mutableStateOf(KeyState.Off) }
    var alt by remember { mutableStateOf(KeyState.Off) }
    var closing by remember { mutableStateOf<ShellService.Tab?>(null) }
    var menu by remember { mutableStateOf<ShellService.Tab?>(null) }
    var editPanel by remember { mutableStateOf(false) }
    var newSession by remember { mutableStateOf(false) }
    val appearance = active.appearance ?: service.defaults.appearance
    val keys = active.keys ?: service.defaults.keys
    val face = remember(appearance.face, context) { appearance.face.load(context) }
    val colors = controlColors(appearance.tone)
    val chrome = remember(appearance.tone) { sessionChrome(appearance.tone) }
    val imeVisible = WindowInsets.isImeVisible
    var expanded by remember { mutableStateOf(false) }
    val panel = expanded && keys.visible
    BackHandler(enabled = panel) { expanded = false }
    LaunchedEffect(imeVisible, keys.visible) {
        if (imeVisible || !keys.visible) expanded = false
    }
    val density = LocalDensity.current
    var lastIme by remember { mutableStateOf(288.dp) }
    val ime = WindowInsets.imeAnimationTarget
    val nav = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
    LaunchedEffect(imeVisible, density) {
        if (imeVisible) snapshotFlow { ime.getBottom(density) - nav.getBottom(density) }
            .collect { pixels ->
                if (pixels > 0) lastIme = with(density) { pixels.toDp() }
            }
    }
    CompositionLocalProvider(LocalColors provides colors, LocalChrome provides chrome) {
        BoxWithConstraints(Modifier.fillMaxSize().background(colors.shortcut).windowInsetsPadding(nav)) {
            val panelHeight = lastIme.coerceIn(144.dp, 360.dp).coerceAtMost(maxHeight * .45f)
            val wide = maxWidth >= 600.dp
            val side = wide && (service.side ?: (maxWidth >= 840.dp))
            Column(Modifier.fillMaxSize().then(if (panel && !wide) Modifier else Modifier.imePadding())) {
                val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                val toggleKeyboard = { if (imeVisible) renderer.hideKeyboard() else renderer.showKeyboard() }
                if (wide) {
                    CompositionLocalProvider(LocalColors provides chrome.controls) {
                        Box(Modifier.fillMaxWidth().background(chrome.bar)) {
                            TopBar(
                                service, resume = { service.select(it) },
                                start = { distro -> if (distro == null) service.open() else service.open(distro) },
                                browseLinux = onBack, home = onBack,
                                style = { editPanel = false; menu = it }
                            ) {
                                Control({ service.showSide(!side) }, label = if (side) "Hide side panel" else "Show side panel",
                                    fill = if (side) chrome.raised else Color.Transparent, shape = ChromeShape.chip, inset = 5.dp, minSize = 40.dp) {
                                    ControlIcon(Glyph.SidePanel, if (side) chrome.text else chrome.muted, Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().weight(1f).background(Color(appearance.tone.palette.background))) {
                AndroidView(
                    factory = { context ->
                        renderer.onModifiersChanged = { control, alternate ->
                            ctrl = control
                            alt = alternate
                        }
                        renderer.onOpen = { targets ->
                            service.active?.let { tab ->
                                Opener.open(context, targets, tab.session.pid, service.packages.home,
                                    tab.distro?.let(service.store::rootfs))
                            }
                        }
                        renderer.onZoom = { step ->
                            val tab = service.active
                            val current = tab?.appearance ?: service.defaults.appearance
                            val size = (current.size + step).coerceIn(Appearance.MIN_SIZE, Appearance.MAX_SIZE)
                            if (size != current.size) {
                                if (tab?.appearance != null) tab.appearance = current.copy(size = size)
                                else service.save(service.defaults.copy(appearance = current.copy(size = size)))
                            }
                        }
                        renderer
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight().background(Color(appearance.tone.palette.background))
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(
                            if (wide) WindowInsetsSides.Horizontal else WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    onRelease = { it.release() },
                    update = { it.bind(active.session, appearance.tone.palette, appearance.cursor, face, appearance.size) }
                )
                if (side) {
                    CompositionLocalProvider(LocalColors provides chrome.controls) {
                        SidePanel(
                            service, active, ctrl, alt, imeVisible, toggleKeyboard,
                            customize = { editPanel = true; menu = active }, press = { renderer.press(it) },
                            insert = { text, run -> renderer.insert(text, run) },
                            modifier = Modifier.windowInsetsPadding(sides).padding(end = 10.dp, bottom = 10.dp).width(290.dp).fillMaxHeight()
                        )
                    }
                }
                }
                if (wide) {
                    if (!side) CompositionLocalProvider(LocalColors provides chrome.controls) {
                        Row(
                            Modifier.fillMaxWidth().background(chrome.bar).clip(ChromeShape.panel).background(chrome.panel)
                                .windowInsetsPadding(sides).padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.weight(1f)) {
                                if (keys.visible) ShortcutBar(keys.groups, false, ctrl, alt, WindowInsets(0), toggle = null,
                                    press = { renderer.press(it) }, surface = chrome.panel)
                            }
                            SessionAction(
                                if (imeVisible) Glyph.KeyboardHide else Glyph.Keyboard,
                                if (imeVisible) "Hide keyboard" else "Show keyboard", toggleKeyboard
                            )
                        }
                    }
                } else ControlDeck(sides) {
                    SessionBar(
                        service, active, imeVisible,
                        toggleKeyboard = {
                            if (imeVisible) renderer.hideKeyboard() else renderer.showKeyboard()
                        },
                        sides = WindowInsets(0), onBack = onBack, close = { closing = it },
                        style = { editPanel = false; menu = it },
                        newSession = { if (imeVisible) renderer.hideKeyboard(); newSession = true },
                        surface = Color(appearance.tone.palette.background)
                    )
                    if (keys.visible) {
                        ShortcutBar(keys.groups, panel, ctrl, alt, WindowInsets(0), toggle = {
                            if (imeVisible) renderer.hideKeyboard()
                            expanded = !panel
                        }, press = { renderer.press(it) }, surface = Color(appearance.tone.palette.background))
                    }
                }
                if (panel && !wide) {
                    ExpandedKeys(keys.groups, ctrl, alt, panelHeight, sides,
                        edit = { editPanel = true; menu = active }, press = { renderer.press(it) })
                }
            }
        }
        CompositionLocalProvider(LocalColors provides chrome.controls) {
            closing?.takeIf { it in service.tabs }?.let { tab ->
                CloseDialog(tab.label, dismiss = { closing = null }) {
                    closing = null
                    service.close(tab)
                }
            }
            if (newSession) NewSessionSheet(service) { newSession = false }
            menu?.takeIf { it in service.tabs }?.let { tab ->
                SessionMenu(tab, service, editPanel, dismiss = { menu = null }, close = {
                    menu = null
                    closing = tab
                })
            }
        }
    }
}

internal fun TerminalRenderer.press(key: Shortcut) = when (val send = key.send) {
    is Send.Code -> sendKey(send.code)
    is Send.Text -> sendText(send.text)
    Send.Paste -> pasteClipboard()
}

@Composable
internal fun ControlDeck(sides: WindowInsets, content: @Composable () -> Unit) {
    Layout(content = content, modifier = Modifier.fillMaxWidth().windowInsetsPadding(sides)) { bars, bounds ->
        val width = bounds.maxWidth
        val first = if (bars.size == 1) width else sessionWidth(width, bounds.maxHeight, Metrics.target.roundToPx())
        val stacked = first == width
        val sessions = bars.first().measure(Constraints.fixedWidth(first))
        val shortcuts = bars.getOrNull(1)?.measure(Constraints.fixedWidth(if (stacked) width else width - first))
        val secondHeight = shortcuts?.height ?: 0
        val height = if (stacked) sessions.height + secondHeight else maxOf(sessions.height, secondHeight)
        layout(width, height.coerceAtMost(bounds.maxHeight)) {
            sessions.placeRelative(0, 0)
            if (stacked) shortcuts?.placeRelative(0, sessions.height)
            else shortcuts?.placeRelative(first, 0)
        }
    }
}
