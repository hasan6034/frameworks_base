/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.axdynamicbar.shared

import androidx.compose.ui.text.rememberTextMeasurer
import kotlin.math.roundToInt
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedVisibility
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.service.notification.StatusBarNotification
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.media.ax.ui.compose.MediaChrome

/**
 * What every island card is made of: large rounded digits, round buttons, one accent, and the
 * accent's glow rising from the bottom of the black.
 */

// ---- Type ----

private const val HERO_WEIGHT = 560
private const val PILL_WEIGHT = 650

@OptIn(ExperimentalTextApi::class)
private fun roundedFlex(weight: Int) =
    Font(
        DeviceFontFamilyName("google-sans-flex"),
        weight = FontWeight(weight),
        variationSettings =
            FontVariation.Settings(
                FontVariation.weight(weight),
                FontVariation.Setting("ROND", 100f),
            ),
    )

/** Google Sans Flex with round ends; the platform's own face where that is not installed. */
internal val IslandNumbers = FontFamily(roundedFlex(HERO_WEIGHT), roundedFlex(PILL_WEIGHT))

private val NoFontPadding = PlatformTextStyle(includeFontPadding = false)

/** Counting digits in the pill: one width each, so a running count does not shake. */
internal val PillDigits: TextStyle
    @Composable
    get() =
        MaterialTheme.typography.labelLarge.copy(
            fontFamily = IslandNumbers,
            fontWeight = FontWeight(PILL_WEIGHT),
            fontSize = 14.5.sp,
            lineHeight = 18.sp,
            letterSpacing = 0.1.sp,
            fontFeatureSettings = "tnum",
            platformStyle = NoFontPadding,
        )

/** The one large number on a card. */
internal val HeroDigits: TextStyle
    @Composable
    get() =
        MaterialTheme.typography.displayMedium.copy(
            fontFamily = IslandNumbers,
            fontWeight = FontWeight(HERO_WEIGHT),
            fontSize = 38.sp,
            lineHeight = 42.sp,
            letterSpacing = (-1).sp,
            fontFeatureSettings = "tnum",
            platformStyle = NoFontPadding,
        )

internal val CardTitle: TextStyle
    @Composable
    get() =
        MaterialTheme.typography.titleMedium.copy(
            fontSize = 16.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.SemiBold,
            platformStyle = NoFontPadding,
        )

internal val CardSubtitle: TextStyle
    @Composable
    get() =
        MaterialTheme.typography.bodyMedium.copy(
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            platformStyle = NoFontPadding,
        )

// ---- Colour ----

/** Relative luminance of the glow: vivid, and white text over it still reads. */
private const val AURORA_LUMINANCE = 0.17f
/** Below this a colour is a grey, and a grey has no hue worth amplifying. */
private const val GREY_SATURATION = 0.10f
/** Red and blue reach that luminance only when they glare, so no channel goes above this. */
private const val AURORA_PEAK = 0.56f
private val NeutralAurora = Color(0xFF3A3D44)

/** [accent] as the glow under an open card. */
internal fun auroraTint(accent: Color): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(accent.toArgb(), hsl)
    if (hsl[1] < GREY_SATURATION) return NeutralAurora
    val tint = MediaChrome.accentTint(accent, AURORA_LUMINANCE)
    val peak = maxOf(tint.red, tint.green, tint.blue)
    return if (peak <= AURORA_PEAK) tint else lerp(Color.Black, tint, AURORA_PEAK / peak)
}

/** Black, with [tint] rising from below the bottom edge; plain black for a black [tint]. */
internal fun Modifier.aurora(tint: Color, motion: AuroraMotion = AuroraMotion.Still): Modifier =
    drawWithCache {
        val glows = tint.luminance() >= 0.001f && size.minDimension > 0f
        val center = Offset(size.width / 2f, size.height * 1.18f)
        val radius = (size.width * 1.3f).coerceAtLeast(1f)
        val glow =
            Brush.radialGradient(
                0f to tint,
                0.42f to tint.copy(alpha = 0.42f),
                0.78f to tint.copy(alpha = 0f),
                center = center,
                radius = radius,
            )
        onDrawBehind {
            drawRect(Color.Black)
            if (!glows) return@onDrawBehind
            val rise = motion.rise
            withTransform({
                translate(size.width * motion.sway, size.height * AURORA_BELOW * (1f - rise))
                scale(1f, size.height * 1.2f * (1f + motion.swell) / radius, center)
            }) {
                drawCircle(glow, radius, center, alpha = rise)
            }
        }
    }

/** How far below its place the glow starts, in card heights. */
private const val AURORA_BELOW = 0.6f

/** A glyph on [fill]: near black on a bright one, near white on the others. */
internal fun glyphOver(fill: Color): Color =
    if (fill.alpha > 0.5f && fill.luminance() > 0.5f) Color(0xFF101114) else Color(0xFFFAFAFA)

// ---- Marks ----

/** What is left, or done, of [progress] as a ring with round ends. */
@Composable
internal fun IslandRing(progress: Float, color: Color, size: Dp, stroke: Dp = 3.dp) {
    Canvas(Modifier.size(size)) {
        val width = stroke.toPx()
        val topLeft = Offset(width / 2f, width / 2f)
        val arc = Size(this.size.width - width, this.size.height - width)
        drawArc(color.copy(alpha = 0.26f), 0f, 360f, false, topLeft, arc, style = Stroke(width))
        val sweep = 360f * progress.coerceIn(0f, 1f)
        if (sweep > 0f) {
            drawArc(
                color, -90f, sweep, false, topLeft, arc,
                style = Stroke(width, cap = StrokeCap.Round),
            )
        }
    }
}

/** A dot in a halo: something is being recorded. It breathes only where it is [animated]. */
@Composable
internal fun LiveDot(color: Color, animated: Boolean, size: Dp = 18.dp) {
    val breath =
        if (!animated) null
        else
            rememberInfiniteTransition(label = "live_dot")
                .animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec =
                        infiniteRepeatable(
                            tween(900, easing = FastOutSlowInEasing),
                            RepeatMode.Reverse,
                        ),
                    label = "live_dot_halo",
                )
    Canvas(Modifier.size(size)) {
        val grown = 1f + 0.22f * (breath?.value ?: 0f)
        val whole = this.size.minDimension / 2f
        drawCircle(color.copy(alpha = 0.26f), radius = whole * grown)
        drawCircle(color, radius = whole * 0.58f * grown)
    }
}

/** A thick bar with round ends, filled to [progress]. */
@Composable
internal fun FillBar(progress: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 5.dp) {
    val track = OnCardText.copy(alpha = 0.18f)
    Canvas(modifier.fillMaxWidth().height(height)) {
        val round = CornerRadius(size.height / 2f)
        drawRoundRect(track, cornerRadius = round)
        val filled = size.width * progress.coerceIn(0f, 1f)
        if (filled > 0f) {
            drawRoundRect(
                color,
                size = Size(filled.coerceAtLeast(size.height), size.height),
                cornerRadius = round,
            )
        }
    }
}

/** A caller without a photo: the first letter of their name, or a figure. */
@Composable
internal fun InitialAvatar(name: String?, size: Dp) {
    val letter = name?.trim()?.firstOrNull { it.isLetter() }?.uppercase()
    Box(
        Modifier.size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(0xFF8FB4FF), Color(0xFF5661D8)))),
        contentAlignment = Alignment.Center,
    ) {
        if (letter != null) {
            Text(
                letter,
                color = Color.White,
                style =
                    CardTitle.copy(
                        fontSize = (size.value * 0.46f).sp,
                        lineHeight = (size.value * 0.6f).sp,
                    ),
            )
        } else {
            Icon(Icons.Filled.Person, null, tint = Color.White, modifier = Modifier.size(size * 0.6f))
        }
    }
}

// ---- Buttons ----

internal val RoundActionSize = 46.dp

/**
 * A card's button: a circle with a glyph, or with [text] ("+1") where no glyph says it. [label]
 * is its name, for whoever cannot see it. With [playing] it is the button that pauses and resumes:
 * its glyph and shape turn from one into the other. A [ringing] one shakes to be pressed.
 */
@Composable
internal fun RoundAction(
    icon: ImageVector?,
    label: String,
    fill: Color = ActionBg,
    size: Dp = RoundActionSize,
    iconSize: Dp = 22.dp,
    text: String? = null,
    playing: Boolean? = null,
    ringing: Boolean = false,
    tint: Color = if (fill == ActionBg) OnActionText else glyphOver(fill),
    onClick: () -> Unit,
) {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val press by
        animateFloatAsState(
            if (pressed) 0.88f else 1f,
            spring(dampingRatio = 0.6f, stiffness = 900f),
            label = "round_action",
        )
    // A circle while it runs, a rounded square while it waits.
    val corner by
        animateFloatAsState(
            if (playing == false) 36f else 50f,
            spring(dampingRatio = 0.6f, stiffness = 500f),
            label = "round_action_corner",
        )
    Box(
        Modifier.size(size)
            .graphicsLayer {
                scaleX = press
                scaleY = press
            }
            .clip(RoundedCornerShape(percent = corner.roundToInt().coerceIn(0, 50)))
            .background(fill)
            .clickable(
                interactionSource = touches,
                indication = ripple(),
                role = Role.Button,
                onClick = gatedTap(onClick = onClick),
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (playing != null) {
            PlayPauseGlyph(playing, tint, iconSize)
        } else if (icon != null) {
            val still = Modifier.size(iconSize)
            Icon(
                icon,
                contentDescription = null,
                tint = tint,
                modifier = if (ringing) still.ringing() else still,
            )
        } else if (text != null) {
            Text(text, color = tint, style = CardTitle.copy(fontFamily = IslandNumbers), maxLines = 1)
        }
    }
}

/** Sends the app's own intent; an app that has gone in the meantime is not our error. */
internal fun IslandEvent.NotificationAction.send(context: Context) {
    try {
        action.actionIntent?.sendWithBal(context)
    } catch (_: Exception) {}
}

/** Buttons no glyph can stand for, by their names, sharing one row. */
@Composable
internal fun NamedActions(
    actions: List<IslandEvent.NotificationAction>,
    onClick: (IslandEvent.NotificationAction) -> Unit,
) {
    if (actions.isEmpty()) return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SpaceMd)) {
        actions.forEach { action ->
            ActionChip(
                label = action.label.toString(),
                modifier = Modifier.weight(1f),
                onClick = { onClick(action) },
            )
        }
    }
}

/** What [action] does to the call of [sbn], by the intents the notification itself names. */
internal fun callButtonOf(
    sbn: StatusBarNotification,
    action: IslandEvent.NotificationAction,
): CallButton {
    val extras = sbn.notification?.extras
    fun isNamed(vararg keys: String): Boolean {
        val intent = action.action.actionIntent ?: return false
        return keys.any { extras?.getParcelable(it, PendingIntent::class.java) == intent }
    }
    return callButton(
        isAnswer = isNamed(Notification.EXTRA_ANSWER_INTENT),
        isHangUp = isNamed(Notification.EXTRA_DECLINE_INTENT, Notification.EXTRA_HANG_UP_INTENT),
        label = action.label.toString(),
    )
}

/** Red to hang up and, for a call still ringing, green to answer, in that order. */
@Composable
internal fun CallActions(
    sbn: StatusBarNotification,
    actions: List<IslandEvent.NotificationAction>,
    onClick: (IslandEvent.NotificationAction) -> Unit,
) {
    val byKind = actions.groupBy { callButtonOf(sbn, it) }
    Row(horizontalArrangement = Arrangement.spacedBy(SpaceLg)) {
        byKind[CallButton.HANG_UP]?.firstOrNull()?.let {
            RoundAction(Icons.Filled.CallEnd, it.label.toString(), fill = CallRed) { onClick(it) }
        }
        byKind[CallButton.ANSWER]?.firstOrNull()?.let {
            RoundAction(
                Icons.Filled.Call,
                it.label.toString(),
                fill = CallGreen,
                tint = Color.White,
                ringing = true,
            ) {
                onClick(it)
            }
        }
    }
}

private val CallRed = Color(0xFFFF4B4F)
private val CallGreen = Color(0xFF2FD366)

/** The one button a card would have you press: solid, where the others are see-through. */
@Composable
internal fun PrimaryPill(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    ActionChip(
        label = label,
        icon = icon,
        color = glyphOver(OnCardText),
        bg = OnCardText,
        modifier = modifier,
        onClick = onClick,
    )
}

// ---- Card ----

/** From the open card's edge to what is on it. */
internal val IslandCardPadding = 14.dp

/**
 * A card about one number: the number, and its round buttons on the right. It says what it is only
 * where the number and the colour do not: by a [leading] mark, or by a [label] someone chose.
 */
@Composable
internal fun HeroCard(
    accent: Color,
    value: String,
    label: String? = null,
    unit: String? = null,
    /** Beside the number, as long as there is something to say. */
    aside: String? = null,
    /** [value] is a running time. */
    counts: Boolean = false,
    dimmed: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val color by
        animateColorAsState(if (dimmed) SubtleGray else OnCardText, tween(250), label = "hero")
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(SpaceLg)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SpaceLg),
        ) {
            if (leading != null) Box(Modifier.cardEnter(0)) { leading() }
            Column(Modifier.weight(1f).cardEnter(if (leading == null) 0 else 1, FromStart)) {
                if (label != null) {
                    Text(
                        label,
                        color = accent,
                        style = CardSubtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (counts) RunningTime(value, color, accent, aside) else HeroNumber(value, color, unit)
            }
            if (actions != null) {
                Row(
                    Modifier.cardEnter(2),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SpaceMd),
                ) {
                    actions()
                }
            }
        }
        if (footer != null) {
            Column(
                Modifier.cardEnter(3),
                verticalArrangement = Arrangement.spacedBy(SpaceMd),
                content = footer,
            )
        }
    }
}

/** The mark of a card whose number could be anything's. */
@Composable
internal fun HeroIcon(icon: ImageVector, color: Color, ringing: Boolean = false) {
    val still = Modifier.size(24.dp)
    Icon(icon, null, tint = color, modifier = if (ringing) still.ringing() else still)
}

@Composable
private fun RunningTime(value: String, color: Color, accent: Color, aside: String?) {
    val digits = HeroDigits.copy(color = color)
    val (time, tenths) = splitTenths(value)
    // Digits rolling over each other have no one baseline, so theirs is measured apart.
    val measurer = rememberTextMeasurer()
    val baseline =
        remember(measurer, digits) { measurer.measure("0", digits).firstBaseline.roundToInt() }
    Row(Modifier.shrinkToFit()) {
        RollingDigits(time, digits, Modifier.alignBy { baseline })
        if (tenths.isNotEmpty()) {
            Text(
                tenths,
                color = SubtleGray,
                style = digits.copy(fontSize = digits.fontSize * 0.62f),
                maxLines = 1,
                modifier = Modifier.alignByBaseline(),
            )
        }
        // Kept while it leaves.
        val shown = remember { arrayOf("") }
        if (aside != null) shown[0] = aside
        val asideStyle = CardSubtitle
        val asideBaseline =
            remember(measurer, asideStyle) {
                measurer.measure("0", asideStyle).firstBaseline.roundToInt()
            }
        AnimatedVisibility(
            visible = aside != null,
            enter = fadeIn(tween(200)) + slideInVertically(spring(0.6f, 500f)) { it / 2 },
            exit = fadeOut(tween(120)),
            modifier = Modifier.alignBy { asideBaseline },
        ) {
            Text(
                shown[0],
                color = accent,
                style = asideStyle,
                maxLines = 1,
                modifier = Modifier.padding(start = SpaceMd),
            )
        }
    }
}

/** A long number shrinks before it pushes the buttons. */
private fun Modifier.shrinkToFit(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints())
    val scale =
        if (constraints.hasBoundedWidth && placeable.width > constraints.maxWidth) {
            constraints.maxWidth.toFloat() / placeable.width
        } else {
            1f
        }
    layout((placeable.width * scale).roundToInt(), (placeable.height * scale).roundToInt()) {
        placeable.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}

@Composable
private fun HeroNumber(value: String, color: Color, unit: String?) {
    Row {
        val digits = HeroDigits
        BasicText(
            value,
            style = digits.copy(color = color),
            maxLines = 1,
            autoSize =
                TextAutoSize.StepBased(
                    minFontSize = 20.sp,
                    maxFontSize = digits.fontSize,
                    stepSize = 1.sp,
                ),
            modifier = Modifier.weight(1f, fill = false).alignByBaseline(),
        )
        if (unit != null) {
            Text(
                unit,
                color = SubtleGray,
                style = digits.copy(fontSize = 20.sp),
                modifier = Modifier.alignByBaseline().padding(start = 2.dp),
            )
        }
    }
}
