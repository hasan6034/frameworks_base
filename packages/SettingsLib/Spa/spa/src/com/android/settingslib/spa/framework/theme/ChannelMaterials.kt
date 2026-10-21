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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.android.settingslib.color.TintColors

/** Same lane as native ChannelPreferenceRows.laneColor, on any face. */
internal fun channelLane(face: Color, accent: Color, ink: Color, floor: Double): Color {
    return Color(TintColors.withInk(accent.toArgb(), 0.12f, face.toArgb(), ink.toArgb(), floor))
}

/**
 * Container band only. Draw after a Material Surface, which paints its own opaque face.
 * Dashboard's containers are edged like its cards.
 */
internal fun Modifier.channelContainer(style: SettingsStyle, radius: Dp, face: Color): Modifier {
    if (style.dashboard) return border(1.dp, style.groupEdge, RoundedCornerShape(radius))
    if (!style.channel) return this
    if (style.filament) return border(1.dp, style.groupLine, RoundedCornerShape(radius))
    val lane = channelLane(face, style.accent, style.summary, style.channelContrastFloor)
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
