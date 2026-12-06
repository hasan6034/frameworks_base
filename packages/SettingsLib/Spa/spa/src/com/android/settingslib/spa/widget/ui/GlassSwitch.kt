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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.settingslib.spa.framework.compose.contentDescription
import com.android.settingslib.spa.framework.theme.LocalSettingsStyle

/**
 * Dashboard glass's switch, Alloy's shape: the track keeps its coat, and the accent is its edge
 * and handle. Only the paint is custom. Toggleable retains touch, keyboard and accessibility
 * semantics.
 */
@Composable
internal fun GlassSwitch(
    checked: Boolean,
    enabled: Boolean,
    description: String?,
    onCheckedChange: ((Boolean) -> Unit)?,
    interactionSource: MutableInteractionSource,
) {
    val style = LocalSettingsStyle.current
    val position by animateFloatAsState(if (checked) 1f else 0f, label = "GlassSwitchPosition")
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
    Canvas(Modifier.size(48.dp, 48.dp).then(interaction).contentDescription(description)) {
        val track = if (!enabled) style.disabledTrack else style.switchTrack
        val trackTop = 10.dp.toPx()
        val trackHeight = 28.dp.toPx()
        drawRoundRect(track, Offset(0f, trackTop),
            Size(48.dp.toPx(), trackHeight), CornerRadius(style.switchTrackRadius.toPx()))
        val edge = if (!enabled) style.disabledControl
            else if (checked) style.mark else style.atmosSwitchEdge
        if (edge.isSpecified) drawRoundRect(
            edge, Offset(.5.dp.toPx(), trackTop + .5.dp.toPx()),
            Size(47.dp.toPx(), 27.dp.toPx()),
            CornerRadius((style.switchTrackRadius.toPx() - .5.dp.toPx()).coerceAtLeast(0f)),
            style = Stroke(1.dp.toPx()),
        )
        val fraction = if (layoutDirection == LayoutDirection.Rtl) 1f - position else position
        val x = (4 + 20 * fraction).dp.toPx()
        val y = 14.dp.toPx()
        if (!enabled) drawRoundRect(style.disabledControl, Offset(x, y),
            Size(20.dp.toPx(), 20.dp.toPx()), CornerRadius(style.switchThumbRadius.toPx()))
        else if (checked) drawRoundRect(style.mark, Offset(x, y),
            Size(20.dp.toPx(), 20.dp.toPx()), CornerRadius(style.switchThumbRadius.toPx()))
        else drawRoundRect(
            Brush.verticalGradient(listOf(Color.White, style.text)), Offset(x, y),
            Size(20.dp.toPx(), 20.dp.toPx()), CornerRadius(style.switchThumbRadius.toPx()),
        )
    }
}
