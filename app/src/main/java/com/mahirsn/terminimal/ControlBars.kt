package com.mahirsn.terminimal

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mahirsn.terminimal.terminal.KeyState

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Control(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.Button,
    label: String? = null,
    fill: Color = Color.Transparent,
    shape: Shape = Metrics.tabShape,
    inset: Dp = Metrics.tabInset,
    compactSurface: Boolean = false,
    modifierKey: Boolean = false,
    inverted: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    longLabel: String = "Session actions",
    minSize: Dp = Metrics.target,
    onRepeat: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalColors.current
    val repeat by rememberUpdatedState(onRepeat)
    var repeated by remember { mutableStateOf(false) }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val target = when {
        !pressed -> fill
        inverted -> colors.accent
        else -> colors.pressed
    }
    val background = if (modifierKey) target else key(colors.light) {
        animateColorAsState(target, tween(Metrics.feedbackMs), label = "Control feedback").value
    }
    Box(
        modifier.sizeIn(minWidth = minSize, minHeight = minSize)
            .semantics { if (label != null) contentDescription = label }
            .then(if (onRepeat == null) Modifier else Modifier.pointerInput(Unit) {
                coroutineScope {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        repeated = false
                        val ticker = launch {
                            delay(Metrics.repeatDelayMs)
                            while (isActive) {
                                repeated = true
                                repeat?.invoke()
                                delay(Metrics.repeatEveryMs)
                            }
                        }
                        waitForUpOrCancellation()
                        ticker.cancel()
                    }
                }
            })
            .combinedClickable(
                interactionSource = source, indication = null, role = role,
                onLongClickLabel = if (onLongClick != null) longLabel else null,
                onLongClick = onLongClick, onClick = { if (repeated) repeated = false else onClick() }
            ),
        contentAlignment = Alignment.Center
    ) {
        val surface = if (compactSurface) {
            Modifier.size(Metrics.buttonSize)
        } else {
            Modifier.matchParentSize().padding(horizontal = 2.dp, vertical = inset)
        }
        Box(surface
            .background(background, shape)
            .then(if (focused) Modifier.border(1.5.dp, if (inverted) colors.session else colors.focus, shape) else Modifier))
        content()
    }
}

private fun Modifier.scrollStrip(scroll: ScrollState, surface: Color) = drawWithCache {
    val width = 12.dp.toPx()
    val clear = surface.copy(alpha = 0f)
    val left = Brush.horizontalGradient(listOf(surface, clear), 0f, width)
    val right = Brush.horizontalGradient(listOf(clear, surface), size.width - width, size.width)
    val rtl = layoutDirection == LayoutDirection.Rtl
    onDrawWithContent {
        drawContent()
        if (if (rtl) scroll.canScrollForward else scroll.canScrollBackward) drawRect(left)
        if (if (rtl) scroll.canScrollBackward else scroll.canScrollForward) drawRect(right)
    }
}.horizontalScroll(scroll)

@Composable
internal fun SessionAction(glyph: Glyph, label: String, onClick: () -> Unit) {
    val colors = LocalColors.current
    Control(
        onClick, label = label, fill = colors.button,
        shape = Metrics.buttonShape, compactSurface = true
    ) {
        val icon = if (glyph == Glyph.Back) Metrics.inlineIcon else Metrics.buttonIcon
        ControlIcon(glyph, colors.secondary, Modifier.size(icon))
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun SessionBar(
    service: ShellService,
    active: ShellService.Tab,
    imeVisible: Boolean,
    toggleKeyboard: () -> Unit,
    sides: WindowInsets,
    onBack: () -> Unit,
    close: (ShellService.Tab) -> Unit,
    style: (ShellService.Tab) -> Unit,
    newSession: () -> Unit = service::open,
    surface: Color = LocalColors.current.session
) {
    val colors = LocalColors.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    Row(
        Modifier.fillMaxWidth().background(surface).windowInsetsPadding(sides),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SessionAction(Glyph.Back, "Back", onBack)
        BoxWithConstraints(Modifier.weight(1f).zIndex(-1f).clipToBounds()) {
            val viewport = maxWidth
            val viewportPx = constraints.maxWidth
            val target = with(density) { Metrics.target.roundToPx() }
            val medium = Type.session.copy(fontWeight = FontWeight.Medium)
            val labels = service.tabs.map { it.label }
            val layouts = remember(labels, viewportPx, measurer, density) {
                var start = 0
                labels.map { label ->
                    val px = maxOf(
                        measurer.measure(label, Type.session).size.width,
                        measurer.measure(label, medium).size.width
                    )
                    with(density) {
                        val layout = tabLayout(viewport, px.toDp(), labels.size)
                        val width = (layout.body + Metrics.target).roundToPx()
                        val span = TabSpan(start, start + width)
                        start += width
                        layout to span
                    }
                }
            }
            val selected = layouts[service.tabs.indexOf(active)].second
            Row(
                Modifier.fillMaxWidth().drawWithCache {
                    val mark = Metrics.mark.toPx()
                    val length = 10.dp.toPx()
                    val rtl = layoutDirection == LayoutDirection.Rtl
                    onDrawWithContent {
                        drawContent()
                        val center = (selected.start + selected.end) / 2f - scroll.value
                        if (center < length || center > size.width - length) {
                            val x = if ((center < length) != rtl) 0f else size.width - length
                            drawRoundRect(colors.accent, Offset(x, size.height - Metrics.tabInset.toPx() - mark),
                                Size(length, mark), CornerRadius(mark / 2))
                        }
                    }
                }.scrollStrip(scroll, surface),
                verticalAlignment = Alignment.CenterVertically
            ) {
                service.tabs.forEachIndexed { index, tab ->
                    key(tab.id) {
                        val current = tab === active
                        val reveal = remember { BringIntoViewRequester() }
                        val (layout, span) = layouts[index]
                        val closeVisible by remember(span, viewportPx, target, scroll) {
                            derivedStateOf { span.closeVisible(scroll.value, viewportPx, target) }
                        }
                        LaunchedEffect(current, span, viewportPx) {
                            if (current) {
                                withFrameNanos { }
                                reveal.bringIntoView()
                            }
                        }
                        SessionTab(
                            tab.label, current, layout, closeVisible, Modifier.bringIntoViewRequester(reveal),
                            glyph = tab.distro?.let { distroGlyph(it.image) } ?: Glyph.Android,
                            select = { service.select(tab) },
                            style = { style(tab) },
                            close = { close(tab) }
                        )
                    }
                }
            }
        }
        SessionAction(Glyph.Add, "New session", newSession)
        SessionAction(
            if (imeVisible) Glyph.KeyboardHide else Glyph.Keyboard,
            if (imeVisible) "Hide keyboard" else "Show keyboard"
        ) {
            toggleKeyboard()
        }
    }
}

@Composable
private fun SessionTab(
    title: String,
    current: Boolean,
    layout: TabLayout,
    closeVisible: Boolean,
    modifier: Modifier,
    glyph: Glyph,
    select: () -> Unit,
    style: () -> Unit,
    close: () -> Unit
) {
    val colors = LocalColors.current
    val tint = if (current) colors.primary else colors.secondary
    Box(modifier.width(layout.body + Metrics.target)) {
        Box(Modifier.matchParentSize().padding(horizontal = 2.dp, vertical = Metrics.tabInset)
            .background(if (current) colors.selected else colors.button, Metrics.tabShape))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Control(
                onClick = select,
                modifier = Modifier.weight(1f)
                    .semantics { selected = current },
                role = Role.Tab,
                onLongClick = style
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 10.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (layout.showPrompt) {
                        ControlIcon(glyph, tint, Modifier.size(Metrics.inlineIcon))
                    }
                    BasicText(
                        title,
                        style = Type.session.copy(
                            color = tint,
                            fontWeight = if (current) FontWeight.Medium else FontWeight.Normal
                        ),
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (closeVisible) {
                Control(close, label = "Close $title", compactSurface = true) {
                    ControlIcon(Glyph.Close, tint, Modifier.size(Metrics.inlineIcon).offset(x = 5.dp))
                }
            } else {
                Spacer(Modifier.size(Metrics.target))
            }
        }
    }
}

@Composable
internal fun ShortcutBar(
    groups: List<List<Shortcut>>, expanded: Boolean, ctrl: KeyState, alt: KeyState,
    sides: WindowInsets, toggle: (() -> Unit)?, press: (Shortcut) -> Unit,
    surface: Color = LocalColors.current.session
) {
    val colors = LocalColors.current
    Row(
        Modifier.fillMaxWidth().background(surface)
            .clip(Metrics.shortcutShape).background(colors.shortcut).windowInsetsPadding(sides)
            .scrollStrip(rememberScrollState(), colors.shortcut),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (toggle != null) Control(toggle, label = if (expanded) "Collapse keys" else "Expand keys") {
            ControlIcon(if (expanded) Glyph.Hide else Glyph.Grid, colors.secondary, Modifier.size(Metrics.inlineIcon))
        }
        groups.forEachIndexed { index, group ->
            if (index > 0) Box(Modifier.padding(horizontal = 4.dp).size(1.dp, 18.dp).background(colors.border))
            for (item in group) key(index, item.id) {
                ShortcutKey(item, ctrl, alt, press)
            }
        }
    }
}

@Composable
internal fun ExpandedKeys(
    groups: List<List<Shortcut>>, ctrl: KeyState, alt: KeyState, height: Dp,
    sides: WindowInsets, edit: () -> Unit, press: (Shortcut) -> Unit
) {
    val colors = LocalColors.current
    Column(
        Modifier.fillMaxWidth().height(height).background(colors.shortcut)
            .windowInsetsPadding(sides).verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val perRow = ((maxWidth + 8.dp) / (Metrics.target * ShortcutProfile.GROUP_SIZE + 16.dp)).toInt().coerceIn(1, 4)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                groups.chunked(perRow).forEachIndexed { row, line ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        line.forEachIndexed { column, group ->
                            Row(
                                Modifier.weight(1f).background(colors.button.copy(alpha = .45f), Metrics.tabShape)
                                    .padding(horizontal = 2.dp)
                            ) {
                                for (slot in 0 until ShortcutProfile.GROUP_SIZE) {
                                    val item = group.getOrNull(slot)
                                    if (item == null) Spacer(Modifier.weight(1f))
                                    else key(row, column, item.id) {
                                        ShortcutKey(item, ctrl, alt, press, Modifier.weight(1f), panel = true)
                                    }
                                }
                            }
                        }
                        repeat(perRow - line.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        Control(edit, Modifier.fillMaxWidth(), fill = colors.button, shape = Metrics.keyShape, inset = 5.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ControlIcon(Glyph.Rename, colors.accent, Modifier.size(16.dp))
                BasicText("Customize keys", style = Type.key.copy(color = colors.primary))
            }
        }
    }
}

@Composable
private fun ShortcutKey(
    item: Shortcut, ctrl: KeyState, alt: KeyState, press: (Shortcut) -> Unit,
    modifier: Modifier = Modifier, panel: Boolean = false
) {
    val colors = LocalColors.current
    val state = when (item) {
        Shortcut.Ctrl -> ctrl
        Shortcut.Alt -> alt
        else -> null
    }
    val fill = when (state) {
        KeyState.Once -> colors.once
        KeyState.Locked -> colors.locked
        else -> if (panel) colors.button else Color.Transparent
    }
    val ink = when (state) {
        KeyState.Locked -> colors.session
        KeyState.Once -> colors.primary
        else -> colors.secondary
    }
    Control(
        onClick = { press(item) },
        modifier = modifier.semantics {
            if (state != null) stateDescription = when (state) {
                KeyState.Once -> "Next key"
                KeyState.Locked -> "Locked"
                KeyState.Off -> "Off"
            }
        },
        label = if (item.glyph != null) item.label else null,
        fill = fill, shape = Metrics.keyShape, inset = if (panel) 5.dp else Metrics.keyInset,
        modifierKey = state != null, inverted = state == KeyState.Locked,
        onRepeat = if (item.repeats) ({ press(item) }) else null
    ) {
        if (item.glyph != null) {
            ControlIcon(item.glyph, ink, Modifier.size(Metrics.icon))
        } else {
            BasicText(
                item.caption,
                Modifier.padding(horizontal = if (state == null) 6.dp else 13.dp, vertical = 6.dp)
                    .offset(x = if (state == KeyState.Locked) (-4).dp else 0.dp),
                style = if (panel && item.caption.length == 1) Type.action.copy(color = ink)
                    else Type.key.copy(color = ink),
                maxLines = 1, softWrap = false
            )
            if (state == KeyState.Once) {
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 11.dp)
                    .size(12.dp, Metrics.mark).background(colors.accent, RoundedCornerShape(1.dp)))
            } else if (state == KeyState.Locked) {
                ControlIcon(Glyph.Lock, ink, Modifier.align(Alignment.CenterEnd)
                    .padding(end = 4.dp).size(10.dp))
            }
        }
    }
}
