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
import androidx.compose.ui.graphics.drawscope.clipPath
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
import com.android.internal.graphics.alpha.AlphaPalette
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
    val terrace: AlphaSliderTerrace? = null,
    val filament: AlphaSliderFilament? = null,
) {
    fun trackCorner(trackSize: Dp): Dp = min(trackShape, trackSize / 2)

    fun gap(aosp: Dp): Dp =
        when {
            filament != null -> FilamentSegmentGap
            terrace != null -> 0.dp
            else -> thumbGap ?: aosp
        }

    /** How far a track's icons stay from the value: where that part of the track ends. */
    fun iconGap(aosp: Dp): Dp =
        when {
            thumbWidth == null || thumbGap == null -> aosp
            filament != null -> thumbAlong()!! / 2 + gap(aosp)
            else -> thumbWidth / 2 + gap(aosp)
        }

    /** With no gap the two parts of the track meet square under the thumb. */
    fun insideCorner(aosp: Dp): Dp =
        when {
            filament != null -> SplitSegmentInsideCorner
            terrace != null || thumbGap == 0.dp -> 0.dp
            else -> aosp
        }

    /** The thumb's width along the track that SystemUI draws, or null without a style. */
    fun thumbAlong(): Dp? =
        when {
            thumbWidth == null -> null
            filament != null -> maxOf(thumbWidth, FilamentThumbAlong)
            terrace != null && thumbWidth < 10.dp -> 12.dp
            else -> thumbWidth
        }

    /** The thumb's size: the style's width along the track, SystemUI's length across it. */
    fun thumbSize(aosp: DpSize, vertical: Boolean = false): DpSize {
        val along = thumbAlong()
        return when {
            along == null -> aosp
            vertical -> aosp.copy(height = along)
            else -> aosp.copy(width = along)
        }
    }

    /** Whether the thumb is drawn here: M3 can only round it fully. */
    fun drawsThumb(thumb: DpSize): Boolean =
        thumbEdge != Color.Unspecified || bevel != null || glass != null || terrace != null ||
            filament != null || thumbShape < min(thumb.width, thumb.height) / 2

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
        if (bevel == null && glass == null && terrace == null && filament == null) {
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

@Immutable
data class AlphaSliderTerrace(
    val well: Color,
    val edge: Color,
    val panel: Color,
    val control: Color,
    val onControl: Color,
)

/**
 * Filament's A16 split-segment slider: the value cuts the track into two twin-filament segments
 * with a gap around a core-lit capsule thumb. Each segment keeps the palette's track fill, so its
 * icon keeps its contrast, under a 2dp tinted outer contour and a fine concentric inner filament.
 */
@Immutable
data class AlphaSliderFilament(
    val edge: Color,
    val line: Color,
    val accent: Color,
    val panel: Color,
    val control: Color,
)

/** The split around Filament's thumb, past its edges. */
private val FilamentSegmentGap = 3.dp
/** The corners of split-gap track segments that face the thumb (2dp inner radius). */
private val SplitSegmentInsideCorner = 2.dp
/** Filament's SystemUI capsule thumb: the Settings thumb is a 12dp handle on a 4dp rail. */
private val FilamentThumbAlong = 16.dp

internal data class FilamentThumbColors(
    val body: Color,
    val border: Color,
)

internal data class FilamentSegmentColors(
    val fill: Color,
    val outerBorder: Color,
    val innerFilament: Color,
)

internal fun filamentThumbColors(panel: Int, control: Int): FilamentThumbColors =
    FilamentThumbColors(
        body = Color(ColorUtils.blendARGB(panel, control, 0.45f)),
        border = Color(ColorUtils.blendARGB(control, AndroidColor.WHITE, 0.65f)),
    )

internal fun filamentSegmentColors(
    face: Int,
    edge: Int,
    line: Int,
    accent: Int,
    active: Boolean,
    enabled: Boolean,
): FilamentSegmentColors {
    if (!enabled) {
        return FilamentSegmentColors(
            fill = Color(face),
            outerBorder = Color(ColorUtils.blendARGB(face, edge, 0.30f)),
            innerFilament = Color(ColorUtils.blendARGB(face, edge, 0.18f)),
        )
    }
    if (active) {
        return FilamentSegmentColors(
            fill = Color(face),
            outerBorder = Color(ColorUtils.blendARGB(accent, AndroidColor.WHITE, 0.60f)),
            innerFilament = Color(0x6BFFFFFF),
        )
    }
    return FilamentSegmentColors(
        fill = Color(face),
        outerBorder = Color(ColorUtils.blendARGB(edge, accent, 0.28f)),
        innerFilament = Color(ColorUtils.blendARGB(line, 0x00000000, 0.35f)),
    )
}

internal fun DrawScope.drawFilamentFace(
    rect: Rect,
    tl: CornerRadius,
    tr: CornerRadius,
    br: CornerRadius,
    bl: CornerRadius,
    colors: FilamentSegmentColors,
    active: Boolean,
) {
    if (rect.width < 1f || rect.height < 1f) return
    val roundRect = RoundRect(rect, tl, tr, br, bl)
    val path = Path().apply { addRoundRect(roundRect) }
    clipPath(path) {
        drawPath(path, colors.fill)
        val outerStroke = 2.dp.toPx()
        drawPath(path, colors.outerBorder, style = Stroke(outerStroke * 2f))
        val gap = 3.5.dp.toPx()
        val innerInset = outerStroke + gap
        if (rect.width > innerInset * 2f && rect.height > innerInset * 2f) {
            val innerRect =
                RoundRect(
                    rect =
                        Rect(
                            rect.left + innerInset,
                            rect.top + innerInset,
                            rect.right - innerInset,
                            rect.bottom - innerInset,
                        ),
                    topLeft = shrinkCorner(tl, innerInset),
                    topRight = shrinkCorner(tr, innerInset),
                    bottomRight = shrinkCorner(br, innerInset),
                    bottomLeft = shrinkCorner(bl, innerInset),
                )
            val innerPath = Path().apply { addRoundRect(innerRect) }
            val innerWidth = if (active) 1.5.dp.toPx() else 1.dp.toPx()
            drawPath(innerPath, colors.innerFilament, style = Stroke(innerWidth))
        }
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
        terrace =
            if (
                styled &&
                    (booleanResource(R.bool.alpha_style_terrace) ||
                        booleanResource(R.bool.alpha_style_channel) ||
                        booleanResource(R.bool.alpha_style_atmos) ||
                        booleanResource(R.bool.alpha_style_dashboard))
            )
                terraceSlider()
            else null,
        filament =
            if (styled && booleanResource(R.bool.alpha_style_filament)) filamentSlider() else null,
    )
}

@Composable
private fun filamentSlider(): AlphaSliderFilament =
    AlphaSliderFilament(
        edge = colorResource(InternalR.color.alpha_role_boundary),
        line = colorResource(InternalR.color.alpha_role_line),
        accent = colorResource(InternalR.color.alpha_role_accent),
        panel = colorResource(InternalR.color.alpha_role_panel),
        control = colorResource(InternalR.color.alpha_role_control),
    )

@Composable
private fun terraceSlider(): AlphaSliderTerrace =
    AlphaSliderTerrace(
        well = colorResource(InternalR.color.alpha_role_inset),
        edge = colorResource(InternalR.color.alpha_role_boundary),
        panel = colorResource(InternalR.color.alpha_role_panel),
        control = colorResource(InternalR.color.alpha_role_control),
        onControl = colorResource(InternalR.color.alpha_role_on_control),
    )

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
    style.filament?.let { filament ->
        return drawBehind {
            val radius = minOf(style.thumbShape.toPx(), size.minDimension / 2)
            if (!enabled) {
                drawRoundRect(colors.disabledThumbColor, cornerRadius = CornerRadius(radius))
                return@drawBehind
            }
            val colorsOf = filamentThumbColors(filament.panel.toArgb(), filament.control.toArgb())
            drawRoundRect(colorsOf.body, cornerRadius = CornerRadius(radius))
            val border = 2.dp.toPx()
            drawRoundRect(
                colorsOf.border,
                topLeft = Offset(border / 2f, border / 2f),
                size =
                    Size(
                        (size.width - border).coerceAtLeast(0f),
                        (size.height - border).coerceAtLeast(0f),
                    ),
                cornerRadius = CornerRadius((radius - border / 2f).coerceAtLeast(0f)),
                style = Stroke(border),
            )
            // The core runs across the track, lit by a soft halo of itself.
            val acrossX = size.width < size.height
            val coreThin = 4.dp.toPx().coerceAtMost(size.minDimension * 0.4f)
            val coreLong =
                (size.maxDimension * 0.45f).coerceIn(10.dp.toPx(), 22.dp.toPx())
            val coreW = if (acrossX) coreThin else coreLong
            val coreH = if (acrossX) coreLong else coreThin
            val glow = 2.dp.toPx()
            drawRoundRect(
                Color.White.copy(alpha = 0.32f),
                topLeft =
                    Offset((size.width - coreW) / 2f - glow, (size.height - coreH) / 2f - glow),
                size = Size(coreW + 2f * glow, coreH + 2f * glow),
                cornerRadius = CornerRadius(minOf(coreW, coreH) / 2f + glow),
            )
            drawRoundRect(
                Color.White,
                topLeft = Offset((size.width - coreW) / 2f, (size.height - coreH) / 2f),
                size = Size(coreW, coreH),
                cornerRadius = CornerRadius(minOf(coreW, coreH) / 2f),
            )
        }
    }
    style.terrace?.let { terrace ->
        return drawBehind {
            val radius = minOf(style.thumbShape.toPx(), size.minDimension / 2)
            if (!enabled) {
                drawRoundRect(
                    colors.disabledThumbColor,
                    cornerRadius = CornerRadius(radius),
                )
                return@drawBehind
            }
            val body =
                Color(
                    ColorUtils.blendARGB(
                        terrace.panel.toArgb(),
                        terrace.control.toArgb(),
                        0.70f,
                    )
                )
            drawRoundRect(body, cornerRadius = CornerRadius(radius))
            val border = 2.dp.toPx()
            drawRoundRect(
                Color.White,
                topLeft = Offset(border / 2f, border / 2f),
                size =
                    Size(
                        (size.width - border).coerceAtLeast(0f),
                        (size.height - border).coerceAtLeast(0f),
                    ),
                cornerRadius = CornerRadius((radius - border / 2f).coerceAtLeast(0f)),
                style = Stroke(border),
            )
            val horizontalThumb = size.width > size.height
            val coreWidth =
                if (horizontalThumb) {
                    (size.width * 0.45f).coerceIn(10.dp.toPx(), 18.dp.toPx())
                } else {
                    4.dp.toPx().coerceAtMost(size.width * 0.4f)
                }
            val coreHeight =
                if (horizontalThumb) {
                    4.dp.toPx().coerceAtMost(size.height * 0.4f)
                } else {
                    (size.height * 0.45f).coerceIn(10.dp.toPx(), 18.dp.toPx())
                }
            val coreRadius = minOf(coreWidth, coreHeight) / 2f
            drawRoundRect(
                Color.White,
                topLeft = Offset((size.width - coreWidth) / 2f, (size.height - coreHeight) / 2f),
                size = Size(coreWidth, coreHeight),
                cornerRadius = CornerRadius(coreRadius),
            )
        }
    }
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
    /** How far a handle wider than M3's thumb slot keeps from the track's ends. */
    handleInset: Dp = 0.dp,
): Modifier {
    style.filament?.let { filament ->
        return drawBehind {
            val fraction = state.coercedValueAsFraction
            val reversed = vertical || layoutDirection == LayoutDirection.Rtl
            val length = if (vertical) size.height else size.width
            val inset = handleInset.toPx().coerceAtMost(length / 2)
            val split = (length * if (reversed) 1 - fraction else fraction).coerceIn(inset, length - inset)
            val cut = ((style.thumbAlong() ?: 0.dp) / 2 + style.gap(0.dp)).toPx()
            val outer = corner.toPx()
            val inside = SplitSegmentInsideCorner.toPx()
            val active =
                filamentSegmentColors(
                    face = (if (enabled) colors.activeTrackColor else colors.disabledActiveTrackColor)
                        .toArgb(),
                    edge = filament.edge.toArgb(),
                    line = filament.line.toArgb(),
                    accent = filament.accent.toArgb(),
                    active = true,
                    enabled = enabled,
                )
            val inactive =
                filamentSegmentColors(
                    face =
                        (if (enabled) colors.inactiveTrackColor
                            else colors.disabledInactiveTrackColor)
                            .toArgb(),
                    edge = filament.edge.toArgb(),
                    line = filament.line.toArgb(),
                    accent = filament.accent.toArgb(),
                    active = false,
                    enabled = enabled,
                )
            // The start segment runs from the track's start, so its outer corners are there.
            fun segment(start: Float, end: Float, isActive: Boolean, atStart: Boolean) {
                if (end - start < 1f) return
                val rect =
                    if (vertical) Rect(0f, start, size.width, end)
                    else Rect(start, 0f, end, size.height)
                val half = minOf(rect.width, rect.height) / 2f
                val o = CornerRadius(minOf(outer, half))
                val i = CornerRadius(minOf(inside, half))
                val (tl, tr, br, bl) =
                    when {
                        vertical && atStart -> listOf(o, o, i, i)
                        vertical -> listOf(i, i, o, o)
                        atStart -> listOf(o, i, i, o)
                        else -> listOf(i, o, o, i)
                    }
                drawFilamentFace(
                    rect,
                    tl,
                    tr,
                    br,
                    bl,
                    if (isActive) active else inactive,
                    isActive,
                )
            }
            segment(0f, (split - cut).coerceIn(0f, length), !reversed, atStart = true)
            segment((split + cut).coerceIn(0f, length), length, reversed, atStart = false)
        }
    }
    style.terrace?.let { terrace ->
        return drawBehind {
            val radius = corner.toPx()
            val fraction = state.coercedValueAsFraction
            val wellFill =
                if (enabled) {
                    Color(
                        ColorUtils.blendARGB(
                            terrace.well.toArgb(),
                            0xFF000000.toInt(),
                            0.18f,
                        )
                    )
                } else {
                    colors.disabledInactiveTrackColor
                }
            val wellRim =
                Color(
                    ColorUtils.blendARGB(
                        terrace.well.toArgb(),
                        terrace.edge.toArgb(),
                        if (enabled) 0.55f else 0.28f,
                    )
                )
            drawRoundRect(wellFill, cornerRadius = CornerRadius(radius))
            val stroke = 1.5.dp.toPx()
            drawRoundRect(
                wellRim,
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size =
                    Size(
                        (size.width - stroke).coerceAtLeast(0f),
                        (size.height - stroke).coerceAtLeast(0f),
                    ),
                cornerRadius = CornerRadius((radius - stroke / 2f).coerceAtLeast(0f)),
                style = Stroke(stroke),
            )
            val conduitInset = 4.dp.toPx()
            val innerWidth = (size.width - 2f * conduitInset).coerceAtLeast(0f)
            val innerHeight = (size.height - 2f * conduitInset).coerceAtLeast(0f)
            val innerRadius = CornerRadius((radius - conduitInset).coerceAtLeast(3.dp.toPx()))
            val activeRect =
                when {
                    vertical -> {
                        val fillH = innerHeight * fraction
                        Rect(
                            conduitInset,
                            size.height - conduitInset - fillH,
                            size.width - conduitInset,
                            size.height - conduitInset,
                        )
                    }
                    layoutDirection == LayoutDirection.Rtl -> {
                        val fillW = innerWidth * fraction
                        Rect(
                            size.width - conduitInset - fillW,
                            conduitInset,
                            size.width - conduitInset,
                            size.height - conduitInset,
                        )
                    }
                    else -> {
                        val fillW = innerWidth * fraction
                        Rect(
                            conduitInset,
                            conduitInset,
                            conduitInset + fillW,
                            size.height - conduitInset,
                        )
                    }
                }
            val innerPath =
                Path().apply {
                    addRoundRect(
                        RoundRect(
                            Rect(
                                conduitInset,
                                conduitInset,
                                size.width - conduitInset,
                                size.height - conduitInset,
                            ),
                            innerRadius,
                        )
                    )
                }
            clipPath(innerPath) {
                clipRect(activeRect.left, activeRect.top, activeRect.right, activeRect.bottom) {
                    if (enabled) {
                        val activeFace = colors.activeTrackColor.toArgb()
                        val activeStops = satin(activeFace, terrace.onControl.toArgb(), 0.18f)
                        drawRoundRect(
                            Brush.verticalGradient(
                                listOf(
                                    activeStops?.first ?: colors.activeTrackColor,
                                    activeStops?.second ?: colors.activeTrackColor,
                                )
                            ),
                            topLeft = Offset(conduitInset, conduitInset),
                            size = Size(innerWidth, innerHeight),
                            cornerRadius = innerRadius,
                        )
                        val innerRim = 1.dp.toPx()
                        drawRoundRect(
                            Brush.verticalGradient(
                                listOf(Color(0x66FFFFFF), Color(0x26000000)),
                                startY = conduitInset,
                                endY = size.height - conduitInset,
                            ),
                            topLeft =
                                Offset(conduitInset + innerRim / 2f, conduitInset + innerRim / 2f),
                            size =
                                Size(
                                    (innerWidth - innerRim).coerceAtLeast(0f),
                                    (innerHeight - innerRim).coerceAtLeast(0f),
                                ),
                            cornerRadius =
                                CornerRadius((innerRadius.x - innerRim / 2f).coerceAtLeast(0f)),
                            style = Stroke(innerRim),
                        )
                    } else {
                        drawRoundRect(
                            colors.disabledActiveTrackColor,
                            topLeft = Offset(conduitInset, conduitInset),
                            size = Size(innerWidth, innerHeight),
                            cornerRadius = innerRadius,
                        )
                    }
                }
            }
        }
    }
    style.glass?.let { glass ->
        return drawBehind {
            val outer = corner.toPx()
            val inside = SplitSegmentInsideCorner.toPx()
            val fraction = state.coercedValueAsFraction
            val reversed = vertical || layoutDirection == LayoutDirection.Rtl
            val length = if (vertical) size.height else size.width
            val split = length * if (reversed) 1 - fraction else fraction
            val gap = ((style.thumbWidth ?: 0.dp) / 2 + (style.thumbGap ?: 0.dp)).toPx()
            fun segment(start: Float, end: Float, active: Boolean, atStart: Boolean) {
                if (end <= start) return
                val rect =
                    if (vertical) Rect(0f, start, size.width, end)
                    else Rect(start, 0f, end, size.height)
                val half = minOf(rect.width, rect.height) / 2f
                val o = CornerRadius(minOf(outer, half))
                val i = CornerRadius(minOf(inside, half))
                val (tl, tr, br, bl) =
                    when {
                        vertical && atStart -> listOf(o, o, i, i)
                        vertical -> listOf(i, i, o, o)
                        atStart -> listOf(o, i, i, o)
                        else -> listOf(i, o, o, i)
                    }
                val segPath = Path().apply { addRoundRect(RoundRect(rect, tl, tr, br, bl)) }
                drawGlassFace(
                    segPath,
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
            segment(0f, (split - gap).coerceIn(0f, length), !reversed, atStart = true)
            segment((split + gap).coerceIn(0f, length), length, reversed, atStart = false)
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
    val red = light == AndroidColor.WHITE && AlphaPalette.isRed(face)
    for (alpha in Math.round(255 * strength.coerceIn(0f, 1f)) downTo 1) {
        val candidate = ColorUtils.blendARGB(face, light, alpha / 255f)
        if (red && !AlphaPalette.isRed(candidate)) continue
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
