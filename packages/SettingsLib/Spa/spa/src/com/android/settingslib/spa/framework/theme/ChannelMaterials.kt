/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.settingslib.spa.framework.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection

/** Same opaque 12% wash and foreground floor as native ChannelPreferenceRows. */
internal fun channelLane(face: Color, accent: Color, ink: Color, floor: Double): Color {
    fun contrast(a: Color, b: Color): Double {
        val x = a.luminance().toDouble()
        val y = b.luminance().toDouble()
        return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
    }
    val minimum = minOf(floor, contrast(ink, face))
    for (step in 12 downTo 0) {
        // Match ColorUtils.blendARGB, not Compose's perceptual-space Color.lerp.
        val amount = step / 100f
        val base = face.toArgb()
        val tint = accent.toArgb()
        fun channel(shift: Int) = (((base shr shift) and 255) * (1f - amount) +
            ((tint shr shift) and 255) * amount).toInt()
        val candidate = Color(0xff000000.toInt() or (channel(16) shl 16) or
            (channel(8) shl 8) or channel(0))
        if (contrast(ink, candidate) >= minimum) return candidate
    }
    return face
}

/**
 * Container band only. Draw after a Material Surface, which paints its own opaque face.
 * Dashboard's containers are edged like its cards.
 */
internal fun Modifier.channelContainer(style: SettingsStyle, radius: Dp, face: Color): Modifier {
    if (style.dashboard) return border(1.dp, style.groupEdge, RoundedCornerShape(radius))
    if (!style.channel) return this
    if (style.filament) return border(1.dp, style.groupLine, RoundedCornerShape(radius))
    val lane = channelLane(face, style.control, style.summary, style.channelContrastFloor)
    return clip(RoundedCornerShape(radius)).drawWithContent {
        drawContent()
        val width = style.channelBandWidth.toPx().coerceAtMost(size.width)
        drawRect(
            lane,
            Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f, 0f),
            Size(width, size.height),
        )
    }
}
