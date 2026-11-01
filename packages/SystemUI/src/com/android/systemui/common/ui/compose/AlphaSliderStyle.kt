/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3Api::class)

package com.android.systemui.common.ui.compose

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.android.internal.R as InternalR
import com.android.internal.graphics.ColorUtils
import com.android.systemui.res.R
import com.android.systemui.shade.ui.ShadeSurfaceColors
import kotlin.math.abs
import kotlin.math.pow

/**
 * How the brightness and volume sliders follow the applied look. Their corners come from the shape
 * layer, as every object's do: the track takes the button corner, which the shape ladder sets for a
 * 40dp face like these tracks, and the thumb the control corner. Native's button corner is AOSP's
 * own 12dp, so Stock with Native keeps AOSP's sliders.
 *
 * Under an Alpha style the thumb also takes the style's width along the track and its gap (the
 * framework slider sizes its Settings sliders use), and Alloy its bevel. SystemUI's tracks hold an
 * icon, so they keep their own thickness, and the colors stay the palette's.
 */
@Immutable
data class AlphaSliderStyle(
    /** The thumb's width along the track, or null without a style. */
    val thumbWidth: Dp?,
    /** The gap between the thumb and the track, or null without a style. */
    val thumbGap: Dp?,
    val trackShape: Dp,
    val thumbShape: Dp,
    val bevel: AlphaSliderBevel?,
    val thumbInk: Color = Color.Unspecified,
    val glass: AlphaGlassMaterial? = null,
    val thumbEdge: Color = Color.Unspecified,
) {
    fun trackCorner(trackSize: Dp): Dp = min(trackShape, trackSize / 2)

    fun gap(aosp: Dp): Dp = thumbGap ?: aosp

    /** How far a track's icons stay from the value: where that part of the track ends. */
    fun iconGap(aosp: Dp): Dp =
        if (thumbWidth == null || thumbGap == null) aosp else thumbWidth / 2 + thumbGap

    /** With no gap the two parts of the track meet square under the thumb. */
    fun insideCorner(aosp: Dp): Dp = if (thumbGap == 0.dp) 0.dp else aosp

    /** The thumb's size: the style's width along the track, SystemUI's length across it. */
    fun thumbSize(aosp: DpSize, vertical: Boolean = false): DpSize =
        when {
            thumbWidth == null -> aosp
            vertical -> aosp.copy(height = thumbWidth)
            else -> aosp.copy(width = thumbWidth)
        }

    /** Whether the thumb is drawn here: M3 can only round it fully. */
    fun drawsThumb(thumb: DpSize): Boolean =
        thumbEdge != Color.Unspecified || bevel != null || glass != null ||
            thumbShape < min(thumb.width, thumb.height) / 2

    /** [colors] for M3's track, which leaves its faces to the bevel when there is one. */
    fun foregroundColors(colors: SliderColors): SliderColors =
        if (bevel == null) {
            if (thumbInk == Color.Unspecified) colors else colors.copy(thumbColor = thumbInk)
        } else
            colors.copy(
                thumbColor = bevel.knob,
                activeTickColor = bevel.knob,
                inactiveTickColor = bevel.wellInk,
            )

    fun trackColors(colors: SliderColors): SliderColors =
        if (bevel == null && glass == null) {
            colors
        } else {
            colors.copy(
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent,
                disabledActiveTrackColor = Color.Transparent,
                disabledInactiveTrackColor = Color.Transparent,
            )
        }

    /** [colors] for M3's thumb, which draws nothing of its own when the thumb is drawn here. */
    fun thumbColors(colors: SliderColors, thumb: DpSize): SliderColors =
        if (!drawsThumb(thumb)) {
            colors
        } else {
            colors.copy(thumbColor = Color.Transparent, disabledThumbColor = Color.Transparent)
        }
}

/**
 * Alloy's slider material, the recipe of its Settings slider (settingslib_seekbar_track and
 * settingslib_seekbar_thumb in the Alloy overlay): a face, a rim lit from above, or from below on
 * the sunk well, the face again inside the rim, a satin wash on the well, and an outline.
 */
@Immutable
data class AlphaSliderBevel(
    val well: Color,
    val wellInk: Color,
    val wellSatin: Pair<Color, Color>?,
    val knob: Color,
    val disabledWell: Color,
    val disabledFace: Color,
    /** Highlight and shadow, on the active face. */
    val activeLight: List<Color>,
    /** Highlight and shadow, on the well and the knob. */
    val inactiveLight: List<Color>,
    val activeOutline: Color,
    val inactiveOutline: Color,
)

/** check-alloy.py ties this to the overlay's 1dp rim and outline. */
private val Rim = 1.dp

@Composable
fun alphaSliderStyle(): AlphaSliderStyle {
    val styled = booleanResource(R.bool.alpha_style_applied)
    return AlphaSliderStyle(
        thumbWidth =
            if (styled) dimensionResource(InternalR.dimen.alpha_style_slider_thumb_width) else null,
        thumbGap =
            if (styled) dimensionResource(InternalR.dimen.alpha_style_slider_thumb_gap) else null,
        trackShape = dimensionResource(InternalR.dimen.alpha_shape_button),
        thumbShape = dimensionResource(InternalR.dimen.alpha_shape_control),
        bevel = if (styled && booleanResource(R.bool.alpha_slider_bevel)) alloyBevel() else null,
        thumbInk =
            if (booleanResource(InternalR.bool.alpha_theme_aosp)) Color.Unspecified
            else Color.White,
        glass = alphaGlassMaterial(),
        thumbEdge =
            if (booleanResource(InternalR.bool.alpha_theme_aosp)) Color.Unspecified
            else Color(
                ShadeSurfaceColors.thumbEdge(
                    colorResource(InternalR.color.alpha_role_boundary).toArgb()
                )
            ),
    )
}

@Composable
private fun alloyBevel(): AlphaSliderBevel {
    val well = colorResource(InternalR.color.alpha_role_inset)
    val ink = colorResource(InternalR.color.alpha_role_text)
    val strength = LocalContext.current.resources.getFloat(R.dimen.alpha_alloy_satin_strength)
    val satin = remember(well, ink, strength) { satin(well.toArgb(), ink.toArgb(), strength) }
    return AlphaSliderBevel(
        well = well,
        wellInk = ink,
        wellSatin = satin,
        knob = Color.White,
        disabledWell = colorResource(InternalR.color.alpha_role_disabled_track),
        disabledFace = colorResource(InternalR.color.alpha_role_disabled_control),
        activeLight =
            listOf(
                colorResource(R.color.alpha_alloy_active_highlight),
                colorResource(R.color.alpha_alloy_active_shadow),
            ),
        inactiveLight =
            listOf(
                colorResource(R.color.alpha_alloy_inactive_highlight),
                colorResource(R.color.alpha_alloy_inactive_shadow),
            ),
        activeOutline = colorResource(R.color.alpha_alloy_outline_active),
        inactiveOutline = colorResource(R.color.alpha_alloy_outline_inactive),
    )
}

/**
 * The thumb under M3's, at the size M3 gives it, when [AlphaSliderStyle.drawsThumb]: the thumb's
 * color at the shape's control corner, or Alloy's bevelled knob, raised and sunk while held as the
 * Settings thumb is.
 */
fun Modifier.alphaSliderThumb(
    style: AlphaSliderStyle,
    thumb: DpSize,
    colors: SliderColors,
    interactionSource: InteractionSource,
    enabled: Boolean,
): Modifier {
    if (!style.drawsThumb(thumb)) return this
    style.glass?.let { glass ->
        return drawBehind {
            val radius = minOf(style.thumbShape.toPx(), size.minDimension / 2)
            drawRoundRect(
                if (enabled) Color.White else colors.disabledThumbColor,
                cornerRadius = CornerRadius(radius),
            )
            val rim = Rim.toPx()
            drawRoundRect(
                if (enabled && style.thumbEdge != Color.Unspecified) style.thumbEdge else glass.edge,
                topLeft = Offset(rim / 2, rim / 2),
                size =
                    Size(
                        (size.width - rim).coerceAtLeast(0f),
                        (size.height - rim).coerceAtLeast(0f),
                    ),
                cornerRadius = CornerRadius((radius - rim / 2).coerceAtLeast(0f)),
                style = Stroke(rim),
            )
        }
    }
    val bevel = style.bevel
    if (bevel == null) {
        return drawBehind {
            val radius = minOf(style.thumbShape.toPx(), size.minDimension / 2)
            drawRoundRect(
                if (enabled) colors.thumbColor else colors.disabledThumbColor,
                cornerRadius = CornerRadius(radius),
            )
            if (enabled && style.thumbEdge != Color.Unspecified) {
                val rim = Rim.toPx()
                drawRoundRect(
                    style.thumbEdge,
                    topLeft = Offset(rim / 2, rim / 2),
                    size = Size(
                        (size.width - rim).coerceAtLeast(0f),
                        (size.height - rim).coerceAtLeast(0f),
                    ),
                    cornerRadius = CornerRadius((radius - rim / 2).coerceAtLeast(0f)),
                    style = Stroke(rim),
                )
            }
        }
    }
    return composed {
        val pressed by interactionSource.collectIsPressedAsState()
        val dragged by interactionSource.collectIsDraggedAsState()
        val held = pressed || dragged
        drawBehind {
            val radius = minOf(style.thumbShape.toPx(), size.minDimension / 2)
            if (enabled) {
                drawFace(
                    bevel.knob,
                    if (held) bevel.inactiveLight.reversed() else bevel.inactiveLight,
                    null,
                    if (style.thumbEdge != Color.Unspecified) style.thumbEdge
                    else bevel.inactiveOutline,
                    radius,
                )
            } else {
                drawFace(bevel.disabledFace, null, null, bevel.inactiveOutline, radius)
            }
        }
    }
}

/**
 * The bevel under M3's track: the sunk well along the whole track, and the raised active face over
 * it up to the value, cut square there as the Settings slider's progress layer is. A vertical track
 * fills from the bottom, as SystemUI's vertical sliders do.
 */
fun Modifier.alphaSliderTrack(
    style: AlphaSliderStyle,
    state: SliderState,
    colors: SliderColors,
    enabled: Boolean,
    corner: Dp,
    vertical: Boolean = false,
): Modifier {
    style.glass?.let { glass ->
        return drawBehind {
            val path =
                Path().apply {
                    addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(corner.toPx())))
                }
            val fraction = state.coercedValueAsFraction
            val reversed = vertical || layoutDirection == LayoutDirection.Rtl
            val length = if (vertical) size.height else size.width
            val split = length * if (reversed) 1 - fraction else fraction
            val gap = ((style.thumbWidth ?: 0.dp) / 2 + (style.thumbGap ?: 0.dp)).toPx()
            fun segment(start: Float, end: Float, active: Boolean) {
                if (end <= start) return
                val rect =
                    if (vertical) Rect(0f, start, size.width, end)
                    else Rect(start, 0f, end, size.height)
                clipRect(rect.left, rect.top, rect.right, rect.bottom) {
                    drawGlassFace(
                        path,
                        glass,
                        if (active) {
                            if (enabled) colors.activeTrackColor
                            else colors.disabledActiveTrackColor
                        } else {
                            if (enabled) glass.well else colors.disabledInactiveTrackColor
                        },
                        if (active) colors.activeTickColor else glass.text,
                        active,
                        enabled,
                        well = !active,
                    )
                }
            }
            segment(0f, (split - gap).coerceIn(0f, length), !reversed)
            segment((split + gap).coerceIn(0f, length), length, reversed)
        }
    }
    val bevel = style.bevel ?: return this
    return drawBehind {
        val radius = corner.toPx()
        val fraction = state.coercedValueAsFraction
        val active =
            when {
                vertical -> Rect(0f, size.height * (1 - fraction), size.width, size.height)
                layoutDirection == LayoutDirection.Rtl ->
                    Rect(size.width * (1 - fraction), 0f, size.width, size.height)
                else -> Rect(0f, 0f, size.width * fraction, size.height)
            }
        if (enabled) {
            drawFace(
                bevel.well,
                bevel.inactiveLight.reversed(),
                bevel.wellSatin,
                bevel.inactiveOutline,
                radius,
            )
            clipRect(active.left, active.top, active.right, active.bottom) {
                val face = colors.activeTrackColor
                drawFace(face, bevel.activeLight, null, bevel.activeOutline, radius)
            }
        } else {
            drawFace(bevel.disabledWell, null, null, bevel.inactiveOutline, radius)
            clipRect(active.left, active.top, active.right, active.bottom) {
                drawFace(bevel.disabledFace, null, null, bevel.inactiveOutline, radius)
            }
        }
    }
}

/**
 * One face: [fill], the rim's [light] from top to bottom, [fill] or its [satin] inside the rim, and
 * the [outline]. A face without light is flat, as a disabled one is.
 */
private fun DrawScope.drawFace(
    fill: Color,
    light: List<Color>?,
    satin: Pair<Color, Color>?,
    outline: Color,
    radius: Float,
) {
    val rim = Rim.toPx()
    drawRoundRect(fill, cornerRadius = CornerRadius(radius))
    if (light != null) {
        drawRoundRect(
            Brush.verticalGradient(light, 0f, size.height),
            cornerRadius = CornerRadius(radius),
        )
        val inner =
            Size(
                (size.width - rim * 2).coerceAtLeast(0f),
                (size.height - rim * 2).coerceAtLeast(0f),
            )
        val innerRadius = CornerRadius((radius - rim).coerceAtLeast(0f))
        if (satin != null) {
            drawRoundRect(
                Brush.linearGradient(
                    listOf(satin.first, satin.second),
                    start = Offset(size.width - rim, rim),
                    end = Offset(rim, size.height - rim),
                ),
                topLeft = Offset(rim, rim),
                size = inner,
                cornerRadius = innerRadius,
            )
        } else {
            drawRoundRect(
                fill,
                topLeft = Offset(rim, rim),
                size = inner,
                cornerRadius = innerRadius,
            )
        }
    }
    val half = rim / 2
    drawRoundRect(
        outline,
        topLeft = Offset(half, half),
        size = Size(size.width - rim, size.height - rim),
        cornerRadius = CornerRadius((radius - half).coerceAtLeast(0f)),
        style = Stroke(rim),
    )
}

/**
 * ContrastSafeSatinDrawable's two ends: [face] washed toward white and toward black by up to
 * [strength], each stopping where [ink] would fall out of its contrast tier.
 */
internal fun satin(face: Int, ink: Int, strength: Float): Pair<Color, Color>? {
    if (strength <= 0f) return null
    return Color(endpoint(face, ink, AndroidColor.WHITE, strength)) to
        Color(endpoint(face, ink, AndroidColor.BLACK, strength))
}

private fun endpoint(face: Int, ink: Int, light: Int, strength: Float): Int {
    val fillLabel = ink == AndroidColor.WHITE || ink == AndroidColor.BLACK
    val contrast = { background: Int ->
        if (fillLabel) {
            labelContrast(ink, background)
        } else {
            ColorUtils.calculateContrast(ink, background)
        }
    }
    val floor = if (fillLabel) labelFloor(contrast(face)) else contrastFloor(contrast(face))
    for (alpha in Math.round(255 * strength.coerceIn(0f, 1f)) downTo 1) {
        val candidate = ColorUtils.blendARGB(face, light, alpha / 255f)
        if (contrast(candidate) >= floor) return candidate
    }
    return face
}

/** APCA lightness contrast, as the framework's satin drawable measures a white or black label. */
private fun labelContrast(ink: Int, face: Int): Double {
    val foreground = screenLuminance(ink)
    val background = screenLuminance(face)
    if (abs(background - foreground) < 0.0005) return 0.0
    val sapc =
        if (background > foreground) {
            (background.pow(0.56) - foreground.pow(0.57)) * 1.14
        } else {
            (foreground.pow(0.62) - background.pow(0.65)) * 1.14
        }
    return if (sapc < 0.1) 0.0 else (sapc - 0.027) * 100
}

private fun screenLuminance(color: Int): Double {
    val y =
        0.2126729 * (AndroidColor.red(color) / 255.0).pow(2.4) +
            0.7151522 * (AndroidColor.green(color) / 255.0).pow(2.4) +
            0.0721750 * (AndroidColor.blue(color) / 255.0).pow(2.4)
    return if (y > 0.022) y else y + (0.022 - y).pow(1.414)
}

private fun labelFloor(actual: Double): Double =
    doubleArrayOf(75.0, 67.5, 54.0).firstOrNull { actual >= it } ?: actual

private fun contrastFloor(actual: Double): Double =
    doubleArrayOf(7.0, 5.5, 4.5, 3.5, 3.0)
        .firstOrNull { actual >= it - 0.1 }
        ?.let { minOf(actual, it) } ?: actual
