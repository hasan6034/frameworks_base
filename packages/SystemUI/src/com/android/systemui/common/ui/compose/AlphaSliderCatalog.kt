/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.android.systemui.common.ui.compose

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.internal.R as InternalR
import com.android.internal.graphics.drawable.AlphaSliderDrawable
import com.android.internal.graphics.drawable.AlphaSliderLayout
import kotlin.math.roundToInt

/** Each slider owns its drawables; their mutable level never leaks to another slider. */
class AlphaSliderCatalog(
    val design: Int,
    val track: AlphaSliderDrawable,
    private val handle: AlphaSliderDrawable,
    val width: Dp,
    private val height: Dp,
    /** A lens or a dial, which sits inside the track; every other thumb is a bar across it. */
    val contained: Boolean,
    private val ink: Color,
    private val controlFill: Boolean,
) {
    fun useControlIcons() {
        handle.setThumbIcon(AlphaSliderLayout.thumbIcon(design))
    }

    fun thumbSize(aosp: DpSize, vertical: Boolean): DpSize {
        // The bar meter's thumb is one of the track's bars, so M3 keeps AOSP's own slot.
        if (AlphaSliderLayout.barThumb(design)) return aosp
        val across = if (vertical) aosp.width else aosp.height
        val cross = if (contained) height else (across + height - 44.dp).coerceAtLeast(width)
        return if (vertical) DpSize(cross, width) else DpSize(width, cross)
    }

    // Tonal, transparent and inset faces use text ink; only the full control fill uses onControl.
    fun foregroundColors(colors: SliderColors): SliderColors =
        colors.copy(
            activeTickColor = if (controlFill) colors.activeTickColor else ink,
            inactiveTickColor = ink,
        )

    fun thumb(modifier: Modifier, size: DpSize, enabled: Boolean, vertical: Boolean): Modifier =
        modifier.requiredSize(size).drawBehind {
            handle.setVertical(vertical)
            val targetState = if (enabled) STATE_ENABLED else STATE_DISABLED
            if (!handle.state.contentEquals(targetState)) {
                handle.state = targetState
            }
            handle.setBounds(0, 0, this.size.width.roundToInt(), this.size.height.roundToInt())
            drawIntoCanvas { handle.draw(it.nativeCanvas) }
        }

    fun track(
        modifier: Modifier,
        state: SliderState,
        enabled: Boolean,
        vertical: Boolean,
        inset: Dp,
        thumbless: Boolean = false,
        corner: Dp? = null,
    ): Modifier =
        modifier.drawBehind {
            track.setVertical(vertical)
            track.setHandleInset(inset.toPx())
            track.setHandleWidth(width.toPx())
            track.setThumbless(thumbless)
            track.setTrackRadius(corner?.toPx() ?: -1f)
            track.level = (state.coercedValueAsFraction * 10000f).roundToInt()
            track.layoutDirection = if (layoutDirection == LayoutDirection.Rtl) 1 else 0
            // An empty set is a new drawable's own state, so it would never reach the drawable.
            val targetState = if (enabled) STATE_ENABLED else STATE_DISABLED
            if (!track.state.contentEquals(targetState)) {
                track.state = targetState
            }
            track.setBounds(0, 0, size.width.roundToInt(), size.height.roundToInt())
            drawIntoCanvas { track.draw(it.nativeCanvas) }
        }
}

private val STATE_ENABLED = intArrayOf(android.R.attr.state_enabled)
private val STATE_DISABLED = intArrayOf(-android.R.attr.state_enabled)

@Composable
internal fun alphaSliderCatalog(glass: AlphaGlassMaterial?, qs: Boolean): AlphaSliderCatalog? {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val resources = context.resources
    val design =
        integerResource(
            if (qs) InternalR.integer.alpha_style_qs else InternalR.integer.alpha_style_slider
        )
    // Atmos's QS surfaces are opaque; Dashboard glass owns the existing live fallback/coat.
    val coat = if (glass == null || glass.solid) 1f else glass.coat
    val companion = LocalAlphaCompanion.current
    return remember(context, configuration, density, design, coat, companion) {
        if (design == 0) return@remember null
        val track = AlphaSliderDrawable.create(resources, context.theme, design, true, false)
        val thumb = AlphaSliderDrawable.create(resources, context.theme, design, true, true)
        track.setCoat(coat)
        thumb.setCoat(coat)
        if (companion) {
            track.useCompanion(resources, context.theme)
            thumb.useCompanion(resources, context.theme)
        }
        AlphaSliderCatalog(
            design,
            track,
            thumb,
            with(density) { thumb.intrinsicWidth.toDp() },
            with(density) { thumb.intrinsicHeight.toDp() },
            design in listOf(32, 62, 71),
            Color(resources.getColor(InternalR.color.alpha_role_text, context.theme)),
            design in listOf(12, 21, 22),
        )
    }
}
