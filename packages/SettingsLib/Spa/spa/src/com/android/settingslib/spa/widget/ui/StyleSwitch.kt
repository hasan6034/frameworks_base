/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.settingslib.spa.widget.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.settingslib.spa.framework.compose.contentDescription
import com.android.settingslib.spa.framework.theme.LocalSettingsStyle
import com.android.settingslib.spa.framework.theme.drawBevelFace

/**
 * The switch a style draws in its View pages, so SPA's matches: a 52x32dp track at the
 * switch-track corner, a 24dp handle 4dp inside it at the handle corner, the same size checked
 * or not, and no glyph. The colors are the style's View switch's. Toggleable retains touch,
 * keyboard and accessibility semantics.
 */
@Composable
internal fun StyleSwitch(
    checked: Boolean,
    enabled: Boolean,
    description: String?,
    onCheckedChange: ((Boolean) -> Unit)?,
    interactionSource: MutableInteractionSource,
) {
    val style = LocalSettingsStyle.current
    val position by animateFloatAsState(if (checked) 1f else 0f, label = "StyleSwitchPosition")
    val interaction =
        if (onCheckedChange == null) Modifier
        else
            Modifier.toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = ripple(),
                onValueChange = onCheckedChange,
            )
    Canvas(Modifier.size(52.dp, 48.dp).then(interaction).contentDescription(description)) {
        // Every style places the vivid accent mark on the checked handle. A rail keeps the
        // track's fill when checked; Terrace and Filament fill the checked track/rail with the
        // tonal active wash inside a 1dp mark edge.
        val rail = style.switchRail
        val track =
            if (!enabled) style.disabledTrack
            else if (checked && !rail) style.active else style.switchTrack
        val handle =
            if (!enabled) style.disabledControl
            else if (checked) style.mark else style.boundary
        val edge =
            if (!enabled) style.disabledControl
            else if (checked) style.mark else style.boundary
        val trackTopLeft = Offset(0f, 8.dp.toPx())
        val trackSize = Size(52.dp.toPx(), 32.dp.toPx())
        val trackRadius = style.switchTrackRadius.toPx()
        val fraction = if (layoutDirection == LayoutDirection.Rtl) 1f - position else position
        val handleTopLeft = Offset((4 + 20 * fraction).dp.toPx(), 12.dp.toPx())
        val handleSize = Size(24.dp.toPx(), 24.dp.toPx())
        val handleRadius = style.switchThumbRadius.toPx()
        if (style.alloy) {
            // Alloy's switch is its well and its raised key: each takes the bevel, and only the
            // checked track's outline is the accent. The key is flat inside its rim, so it takes
            // no satin.
            drawBevelFace(style, trackTopLeft, trackSize, trackRadius, track, enabled)
            if (enabled && checked) drawEdge(style.mark, trackTopLeft, trackSize, trackRadius)
            drawBevelFace(style, handleTopLeft, handleSize, handleRadius, handle, enabled = false)
            return@Canvas
        }
        if (style.filament) {
            // Filament (Option F1): slim 8dp horizontal rail centered in the 52x32dp bounds,
            // with an over-riding 24dp handle.
            val railTopLeft = Offset(1.dp.toPx(), 20.dp.toPx())
            val railSize = Size(50.dp.toPx(), 8.dp.toPx())
            val railRadius = minOf(4.dp.toPx(), trackRadius)
            drawRoundRect(track, railTopLeft, railSize, CornerRadius(railRadius))
            if (edge.isSpecified) drawEdge(edge, railTopLeft, railSize, railRadius)
            drawRoundRect(handle, handleTopLeft, handleSize, CornerRadius(handleRadius))
            return@Canvas
        }
        drawRoundRect(track, trackTopLeft, trackSize, CornerRadius(trackRadius))
        if (edge.isSpecified) drawEdge(edge, trackTopLeft, trackSize, trackRadius)
        if (!rail && style.groupLedge > 0.dp) {
            // Terrace (Option T1): 24dp tactile handle with a 2dp lower ledge.
            val faceSize = Size(24.dp.toPx(), 22.dp.toPx())
            val ledgeTopLeft = Offset(handleTopLeft.x, 14.dp.toPx())
            drawRoundRect(handle, ledgeTopLeft, faceSize, CornerRadius(handleRadius))
            drawRoundRect(
                Color.Black.copy(alpha = 0.4f),
                ledgeTopLeft,
                faceSize,
                CornerRadius(handleRadius),
            )
            drawRoundRect(handle, handleTopLeft, faceSize, CornerRadius(handleRadius))
        } else {
            drawRoundRect(handle, handleTopLeft, handleSize, CornerRadius(handleRadius))
        }
    }
}

/** A 1dp line just inside the track's outline. */
private fun DrawScope.drawEdge(color: Color, topLeft: Offset, size: Size, radius: Float) {
    val half = 0.5.dp.toPx()
    drawRoundRect(
        color,
        Offset(topLeft.x + half, topLeft.y + half),
        Size(size.width - 2 * half, size.height - 2 * half),
        CornerRadius((radius - half).coerceAtLeast(0f)),
        style = Stroke(1.dp.toPx()),
    )
}
