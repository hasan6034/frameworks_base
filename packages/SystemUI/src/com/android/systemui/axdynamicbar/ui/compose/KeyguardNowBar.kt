/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.ui.compose

import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.systemui.alpha.theme.LocalNightLockedSurface
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.model.RecordingState
import com.android.systemui.axdynamicbar.shared.*
import com.android.systemui.axdynamicbar.ui.AxDynamicBarChipViewModel
import com.android.systemui.axdynamicbar.ui.KeyguardBatteryInfo
import com.android.systemui.axdynamicbar.ui.KeyguardLaneContent
import com.android.systemui.axdynamicbar.ui.KeyguardLaneInputs
import com.android.systemui.axdynamicbar.ui.KeyguardLaneOccupant
import com.android.systemui.axdynamicbar.ui.laneContentKey
import com.android.systemui.axdynamicbar.ui.resolveKeyguardLane
import com.android.systemui.res.R
import com.android.systemui.statusbar.chips.ui.model.OngoingActivityChipModel
import java.util.Calendar
import kotlin.math.sign
import kotlinx.coroutines.delay

/** Dark whatever the theme is: it lies on the wallpaper, and its cards tell each other by glow. */
private val BarBody = Color(0xFF1B1D2B)
private val BarText = Color.White
private val BarRim = Color.White.copy(alpha = 0.14f)
private val BarShape = RoundedCornerShape(26.dp)

private const val GLOW_ALPHA = 0.55f
/** How much of the bar the glow reaches across. */
private const val GLOW_REACH = 0.62f
private const val DIM = 0.7f

private val IconShape = RoundedCornerShape(13.dp)
private val SmallIcon = 30.dp
private val WideIcon = 42.dp
private val SmallAction = 36.dp
private val WideAction = 42.dp
/** Free space between the small bar and a shortcut. */
private val ShortcutGap = 12.dp

/** The stretched bar covers the shortcuts, so it does not stay for good. */
private const val WIDE_TIMEOUT_MS = 8_000L
private const val TURN_MS = 380

/** The state of the pile of cards. Outlives the lane, so a card closing finds its place again. */
@Stable
internal class NowBarPile {
    var front by mutableStateOf<String?>(null)
        private set

    private var keys by mutableStateOf(emptyList<String>())
    /** The front before the present one, to go back to when that one ends. */
    private var earlier: String? = null
    private var leaving by mutableStateOf<String?>(null)
    private var direction = -1
    private var start = 0f
    private var releasedAt = 0f
    private var turn by mutableFloatStateOf(1f)
    /** How far the finger holds the front card off its place, in dp. */
    var drag by mutableFloatStateOf(0f)
    /** Counts the turns, to run each one's animation. */
    var turns by mutableIntStateOf(0)
        private set

    /** The front for [keys]; a pile that has just come up starts with [first]. */
    fun frontOf(keys: List<String>, first: String?): String? =
        nowBarFront(keys, this.keys, front, earlier, first)

    /** The screen is unlocked: the next time, the pile starts anew. */
    fun clear() {
        keys = emptyList()
        front = null
        earlier = null
        leaving = null
        drag = 0f
    }

    /** Takes over what the lane has just composed. */
    fun settle(keys: List<String>, front: String?) {
        val old = this.front
        if (old != front) {
            if (old != null && old in keys) begin(old, -1, 0f)
            earlier = old
        }
        this.keys = keys
        this.front = front
    }

    /** Sends the front card behind the pile, up (-1) or down (1). */
    fun swipe(direction: Int): Boolean {
        val old = front ?: return false
        val next = nowBarNext(keys, old, forward = direction < 0) ?: return false
        begin(old, direction, drag)
        earlier = old
        front = next
        return true
    }

    private fun begin(card: String, direction: Int, drag: Float) {
        leaving = card
        this.direction = direction
        releasedAt = drag
        start = nowBarDragDepth(drag)
        turn = start
        this.drag = 0f
        turns++
    }

    suspend fun runTurn() {
        if (leaving == null) return
        animate(turn, 1f, animationSpec = tween(TURN_MS, easing = FastOutSlowInEasing)) { v, _ ->
            turn = v
        }
        leaving = null
    }

    fun poseOf(card: String): NowBarPose {
        if (leaving != null) {
            val behind = nowBarBehind(keys, front)
            return when (card) {
                leaving -> nowBarLeavingPose(turn, start, releasedAt, direction, behind == leaving)
                front -> nowBarPose(1f - turn)
                behind -> nowBarPose(2f - turn)
                else -> nowBarPose(2f)
            }
        }
        val depth = nowBarDragDepth(drag)
        val under = nowBarNext(keys, front, forward = drag <= 0f)
        return when {
            card == front && depth == 0f -> nowBarPose(0f)
            card == front ->
                nowBarLeavingPose(depth, depth, drag, sign(drag).toInt(), keys.size == 2 || drag > 0f)
            card == under -> nowBarPose(1f - depth)
            drag < 0f && card == nowBarBehind(keys, under) -> nowBarPose(2f - depth)
            else -> nowBarPose(2f)
        }
    }

    fun layerOf(card: String): Float =
        when (card) {
            leaving -> if (turn < 0.5f) 3f else 0.5f
            front -> 2f
            nowBarBehind(keys, front) -> 1f
            else -> 0f
        }
}

@Composable
internal fun KeyguardNowBar(
    inputs: KeyguardLaneInputs,
    pile: NowBarPile,
    viewModel: AxDynamicBarChipViewModel,
    batteryString: String,
) {
    val sideInset =
        dimensionResource(R.dimen.keyguard_affordance_horizontal_offset) +
            dimensionResource(R.dimen.keyguard_affordance_fixed_width) + ShortcutGap
    CompositionLocalProvider(LocalNightLockedSurface provides true) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val screenWidth = maxWidth
            AnimatedContent(
                targetState = resolveKeyguardLane(inputs),
                transitionSpec = {
                    (fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.95f)) togetherWith
                        (fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.95f))
                },
                contentKey = { laneContentKey(it) },
                label = "now_bar",
            ) { lane ->
                // Every content is as large as the lane, so only the bar itself changes size.
                Box(
                    Modifier.fillMaxWidth().height(nowBarSize(1f, screenWidth.value, 0f).height.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    when (lane) {
                        KeyguardLaneContent.Empty -> {}
                        is KeyguardLaneContent.Indication ->
                            IndicationBar(lane.indication, screenWidth, sideInset)
                        is KeyguardLaneContent.Occupants ->
                            Pile(
                                lane.items,
                                inputs.mainEventId,
                                pile,
                                viewModel,
                                batteryString,
                                screenWidth,
                                sideInset,
                            )
                    }
                }
            }
        }
    }
}

@Composable
private fun Pile(
    items: List<KeyguardLaneOccupant>,
    first: String?,
    pile: NowBarPile,
    viewModel: AxDynamicBarChipViewModel,
    batteryString: String,
    screenWidth: Dp,
    sideInset: Dp,
) {
    val view = LocalView.current
    val isWide by viewModel.keyguardExpansion.isWide.collectAsStateWithLifecycle()
    val wide = animateFloatAsState(if (isWide) 1f else 0f, spring(0.82f, 420f), label = "now_bar_wide")
    var touches by remember { mutableIntStateOf(0) }

    val keys = items.map { it.key }
    val front = pile.frontOf(keys, first)
    val frontItem = items.firstOrNull { it.key == front } ?: return
    val severalCards = items.size > 1
    SideEffect { pile.settle(keys, front) }
    LaunchedEffect(pile.turns) { pile.runTurn() }
    LaunchedEffect(isWide, touches) {
        if (isWide) {
            delay(WIDE_TIMEOUT_MS)
            viewModel.keyguardExpansion.shrink()
        }
    }

    fun swipe(direction: Int) {
        if (pile.swipe(direction)) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    val nextLabel = stringResource(R.string.ax_dynamic_bar_next)
    Box(
        Modifier.layout { measurable, _ ->
                val size = nowBarSize(wide.value, screenWidth.value, sideInset.value)
                val w = size.width.dp.roundToPx()
                val h = size.height.dp.roundToPx()
                val placeable = measurable.measure(Constraints.fixed(w, h))
                layout(w, h) { placeable.place(0, 0) }
            }
            .pointerInput(severalCards) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    touches++
                    // Otherwise the shade and the bouncer take every vertical swipe. A single
                    // card has nothing to turn to, and leaves the swipe to them.
                    if (severalCards) view.parent?.requestDisallowInterceptTouchEvent(true)
                }
            }
            .draggable(
                state =
                    rememberDraggableState { delta ->
                        pile.drag = (pile.drag + delta / view.resources.displayMetrics.density)
                            .coerceIn(-MAX_DRAG, MAX_DRAG)
                    },
                orientation = Orientation.Vertical,
                enabled = severalCards,
                onDragStopped = { velocity ->
                    viewModel.interactor.noteKeyguardSwipe()
                    val direction =
                        nowBarSwipe(pile.drag, velocity / view.resources.displayMetrics.density)
                    if (direction != 0) {
                        swipe(direction)
                    } else {
                        animate(pile.drag, 0f, animationSpec = spring(0.8f, 500f)) { v, _ ->
                            pile.drag = v
                        }
                    }
                },
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                onBarTap(viewModel, view, frontItem, isWide)
            }
            .semantics {
                if (severalCards) {
                    customActions =
                        listOf(CustomAccessibilityAction(nextLabel) { swipe(-1); true })
                }
            }
    ) {
        items.forEach { item ->
            key(item.key) {
                val layer by remember(item.key) { derivedStateOf { pile.layerOf(item.key) } }
                val isFront = item.key == front
                Card(
                    item = item,
                    isFront = isFront,
                    wide = { wide.value },
                    pose = { pile.poseOf(item.key) },
                    viewModel = viewModel,
                    batteryString = batteryString,
                    modifier =
                        Modifier.zIndex(layer)
                            .then(if (isFront) Modifier else Modifier.clearAndSetSemantics {}),
                )
            }
        }
    }
}

private const val MAX_DRAG = 46f

/** The first tap stretches the bar, one on the stretched bar opens the card. */
private fun onBarTap(
    viewModel: AxDynamicBarChipViewModel,
    view: View,
    item: KeyguardLaneOccupant,
    isWide: Boolean,
) {
    val event = (item as? KeyguardLaneOccupant.Event)?.event
    if (event is IslandEvent.Notification) {
        // Classifies the tap itself.
        if (!viewModel.launchNotificationFromKeyguard(event)) view.rejectTap()
        return
    }
    // A tap nobody asks about is booked false, and two of those get the next one refused: see
    // `IslandActions.acceptKeyguardTap`.
    if (!viewModel.interactor.acceptKeyguardTap(leavesKeyguard = false)) {
        view.rejectTap()
        return
    }
    val expansion = viewModel.keyguardExpansion
    when {
        event is IslandEvent.AppSwitch -> {}
        !isWide -> expansion.widen()
        item is KeyguardLaneOccupant.Event -> expansion.expandPinned(item.eventIndex)
        else -> expansion.expandBattery()
    }
}

private fun View.rejectTap() = performHapticFeedback(HapticFeedbackConstants.REJECT)

@Composable
private fun Card(
    item: KeyguardLaneOccupant,
    isFront: Boolean,
    wide: () -> Float,
    pose: () -> NowBarPose,
    viewModel: AxDynamicBarChipViewModel,
    batteryString: String,
    modifier: Modifier,
) {
    val accent: Color
    val progress: Float?
    when (item) {
        is KeyguardLaneOccupant.Battery -> {
            accent = batteryLevelColor(item.info.level)
            progress = item.info.level / 100f
        }
        is KeyguardLaneOccupant.Event -> {
            accent = chipTintAccentFor(item.event)
            progress = chipProgressFor(item.event)
        }
    }
    val line = remember(accent) { progressColorOn(accent, BarBody) }
    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = pose()
                translationY = p.offsetY.dp.toPx()
                scaleX = p.scale
                scaleY = p.scale
                alpha = p.alpha
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .barBody(accent)
            .drawWithContent {
                drawContent()
                if (progress != null) drawProgress(progress, line, pose().contentAlpha)
            }
    ) {
        Row(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = pose().contentAlpha }
                .padding(start = 9.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (item) {
                is KeyguardLaneOccupant.Battery ->
                    BatteryContent(item.info, batteryString, accent, wide)
                is KeyguardLaneOccupant.Event ->
                    EventContent(item.event, accent, wide, isFront, viewModel)
            }
        }
    }
}

private fun Modifier.barBody(accent: Color): Modifier =
    clip(BarShape)
        .background(BarBody)
        .drawWithContent {
            drawRect(
                Brush.horizontalGradient(
                    0f to accent.copy(alpha = GLOW_ALPHA),
                    1f to accent.copy(alpha = 0f),
                    endX = size.width * GLOW_REACH,
                )
            )
            drawContent()
        }
        .border(1.dp, BarRim, BarShape)

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawProgress(
    progress: Float,
    accent: Color,
    alpha: Float,
) {
    val side = 22.dp.toPx()
    val thick = 2.dp.toPx()
    val track = Size(size.width - 2 * side, thick)
    val at = Offset(side, size.height - thick - 2.dp.toPx())
    val round = CornerRadius(thick / 2)
    drawRoundRect(BarText.copy(alpha = 0.16f * alpha), at, track, round)
    drawRoundRect(
        accent.copy(alpha = alpha), at, Size(track.width * progress.coerceIn(0f, 1f), thick), round,
    )
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.EventContent(
    event: IslandEvent,
    accent: Color,
    wide: () -> Float,
    enabled: Boolean,
    viewModel: AxDynamicBarChipViewModel,
) {
    val context = LocalContext.current
    val actions = barActionsFor(event, context)
    val secondary = secondaryTextFor(event)
    IconPlate(accent, wide) { EventIcon(event, accent, it) }
    Texts(
        wide = wide,
        secondary = secondary,
        // Nothing to press: the room goes to the second line, small and at the end.
        hint = secondary.takeIf { actions.none { it.main } },
    ) { style ->
        PrimaryText(event, style)
    }
    actions.forEach { action ->
        ActionButton(action, wide, enabled) { action.perform(viewModel, context) }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.BatteryContent(
    info: KeyguardBatteryInfo,
    batteryString: String,
    accent: Color,
    wide: () -> Float,
) {
    val charging =
        stringResource(
            if (info.isWireless) R.string.ax_dynamic_bar_wireless_charging
            else R.string.ax_dynamic_bar_charging
        )
    // The keyguard's own line, whose first word is the level that is already shown large.
    val details =
        remember(batteryString) {
            batteryString.lines().joinToString(" · ") { it.trim() }.replaceFirst(LeadingLevel, "")
        }
    IconPlate(accent, wide) { ChargingBoltIcon(info.level, glyphOn(accent), it * 0.6f) }
    Texts(wide = wide, secondary = details.ifEmpty { charging }, hint = charging) { style ->
        BarLine("${info.level}%", style)
    }
    Spacer(Modifier.width(8.dp))
}

private val LeadingLevel = Regex("""^\s*(%\s*\d+|\d+\s*%)\s*[•·-]?\s*""")

/** A large first line; the second one opens below it as the bar stretches. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.Texts(
    wide: () -> Float,
    secondary: String?,
    hint: String?,
    primary: @Composable (TextStyle) -> Unit,
) {
    val w = wide().coerceIn(0f, 1f)
    Spacer(Modifier.width(10.dp))
    Column(Modifier.weight(1f)) {
        primary(barTextStyle(lerp(15.sp, 18.sp, w), FontWeight.Bold))
        if (secondary != null && w > 0f) {
            BarLine(
                secondary,
                barTextStyle(13.sp, FontWeight.Medium),
                Modifier.layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val h = (placeable.height * w).toInt()
                        layout(placeable.width, h) { placeable.place(0, 0) }
                    }
                    .graphicsLayer { alpha = w * DIM },
            )
        }
    }
    if (hint != null && w < 1f) {
        BarLine(
            hint,
            barTextStyle(12.sp, FontWeight.Medium),
            Modifier.widthIn(max = lerp(96.dp, 0.dp, w))
                .padding(start = 6.dp, end = 6.dp)
                .graphicsLayer { alpha = (1f - 2f * w).coerceAtLeast(0f) * DIM },
        )
    }
}

@Composable
private fun barTextStyle(size: androidx.compose.ui.unit.TextUnit, weight: FontWeight): TextStyle =
    MaterialTheme.typography.titleMedium.copy(
        fontSize = size,
        lineHeight = size * 1.2f,
        fontWeight = weight,
        color = BarText,
        // Digits of one width: a running count must not shake.
        fontFeatureSettings = "tnum",
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )

@Composable
private fun BarLine(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    Text(
        text,
        style = style,
        maxLines = 1,
        // Clip, not ellipsis: the marquee measures unbounded and an ellipsis would win.
        overflow = TextOverflow.Clip,
        modifier = modifier.basicMarquee(iterations = 2),
    )
}

/** White on a deep accent, near black on a bright one. */
private fun glyphOn(accent: Color): Color = if (accent.luminance() > 0.32f) BarBody else BarText

/** Round while the bar is small, a rounded square when it is stretched. */
@Composable
private fun IconPlate(accent: Color, wide: () -> Float, icon: @Composable (Dp) -> Unit) {
    val size = lerp(SmallIcon, WideIcon, wide())
    Box(
        Modifier.size(size).clip(IconShape).background(accent.copy(alpha = 1f)),
        contentAlignment = Alignment.Center,
    ) {
        icon(size)
    }
}

@Composable
private fun EventIcon(event: IslandEvent, accent: Color, size: Dp) {
    val drawable = pillIconDrawable(event)
    when {
        drawable == null -> ScaledPillEventIcon(event, glyphOn(accent), size * 0.6f)
        pillIconIsTemplate(event) ->
            Image(
                drawable.toScaledBitmap(WideIcon),
                contentDescription = null,
                colorFilter = ColorFilter.tint(glyphOn(accent)),
                modifier = Modifier.size(size * 0.6f),
            )
        else ->
            Image(
                drawable.toCoverBitmap(WideIcon),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size),
            )
    }
}

/** [PillEventIcon] draws at the pill's size; its vectors lose nothing by being magnified. */
@Composable
private fun ScaledPillEventIcon(event: IslandEvent, tint: Color, size: Dp) {
    val factor = size / SizeBadge
    Box(
        Modifier.size(size).graphicsLayer {
            scaleX = factor
            scaleY = factor
        },
        contentAlignment = Alignment.Center,
    ) {
        PillEventIcon(event, tint = tint)
    }
}

@Composable
private fun ChargingBoltIcon(level: Int, color: Color, iconSize: Dp) {
    val bolt = remember { Path() }
    Canvas(Modifier.size(iconSize)) {
        val w = size.width
        val h = size.height
        bolt.rewind()
        bolt.moveTo(w * 0.55f, 0f)
        bolt.lineTo(w * 0.20f, h * 0.63f)
        bolt.lineTo(w * 0.45f, h * 0.63f)
        bolt.lineTo(w * 0.45f, h)
        bolt.lineTo(w * 0.80f, h * 0.47f)
        bolt.lineTo(w * 0.55f, h * 0.47f)
        bolt.close()
        drawPath(bolt, color)
    }
}

/**
 * A line of text from the keyguard. The only place these messages appear — the bar suppresses
 * AOSP's indication area — and some are whole sentences, so it takes all the room between the
 * shortcuts and marquees what still will not fit.
 */
@Composable
private fun IndicationBar(
    indication: IslandEvent.KeyguardIndication,
    screenWidth: Dp,
    sideInset: Dp,
) {
    Box(
        Modifier.height(nowBarSize(0f, screenWidth.value, sideInset.value).height.dp)
            .widthIn(max = screenWidth - sideInset * 2)
            .barBody(chipAccentColorFor(indication))
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            indication.text,
            style = barTextStyle(14.sp, FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Clip,
            modifier = Modifier.basicMarquee(),
        )
    }
}

/** A button on the bar. The [main] one is always there, the others come as the bar stretches. */
private class BarAction(
    val icon: ImageVector?,
    val label: String,
    val main: Boolean,
    val perform: (AxDynamicBarChipViewModel, Context) -> Unit,
)

@Composable
private fun ActionButton(
    action: BarAction,
    wide: () -> Float,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val w = wide().coerceIn(0f, 1f)
    val shown = if (action.main) 1f else w
    if (shown < 0.05f) return
    val size = lerp(SmallAction, WideAction, w)
    val tap = gatedTap(onClick = onClick)
    Box(
        Modifier.width(size * shown)
            .height(size)
            .graphicsLayer { alpha = shown }
            .clip(CircleShape)
            .then(
                if (enabled) Modifier.clickable(onClickLabel = action.label, onClick = tap)
                else Modifier
            )
            .semantics { contentDescription = action.label },
        contentAlignment = Alignment.Center,
    ) {
        if (action.icon != null) {
            Icon(
                action.icon,
                contentDescription = null,
                tint = BarText,
                modifier = Modifier.size(lerp(24.dp, 28.dp, w)),
            )
        } else {
            Text("+1", style = barTextStyle(17.sp, FontWeight.Bold), maxLines = 1)
        }
    }
}

@Composable
private fun barActionsFor(event: IslandEvent, context: Context): List<BarAction> {
    val play = stringResource(R.string.ax_dynamic_bar_play)
    val pause = stringResource(R.string.ax_dynamic_bar_pause)
    val previous = stringResource(R.string.ax_dynamic_bar_previous)
    val next = stringResource(R.string.ax_dynamic_bar_next)
    val flashlight = stringResource(R.string.ax_dynamic_bar_flashlight)
    return when (event) {
        is IslandEvent.Media ->
            listOf(
                BarAction(Icons.Filled.SkipPrevious, previous, false) { vm, _ -> vm.skipPrev() },
                BarAction(
                    if (event.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    if (event.isPlaying) pause else play,
                    main = true,
                ) { vm, _ -> vm.togglePlayPause() },
                BarAction(Icons.Filled.SkipNext, next, false) { vm, _ -> vm.skipNext() },
            )
        is IslandEvent.Timer ->
            clockActions(event.actions, paused = event.isPaused, isTimer = true)
        is IslandEvent.Stopwatch ->
            clockActions(event.actions, paused = !event.isRunning, isTimer = false)
        is IslandEvent.AudioRecording -> recorderActions(event, context)
        is IslandEvent.Torch ->
            listOf(
                BarAction(Icons.Filled.Stop, flashlight, main = true) { vm, _ -> vm.toggleTorch() }
            )
        else -> emptyList()
    }
}

private fun clockActions(
    actions: List<IslandEvent.NotificationAction>,
    paused: Boolean,
    isTimer: Boolean,
): List<BarAction> =
    actions.mapIndexed { index, action ->
        val button = clockButton(index, actions.size, paused, isTimer)
        BarAction(
            icon =
                when (button) {
                    ClockButton.PAUSE -> Icons.Filled.Pause
                    ClockButton.RESUME -> Icons.Filled.PlayArrow
                    ClockButton.RESET -> Icons.Filled.Refresh
                    ClockButton.LAP -> Icons.Filled.Flag
                    ClockButton.ADD_MINUTE -> null
                },
            label = action.label.toString(),
            // Never a reset on the small bar: it cannot be taken back, and has no name there.
            main = button == ClockButton.PAUSE || button == ClockButton.RESUME,
        ) { _, context ->
            action.action.actionIntent?.sendWithBal(context)
        }
    }

private fun recorderActions(
    event: IslandEvent.AudioRecording,
    context: Context,
): List<BarAction> {
    val classified =
        event.actions.map {
            val owner = it.action.actionIntent?.creatorPackage ?: context.packageName
            it to it.action.classify(context, owner)
        }
    fun first(vararg types: NotificationActionType) =
        classified.firstOrNull { it.second in types }?.first
    val toggle = first(NotificationActionType.PAUSE, NotificationActionType.RESUME)
    val stop = first(NotificationActionType.STOP, NotificationActionType.DELETE)
    fun button(action: IslandEvent.NotificationAction, icon: ImageVector, main: Boolean) =
        BarAction(icon, action.label.toString(), main) { _, ctx ->
            action.action.actionIntent?.sendWithBal(ctx)
        }
    val recording = event.state == RecordingState.RECORDING
    return listOfNotNull(
        toggle?.let {
            button(it, if (recording) Icons.Filled.Pause else Icons.Filled.PlayArrow, true)
        },
        stop?.let { button(it, Icons.Filled.Stop, toggle == null) },
    )
}

/** Reads its own clock, so that a running count redraws one line and not the card. */
@Composable
private fun PrimaryText(event: IslandEvent, style: TextStyle) {
    val text = primaryTextFor(event) ?: return
    BarLine(text, style)
}

@Composable
private fun primaryTextFor(event: IslandEvent): String? =
    when (event) {
        is IslandEvent.AudioRecording ->
            when (event.state) {
                RecordingState.RECORDING ->
                    elapsedText(event.startTimeMs + event.pausedDurationMs)
                RecordingState.PAUSED -> stringResource(R.string.ax_dynamic_bar_paused)
                RecordingState.SAVED -> stringResource(R.string.ax_dynamic_bar_saved)
            }
        is IslandEvent.Media -> event.track
        is IslandEvent.Timer ->
            if (event.endTimeMs > 0L || event.pausedMs != null) timerText(timerCount(event))
            else event.label.ifEmpty { stringResource(R.string.ax_dynamic_bar_timer) }
        is IslandEvent.Stopwatch -> stopwatchText(stopwatchCount(event))
        is IslandEvent.Notification -> event.title ?: event.appName
        is IslandEvent.Charging -> "${event.level}%"
        is IslandEvent.Bluetooth -> event.deviceName
        is IslandEvent.Hotspot -> stringResource(R.string.ax_dynamic_bar_hotspot)
        is IslandEvent.Alarm ->
            event.label.ifEmpty { stringResource(R.string.ax_dynamic_bar_alarm) }
        is IslandEvent.Call ->
            when {
                event.callType != "Phone:active" ->
                    stringResource(R.string.ax_dynamic_bar_incoming_call)
                event.callStartTimeMs > 0 -> elapsedText(event.callStartTimeMs)
                else -> stringResource(R.string.ax_dynamic_bar_call)
            }
        is IslandEvent.Torch ->
            if (event.supportsLevel) "${(event.level.toFloat() / event.maxLevel * 100).toInt()}%"
            else stringResource(R.string.ax_dynamic_bar_flashlight)
        is IslandEvent.RingerMode -> event.label
        is IslandEvent.Vpn -> stringResource(R.string.ax_dynamic_bar_vpn_active)
        is IslandEvent.Clipboard ->
            event.preview.ifEmpty { stringResource(R.string.ax_dynamic_bar_copied) }
        is IslandEvent.BiometricUnlock -> stringResource(R.string.ax_dynamic_bar_unlocked)
        is IslandEvent.AppSwitch -> stringResource(R.string.ax_dynamic_bar_recents)
        is IslandEvent.PromotedOngoing ->
            event.shortText.ifEmpty { event.title.ifEmpty { event.appName } }
        is IslandEvent.Sports ->
            if (event.score1.isNotEmpty()) {
                "${event.team1Name} ${event.score1}-${event.score2} ${event.team2Name}".trim()
            } else {
                event.team1Name.ifEmpty { stringResource(R.string.ax_dynamic_bar_sports_live_event) }
            }
        is IslandEvent.NowPlaying -> event.songTitle
        is IslandEvent.KeyguardIndication -> event.text
        is IslandEvent.AospChip ->
            (event.active.content as? OngoingActivityChipModel.Content.Text)?.text
    }

@Composable
private fun elapsedText(startMs: Long): String {
    fun elapsed() = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
    var elapsedMs by remember(startMs) { mutableLongStateOf(elapsed()) }
    LaunchedEffect(startMs) {
        while (true) {
            delay(1000)
            elapsedMs = elapsed()
        }
    }
    return formatElapsedTime(elapsedMs)
}

@Composable
private fun secondaryTextFor(event: IslandEvent): String? =
    when (event) {
        is IslandEvent.Media -> event.artist
        is IslandEvent.AudioRecording -> event.appName
        is IslandEvent.Timer ->
            event.label.ifBlank { stringResource(R.string.ax_dynamic_bar_timer) }
        is IslandEvent.Stopwatch ->
            event.label.ifBlank { stringResource(R.string.ax_dynamic_bar_stopwatch) }
        is IslandEvent.Charging -> event.timeRemaining
        is IslandEvent.Bluetooth -> if (event.batteryLevel >= 0) "${event.batteryLevel}%" else null
        is IslandEvent.Hotspot ->
            if (event.numDevices > 0) {
                stringResource(R.string.ax_dynamic_bar_hotspot_devices, event.numDevices)
            } else {
                null
            }
        is IslandEvent.Alarm ->
            if (event.triggerTimeMs > 0) {
                val at = Calendar.getInstance().apply { timeInMillis = event.triggerTimeMs }
                "%d:%02d".format(at.get(Calendar.HOUR_OF_DAY), at.get(Calendar.MINUTE))
            } else {
                null
            }
        is IslandEvent.Call -> event.callerName
        is IslandEvent.Vpn -> stringResource(R.string.ax_dynamic_bar_active)
        is IslandEvent.BiometricUnlock -> event.sourceName
        is IslandEvent.Notification -> event.text
        is IslandEvent.PromotedOngoing ->
            // The short text took the title's place on the first line.
            listOf(if (event.shortText.isEmpty()) "" else event.title, event.text)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
        is IslandEvent.Sports ->
            when {
                event.score1.isNotEmpty() -> event.statusDetail.ifEmpty { event.league }
                event.team2Name.isNotEmpty() ->
                    "${stringResource(R.string.ax_dynamic_bar_sports_vs)} ${event.team2Name}"
                else -> event.league
            }
        is IslandEvent.NowPlaying -> event.artist
        else -> null
    }?.takeIf { it.isNotBlank() }
