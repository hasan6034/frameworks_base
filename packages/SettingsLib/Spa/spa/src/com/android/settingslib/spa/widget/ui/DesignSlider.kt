/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.settingslib.spa.widget.ui

import android.graphics.drawable.Drawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt

internal class SliderParts(val track: Drawable, val thumb: Drawable)

@Composable
internal fun rememberSliderParts(): SliderParts? {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) {
        val resources = context.resources
        val design = resources.getIdentifier("alpha_style_slider", "integer", "android")
        if (design == 0 || resources.getInteger(design) == 0) return@remember null
        fun part(name: String): Drawable? {
            val id = resources.getIdentifier(name, "drawable", context.packageName)
            return if (id == 0) null else context.getDrawable(id)?.mutate()
        }
        val track = part("settingslib_slider_design_track")
        val thumb = part("settingslib_slider_design_thumb")
        if (track == null || thumb == null) null else SliderParts(track, thumb)
    }
}

internal fun Modifier.sliderPart(part: Drawable, fraction: () -> Float = { 0f }): Modifier =
    drawBehind {
        part.level = (fraction().coerceIn(0f, 1f) * 10000f).roundToInt()
        part.layoutDirection = if (layoutDirection == LayoutDirection.Rtl) 1 else 0
        part.state = intArrayOf(android.R.attr.state_enabled)
        part.setBounds(0, 0, size.width.roundToInt(), size.height.roundToInt())
        drawIntoCanvas { part.draw(it.nativeCanvas) }
    }
