/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.shared

import kotlin.math.max
import kotlin.math.min

/**
 * Where the iPhone-style island draws, in dp, worked out from the camera cutout alone.
 *
 * The pill is symmetric about the camera: both wings always have the same width, so the pill
 * stays centred on the hole whatever it shows (A16 sized the two sides from their content and
 * slid the pill to keep the gap on the hole, which left it off-centre). Pure arithmetic, no
 * Android types, so the host tests can check it.
 */
data class IslandRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float
        get() = right - left

    val height: Float
        get() = bottom - top

    val centerX: Float
        get() = (left + right) / 2f
}

fun IslandRect.scaledBy(factor: Float): IslandRect =
    IslandRect(left * factor, top * factor, right * factor, bottom * factor)

/** Sizes in dp. The compact pill follows Evolution X's island (crDroid's AxDynamicBar). */
object IslandDimens {
    /** Black either side of the lens. */
    const val LENS_PAD = 10f
    /** The camera's part of the pill is never narrower than this. */
    const val MIN_GAP = 34f
    /** Pill height: the hole plus this, within [MIN_HEIGHT]..[MAX_HEIGHT]. */
    const val HEIGHT_PAD = 9f
    const val MIN_HEIGHT = 30f
    const val MAX_HEIGHT = 40f
    /** Each side is as wide as its content, within these; both sides take the wider one. */
    const val SIDE_MIN = 6f
    const val SIDE_MAX = 60f
    /** A side's width before its content has been measured. */
    const val SIDE_ESTIMATE = 31f
    /** Between the pill and the side bubble, and between the card and the bubble. */
    const val GAP = 6f
    /** Nearest the island comes to a screen edge. */
    const val MARGIN = 8f
    /** The open card's distance from either screen edge, and from the pill above it. */
    const val OPEN_MARGIN = 26f
    const val OPEN_GAP = 10f
}

/** The cutout the island hugs, or null when there is none at the top (no hole, or landscape). */
fun topCutoutOrNull(cutout: IslandRect?, screenWidth: Float, statusBarHeight: Float): IslandRect? {
    if (cutout == null || cutout.width <= 0f || cutout.height <= 0f) return null
    if (cutout.top >= statusBarHeight) return null
    if (cutout.right <= 0f || cutout.left >= screenWidth) return null
    return cutout
}

/**
 * The compact pill: the camera, scaled about its centre and moved by the user's fine-tuning,
 * with [IslandDimens.LENS_PAD] of black either side of it and a side of [wing] (the wider of
 * the two sides' contents) on each side, so it stays centred on the hole. It is centred on the
 * hole vertically too, never above the screen, and slid back on screen whole if the offset
 * pushed it off sideways.
 */
fun compactPill(
    cutout: IslandRect,
    scaleX: Float,
    scaleY: Float,
    offsetX: Float,
    offsetY: Float,
    screenWidth: Float,
    wing: Float,
): IslandRect {
    val holeWidth = cutout.width * scaleX
    val holeHeight = cutout.height * scaleY
    val centerX = cutout.centerX + offsetX
    val centerY = (cutout.top + cutout.bottom) / 2f + offsetY
    val gap = max(holeWidth + 2 * IslandDimens.LENS_PAD, IslandDimens.MIN_GAP)
    val side = wing.coerceIn(IslandDimens.SIDE_MIN, IslandDimens.SIDE_MAX)
    val height = (holeHeight + IslandDimens.HEIGHT_PAD).coerceIn(IslandDimens.MIN_HEIGHT, IslandDimens.MAX_HEIGHT)
    val top = max(centerY - height / 2f, 0f)
    val halfWidth = gap / 2f + side
    var left = centerX - halfWidth
    var right = centerX + halfWidth
    if (left < 0f) {
        right -= left
        left = 0f
    }
    if (right > screenWidth) {
        left -= right - screenWidth
        right = screenWidth
    }
    return IslandRect(left, top, right, top + height)
}

/** Width of the camera's part of [compactPill], for laying the two sides out around it. */
fun lensGap(cutout: IslandRect, scaleX: Float): Float =
    max(cutout.width * scaleX + 2 * IslandDimens.LENS_PAD, IslandDimens.MIN_GAP)

/** The second event's circle beside the compact pill, or null when it would not fit on screen. */
fun compactBubble(
    pill: IslandRect,
    screenWidth: Float,
    gap: Float = IslandDimens.GAP,
    margin: Float = IslandDimens.MARGIN,
): IslandRect? {
    val left = pill.right + gap
    val right = left + pill.height
    if (right > screenWidth - margin) return null
    return IslandRect(left, pill.top, right, pill.bottom)
}

/** The second event's circle beside a grown alert: at the right edge, level with the pill. */
fun expandedBubble(
    pill: IslandRect,
    screenWidth: Float,
    margin: Float = IslandDimens.MARGIN,
): IslandRect {
    val right = screenWidth - margin
    return IslandRect(right - pill.height, pill.top, right, pill.bottom)
}

/**
 * A grown alert: it grows down from the pill's top edge, stays centred on the camera and is as
 * wide as the screen allows, leaving [gap] before the [bubble] when there is one.
 */
fun expandedCard(
    pill: IslandRect,
    screenWidth: Float,
    contentHeight: Float,
    bubble: IslandRect?,
    gap: Float = IslandDimens.GAP,
    margin: Float = IslandDimens.MARGIN,
): IslandRect {
    var width = screenWidth - 2 * margin
    // Centred on the camera: the half towards the nearer edge must still fit on screen.
    width = min(width, 2 * min(pill.centerX, screenWidth - pill.centerX))
    if (bubble != null) width = min(width, 2 * (bubble.left - gap - pill.centerX))
    width = max(width, pill.width)
    val left = pill.centerX - width / 2f
    return IslandRect(left, pill.top, left + width, pill.top + contentHeight)
}

/**
 * The open card, as on HyperOS: a shape of its own below the [pill], which now shows the next
 * event, and below the status bar.
 */
fun openCard(
    pill: IslandRect,
    statusBarHeight: Float,
    screenWidth: Float,
    contentHeight: Float,
): IslandRect {
    val top = max(pill.bottom, statusBarHeight) + IslandDimens.OPEN_GAP
    return IslandRect(
        IslandDimens.OPEN_MARGIN,
        top,
        screenWidth - IslandDimens.OPEN_MARGIN,
        top + contentHeight,
    )
}

/** Where a shape comes from and goes back to: black on the black camera, so out of sight. */
fun cameraSeed(pill: IslandRect, cutout: IslandRect): IslandRect {
    val half = min(min(cutout.width, cutout.height), pill.height) / 2f
    val centerY = (pill.top + pill.bottom) / 2f
    return IslandRect(pill.centerX - half, centerY - half, pill.centerX + half, centerY + half)
}

/** The same for the bubble, which buds off the pill's right end. */
fun bubbleSeed(pill: IslandRect): IslandRect {
    val quarter = pill.height / 4f
    val centerY = (pill.top + pill.bottom) / 2f
    return IslandRect(pill.right - 2 * quarter, centerY - quarter, pill.right, centerY + quarter)
}
