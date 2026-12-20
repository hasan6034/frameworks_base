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

object IslandDimens {
    /** Width of each wing beside the camera. */
    const val WING = 40f
    /** Black around the hole, on every side. */
    const val PAD = 4f
    /** Between the pill and the side bubble, and between the card and the bubble. */
    const val GAP = 6f
    /** Nearest the island comes to a screen edge. */
    const val MARGIN = 8f
    const val MIN_HEIGHT = 30f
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
 * plus [pad] all round and a [wing] on each side. It grows downwards to reach the minimum
 * height, and is slid back on screen whole if the offset pushed it off.
 */
fun compactPill(
    cutout: IslandRect,
    scaleX: Float,
    scaleY: Float,
    offsetX: Float,
    offsetY: Float,
    screenWidth: Float,
    wing: Float = IslandDimens.WING,
    pad: Float = IslandDimens.PAD,
): IslandRect {
    val holeWidth = cutout.width * scaleX
    val holeHeight = cutout.height * scaleY
    val centerX = cutout.centerX + offsetX
    val centerY = (cutout.top + cutout.bottom) / 2f + offsetY
    val halfWidth = holeWidth / 2f + pad + wing
    val top = centerY - holeHeight / 2f - pad
    val height = max(holeHeight + 2 * pad, IslandDimens.MIN_HEIGHT)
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

/** The second event's circle while the card is open: at the right edge, level with the pill. */
fun expandedBubble(
    pill: IslandRect,
    screenWidth: Float,
    margin: Float = IslandDimens.MARGIN,
): IslandRect {
    val right = screenWidth - margin
    return IslandRect(right - pill.height, pill.top, right, pill.bottom)
}

/**
 * The open card: it grows down from the pill's top edge, stays centred on the camera and is as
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
