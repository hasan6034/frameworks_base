/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.common.ui.compose

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SliderColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.internal.R as InternalR
import com.android.internal.graphics.drawable.AlphaSliderLayout
import com.android.systemui.qs.layout.qsSliderHandleShift
import kotlin.math.roundToInt

internal fun AlphaSliderCatalog?.hasControlIcons(): Boolean =
    this != null && AlphaSliderLayout.customIcons(design)

internal fun AlphaSliderCatalog?.hasThumbIcon(): Boolean =
    this != null && AlphaSliderLayout.thumbIcon(design)

internal fun AlphaSliderCatalog?.hasBarIcon(): Boolean =
    this != null && AlphaSliderLayout.barThumb(design)

internal fun controlIconSize(thickness: Dp): Dp = AlphaSliderLayout.iconSize(thickness.value).dp

/** The handle for a track of [thickness]: a dial or a lens is sized from the track it sits in. */
internal fun AlphaSliderStyle.handleSize(
    aosp: DpSize,
    thickness: Dp,
    vertical: Boolean = false,
): DpSize {
    val design = catalog?.design
    if (design == null || !AlphaSliderLayout.thumbIcon(design)) return thumbSize(aosp, vertical)
    return AlphaSliderLayout.thumbSize(design, thickness.value).dp.let { DpSize(it, it) }
}

/**
 * A lens or a dial stays inside the track at both limits. M3 lays out [slot], AOSP's own thumb, so
 * the track keeps its length; the handle is drawn at its own size and shifts within the slot near
 * either end.
 *
 * @param position the value's place along the track, from its start or its top, in pixels
 */
@Composable
internal fun AlphaContainedThumb(
    style: AlphaSliderStyle,
    slot: DpSize,
    handle: DpSize,
    colors: SliderColors,
    interactions: InteractionSource,
    enabled: Boolean,
    vertical: Boolean,
    trackLength: () -> Int,
    position: () -> Float,
    content: @Composable BoxScope.() -> Unit = {},
) {
    Box(Modifier.size(slot), contentAlignment = Alignment.Center) {
        Box(
            Modifier.offset {
                    val shift =
                        qsSliderHandleShift(
                                position(),
                                trackLength().toFloat(),
                                (if (vertical) handle.height else handle.width).toPx(),
                                (if (vertical) slot.height else slot.width).toPx(),
                            )
                            .roundToInt()
                    if (vertical) IntOffset(0, shift) else IntOffset(shift, 0)
                }
                .requiredSize(handle)
                .alphaSliderThumb(style, handle, colors, interactions, enabled, vertical),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

/**
 * The bar meter's icon, centred in the bar that is the thumb. It is laid over the whole track, and
 * reads the bars from the track's own size and the drawable's corner, as the drawable does: a
 * nominal thickness can fall on the other side of a bar count's rounding.
 */
@Composable
internal fun ControlBarIcon(
    fraction: () -> Float,
    vertical: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    icon: @Composable (Modifier, Color) -> Unit,
) {
    val ink =
        colorResource(
            if (enabled) InternalR.color.alpha_role_text
            else InternalR.color.alpha_role_on_disabled_surface
        )
    val corner = dimensionResource(InternalR.dimen.alpha_shape_button)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Layout(content = { icon(Modifier, ink) }, modifier = modifier) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        // The editor's size sliders and a stream without an icon yet compose no icon.
        val measurable = measurables.firstOrNull() ?: return@Layout layout(width, height) {}
        val length = if (vertical) height else width
        val thickness = if (vertical) width else height
        val bars =
            AlphaSliderLayout.bars(
                length.toDp().value,
                thickness.toDp().value,
                corner.value,
                fraction(),
            )
        val side = bars.icon.dp.roundToPx()
        val placeable = measurable.measure(Constraints.fixed(side, side))
        layout(width, height) {
            // The track's start is at the bottom when vertical, and at the right in RTL.
            val centre = bars.centre().dp.toPx()
            val along = if (vertical || rtl) length - centre else centre
            val start = (along - side / 2f).roundToInt()
            if (vertical) placeable.place((width - side) / 2, start)
            else placeable.place(start, (height - side) / 2)
        }
    }
}

@Composable
internal fun ControlThumbIcon(
    design: Int,
    thickness: Dp,
    enabled: Boolean,
    icon: @Composable (Modifier, Color) -> Unit,
) {
    if (!AlphaSliderLayout.thumbIcon(design)) return
    val ink =
        colorResource(
            when {
                !enabled -> InternalR.color.alpha_role_on_disabled_surface
                design == 71 -> InternalR.color.alpha_role_on_mark
                else -> InternalR.color.alpha_role_mark
            }
        )
    icon(Modifier.size(controlIconSize(thickness)), ink)
}
