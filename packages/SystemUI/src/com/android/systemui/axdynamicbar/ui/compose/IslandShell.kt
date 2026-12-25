/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.ui.compose

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.model.RecordingState
import com.android.systemui.axdynamicbar.model.islandKey
import com.android.systemui.axdynamicbar.shared.CardEntrance
import com.android.systemui.axdynamicbar.shared.IslandDimens
import com.android.systemui.axdynamicbar.shared.IslandLanding
import com.android.systemui.axdynamicbar.shared.IslandMode
import com.android.systemui.axdynamicbar.shared.IslandRect
import com.android.systemui.axdynamicbar.shared.LocalCardEntrance
import com.android.systemui.axdynamicbar.shared.LocalFlatIslandCard
import com.android.systemui.axdynamicbar.shared.NOTIFICATION_GROUP_ID
import com.android.systemui.axdynamicbar.shared.aurora
import com.android.systemui.axdynamicbar.shared.bubbleSeed
import com.android.systemui.axdynamicbar.shared.cameraSeed
import com.android.systemui.axdynamicbar.shared.compactBubble
import com.android.systemui.axdynamicbar.shared.compactPill
import com.android.systemui.axdynamicbar.shared.cornerOf
import com.android.systemui.axdynamicbar.shared.expandedBubble
import com.android.systemui.axdynamicbar.shared.expandedCard
import com.android.systemui.axdynamicbar.shared.lensGap
import com.android.systemui.axdynamicbar.shared.openCard
import com.android.systemui.axdynamicbar.shared.openIsland
import com.android.systemui.axdynamicbar.shared.opensWindow
import com.android.systemui.axdynamicbar.shared.pillAlphaAt
import com.android.systemui.axdynamicbar.shared.pulledCard
import com.android.systemui.axdynamicbar.shared.rectAt
import com.android.systemui.axdynamicbar.shared.rememberAuroraMotion
import com.android.systemui.axdynamicbar.shared.scaledBy
import com.android.systemui.axdynamicbar.shared.topCutoutOrNull
import com.android.systemui.axdynamicbar.ui.AxDynamicBarChipViewModel
import com.android.systemui.statusbar.chips.ui.model.OngoingActivityChipModel
import kotlin.math.abs
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val CARD_CORNER = 30f
/** Below a grown alert's content, inside the black. */
private val AlertBottomPad = 4.dp
private val NotificationListMaxHeight = 480.dp

/** At most this much of the pill's height for the content of a pill that is still landing. */
private const val LANDING_CONTENT_HEIGHT = 1.6f

private const val TINT_MS = 250

private const val CONTENT_FADE_MS = 130
/** By then a shape whose event has gone is back inside the camera. */
private const val GONE_AFTER_MS = 350L
/** After the last change the shapes are at rest. */
private const val CALM_AFTER_MS = 800L

/** Tells that the card can be pulled down into a window. */
private val GripColor = Color.White.copy(alpha = 0.42f)

/** A card growing into its app's window. */
private val WindowSpring = spring<IslandRect>(dampingRatio = 0.8f, stiffness = 260f, ShapeThreshold)
/** HyperOS's card is open, and closed, in about a quarter of a second. */
private val ShapeSpring = spring<IslandRect>(dampingRatio = 0.85f, stiffness = 480f, ShapeThreshold)
private val ShapeThreshold
    get() = IslandRect(0.1f, 0.1f, 0.1f, 0.1f)
private val IslandRectConverter =
    TwoWayConverter<IslandRect, AnimationVector4D>(
        convertToVector = { AnimationVector4D(it.left, it.top, it.right, it.bottom) },
        convertFromVector = { IslandRect(it.v1, it.v2, it.v3, it.v4) },
    )

/**
 * The island, HyperOS-style: a black shape per event. The main one is the compact pill around the
 * camera, the second a circle beside it; an incoming notification grows the pill into an alert.
 * An open event leaves the camera for a card below the status bar, and the next two take the
 * pill and the circle. Everything is placed from [compactPill] and friends, so the pill is
 * always centred on the camera.
 *
 * Drawn in the island's own overlay window, which starts at the physical top of the screen and
 * spans its width, so dp offsets here are screen coordinates.
 */
@Composable
fun IslandShell(viewModel: AxDynamicBarChipViewModel, statusBarHeightPx: Int) {
    val density = LocalDensity.current
    val screenWidth = LocalConfiguration.current.screenWidthDp.toFloat()
    val chip by viewModel.chipState.collectAsStateWithLifecycle()
    val mode by viewModel.mode.collectAsStateWithLifecycle()
    val uiState by viewModel.interactor.uiState.collectAsStateWithLifecycle()
    val cutoutPx by viewModel.cutoutRectPx.collectAsStateWithLifecycle()
    val scaleX by viewModel.islandScaleX.collectAsStateWithLifecycle()
    val scaleY by viewModel.islandScaleY.collectAsStateWithLifecycle()
    val offsetX by viewModel.islandOffsetXDp.collectAsStateWithLifecycle()
    val offsetY by viewModel.islandOffsetYDp.collectAsStateWithLifecycle()
    val compactNotifs by viewModel.interactor.settings.compactNotifications.collectAsStateWithLifecycle()
    val isMediaPinned by viewModel.interactor.settings.isMediaPinned.collectAsStateWithLifecycle()
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val view = LocalView.current
    val isTouchHapticOn by
        viewModel.interactor.settings.isTouchHapticOn.collectAsStateWithLifecycle()
    // One instance for good: the gesture detectors keep the first they are given.
    val touchTick =
        remember(view) {
            {
                if (isTouchHapticOn) {
                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                }
                Unit
            }
        }

    val cutout =
        cutoutPx?.let {
            with(density) {
                IslandRect(it.left.toDp().value, it.top.toDp().value, it.right.toDp().value, it.bottom.toDp().value)
            }
        }
    // Until the status bar height is known, do not filter on it (landscape and fullscreen are
    // already kept out by the interactor's cutout-mode flag).
    val statusBar = with(density) { statusBarHeightPx.toDp().value }.takeIf { it > 0f } ?: Float.MAX_VALUE
    val hole = topCutoutOrNull(cutout, screenWidth, statusBar)
    val event = chip?.event
    val cardWindow by viewModel.cardWindow.collectAsStateWithLifecycle()
    val isEmpty = mode == IslandMode.HIDDEN || (event == null && mode != IslandMode.ALERT)
    if (hole == null || (isEmpty && cardWindow == null)) {
        LaunchedEffect(Unit) { viewModel.updatePillTouchBounds(null) }
        return
    }

    // Each side is as wide as the wider side's content (Evolution X's island); until that has
    // been measured, a typical width.
    var sideWidth by remember { mutableFloatStateOf(IslandDimens.SIDE_ESTIMATE) }
    val pill = compactPill(hole, scaleX, scaleY, offsetX, offsetY, screenWidth, sideWidth)
    val gap = lensGap(hole, scaleX)
    val lastAlert = remember { mutableStateOf<IslandEvent.Notification?>(null) }
    uiState.notificationAlert?.let { lastAlert.value = it }
    val openKey by viewModel.openKey.collectAsStateWithLifecycle()
    val landingPx by viewModel.landing.collectAsStateWithLifecycle()
    val landing =
        remember(landingPx, density) { landingPx?.scaledBy(1f / density.density) }
            .takeIf { mode == IslandMode.COMPACT }

    val current =
        when (mode) {
            IslandMode.EXPANDED ->
                (openKey?.let { openIsland(uiState.orderedIds, it) })?.let { open ->
                    listOfNotNull(
                        islandPart(uiState.eventFor(open.cardId), IslandRole.CARD),
                        islandPart(uiState.eventFor(open.pillId), IslandRole.PILL),
                        islandPart(uiState.eventFor(open.bubbleId), IslandRole.BUBBLE),
                    )
                } ?: emptyList()
            IslandMode.ALERT ->
                listOfNotNull(
                    IslandPart(event?.islandKey ?: NOTIFICATION_GROUP_ID, IslandRole.ALERT, event),
                    islandPart(chip?.secondEvent, IslandRole.BUBBLE),
                )
            else ->
                listOfNotNull(
                    islandPart(event, IslandRole.PILL),
                    islandPart(chip?.secondEvent, IslandRole.BUBBLE),
                )
        }
    // A card on its way to a window stays a card, whatever becomes of its event meanwhile.
    val parts =
        cardWindow?.let { window ->
            current.filter { it.key != window.key } +
                IslandPart(window.key, IslandRole.CARD, window.event)
        } ?: current
    // Shapes whose event has gone stay until they have shrunk away. Plain memory, not state: it
    // only ever follows [parts], and [forgotten] recomposes when a shape is done.
    val held = remember { LinkedHashMap<String, IslandPart>() }
    var forgotten by remember { mutableIntStateOf(0) }
    val lastWindow = remember { mutableStateOf<String?>(null) }
    val drawn =
        remember(parts, forgotten, cardWindow == null) {
            // Once the window shows, the card that covered it has nothing left to shrink back from.
            if (cardWindow == null) lastWindow.value?.let { held.remove(it) }
            lastWindow.value = cardWindow?.key
            parts.forEach { held[it.key] = it }
            held.values.map { part -> part to parts.none { it.key == part.key } }
                .sortedBy { (part, _) -> part.role }
        }
    val currentKeys by rememberUpdatedState(parts.map { it.key })

    var alertRect by remember(mode) { mutableStateOf<IslandRect?>(null) }
    val bubble = compactBubble(pill, screenWidth)
    val alertBubble = expandedBubble(pill, screenWidth)
    val hasBubble = parts.any { it.role == IslandRole.BUBBLE }
    // Not taken from the shape's own target: that is the pill's as soon as a card closes, while
    // the card's content is still fading out.
    val alertWidth =
        expandedCard(
                pill,
                screenWidth,
                0f,
                alertBubble.takeIf { hasBubble },
                margin = IslandDimens.OPEN_MARGIN,
            )
            .width

    // Outside its shapes the overlay passes touches through; an open card takes the whole
    // window instead, so a tap beside it closes it.
    val touchable =
        when (mode) {
            IslandMode.ALERT -> listOfNotNull(alertRect ?: pill, alertBubble.takeIf { hasBubble })
            else -> listOfNotNull(pill, bubble.takeIf { hasBubble })
        }
    LaunchedEffect(touchable, mode, isEmpty) {
        if (mode == IslandMode.EXPANDED) return@LaunchedEffect
        if (isEmpty) {
            viewModel.updatePillTouchBounds(null)
            return@LaunchedEffect
        }
        with(density) {
            viewModel.updatePillTouchBounds(
                android.graphics.Rect(
                    touchable.minOf { it.left }.dp.roundToPx(),
                    touchable.minOf { it.top }.dp.roundToPx(),
                    touchable.maxOf { it.right }.dp.roundToPx(),
                    touchable.maxOf { it.bottom }.dp.roundToPx(),
                )
            )
        }
    }

    // The window is only as tall as the pill while nothing moves, and never resized during an
    // animation: that would stutter, or cut the shape off.
    var calm by remember { mutableStateOf(false) }
    val isCompact = mode == IslandMode.COMPACT && landing == null && cardWindow == null
    LaunchedEffect(isCompact) {
        if (isCompact) delay(CALM_AFTER_MS)
        calm = isCompact
    }
    val windowModifier =
        if (isCompact && calm) Modifier.fillMaxWidth().height(pill.bottom.dp + 16.dp)
        else Modifier.fillMaxSize()

    val canOpenWindows by viewModel.canOpenWindows.collectAsStateWithLifecycle()

    Box(windowModifier) {
        if (mode == IslandMode.EXPANDED) {
            Box(Modifier.fillMaxSize().collapseOnSwipeUp(orTap = true) { viewModel.collapsePanel() })
        }
        drawn.forEach { (part, gone) ->
            key(part.key) {
                val window = cardWindow?.takeIf { it.key == part.key }
                val windowEvent =
                    remember(part, canOpenWindows, uiState.notificationEvents) {
                        if (part.role != IslandRole.CARD || !canOpenWindows) null
                        else viewModel.windowEvent(part.key, part.event)
                    }
                val pull = rememberCardPull()
                val opensWindow by rememberUpdatedState(windowEvent)
                IslandShape(
                    part = part,
                    gone = gone,
                    pull = pull,
                    opensWindow = windowEvent != null,
                    window =
                        remember(window?.place, window?.isUncovering, density) {
                            window?.let {
                                ShapeWindow(it.place.bounds.scaledBy(1f / density.density),
                                    it.place.corner / density.density, it.isUncovering)
                            }
                        },
                    onGone = {
                        if (part.key !in currentKeys) {
                            held.remove(part.key)
                            forgotten++
                        }
                    },
                    seed = if (part.role == IslandRole.BUBBLE) bubbleSeed(pill) else cameraSeed(pill, hole),
                    target = { contentHeight ->
                        when (part.role) {
                            IslandRole.PILL -> pill
                            IslandRole.BUBBLE ->
                                if (mode == IslandMode.ALERT) alertBubble else bubble ?: bubbleSeed(pill)
                            IslandRole.CARD ->
                                openCard(
                                    pill,
                                    // An unknown status bar height leaves the pill to clear.
                                    if (statusBar == Float.MAX_VALUE) 0f else statusBar,
                                    screenWidth,
                                    maxOf(pill.height, contentHeight),
                                )
                            IslandRole.ALERT ->
                                // Until its content has been measured an alert keeps the pill's
                                // height: a guess, corrected later, would make it jump.
                                if (contentHeight <= 0f)
                                    expandedCard(
                                        pill,
                                        screenWidth,
                                        pill.height,
                                        null,
                                        margin = IslandDimens.OPEN_MARGIN,
                                    )
                                else
                                    expandedCard(
                                        pill,
                                        screenWidth,
                                        contentHeight + AlertBottomPad.value,
                                        alertBubble.takeIf { hasBubble },
                                        margin = IslandDimens.OPEN_MARGIN,
                                    )
                        }
                    },
                    onTarget = { if (part.role == IslandRole.ALERT) alertRect = it },
                    landing = landing.takeIf { part.role == IslandRole.PILL && !gone },
                    tint =
                        when {
                            gone || window != null -> Color.Black
                            part.role == IslandRole.ALERT ->
                                openCardTint(lastAlert.value, viewModel.interactor)
                            part.role != IslandRole.CARD -> Color.Black
                            // Several apps' notifications have no one colour.
                            part.key == NOTIFICATION_GROUP_ID &&
                                uiState.notificationEvents.distinctBy { it.sbn.packageName }.size > 1 ->
                                Color.Black
                            else -> openCardTint(part.event, viewModel.interactor)
                        },
                    modifier =
                        when {
                            gone || window != null -> Modifier
                            part.role == IslandRole.CARD ->
                                Modifier.collapseOnSwipeUp(orTap = false) { viewModel.collapsePanel() }
                                    .pullDown(pull, opens = { opensWindow != null }) {
                                        opensWindow?.let {
                                            touchTick()
                                            viewModel.openWindow(part.key, it)
                                        }
                                    }
                            part.role == IslandRole.PILL && mode == IslandMode.COMPACT ->
                                Modifier.islandGestures(viewModel, touchSlop, touchTick)
                            // The bubble, and the pill above an open card: straight to its card.
                            part.role != IslandRole.ALERT ->
                                Modifier.pointerInput(part.key) {
                                    detectTapGestures {
                                        touchTick()
                                        viewModel.openCard(part.key)
                                    }
                                }
                            else -> Modifier
                        },
                ) { role, rect, onHeight ->
                    when (role) {
                        IslandRole.PILL ->
                            part.event?.let {
                                // A pill still landing is wider and taller: the sides keep to its
                                // ends, and the content to its top.
                                val isLanding = landing != null && !gone
                                val landingWidth = if (isLanding) rect.width else pill.width
                                IslandCompactContent(
                                    event = it,
                                    notificationCount = chip?.notificationCount ?: 0,
                                    wing = ((pill.width - gap) / 2f).dp,
                                    gap = (gap + landingWidth - pill.width).coerceAtLeast(0f).dp,
                                    onSideWidth = { side -> if (part.role == IslandRole.PILL && !gone) sideWidth = side },
                                    modifier =
                                        Modifier.requiredWidth(landingWidth.dp)
                                            .height(
                                                if (!isLanding) pill.height.dp
                                                else minOf(rect.height, pill.height * LANDING_CONTENT_HEIGHT).dp
                                            ),
                                )
                            }
                        IslandRole.BUBBLE ->
                            part.event?.let {
                                IslandBubbleContent(it, Modifier.requiredSize(pill.height.dp))
                            }
                        IslandRole.CARD ->
                            IslandCardColumn(screenWidth - 2 * IslandDimens.OPEN_MARGIN, onHeight) {
                                if (part.key == NOTIFICATION_GROUP_ID) {
                                    NotificationGroupList(
                                        events = uiState.notificationEvents,
                                        interactor = viewModel.interactor,
                                        onCollapse = { viewModel.collapsePanel() },
                                        modifier = Modifier.heightIn(max = NotificationListMaxHeight),
                                    )
                                } else {
                                    part.event?.let {
                                        IslandEventCard(
                                            event = it,
                                            interactor = viewModel.interactor,
                                            mediaDismissable = !isMediaPinned,
                                        )
                                    }
                                }
                            }
                        IslandRole.ALERT ->
                            IslandCardColumn(alertWidth, onHeight) {
                                // The camera's row: tap or swipe here like on the pill.
                                Spacer(
                                    Modifier.fillMaxWidth()
                                        .height(pill.height.dp)
                                        .islandGestures(viewModel, touchSlop, touchTick)
                                )
                                lastAlert.value?.let { alert ->
                                    NotificationAlertCard(
                                        notification = alert,
                                        interactor = viewModel.interactor,
                                        onDismiss = { viewModel.interactor.dismissNotificationAlert() },
                                        initiallyCompact = compactNotifs,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                    }
                }
            }
        }
    }
}

/** The window a card is turning into, dp. */
private data class ShapeWindow(val bounds: IslandRect, val corner: Float, val isUncovering: Boolean)

/** What one of the island's black shapes is; drawn in this order, the last on top. */
private enum class IslandRole { CARD, ALERT, PILL, BUBBLE }

private data class IslandPart(val key: String, val role: IslandRole, val event: IslandEvent?)

private fun islandPart(event: IslandEvent?, role: IslandRole): IslandPart? =
    event?.let { IslandPart(it.islandKey, role, it) }

/**
 * One event's black shape. It keeps its identity while its role changes, so the pill itself
 * drops down to become the card, and the card shrinks back up into the pill or the bubble. It
 * grows out of [seed] when its event comes and back into it when that is [gone].
 */
@Composable
private fun IslandShape(
    part: IslandPart,
    gone: Boolean,
    onGone: () -> Unit,
    seed: IslandRect,
    target: (contentHeight: Float) -> IslandRect,
    onTarget: (IslandRect) -> Unit,
    landing: IslandLanding?,
    pull: CardPull,
    opensWindow: Boolean,
    window: ShapeWindow?,
    tint: Color,
    modifier: Modifier,
    content: @Composable (IslandRole, IslandRect, onHeight: (Float) -> Unit) -> Unit,
) {
    // Measured afresh for every role: an alert must not start from the last card's height.
    var contentHeight by remember(part.role) { mutableFloatStateOf(0f) }
    val goal = target(contentHeight)
    val aim = window?.bounds ?: if (gone) seed else goal
    val currentAim by rememberUpdatedState(aim to if (window != null) WindowSpring else ShapeSpring)
    val spring = remember { Animatable(seed, IslandRectConverter, ShapeThreshold) }
    LaunchedEffect(Unit) {
        // Started over each other rather than after a cancel, so a new aim keeps the speed.
        snapshotFlow { currentAim }.collect { (to, by) -> launch { spring.animateTo(to, by) } }
    }
    val finished by rememberUpdatedState(onGone)
    LaunchedEffect(gone) {
        if (gone) {
            delay(GONE_AFTER_MS)
            finished()
        }
    }
    LaunchedEffect(goal) { onTarget(goal) }

    // An app closing into the pill: its path replaces the spring, which goes to the pill.
    val seconds = landing?.let { rememberLandingSeconds(it) } ?: 0f
    val rect = landing?.rectAt(goal, seconds)
            ?: pulledCard(spring.value, pull.distance, opens = opensWindow || window != null)
    val cover by
        animateFloatAsState(
            if (window?.isUncovering == true) 0f else 1f,
            tween(AxDynamicBarChipViewModel.UNCOVER_MS),
            label = "island_cover",
        )
    val shapeAlpha = landing?.pillAlphaAt(seconds) ?: cover
    val cardCorner by animateFloatAsState(window?.corner ?: CARD_CORNER, label = "island_corner")
    val corner =
        if (landing != null) cornerOf(rect.width, rect.height)
        else min(min(rect.width, rect.height) / 2f, cardCorner)
    val surface by animateColorAsState(tint, tween(TINT_MS), label = "island_tint")
    val motion =
        rememberAuroraMotion(
            lit = tint != Color.Black,
            moves = part.role == IslandRole.CARD,
            breathes = isLive(part.event),
        )
    val contentAlpha by animateFloatAsState(if (gone || window != null) 0f else 1f, tween(CONTENT_FADE_MS), label = "island_gone")

    Box(
        modifier =
            Modifier.offset(rect.left.dp, rect.top.dp)
                .size(rect.width.coerceAtLeast(0f).dp, rect.height.coerceAtLeast(0f).dp)
                .graphicsLayer { alpha = shapeAlpha }
                .clip(RoundedCornerShape(corner.coerceAtLeast(0f).dp))
                .aurora(surface, motion)
                .then(modifier),
    ) {
        Crossfade(
            targetState = part.role,
            animationSpec = tween(CONTENT_FADE_MS),
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = contentAlpha },
            label = "island_content",
        ) { role ->
            // The content keeps its final width and stays centred; the shape grows around it.
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                content(role, rect) { if (role == part.role) contentHeight = it }
            }
        }
        val grip by
            animateFloatAsState(
                if (opensWindow && !gone && window == null) 1f else 0f,
                tween(CONTENT_FADE_MS),
                label = "island_grip",
            )
        if (grip > 0f) {
            Box(
                Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = 5.dp)
                    .size(38.dp, 4.dp)
                    .graphicsLayer { alpha = grip }
                    .background(GripColor, CircleShape)
            )
        }
    }
}

/** Whether something is being recorded right now; its card breathes with the live dot. */
private fun isLive(event: IslandEvent?): Boolean =
    when (event) {
        is IslandEvent.AudioRecording -> event.state == RecordingState.RECORDING
        is IslandEvent.AospChip ->
            event.active.key == "ScreenRecord" &&
                event.active.content is OngoingActivityChipModel.Content.Timer
        else -> false
    }

/** A card's content, [width] dp wide whatever the shape around it, reporting its height in dp. */
@Composable
private fun IslandCardColumn(
    width: Float,
    onHeight: (Float) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val entrance = remember { CardEntrance() }
    CompositionLocalProvider(
        LocalFlatIslandCard provides true,
        LocalCardEntrance provides entrance,
    ) {
        Column(
            Modifier.requiredWidth(width.dp)
                .wrapContentHeight(align = Alignment.Top, unbounded = true)
                .onSizeChanged { onHeight(with(density) { it.height.toDp().value }) },
            content = content,
        )
    }
}

/** The landing's own time, frame by frame; the frame clock and Launcher's are the same one. */
@Composable
private fun rememberLandingSeconds(landing: IslandLanding): Float {
    var nowMs by remember(landing) { mutableLongStateOf(SystemClock.uptimeMillis()) }
    LaunchedEffect(landing) {
        while (true) withFrameNanos { nowMs = it / 1_000_000L }
    }
    return landing.secondsAt(nowMs)
}

/** How far a card is pulled down, dp. */
private class CardPull(private val scope: CoroutineScope) {
    private val value = Animatable(0f)
    val distance: Float
        get() = value.value

    fun follow(to: Float) {
        scope.launch { value.snapTo(to) }
    }

    fun release() {
        scope.launch { value.animateTo(0f, spring(dampingRatio = 0.76f, stiffness = 340f)) }
    }
}

@Composable
private fun rememberCardPull(): CardPull {
    val scope = rememberCoroutineScope()
    return remember { CardPull(scope) }
}

/**
 * Pulls the card down with the finger. Past the point where it [opens], [onOpen] is called and the
 * finger no longer matters. A drag some child wants (the timeline, the torch's level) is left to
 * it, and of a list only what is beyond its top end.
 */
@Composable
private fun Modifier.pullDown(pull: CardPull, opens: () -> Boolean, onOpen: () -> Unit): Modifier {
    val density = LocalDensity.current.density
    val open by rememberUpdatedState(onOpen)
    val canOpen by rememberUpdatedState(opens)
    /** Whether the card is done with this finger. */
    fun pullTo(distance: Float): Boolean {
        pull.follow(distance)
        if (!opensWindow(distance, canOpen())) return false
        open()
        // The shape goes on from where the finger has it.
        pull.release()
        return true
    }
    val list =
        remember(pull) {
            object : NestedScrollConnection {
                var distance = 0f

                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (distance <= 0f || available.y >= 0f) return Offset.Zero
                    val back = maxOf(available.y / density, -distance)
                    distance += back
                    pull.follow(distance)
                    return Offset(0f, back * density)
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                    if (distance.isFinite()) {
                        distance += available.y / density
                        // Not again before the finger is up.
                        if (pullTo(distance)) distance = Float.NEGATIVE_INFINITY
                    }
                    return Offset(0f, available.y)
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    val wasPulled = distance > 0f
                    distance = 0f
                    if (!wasPulled) return Velocity.Zero
                    pull.release()
                    return available
                }
            }
        }
    return nestedScroll(list).pointerInput(pull) {
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var isPulling = false
            while (true) {
                val change =
                    awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed || (!isPulling && change.isConsumed)) break
                val dx = change.position.x - down.position.x
                val dy = change.position.y - down.position.y
                if (!isPulling) {
                    if (abs(dx) > slop && abs(dx) >= abs(dy)) break
                    if (dy < -slop) break
                    if (dy <= slop) continue
                    isPulling = true
                }
                change.consume()
                if (pullTo((dy - slop) / density)) return@awaitEachGesture
            }
            if (isPulling) pull.release()
        }
    }
}

/**
 * Closes the card on a swipe up, and with [orTap] on a tap too (beside the card). A drag some
 * child took (a list scrolling, the timeline, a card swiped aside) is not a swipe up.
 */
private fun Modifier.collapseOnSwipeUp(orTap: Boolean, onCollapse: () -> Unit): Modifier =
    pointerInput(orTap) {
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            var taken = false
            while (true) {
                val change =
                    awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id }
                        ?: break
                if (change.pressed) {
                    if (change.isConsumed) taken = true
                    continue
                }
                val dx = change.position.x - down.position.x
                val dy = change.position.y - down.position.y
                val isSwipeUp = !taken && dy < -slop * 3 && abs(dy) > abs(dx)
                val isTap = orTap && !change.isConsumed && dx * dx + dy * dy <= slop * slop
                if (isSwipeUp || isTap) onCollapse()
                break
            }
        }
    }
