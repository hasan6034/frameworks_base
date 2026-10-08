/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.settingslib.spa.widget.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.settingslib.spa.framework.compose.contentDescription
import com.android.settingslib.spa.framework.theme.LocalSettingsStyle

/** Only the paint is custom. Toggleable retains touch, keyboard and accessibility semantics. */
@Composable
internal fun ChannelSwitch(
    checked: Boolean,
    enabled: Boolean,
    description: String?,
    onCheckedChange: ((Boolean) -> Unit)?,
    interactionSource: MutableInteractionSource,
) {
    val style = LocalSettingsStyle.current
    val focused by interactionSource.collectIsFocusedAsState()
    val position by animateFloatAsState(if (checked) 1f else 0f, label = "ChannelSwitchPosition")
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
        val track =
            if (!enabled) style.disabledTrack else if (checked) style.control else style.track
        val thumb =
            if (!enabled) style.disabledControl
            else if (checked) style.switchThumb else style.boundary
        val glyph =
            if (!enabled) style.disabledTrack else if (checked) style.control else style.track
        drawRoundRect(
            track,
            Offset(0f, 8.dp.toPx()),
            Size(52.dp.toPx(), 32.dp.toPx()),
            CornerRadius(style.switchTrackRadius.toPx()),
        )
        if (!checked || focused) {
            val edge =
                if (focused && enabled) style.control
                else if (enabled) style.boundary else style.disabledControl
            drawRoundRect(
                edge,
                Offset(0.5.dp.toPx(), 8.5.dp.toPx()),
                Size(51.dp.toPx(), 31.dp.toPx()),
                CornerRadius((style.switchTrackRadius.toPx() - 0.5.dp.toPx()).coerceAtLeast(0f)),
                style = Stroke(1.dp.toPx()),
            )
        }
        val fraction = if (layoutDirection == LayoutDirection.Rtl) 1f - position else position
        val x = (4 + 20 * fraction).dp.toPx()
        val y = 12.dp.toPx()
        drawRoundRect(
            thumb,
            Offset(x, y),
            Size(24.dp.toPx(), 24.dp.toPx()),
            CornerRadius(style.switchThumbRadius.toPx()),
        )
        val path =
            Path().apply {
                if (checked) {
                    moveTo(x + 6.dp.toPx(), y + 12.dp.toPx())
                    lineTo(x + 10.dp.toPx(), y + 16.dp.toPx())
                    lineTo(x + 18.dp.toPx(), y + 8.dp.toPx())
                } else {
                    moveTo(x + 8.dp.toPx(), y + 8.dp.toPx())
                    lineTo(x + 16.dp.toPx(), y + 16.dp.toPx())
                    moveTo(x + 16.dp.toPx(), y + 8.dp.toPx())
                    lineTo(x + 8.dp.toPx(), y + 16.dp.toPx())
                }
            }
        drawPath(path, glyph, style = Stroke(2.dp.toPx()))
    }
}
