package com.glassplay.app.ui.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.glassplay.app.ui.theme.AccentInk
import com.glassplay.app.ui.theme.GlassType
import com.glassplay.app.ui.theme.Hairline
import com.glassplay.app.ui.theme.Ink
import com.glassplay.app.ui.theme.InkInverse
import com.glassplay.app.ui.theme.LocalPalette
import com.glassplay.app.ui.theme.Marquee
import com.glassplay.app.ui.theme.TextSecondary
import com.glassplay.app.ui.theme.TextTertiary
import com.glassplay.app.ui.theme.glass
import com.glassplay.app.ui.theme.glassDark
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/** Loading state for anything fetched from an add-on. */
sealed interface Loadable<out T> {
    data object Loading : Loadable<Nothing>
    data class Ready<T>(val data: T) : Loadable<T>
    data class Error(val message: String) : Loadable<Nothing>
}

/** Standard motion: a quick, slightly springy settle. */
object Motion {
    val press = spring<Float>(dampingRatio = 0.6f, stiffness = 600f)
    val settle = spring<Float>(dampingRatio = 0.82f, stiffness = 380f)
    val settleDp = spring<Dp>(dampingRatio = 0.8f, stiffness = 380f)
}

// ---------- Touch ----------

/** Press feedback: the element sinks a little and springs back, with a light haptic tick. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.bounceClick(
    pressedScale: Float = 0.96f,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val scale by animateFloatAsState(if (pressed) pressedScale else 1f, Motion.press, label = "press")
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onLongClick = onLongClick?.let { long ->
                {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    long()
                }
            },
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        )
}

fun Modifier.noRippleClick(onClick: () -> Unit): Modifier = composed {
    clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
}

// ---------- Buttons ----------

/**
 * A pill button. [primary] is the amber call to action (one per screen: Play, Install…);
 * the rest are quiet filled pills.
 */
@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    contentColor: Color? = null,
    height: Dp = 50.dp,
    fill: Color? = null,
) {
    val p = LocalPalette.current
    val background = fill ?: when {
        primary -> Marquee
        else -> if (p.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)
    }
    val fg = contentColor ?: if (primary) Color(0xFF1B1300) else Ink
    Row(
        modifier
            .bounceClick(enabled = enabled, onClick = onClick)
            .height(height)
            .clip(CircleShape)
            .background(background)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = GlassType.headline, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Round control floating over artwork or content. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Int = 44,
    tint: Color = Color.White,
    /** Over artwork the button is dark glass; on the page it's the theme's glass. */
    overArt: Boolean = true,
) {
    Box(
        modifier
            .bounceClick(0.88f, onClick = onClick)
            .size(size.dp)
            .then(if (overArt) Modifier.glassDark(CircleShape) else Modifier.glass(CircleShape)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = if (overArt) tint else Ink, modifier = Modifier.size((size * 0.48f).dp))
    }
}

/** An icon with a short label under it, for a row of secondary actions. */
@Composable
fun ActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
) {
    Column(
        modifier
            .bounceClick(0.9f, onClick = onClick)
            .widthIn(min = 64.dp)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(if (active) Marquee.copy(alpha = 0.18f) else Ink.copy(alpha = 0.08f))
                .border(0.5.dp, if (active) Marquee.copy(alpha = 0.5f) else Hairline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = if (active) AccentInk else Ink, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = GlassType.caption, color = if (active) AccentInk else TextSecondary, maxLines = 1)
    }
}

/** A filter chip: outlined when off, filled with ink when on. */
@Composable
fun GlassChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, leading: (@Composable () -> Unit)? = null) {
    val fill by animateColorAsState(if (selected) Ink else Color.Transparent, tween(200), label = "chip")
    val fg by animateColorAsState(if (selected) InkInverse else Ink, tween(200), label = "chipText")
    Row(
        modifier
            .bounceClick(0.93f, onClick = onClick)
            .height(36.dp)
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, if (selected) Color.Transparent else Ink.copy(alpha = 0.16f), CircleShape)
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(7.dp))
        }
        Text(text, style = GlassType.footnote, color = fg, maxLines = 1)
    }
}

/**
 * Text tabs with an amber bar that slides under the chosen one. For switching what a page
 * shows (Movies / TV Shows), where a segmented box would be heavy.
 */
@Composable
fun TabStrip(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.height(44.dp)) {
        val each = maxWidth / options.size
        val x by animateDpAsState(each * selected, Motion.settleDp, label = "tabStrip")
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, label ->
                val color by animateColorAsState(if (i == selected) Ink else TextTertiary, tween(220), label = "tabText")
                Box(
                    Modifier.weight(1f).fillMaxHeight().noRippleClick { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = GlassType.title3, color = color, maxLines = 1)
                }
            }
        }
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(1.dp).background(Hairline))
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .offset(x = x + each * 0.3f)
                .width(each * 0.4f)
                .height(3.dp)
                .clip(CircleShape)
                .background(Marquee)
        )
    }
}

/** Compact segmented control, for settings with a few exclusive options. */
@Composable
fun GlassSegmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    BoxWithConstraints(
        modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(if (p.isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.06f))
            .padding(3.dp)
    ) {
        val segment = maxWidth / options.size
        val offset by animateDpAsState(segment * selected, Motion.settleDp, label = "seg")
        Box(
            Modifier
                .offset(x = offset)
                .width(segment)
                .fillMaxHeight()
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(if (p.isDark) Color(0xFF2A3042) else Color.White)
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, label ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().noRippleClick { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = GlassType.footnote, color = if (i == selected) Ink else TextSecondary, maxLines = 1)
                }
            }
        }
    }
}

// ---------- Headings ----------

/** A page's name in the marquee face, with optional controls on the right. */
@Composable
fun PageHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 14.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = GlassType.display, color = Ink)
            if (subtitle != null) {
                Text(subtitle, style = GlassType.subhead, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
    }
}

/** Kept name for older call sites. */
@Composable
fun LargeTitle(title: String, caption: String? = null, modifier: Modifier = Modifier) =
    PageHeader(title, modifier, subtitle = caption)

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, trailing: String? = null, onTrailing: (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = GlassType.title3, color = Ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (trailing != null) {
            Text(
                trailing,
                style = GlassType.footnote,
                color = if (onTrailing != null) AccentInk else TextTertiary,
                maxLines = 1,
                modifier = if (onTrailing != null) Modifier.noRippleClick(onTrailing).padding(start = 12.dp) else Modifier.padding(start = 12.dp),
            )
        }
    }
}

// ---------- Progress and loading ----------

@Composable
fun ProgressLine(fraction: Float, modifier: Modifier = Modifier, color: Color = Marquee, height: Dp = 4.dp) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(500), label = "progress")
    Box(modifier.height(height).clip(CircleShape).background(Ink.copy(alpha = 0.14f))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(animated).clip(CircleShape).background(color))
    }
}

/** A highlight sweeping across a faint track, for waits of unknown length. */
@Composable
fun SweepLine(modifier: Modifier = Modifier, color: Color = Marquee) {
    val t = rememberInfiniteTransition(label = "sweep")
    val sweep by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1_300, easing = LinearEasing)), label = "sweepX")
    Box(
        modifier
            .height(3.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .drawWithContent {
                val w = size.width * 0.32f
                val x = (size.width + w) * sweep - w
                drawRect(Brush.horizontalGradient(listOf(Color.Transparent, color, Color.Transparent), startX = x, endX = x + w))
            }
    )
}

/** Where content will be: a soft light passes over it while it loads. */
@Composable
fun Placeholder(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(12.dp)) {
    val p = LocalPalette.current
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(1_500, easing = LinearEasing)), label = "shimmerX")
    Box(
        modifier
            .clip(shape)
            .background(p.surface)
            .drawWithContent {
                val w = size.width
                drawRect(
                    Brush.linearGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = if (p.isDark) 0.06f else 0.5f), Color.Transparent),
                        start = androidx.compose.ui.geometry.Offset(w * x - w * 0.5f, 0f),
                        end = androidx.compose.ui.geometry.Offset(w * x + w * 0.5f, size.height),
                    )
                )
            }
    )
}

@Composable
fun Spinner(modifier: Modifier = Modifier, size: Int = 26, color: Color = Marquee) {
    CircularProgressIndicator(
        modifier = modifier.size(size.dp),
        color = color,
        trackColor = Color.Transparent,
        strokeWidth = 2.5.dp,
    )
}

// ---------- Dialogs and fields ----------

/** A centred card over the blurred app, springing in. */
@Composable
fun GlassDialog(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val view = LocalView.current
        LaunchedEffect(view) {
            val window = (view.parent as? DialogWindowProvider)?.window
            if (window != null && Build.VERSION.SDK_INT >= 31) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply { blurBehindRadius = 40 }
                window.setDimAmount(0.4f)
            }
        }
        val enter = remember { Animatable(0f) }
        LaunchedEffect(Unit) { enter.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 420f)) }
        val p = LocalPalette.current
        Column(
            Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    val s = 0.92f + 0.08f * enter.value
                    scaleX = s
                    scaleY = s
                    alpha = enter.value.coerceIn(0f, 1f)
                    translationY = (1f - enter.value) * 40f
                }
                .shadow(30.dp, RoundedCornerShape(28.dp))
                .clip(RoundedCornerShape(28.dp))
                .background(p.sheet)
                .border(0.5.dp, p.hairline, RoundedCornerShape(28.dp))
                .padding(22.dp),
            content = content,
        )
    }
}

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leading: ImageVector? = null,
    imeAction: ImeAction = ImeAction.Done,
    keyboardType: KeyboardType = KeyboardType.Text,
    onSubmit: () -> Unit = {},
    secret: Boolean = false,
    height: Dp = 52.dp,
) {
    val p = LocalPalette.current
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = GlassType.body.copy(color = p.ink),
        cursorBrush = SolidColor(Marquee),
        keyboardOptions = KeyboardOptions(imeAction = imeAction, keyboardType = keyboardType),
        keyboardActions = KeyboardActions(onAny = { onSubmit() }),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        modifier = modifier,
        decorationBox = { inner ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (p.isDark) Color.White.copy(alpha = 0.07f) else Color.White)
                    .border(0.5.dp, p.hairline, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leading != null) {
                    Icon(leading, null, tint = TextSecondary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                }
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(placeholder, style = GlassType.body, color = TextTertiary, maxLines = 1)
                    inner()
                }
                AnimatedVisibility(value.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                    Box(
                        Modifier.size(24.dp).clip(CircleShape).background(Ink.copy(alpha = 0.12f)).noRippleClick { onValueChange("") },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Close, "Clear", tint = Ink, modifier = Modifier.size(14.dp))
                    }
                }
            }
        },
    )
}

// ---------- Tab bar ----------

data class TabItem(val route: String, val label: String, val icon: ImageVector, val badge: Boolean = false)

/**
 * Floating glass bar. The chosen tab opens into a pill with its name; the others are icons.
 * Narrower than the screen, so it reads as a control and not a border.
 */
@Composable
fun GlassTabBar(
    tabs: List<TabItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: Modifier = Modifier,
) {
    val p = LocalPalette.current
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .height(62.dp)
                .shadow(24.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(CircleShape)
                .then(backdrop)
                .glass(CircleShape)
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { i, tab ->
                val isSel = i == selected
                val weight by animateFloatAsState(if (isSel) 2.3f else 1f, Motion.settle, label = "tabWeight")
                val fill by animateColorAsState(
                    if (isSel) (if (p.isDark) Color.White.copy(alpha = 0.14f) else Color.White) else Color.Transparent,
                    tween(220),
                    label = "tabFill",
                )
                Row(
                    Modifier
                        .weight(weight)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(fill)
                        .noRippleClick { onSelect(i) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        Icon(
                            tab.icon,
                            tab.label,
                            tint = if (isSel) AccentInk else Ink.copy(alpha = 0.62f),
                            modifier = Modifier.size(23.dp),
                        )
                        if (tab.badge) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 3.dp, y = (-1).dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Marquee)
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = isSel,
                        enter = fadeIn(tween(220, delayMillis = 60)) + expandHorizontally(),
                        exit = fadeOut(tween(100)) + shrinkHorizontally(),
                    ) {
                        Text(
                            tab.label,
                            style = GlassType.footnote,
                            color = Ink,
                            maxLines = 1,
                            modifier = Modifier.padding(start = 7.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Real frosted glass: blurs whatever scrolls behind this element. The content behind must be
 * marked with `hazeSource` on the same [state]. Android 12+ blurs; older phones get a tint.
 */
fun Modifier.frostedBackdrop(state: HazeState): Modifier = composed {
    val p = LocalPalette.current
    hazeEffect(
        state,
        HazeStyle(
            backgroundColor = p.background,
            tint = HazeTint(p.glassTint.copy(alpha = if (p.isDark) 0.5f else 0.6f)),
            blurRadius = 28.dp,
            noiseFactor = 0.06f,
        ),
    )
}

// ---------- Formatting ----------

fun formatDuration(ms: Long): String {
    val totalMin = (ms / 60_000).coerceAtLeast(1)
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

fun formatBytes(bytes: Long): String = when {
    bytes >= 1L shl 30 -> "%.2f GB".format(bytes / (1L shl 30).toDouble())
    bytes >= 1L shl 20 -> "%.0f MB".format(bytes / (1L shl 20).toDouble())
    else -> "${bytes / 1024} KB"
}

fun formatRate(bytesPerSecond: Long): String = when {
    bytesPerSecond >= 1024 * 1024 -> "%.1f MB/s".format(bytesPerSecond / (1024f * 1024f))
    else -> "${bytesPerSecond / 1024} KB/s"
}

/** Clock time for the player: 1:02:03 or 12:34. */
fun formatClock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
