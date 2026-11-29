/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3Api::class)

package com.android.systemui.common.ui.compose

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.android.internal.R as InternalR
import com.android.internal.graphics.drawable.AlphaQsFaces
import com.android.systemui.res.R
import com.android.systemui.shade.ui.ShadeSurfaceColors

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
    val glass: AlphaSliderGlass? = null,
    val thumbEdge: Color = Color.Unspecified,
    val terrace: AlphaSliderTerrace? = null,
    val filament: AlphaSliderFilament? = null,
    val catalog: AlphaSliderCatalog? = null,
) {
    fun trackCorner(trackSize: Dp): Dp = min(trackShape, trackSize / 2)

    fun gap(aosp: Dp): Dp =
        when {
            catalog != null -> catalog.track.gapDp.dp
            filament != null -> FilamentSegmentGap
            terrace != null -> 0.dp
            else -> thumbGap ?: aosp
        }

    /** How far a track's icons stay from the value: where that part of the track ends. */
    fun iconGap(aosp: Dp): Dp =
        when {
            catalog != null -> catalog.width / 2 + gap(aosp)
            thumbWidth == null || thumbGap == null -> aosp
            filament != null -> thumbAlong()!! / 2 + gap(aosp)
            else -> thumbWidth / 2 + gap(aosp)
        }

    /** With no gap the two parts of the track meet square under the thumb. */
    fun insideCorner(aosp: Dp): Dp =
        when {
            catalog != null -> if (gap(aosp) > 0.dp) SplitSegmentInsideCorner else 0.dp
            filament != null -> SplitSegmentInsideCorner
            terrace != null || thumbGap == 0.dp -> 0.dp
            else -> aosp
        }

    /** The thumb's width along the track that SystemUI draws, or null without a style. */
    fun thumbAlong(): Dp? =
        when {
            catalog != null -> catalog.width
            thumbWidth == null -> null
            filament != null -> maxOf(thumbWidth, FilamentThumbAlong)
            terrace != null && thumbWidth < 10.dp -> 12.dp
            else -> thumbWidth
        }

    /** The thumb's size: the style's width along the track, SystemUI's length across it. */
    fun thumbSize(aosp: DpSize, vertical: Boolean = false): DpSize {
        catalog?.let { return it.thumbSize(aosp, vertical) }
        val along = thumbAlong()
        return when {
            along == null -> aosp
            vertical -> aosp.copy(height = along)
            else -> aosp.copy(width = along)
        }
    }

    /** Whether the thumb is drawn here: M3 can only round it fully. */
    fun drawsThumb(thumb: DpSize): Boolean =
        catalog != null || thumbEdge != Color.Unspecified || bevel != null || glass != null ||
            terrace != null || filament != null || thumbShape < min(thumb.width, thumb.height) / 2

    /** [colors] for M3's track, which leaves its faces to the bevel when there is one. */
    fun foregroundColors(colors: SliderColors): SliderColors =
        if (catalog != null) catalog.foregroundColors(colors)
        else if (bevel == null) {
            if (thumbInk == Color.Unspecified) colors else colors.copy(thumbColor = thumbInk)
        } else
            colors.copy(
                thumbColor = bevel.knob,
                activeTickColor = bevel.activeInk,
                inactiveTickColor = bevel.wellInk,
            )

    fun trackColors(colors: SliderColors): SliderColors =
        if (catalog == null && bevel == null && glass == null && terrace == null && filament == null) {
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
 * Terrace's slider, also Channel's, Atmos's and Dashboard's own: a sunk well around a satin
 * conduit, painted by [own]. The well is [panel].
 */
@Immutable
data class AlphaSliderTerrace(val own: AlphaQsFaces, val panel: Color)

/**
 * Filament's A16 split-segment slider: the value cuts the track into two twin-filament segments
 * with a gap around a core-lit capsule thumb, painted by [own]. The unfilled segment is [panel].
 */
@Immutable
data class AlphaSliderFilament(val own: AlphaQsFaces, val panel: Color)

/**
 * Dashboard glass's own slider: split glass segments around a white key, painted by [own] in the
 * consumer's live [material].
 */
@Immutable
data class AlphaSliderGlass(val own: AlphaQsFaces, val material: AlphaGlassMaterial) {
    /** Hands [own] the coat and fallback it is drawn with now. */
    fun own(): AlphaQsFaces =
        own.apply {
            setGlass(
                material.coat,
                material.solid,
                material.reflection,
                material.glint,
                material.wellShare,
            )
        }
}

/** The split around Filament's thumb, past its edges. */
private val FilamentSegmentGap = 3.dp
/** The corners of split-gap track segments that face the thumb (2dp inner radius). */
internal val SplitSegmentInsideCorner = 2.dp
/** A side of a split track shorter than its two inside corners would be a sliver: it isn't drawn. */
internal val MinSplitSegment = SplitSegmentInsideCorner * 2
/** Filament's SystemUI capsule thumb: the Settings thumb is a 12dp handle on a 4dp rail. */
private val FilamentThumbAlong = 16.dp

/**
 * Alloy's slider material, the recipe of its Settings slider (settingslib_seekbar_track and
 * settingslib_seekbar_thumb in the Alloy overlay), painted by [own]: a sunk well, the raised value
 * over it and a bevelled [knob]. Active icons take [activeInk] (paired with the control fill) and
 * inactive ones take [wellInk]; a knob without a themed edge takes [outline].
 */
@Immutable
data class AlphaSliderBevel(
    val own: AlphaQsFaces,
    val wellInk: Color,
    val activeInk: Color,
    val knob: Color,
    val outline: Color,
)

/** check-alloy.py ties this to the overlay's 1dp rim and outline. */
private val Rim = 1.dp

/**
 * The slider of the QS style when [qs], drawn by QS, the brightness bars and the volume dialog's
 * side panel; otherwise the system slider, drawn by panels such as the volume sheet.
 */
@Composable
fun alphaSliderStyle(qs: Boolean = true): AlphaSliderStyle {
    val styled = booleanResource(R.bool.alpha_style_applied)
    val glass = alphaGlassMaterial()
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
        glass = glassSlider(glass),
        catalog = alphaSliderCatalog(glass, qs),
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
private fun glassSlider(material: AlphaGlassMaterial?): AlphaSliderGlass? {
    val own = alphaOwnLook()
    return if (material == null || own == null) null else AlphaSliderGlass(own, material)
}

@Composable
private fun filamentSlider(): AlphaSliderFilament? {
    val panel = colorResource(InternalR.color.alpha_role_panel)
    return alphaOwnLook()?.let { AlphaSliderFilament(it, panel) }
}

@Composable
private fun terraceSlider(): AlphaSliderTerrace? {
    val panel = colorResource(InternalR.color.alpha_role_panel)
    return alphaOwnLook()?.let { AlphaSliderTerrace(it, panel) }
}

@Composable
private fun alloyBevel(): AlphaSliderBevel? {
    val ink = colorResource(InternalR.color.alpha_role_text)
    val activeInk =
        colorResource(
            if (LocalAlphaCompanion.current) InternalR.color.alpha_role_on_companion
            else InternalR.color.alpha_role_on_control
        )
    val outline = colorResource(R.color.alpha_alloy_outline_inactive)
    return alphaOwnLook()?.let { AlphaSliderBevel(it, ink, activeInk, Color.White, outline) }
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
    vertical: Boolean = false,
): Modifier {
    style.catalog?.let { return it.thumb(this, thumb, enabled, vertical) }
    if (!style.drawsThumb(thumb)) return this
    style.filament?.let { filament ->
        return drawBehind {
            drawIntoCanvas {
                filament.own.drawOwnThumb(
                    it.nativeCanvas,
                    size.width,
                    size.height,
                    style.thumbShape.toPx(),
                    colors.disabledThumbColor.toArgb(),
                    0,
                    enabled,
                    false,
                )
            }
        }
    }
    style.terrace?.let { terrace ->
        return drawBehind {
            drawIntoCanvas {
                terrace.own.drawOwnThumb(
                    it.nativeCanvas,
                    size.width,
                    size.height,
                    style.thumbShape.toPx(),
                    colors.disabledThumbColor.toArgb(),
                    0,
                    enabled,
                    false,
                )
            }
        }
    }
    style.glass?.let { glass ->
        return drawBehind {
            drawIntoCanvas {
                glass.own().drawOwnThumb(
                    it.nativeCanvas,
                    size.width,
                    size.height,
                    style.thumbShape.toPx(),
                    colors.disabledThumbColor.toArgb(),
                    style.thumbEdge.toArgb(),
                    enabled,
                    false,
                )
            }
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
            drawIntoCanvas {
                bevel.own.drawOwnThumb(
                    it.nativeCanvas,
                    size.width,
                    size.height,
                    style.thumbShape.toPx(),
                    0,
                    (if (style.thumbEdge != Color.Unspecified) style.thumbEdge else bevel.outline)
                        .toArgb(),
                    enabled,
                    held,
                )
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
    /**
     * A track with no thumb: a split track keeps its gap but makes no room for a thumb, and a lit
     * part with an outline closes it at its end.
     */
    thumbless: Boolean = false,
    /** A catalog track's corner, when the slider sets its own rather than the shape's button. */
    catalogCorner: Dp? = null,
): Modifier {
    style.catalog?.let {
        return it.track(this, state, enabled, vertical, handleInset, thumbless, catalogCorner)
    }
    style.filament?.let { filament ->
        return drawBehind {
            val fraction = state.coercedValueAsFraction
            val reversed = vertical || layoutDirection == LayoutDirection.Rtl
            val length = if (vertical) size.height else size.width
            val inset = handleInset.toPx().coerceAtMost(length / 2)
            val split = (length * if (reversed) 1 - fraction else fraction).coerceIn(inset, length - inset)
            drawIntoCanvas {
                filament.own.drawOwnTrack(
                    it.nativeCanvas,
                    size.width,
                    size.height,
                    vertical,
                    layoutDirection == LayoutDirection.Rtl,
                    fraction,
                    split,
                    if (thumbless) 0f
                    else ((style.thumbAlong() ?: 0.dp) / 2 + style.gap(0.dp)).toPx(),
                    corner.toPx(),
                    SplitSegmentInsideCorner.toPx(),
                    MinSplitSegment.toPx(),
                    (if (enabled) colors.activeTrackColor else colors.disabledActiveTrackColor)
                        .toArgb(),
                    (if (enabled) filament.panel else colors.disabledInactiveTrackColor).toArgb(),
                    colors.activeTickColor.toArgb(),
                    enabled,
                    thumbless,
                )
            }
        }
    }
    style.terrace?.let { terrace ->
        return drawBehind {
            drawIntoCanvas {
                terrace.own.drawOwnTrack(
                    it.nativeCanvas,
                    size.width,
                    size.height,
                    vertical,
                    layoutDirection == LayoutDirection.Rtl,
                    state.coercedValueAsFraction,
                    0f,
                    0f,
                    corner.toPx(),
                    0f,
                    0f,
                    (if (enabled) colors.activeTrackColor else colors.disabledActiveTrackColor)
                        .toArgb(),
                    (if (enabled) terrace.panel else colors.disabledInactiveTrackColor).toArgb(),
                    colors.activeTickColor.toArgb(),
                    enabled,
                    thumbless,
                )
            }
        }
    }
    style.glass?.let { glass ->
        return drawBehind {
            val fraction = state.coercedValueAsFraction
            val reversed = vertical || layoutDirection == LayoutDirection.Rtl
            val length = if (vertical) size.height else size.width
            val inset = handleInset.toPx().coerceAtMost(length / 2)
            val split =
                (length * if (reversed) 1 - fraction else fraction).coerceIn(inset, length - inset)
            drawIntoCanvas {
                glass.own().drawOwnTrack(
                    it.nativeCanvas,
                    size.width,
                    size.height,
                    vertical,
                    layoutDirection == LayoutDirection.Rtl,
                    fraction,
                    split,
                    if (thumbless) 0f
                    else ((style.thumbWidth ?: 0.dp) / 2 + (style.thumbGap ?: 0.dp)).toPx(),
                    corner.toPx(),
                    SplitSegmentInsideCorner.toPx(),
                    MinSplitSegment.toPx(),
                    (if (enabled) colors.activeTrackColor else colors.disabledActiveTrackColor)
                        .toArgb(),
                    // Enabled, the unlit part is the glass's own panel coat.
                    colors.disabledInactiveTrackColor.toArgb(),
                    colors.activeTickColor.toArgb(),
                    enabled,
                    thumbless,
                )
            }
        }
    }
    val bevel = style.bevel ?: return this
    return drawBehind {
        drawIntoCanvas {
            bevel.own.drawOwnTrack(
                it.nativeCanvas,
                size.width,
                size.height,
                vertical,
                layoutDirection == LayoutDirection.Rtl,
                state.coercedValueAsFraction,
                0f,
                0f,
                corner.toPx(),
                0f,
                0f,
                colors.activeTrackColor.toArgb(),
                0,
                colors.activeTickColor.toArgb(),
                enabled,
                thumbless,
            )
        }
    }
}
