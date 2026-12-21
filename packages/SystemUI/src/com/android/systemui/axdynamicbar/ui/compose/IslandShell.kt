/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.ui.compose

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.android.systemui.axdynamicbar.shared.IslandMode
import com.android.systemui.axdynamicbar.shared.IslandRect
import com.android.systemui.axdynamicbar.shared.NOTIFICATION_GROUP_ID
import com.android.systemui.axdynamicbar.shared.chipProgressFor
import com.android.systemui.axdynamicbar.shared.compactBubble
import com.android.systemui.axdynamicbar.shared.compactPill
import com.android.systemui.axdynamicbar.shared.lensGap
import com.android.systemui.axdynamicbar.shared.expandedBubble
import com.android.systemui.axdynamicbar.shared.expandedCard
import com.android.systemui.axdynamicbar.shared.topCutoutOrNull
import com.android.systemui.axdynamicbar.ui.AxDynamicBarChipViewModel
import kotlin.math.abs
import kotlin.math.roundToInt

private val CardCorner = 32.dp
/** Below the card's content, inside the black. */
private val CardBottomPad = 12.dp
private val NotificationListMaxHeight = 480.dp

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

    val bubble: IslandRect? =
        if (second == null) null
        else if (mode == IslandMode.COMPACT) compactBubble(pill, screenWidth)
        else expandedBubble(pill, screenWidth)
    val card: IslandRect =
        expandedCard(pill, screenWidth, maxOf(pill.height, contentHeight) + CardBottomPad.value, bubble)
    val target: IslandRect =
        when {
            mode == IslandMode.COMPACT -> pill
            // Until the card's content has been measured, keep the pill's height: growing to a
            // guess and then correcting is what made the card jump.
            contentHeight <= 0f -> card.copy(bottom = card.top + pill.height)
            else -> card
        }

    val left by animateDpAsState(target.left.dp, islandSpring(), label = "island_left")
    val top by animateDpAsState(target.top.dp, islandSpring(), label = "island_top")
    val width by animateDpAsState(target.width.dp, islandSpring(), label = "island_width")
    val height by animateDpAsState(target.height.dp, islandSpring(), label = "island_height")
    val corner by animateDpAsState(
        if (mode == IslandMode.COMPACT) (pill.height / 2f).dp else CardCorner,
        islandSpring(),
        label = "island_corner",
    )
    // The bubble rides the surface's right edge, so it moves with the pill or the card instead
    // of flying to its own spot.
    val bubbleLeft = left + width + IslandDimens.GAP.dp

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
        else Modifier.fillMaxWidth().height(maxOf(top + height, (pill.bottom).dp) + 16.dp)

    Box(windowModifier) {
        if (mode == IslandMode.EXPANDED) {
            Box(Modifier.fillMaxSize().collapseOnTapOrSwipeUp { viewModel.collapsePanel() })
        }

        Box(
            modifier =
                Modifier.offset(left, top)
                    .size(width, height)
                    .clip(RoundedCornerShape(corner))
                    .background(Color.Black)
                    .then(
                        if (mode == IslandMode.COMPACT) Modifier.islandGestures(viewModel, touchSlop)
                        else Modifier
                    ),
            // The content keeps its final width and stays centred; the black grows around it.
            contentAlignment = Alignment.TopCenter,
        ) {
            when (mode) {
                IslandMode.COMPACT ->
                    event?.let {
                        IslandCompactContent(
                            event = it,
                            notificationCount = chip?.notificationCount ?: 0,
                            wing = ((pill.width - gap) / 2f).dp,
                            gap = gap.dp,
                            onSideWidth = { sideWidth = it },
                            progress = chipProgressFor(it),
                            modifier = Modifier.width(pill.width.dp).height(pill.height.dp),
                        )
                    }
                IslandMode.ALERT, IslandMode.EXPANDED ->
                    CompositionLocalProvider(LocalFlatIslandCard provides true) {
                    Column(
                        Modifier.requiredWidth(card.width.dp)
                            .wrapContentHeight(align = Alignment.Top, unbounded = true)
                            .onSizeChanged { contentHeight = with(density) { it.height.toDp().value } }
                    ) {
                        // The camera's row: tap or swipe here like on the pill.
                        Spacer(
                            Modifier.fillMaxWidth()
                                .height(pill.height.dp)
                                .islandGestures(viewModel, touchSlop)
                        )
                        if (mode == IslandMode.ALERT) {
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
            visible = bubble != null && second != null,
            enter = fadeIn() + scaleIn(initialScale = 0.4f),
            exit = fadeOut() + scaleOut(targetScale = 0.4f),
            modifier = Modifier.offset(bubbleLeft, (bubble?.top ?: pill.top).dp),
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

/** Tap, or a swipe up, anywhere it is attached; used beside the open card. */
private fun Modifier.collapseOnTapOrSwipeUp(onCollapse: () -> Unit): Modifier =
    pointerInput(Unit) {
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(pass = PointerEventPass.Final)
            val downPos = down.position
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                val change = event.changes.firstOrNull() ?: break
                if (!change.pressed) {
                    val dx = change.position.x - downPos.x
                    val dy = change.position.y - downPos.y
                    val isSwipeUp = dy < -slop * 3 && abs(dy) > abs(dx)
                    val isTap = dx * dx + dy * dy <= slop * slop
                    if (isSwipeUp || isTap) onCollapse()
                    break
                }
            }
        }
    }
