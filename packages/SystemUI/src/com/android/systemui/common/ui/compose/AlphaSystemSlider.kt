/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.android.systemui.common.ui.compose

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.android.internal.R as InternalR
import com.android.internal.graphics.drawable.AlphaSliderDrawable
import com.android.systemui.res.R
import com.android.systemui.shade.ui.ShadeSurfaceColors
import kotlin.math.roundToInt

/**
 * The system slider at Settings size, for SystemUI's panels: the volume sheet, media output and the
 * recorder's scrubber. It draws what SettingsLib's slider draws: a catalog design from the
 * framework's drawables, or the style's own slider in the style's Settings slider sizes, shape
 * corners, and palette slider colours. The stream or device icon belongs beside it, as in Settings.
 */
class AlphaSystemSlider(
    val trackHeight: Dp,
    val thumbSize: DpSize,
    private val gap: Dp,
    private val trackCorner: Dp,
    private val thumbCorner: Dp,
    private val thumbEdge: Color,
    private val ownStyle: AlphaSliderStyle?,
    val colors: SliderColors,
    private val track: AlphaSliderDrawable?,
    private val thumb: AlphaSliderDrawable?,
) {
    private val usesOwnGlassTrack: Boolean
        get() = track == null && ownStyle?.glass != null

    @Composable
    fun Track(state: SliderState, enabled: Boolean) {
        val insideCorner = if (gap == 0.dp) 0.dp else SplitSegmentInsideCorner
        SliderDefaults.Track(
            sliderState = state,
            modifier =
                Modifier.height(trackHeight)
                    .then(
                        when {
                            track != null ->
                                Modifier.part(track, enabled) { state.coercedValueAsFraction }
                            usesOwnGlassTrack ->
                                Modifier.alphaSliderTrack(
                                    ownStyle!!,
                                    state,
                                    colors,
                                    enabled,
                                    trackCorner,
                                )
                            else -> Modifier
                        }
                    ),
            enabled = enabled,
            colors =
                if (track == null && !usesOwnGlassTrack) colors
                else
                    colors.copy(
                        activeTrackColor = Color.Transparent,
                        inactiveTrackColor = Color.Transparent,
                        disabledActiveTrackColor = Color.Transparent,
                        disabledInactiveTrackColor = Color.Transparent,
                    ),
            trackCornerSize = trackCorner,
            trackInsideCornerSize = insideCorner,
            drawStopIndicator = null,
            thumbTrackGapSize = gap,
        )
    }

    @Composable
    fun Thumb(state: SliderState, interactionSource: MutableInteractionSource, enabled: Boolean) {
        val customOwnThumb =
            thumb == null &&
                (ownStyle?.glass != null ||
                    ownStyle?.bevel != null ||
                    thumbEdge != Color.Unspecified ||
                    thumbCorner < min(thumbSize.width, thumbSize.height) / 2)
        SliderDefaults.Thumb(
            interactionSource = interactionSource,
            sliderState = state,
            modifier =
                when {
                    thumb != null -> Modifier.requiredSize(thumbSize).part(thumb, enabled) { 0f }
                    ownStyle?.glass != null || ownStyle?.bevel != null ->
                        Modifier.requiredSize(thumbSize)
                            .alphaSliderThumb(
                                ownStyle!!,
                                thumbSize,
                                colors,
                                interactionSource,
                                enabled,
                            )
                    customOwnThumb ->
                        Modifier.requiredSize(thumbSize).drawBehind {
                            val r = minOf(thumbCorner.toPx(), size.minDimension / 2f)
                            drawRoundRect(
                                if (enabled) colors.thumbColor else colors.disabledThumbColor,
                                cornerRadius = CornerRadius(r),
                            )
                            if (enabled && thumbEdge != Color.Unspecified) {
                                val rim = 1.dp.toPx()
                                drawRoundRect(
                                    thumbEdge,
                                    topLeft = Offset(rim / 2f, rim / 2f),
                                    size = Size(
                                        (size.width - rim).coerceAtLeast(0f),
                                        (size.height - rim).coerceAtLeast(0f),
                                    ),
                                    cornerRadius = CornerRadius((r - rim / 2f).coerceAtLeast(0f)),
                                    style = Stroke(rim),
                                )
                            }
                        }
                    else -> Modifier
                },
            enabled = enabled,
            colors =
                if (thumb == null && !customOwnThumb) colors
                else
                    colors.copy(
                        thumbColor = Color.Transparent,
                        disabledThumbColor = Color.Transparent,
                    ),
            thumbSize = thumbSize,
        )
    }
}

private fun Modifier.part(part: AlphaSliderDrawable, enabled: Boolean, fraction: () -> Float) =
    drawBehind {
        part.level = (fraction().coerceIn(0f, 1f) * 10000f).roundToInt()
        part.layoutDirection = if (layoutDirection == LayoutDirection.Rtl) 1 else 0
        // An empty set is a new drawable's own state, so it would never reach the drawable.
        part.state =
            if (enabled) intArrayOf(android.R.attr.state_enabled)
            else intArrayOf(-android.R.attr.state_enabled)
        part.setBounds(0, 0, size.width.roundToInt(), size.height.roundToInt())
        drawIntoCanvas { part.draw(it.nativeCanvas) }
    }

/** The system slider under an Alpha style, or null where SystemUI keeps AOSP's slider. */
@Composable
fun alphaSystemSlider(): AlphaSystemSlider? {
    if (!booleanResource(R.bool.alpha_style_applied)) return null
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val resources = context.resources
    val id = resources.getIdentifier("alpha_style_slider", "integer", "android")
    val design = if (id == 0) 0 else resources.getInteger(id)
    val glass = alphaGlassMaterial()
    val coat = if (glass == null || glass.solid) 1f else glass.coat
    // SettingsLib's slider colours: the glass styles' mark on the accent, Channel's track behind.
    val glassMark =
        booleanResource(R.bool.alpha_style_atmos) || booleanResource(R.bool.alpha_dashboard_glass)
    val mark =
        colorResource(
            if (glassMark) InternalR.color.alpha_role_glass_mark
            else InternalR.color.alpha_role_mark
        )
    val empty =
        colorResource(
            if (booleanResource(R.bool.alpha_style_channel)) InternalR.color.alpha_role_track
            else InternalR.color.alpha_role_inset
        )
    val disabled = colorResource(InternalR.color.alpha_role_disabled_track)
    val colors =
        SliderDefaults.colors(
            // Handles stay light even when a light accent pairs with dark text.
            thumbColor = Color.White,
            activeTrackColor = mark,
            inactiveTrackColor = empty,
            disabledActiveTrackColor = disabled,
            disabledInactiveTrackColor = disabled,
        )
    val gap = dimensionResource(InternalR.dimen.alpha_style_slider_thumb_gap)
    val trackHeight = dimensionResource(InternalR.dimen.alpha_style_slider_track_height)
    val trackCorner = min(dimensionResource(InternalR.dimen.alpha_shape_progress), trackHeight / 2)
    val thumbCorner = dimensionResource(InternalR.dimen.alpha_shape_control)
    val thumbEdge =
        if (booleanResource(InternalR.bool.alpha_theme_aosp)) Color.Unspecified
        else
            Color(
                ShadeSurfaceColors.thumbEdge(
                    colorResource(InternalR.color.alpha_role_boundary).toArgb()
                )
            )
    val thumbSize =
        DpSize(
            dimensionResource(InternalR.dimen.alpha_style_slider_thumb_width),
            dimensionResource(InternalR.dimen.alpha_style_slider_thumb_height),
        )
    val ownStyle = if (design == 0) alphaSliderStyle(qs = false) else null
    val parts =
        remember(context, configuration, design, coat) {
            if (design == 0) return@remember null
            val track = AlphaSliderDrawable.create(resources, context.theme, design, false, false)
            val thumb = AlphaSliderDrawable.create(resources, context.theme, design, false, true)
            track.setCoat(coat)
            thumb.setCoat(coat)
            track to thumb
        }
    if (parts == null) {
        return AlphaSystemSlider(
            trackHeight,
            thumbSize,
            gap,
            trackCorner,
            thumbCorner,
            thumbEdge,
            ownStyle,
            colors,
            null,
            null,
        )
    }
    val (track, thumb) = parts
    val face = with(density) { DpSize(thumb.intrinsicWidth.toDp(), thumb.intrinsicHeight.toDp()) }
    // As Settings: SliderPreference gives the slider the style's track height and thumb size, and
    // Material scales a custom thumb until its larger side fills that thumb.
    val scale =
        maxOf(thumbSize.width, thumbSize.height) / maxOf(face.width, face.height)
    return AlphaSystemSlider(
        trackHeight,
        face * scale,
        gap,
        trackCorner,
        thumbCorner,
        thumbEdge,
        null,
        colors,
        track,
        thumb,
    )
}
