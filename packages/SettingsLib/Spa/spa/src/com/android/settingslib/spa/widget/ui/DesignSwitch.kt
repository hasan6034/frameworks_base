/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.settingslib.spa.widget.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.settingslib.spa.framework.compose.contentDescription
import kotlin.math.roundToInt

/** The track and the thumb of SettingsTheme's switch, as the View switch is given them. */
internal class SwitchParts(val track: Drawable, val thumb: Drawable)

/**
 * This switch's own copies of the part drawables, or null in an app without SettingsTheme's switch.
 * They are loaded again when the configuration changes, as a View's are.
 */
@Composable
internal fun rememberSwitchParts(): SwitchParts? {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) {
        val track = context.part("settingslib_switch_track_part")
        val thumb = context.part("settingslib_switch_thumb_part")
        if (track == null || thumb == null) null else SwitchParts(track, thumb)
    }
}

private fun Context.part(name: String): Drawable? {
    @SuppressLint("DiscouragedApi") val id = resources.getIdentifier(name, "drawable", packageName)
    return if (id == 0) null else getDrawable(id)?.mutate()
}

/**
 * A switch that a design draws in place of the style's own. It draws the View switch's two part
 * drawables, so a design looks the same in both: the track where it is, and the thumb moved along
 * it. Toggleable retains touch, keyboard and accessibility semantics.
 */
@Composable
internal fun DesignSwitch(
    parts: SwitchParts,
    checked: Boolean,
    enabled: Boolean,
    description: String?,
    onCheckedChange: ((Boolean) -> Unit)?,
    interactionSource: MutableInteractionSource,
) {
    val position by animateFloatAsState(if (checked) 1f else 0f, label = "DesignSwitchPosition")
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
        val state =
            when {
                checked && enabled -> CheckedEnabled
                checked -> Checked
                enabled -> Enabled
                else -> IntArray(0)
            }
        val trackWidth = parts.track.intrinsicWidth.takeIf { it > 0 } ?: 52.dp.roundToPx()
        val trackHeight = parts.track.intrinsicHeight.takeIf { it > 0 } ?: 32.dp.roundToPx()
        val thumbWidth = parts.thumb.intrinsicWidth.takeIf { it > 0 } ?: trackHeight
        val thumbHeight = parts.thumb.intrinsicHeight.takeIf { it > 0 } ?: trackHeight
        val left = ((size.width - trackWidth) / 2f).roundToInt()
        val top = ((size.height - trackHeight) / 2f).roundToInt()
        val fraction = if (layoutDirection == LayoutDirection.Rtl) 1f - position else position
        val thumbLeft = left + ((trackWidth - thumbWidth) * fraction).roundToInt()
        val thumbTop = ((size.height - thumbHeight) / 2f).roundToInt()
        drawIntoCanvas { canvas ->
            val level = 1 + (position * 9999f).roundToInt()
            val direction = if (layoutDirection == LayoutDirection.Rtl) 1 else 0
            parts.track.layoutDirection = direction
            parts.thumb.layoutDirection = direction
            parts.track.level = level
            parts.thumb.level = level
            parts.track.state = state
            parts.track.setBounds(left, top, left + trackWidth, top + trackHeight)
            parts.track.draw(canvas.nativeCanvas)
            parts.thumb.state = state
            parts.thumb.setBounds(
                thumbLeft,
                thumbTop,
                thumbLeft + thumbWidth,
                thumbTop + thumbHeight,
            )
            parts.thumb.draw(canvas.nativeCanvas)
        }
    }
}

private val CheckedEnabled = intArrayOf(android.R.attr.state_checked, android.R.attr.state_enabled)
private val Checked = intArrayOf(android.R.attr.state_checked)
private val Enabled = intArrayOf(android.R.attr.state_enabled)
