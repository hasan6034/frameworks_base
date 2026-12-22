/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.ui.compose

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.model.islandKey
import com.android.systemui.axdynamicbar.shared.IslandDimens
import com.android.systemui.axdynamicbar.shared.LocalFlatIslandCard
import com.android.systemui.axdynamicbar.shared.IslandLanding
import com.android.systemui.axdynamicbar.shared.IslandMode
import com.android.systemui.axdynamicbar.shared.IslandRect
import com.android.systemui.axdynamicbar.shared.NOTIFICATION_GROUP_ID
import com.android.systemui.axdynamicbar.shared.chipProgressFor
import com.android.systemui.axdynamicbar.shared.compactBubble
import com.android.systemui.axdynamicbar.shared.compactPill
import com.android.systemui.axdynamicbar.shared.cornerOf
import com.android.systemui.axdynamicbar.shared.lensGap
import com.android.systemui.axdynamicbar.shared.pillAlphaAt
import com.android.systemui.axdynamicbar.shared.rectAt
import com.android.systemui.axdynamicbar.shared.scaledBy
import com.android.systemui.axdynamicbar.shared.expandedBubble
import com.android.systemui.axdynamicbar.shared.expandedCard
import com.android.systemui.axdynamicbar.shared.openBubble
import com.android.systemui.axdynamicbar.shared.openCard
import com.android.systemui.axdynamicbar.shared.topCutoutOrNull
import com.android.systemui.axdynamicbar.ui.AxDynamicBarChipViewModel
import kotlin.math.abs
import kotlin.math.roundToInt

private val CardCorner = 28.dp
/** Below a grown alert's content, inside the black. */
private val AlertBottomPad = 12.dp
private val NotificationListMaxHeight = 480.dp

/** At most this much of the pill's height for the content of a pill that is still landing. */
private const val LANDING_CONTENT_HEIGHT = 1.6f

private const val TINT_MS = 250

/** Near black behind the title, the full [tint] at the bottom edge; all black for black. */
private fun surfaceBrush(tint: Color): Brush =
    Brush.verticalGradient(
        0f to lerp(Color.Black, tint, 0.12f),
        0.4f to lerp(Color.Black, tint, 0.25f),
        0.75f to lerp(Color.Black, tint, 0.75f),
        1f to tint,
    )

private fun <T> islandSpring() = spring<T>(dampingRatio = 0.8f, stiffness = 380f)

/**
 * The iPhone-style island: one black surface that is the compact pill around the camera, grows
 * into an alert for an incoming notification, and opens into a card; plus a separate black
 * circle beside it for the second event. Everything is placed from [compactPill] and friends,
 * so the pill is always centred on the camera.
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
    if (hole == null || mode == IslandMode.HIDDEN || (event == null && mode != IslandMode.ALERT)) {
        LaunchedEffect(Unit) { viewModel.updatePillTouchBounds(null) }
        return
    }

    // Each side is as wide as the wider side's content (Evolution X's island); until that has
    // been measured, a typical width.
    var sideWidth by remember { mutableFloatStateOf(IslandDimens.SIDE_ESTIMATE) }
    val pill = compactPill(hole, scaleX, scaleY, offsetX, offsetY, screenWidth, sideWidth)
    val gap = lensGap(hole, scaleX)
    val second = chip?.secondEvent
    val lastAlert = remember { mutableStateOf<IslandEvent.Notification?>(null) }
    uiState.notificationAlert?.let { lastAlert.value = it }
    // Measured afresh for every mode: an alert must not start from the last card's height.
    var contentHeight by remember(mode) { mutableFloatStateOf(0f) }

    // The open card hangs below the status bar; an unknown height leaves the pill to clear.
    val openBelow = if (statusBar == Float.MAX_VALUE) 0f else statusBar
    val bubble: IslandRect? =
        when {
            second == null -> null
            mode == IslandMode.COMPACT -> compactBubble(pill, screenWidth)
            mode == IslandMode.EXPANDED -> openBubble(pill, openBelow, screenWidth)
            else -> expandedBubble(pill, screenWidth)
        }
    val card: IslandRect =
        if (mode == IslandMode.EXPANDED)
            openCard(pill, openBelow, screenWidth, maxOf(pill.height, contentHeight), bubble)
        else expandedCard(pill, screenWidth, maxOf(pill.height, contentHeight) + AlertBottomPad.value, bubble)
    val target: IslandRect =
        when {
            mode == IslandMode.COMPACT -> pill
            // Until the card's content has been measured, keep the pill's height: growing to a
            // guess and then correcting is what made the card jump.
            contentHeight <= 0f -> card.copy(bottom = card.top + pill.height)
            else -> card
        }

    val springLeft by animateDpAsState(target.left.dp, islandSpring(), label = "island_left")
    val springTop by animateDpAsState(target.top.dp, islandSpring(), label = "island_top")
    val springWidth by animateDpAsState(target.width.dp, islandSpring(), label = "island_width")
    val springHeight by animateDpAsState(target.height.dp, islandSpring(), label = "island_height")
    val springCorner by animateDpAsState(
        if (mode == IslandMode.COMPACT) (pill.height / 2f).dp else CardCorner,
        islandSpring(),
        label = "island_corner",
    )
    // An app closing into the pill: its path replaces the springs, which rest at the pill.
    val landingPx by viewModel.landing.collectAsStateWithLifecycle()
    val landing =
        remember(landingPx, density) { landingPx?.scaledBy(1f / density.density) }
            .takeIf { mode == IslandMode.COMPACT }
    val landingSeconds = landing?.let { rememberLandingSeconds(it) } ?: 0f
    val landingRect = landing?.rectAt(pill, landingSeconds)
    val left = landingRect?.left?.dp ?: springLeft
    val top = landingRect?.top?.dp ?: springTop
    val width = landingRect?.width?.dp ?: springWidth
    val height = landingRect?.height?.dp ?: springHeight
    val corner = landingRect?.let { cornerOf(it.width, it.height).dp } ?: springCorner
    val surfaceAlpha = landing?.pillAlphaAt(landingSeconds) ?: 1f
    // The bubble rides the surface's top right corner, so it moves with the pill or the card
    // instead of flying to its own spot.
    val bubbleLeft = left + width + IslandDimens.GAP.dp
    val bubbleTop = if (landing != null) pill.top.dp else springTop
    // Black, except under an open music card, whose lower half takes the album's colour.
    val tint by
        animateColorAsState(
            if (mode == IslandMode.EXPANDED) openCardTint(event, viewModel.interactor) else Color.Black,
            tween(TINT_MS),
            label = "island_tint",
        )

    // Outside the pill (and bubble) the overlay passes touches through; the open card takes the
    // whole window instead, so a tap beside it closes it.
    LaunchedEffect(target, bubble, mode) {
        if (mode == IslandMode.EXPANDED) return@LaunchedEffect
        val l = minOf(target.left, bubble?.left ?: target.left)
        val r = maxOf(target.right, bubble?.right ?: target.right)
        val b = maxOf(target.bottom, bubble?.bottom ?: target.bottom)
        with(density) {
            viewModel.updatePillTouchBounds(
                android.graphics.Rect(
                    l.dp.roundToPx(),
                    target.top.dp.roundToPx(),
                    r.dp.roundToPx(),
                    b.dp.roundToPx(),
                )
            )
        }
    }

    val windowModifier =
        if (mode == IslandMode.EXPANDED) Modifier.fillMaxSize()
        // One size for the whole landing: resizing the window every frame would stutter.
        else if (landing != null)
            Modifier.fillMaxWidth().height(landing.rectAt(pill, 0f).bottom.dp + 16.dp)
        else Modifier.fillMaxWidth().height(maxOf(top + height, (pill.bottom).dp) + 16.dp)

    Box(windowModifier) {
        if (mode == IslandMode.EXPANDED) {
            Box(Modifier.fillMaxSize().collapseOnSwipeUp(orTap = true) { viewModel.collapsePanel() }) {
                // The pill's empty place still switches events with a sideways swipe.
                Box(
                    Modifier.offset(pill.left.dp, pill.top.dp)
                        .size(pill.width.dp, pill.height.dp)
                        .islandGestures(viewModel, touchSlop)
                )
            }
        }

        Box(
            modifier =
                Modifier.offset(left, top)
                    .size(width, height)
                    .graphicsLayer { alpha = surfaceAlpha }
                    .clip(RoundedCornerShape(corner))
                    .background(remember(tint) { surfaceBrush(tint) })
                    .then(
                        when (mode) {
                            IslandMode.COMPACT -> Modifier.islandGestures(viewModel, touchSlop)
                            IslandMode.EXPANDED ->
                                Modifier.collapseOnSwipeUp(orTap = false) { viewModel.collapsePanel() }
                            else -> Modifier
                        }
                    ),
            // The content keeps its final width and stays centred; the surface grows around it.
            contentAlignment = Alignment.TopCenter,
        ) {
            when (mode) {
                IslandMode.COMPACT ->
                    event?.let {
                        IslandCompactContent(
                            event = it,
                            notificationCount = chip?.notificationCount ?: 0,
                            wing = ((pill.width - gap) / 2f).dp,
                            // A pill still landing is wider and taller: the sides keep to its
                            // ends, and the content to its top.
                            gap = gap.dp + (landingRect?.let { r -> (r.width - pill.width).dp } ?: 0.dp),
                            onSideWidth = { sideWidth = it },
                            // The music pill has no progress line, as on HyperOS.
                            progress = if (it is IslandEvent.Media) null else chipProgressFor(it),
                            modifier =
                                Modifier.requiredWidth(landingRect?.width?.dp ?: pill.width.dp)
                                    .height(minOf(height, pill.height.dp * LANDING_CONTENT_HEIGHT)
                                        .takeIf { landing != null } ?: pill.height.dp),
                        )
                    }
                IslandMode.ALERT, IslandMode.EXPANDED ->
                    CompositionLocalProvider(LocalFlatIslandCard provides true) {
                    Column(
                        Modifier.requiredWidth(card.width.dp)
                            .wrapContentHeight(align = Alignment.Top, unbounded = true)
                            .onSizeChanged { contentHeight = with(density) { it.height.toDp().value } }
                    ) {
                        if (mode == IslandMode.ALERT) {
                            // The camera's row: tap or swipe here like on the pill.
                            Spacer(
                                Modifier.fillMaxWidth()
                                    .height(pill.height.dp)
                                    .islandGestures(viewModel, touchSlop)
                            )
                            lastAlert.value?.let { alert ->
                                NotificationAlertCard(
                                    notification = alert,
                                    interactor = viewModel.interactor,
                                    onDismiss = { viewModel.interactor.dismissNotificationAlert() },
                                    initiallyCompact = compactNotifs,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                                )
                            }
                        } else if (event != null) {
                            Crossfade(targetState = event.islandKey, label = "island_card") { key ->
                                if (key == NOTIFICATION_GROUP_ID) {
                                    NotificationGroupList(
                                        events = uiState.notificationEvents,
                                        interactor = viewModel.interactor,
                                        onCollapse = { viewModel.collapsePanel() },
                                        modifier = Modifier.heightIn(max = NotificationListMaxHeight),
                                    )
                                } else {
                                    val shown = uiState.eventFor(key) ?: event
                                    IslandEventCard(
                                        event = shown,
                                        interactor = viewModel.interactor,
                                        mediaDismissable = !isMediaPinned,
                                        hapticsViewModelFactory =
                                            viewModel.interactor.sliderHapticsViewModelFactory,
                                    )
                                }
                            }
                        }
                    }
                    }
                IslandMode.HIDDEN -> Unit
            }
        }

        AnimatedVisibility(
            visible =
                bubble != null &&
                    second != null &&
                    (landing == null || landingSeconds >= IslandLanding.BUBBLE_SECONDS),
            enter = fadeIn() + scaleIn(initialScale = 0.4f),
            exit = fadeOut() + scaleOut(targetScale = 0.4f),
            modifier = Modifier.offset(bubbleLeft, bubbleTop),
        ) {
            val size = (bubble?.height ?: pill.height).dp
            Box(
                Modifier.size(size)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        viewModel.swap()
                    }
            ) {
                second?.let { IslandBubbleContent(it, Modifier.fillMaxSize()) }
            }
        }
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
