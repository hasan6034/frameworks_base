/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.shared

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * The lock screen's bar, after One UI's Now Bar: a pile of cards, one per ongoing thing. The
 * front one is read, the edge of the next peeks out below it, and a vertical swipe brings that
 * one forward. Everything here is in dp.
 */

/** How far the card behind sticks out below the front one. */
const val NOW_BAR_PEEK = 6f

private const val SHRINK = 0.08f
/** How far a swiped card rises on its way behind the pile. */
private const val LIFT = 46f
/** How far forward the next card comes while the front one is still being dragged. */
private const val DRAG_DEPTH = 0.4f

private const val SMALL_HEIGHT = 48f
private const val WIDE_HEIGHT = 64f
private const val SMALL_SHARE = 0.58f
private const val SMALL_MAX = 280f
private const val WIDE_MARGIN = 12f
private const val WIDE_MAX = 460f

private const val SWIPE_DISTANCE = 24f
private const val FLING_SPEED = 400f

/** Where a card lies in the pile, relative to the front. */
data class NowBarPose(
    val offsetY: Float,
    val scale: Float,
    val alpha: Float,
    /** The card's text and buttons; a card behind is only an edge. */
    val contentAlpha: Float,
)

data class NowBarSize(val width: Float, val height: Float)

/**
 * The card to show in front of [keys], given the ones there [before] and the [current] front.
 *
 * A pile that has just come up starts with [first], what the pill showed before the screen
 * locked. From then on a new card shows itself, and the front otherwise stays until it is gone;
 * then the [earlier] front comes back, or the card that was behind it moves up.
 */
fun nowBarFront(
    keys: List<String>,
    before: List<String>,
    current: String?,
    earlier: String?,
    first: String?,
): String? {
    if (keys.isEmpty()) return null
    if (before.isEmpty() || current == null) return first?.takeIf { it in keys } ?: keys[0]
    return keys.firstOrNull { it !in before }
        ?: current.takeIf { it in keys }
        ?: earlier?.takeIf { it in keys }
        ?: keys[before.indexOf(current).coerceIn(0, keys.size - 1)]
}

/** The card a swipe brings forward, or null if there is no other. */
fun nowBarNext(keys: List<String>, front: String?, forward: Boolean): String? {
    val index = keys.indexOf(front)
    if (index < 0 || keys.size < 2) return null
    return keys[(index + (if (forward) 1 else keys.size - 1)) % keys.size]
}

/** The card whose edge shows below [front]. */
fun nowBarBehind(keys: List<String>, front: String?): String? = nowBarNext(keys, front, true)

/** A card at [depth] in the pile: 0 in front, 1 behind it, 2 out of sight. */
fun nowBarPose(depth: Float): NowBarPose {
    val near = depth.coerceIn(0f, 1f)
    return NowBarPose(
        offsetY = NOW_BAR_PEEK * near,
        scale = 1f - SHRINK * near,
        alpha = (2f - depth).coerceIn(0f, 1f),
        contentAlpha = 1f - near,
    )
}

/** How far a drag of [drag] dp has already turned the pile. */
fun nowBarDragDepth(drag: Float): Float = (abs(drag) / LIFT).coerceAtMost(1f) * DRAG_DEPTH

/**
 * The swiped card on its way behind the pile, at [turn] of the move that began at [start], where
 * the finger let go of it at [drag]. It goes over the top or the bottom by [direction], and ends
 * as the card behind, or hidden if another card [peeks] there instead.
 */
fun nowBarLeavingPose(
    turn: Float,
    start: Float,
    drag: Float,
    direction: Int,
    peeks: Boolean,
): NowBarPose {
    val end = nowBarPose(1f)
    if (turn >= 1f) return if (peeks) end else end.copy(alpha = 0f)
    fun arc(at: Float) = direction * LIFT * sin(PI.toFloat() * at) + NOW_BAR_PEEK * at
    val offset = arc(turn) + (drag - arc(start)) * (1f - turn) / (1f - start)
    val alpha = 1f - 0.5f * sin(PI.toFloat() * turn)
    return NowBarPose(
        offsetY = offset,
        scale = 1f - SHRINK * turn,
        alpha = if (peeks) alpha else alpha * (1f - turn),
        contentAlpha = (1f - 2f * turn).coerceAtLeast(0f),
    )
}

/** What a vertical drag of [drag] dp ending at [velocity] dp/s does: -1 up, 1 down, 0 nothing. */
fun nowBarSwipe(drag: Float, velocity: Float): Int {
    val way = if (abs(velocity) >= FLING_SPEED) velocity else if (abs(drag) >= SWIPE_DISTANCE) drag else 0f
    return when {
        way == 0f || way * drag < 0f -> 0
        way < 0f -> -1
        else -> 1
    }
}

/**
 * The bar's size on a screen [screenWidth] wide: [wide] 0 is the small bar, which leaves
 * [sideInset] free on both sides for the shortcuts, 1 the wide one, which covers them.
 */
fun nowBarSize(wide: Float, screenWidth: Float, sideInset: Float): NowBarSize {
    val small = minOf(screenWidth * SMALL_SHARE, screenWidth - 2 * sideInset, SMALL_MAX)
        .coerceAtLeast(SMALL_HEIGHT)
    val large = minOf(screenWidth - 2 * WIDE_MARGIN, WIDE_MAX).coerceAtLeast(small)
    return NowBarSize(
        width = small + (large - small) * wide,
        height = SMALL_HEIGHT + (WIDE_HEIGHT - SMALL_HEIGHT) * wide,
    )
}

/** What one of Clock's notification buttons does. */
enum class ClockButton {
    PAUSE,
    RESUME,
    RESET,
    LAP,
    ADD_MINUTE,
}

/**
 * Clock's button number [index] of [count], told by its place: its name is in the user's
 * language. A single button is the one that resets every timer at once.
 */
fun clockButton(index: Int, count: Int, paused: Boolean, isTimer: Boolean): ClockButton =
    when {
        count == 1 -> ClockButton.RESET
        index == 0 -> if (paused) ClockButton.RESUME else ClockButton.PAUSE
        paused -> ClockButton.RESET
        isTimer -> ClockButton.ADD_MINUTE
        else -> ClockButton.LAP
    }
