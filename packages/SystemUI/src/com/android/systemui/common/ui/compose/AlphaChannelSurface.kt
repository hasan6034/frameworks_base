/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.common.ui.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.internal.R as InternalR
import com.android.internal.graphics.ColorUtils
import com.android.systemui.res.R
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Composable
@ReadOnlyComposable
fun isAlphaChannel(): Boolean =
    booleanResource(R.bool.alpha_style_applied) && booleanResource(R.bool.alpha_style_channel)

internal data class ChannelSurfaceColors(
    val bodyTop: Color,
    val bodyBottom: Color,
    val chamberFill: Color,
    val outerRim: Color,
    val topGlint: Color,
    val conduitRimTop: Color,
    val conduitRimBottom: Color,
)

internal fun channelColors(
    face: Int,
    foreground: Int,
    edge: Int,
    active: Boolean,
    enabled: Boolean,
): ChannelSurfaceColors {
    if (!enabled) {
        return ChannelSurfaceColors(
            bodyTop = Color(face),
            bodyBottom = Color(face),
            chamberFill = Color(face),
            outerRim = Color(ColorUtils.blendARGB(face, edge, 0.28f)),
            topGlint = Color(ColorUtils.blendARGB(face, 0xFFFFFFFF.toInt(), 0.10f)),
            conduitRimTop = Color(ColorUtils.blendARGB(face, edge, 0.30f)),
            conduitRimBottom = Color(ColorUtils.blendARGB(face, 0xFFFFFFFF.toInt(), 0.10f)),
        )
    }
    if (active) {
        val body = satin(face, foreground, 0.14f)
        val chamber = satin(face, foreground, 0.22f)
        val recessed = chamber?.second ?: Color(face)
        val canDarken = recessed.toArgb() != face
        return ChannelSurfaceColors(
            bodyTop = (if (canDarken) body?.first else chamber?.first) ?: Color(face),
            bodyBottom = (if (canDarken) Color(face) else body?.first) ?: Color(face),
            chamberFill = recessed,
            outerRim = Color(ColorUtils.blendARGB(face, 0xFFFFFFFF.toInt(), 0.44f)),
            topGlint = Color(ColorUtils.blendARGB(face, 0xFFFFFFFF.toInt(), 0.54f)),
            conduitRimTop = Color(ColorUtils.blendARGB(face, 0xFFFFFFFF.toInt(), 0.58f)),
            conduitRimBottom = Color(ColorUtils.blendARGB(face, 0xFF000000.toInt(), 0.24f)),
        )
    }
    val body = satin(face, foreground, 0.12f)
    val chamber = satin(face, foreground, 0.20f)
    val recessed = chamber?.second ?: Color(face)
    val canDarken = recessed.toArgb() != face
    return ChannelSurfaceColors(
        bodyTop = (if (canDarken) body?.first else chamber?.first) ?: Color(face),
        bodyBottom = (if (canDarken) Color(face) else body?.first) ?: Color(face),
        chamberFill = recessed,
        outerRim = Color(ColorUtils.blendARGB(face, edge, 0.46f)),
        topGlint = Color(ColorUtils.blendARGB(face, 0xFFFFFFFF.toInt(), 0.24f)),
        conduitRimTop = Color(ColorUtils.blendARGB(face, edge, 0.52f)),
        conduitRimBottom = Color(ColorUtils.blendARGB(face, 0xFFFFFFFF.toInt(), 0.22f)),
    )
}

/**
 * Channel's Split-Chamber & Orbital Conduit (Option B) inside the owner's shape:
 * - 135° contrast-bounded tonal surface with a 1.5dp perimeter contour rim and 1dp top glint.
 * - On 1x1 tiles and square toggle wells: a centered recessed Orbital Conduit Ring around the
 *   glyph, as round as the tile's corner carried in to it and never squarer than a control.
 * - On 2x1 connectivity tiles without a separate inner toggle box: a full-height leading
 *   Split-Chamber separated by a 1.5dp structural seam.
 */
@Composable
fun Modifier.alphaChannelSurface(
    shape: Shape,
    face: Color,
    foreground: Color,
    active: Boolean = false,
    enabled: Boolean = true,
    hasInnerTarget: Boolean = false,
): Modifier {
    if (!isAlphaChannel()) return this
    val edge = colorResource(InternalR.color.alpha_role_boundary)
    val controlCorner = dimensionResource(InternalR.dimen.alpha_shape_control)
    val fill = face.copy(alpha = 1f)
    val colors =
        remember(fill, foreground, edge, active, enabled) {
            channelColors(
                face = fill.toArgb(),
                foreground = foreground.toArgb(),
                edge = edge.toArgb(),
                active = active,
                enabled = enabled,
            )
        }
    return drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this@drawWithCache)
        val outerPath = Path().apply { addOutline(outline) }
        val rim = 1.dp.toPx()
        val isSquareWell =
            !hasInnerTarget &&
                abs(size.width - size.height) <= size.minDimension * 0.22f &&
                size.minDimension >= 46.dp.toPx()
        val isSplitChamber =
            !hasInnerTarget &&
                !isSquareWell &&
                size.height in 52.dp.toPx()..96.dp.toPx() &&
                size.width in (size.height * 1.65f)..(size.height * 3.4f)
        val chamberWidth = 60.dp.toPx().coerceAtMost(size.width * 0.38f)
        val orbitalRadius = size.minDimension * 0.30f
        val tileCorner = (outline as? Outline.Rounded)?.roundRect?.topLeftCornerRadius?.x ?: 0f
        val orbitalInset = size.minDimension / 2f - orbitalRadius
        val orbitalCorner =
            min(
                max(controlCorner.toPx(), min(tileCorner, size.minDimension / 2f) - orbitalInset),
                orbitalRadius,
            )
        onDrawBehind {
            clipPath(outerPath) {
                drawPath(
                    outerPath,
                    Brush.linearGradient(
                        colors = listOf(colors.bodyTop, colors.bodyBottom),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    ),
                )
                if (isSquareWell) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val shadow = (orbitalRadius - 1.25f * rim).coerceAtLeast(1f)
                    val shadowCorner = max(orbitalCorner - (orbitalRadius - shadow), 0f)
                    drawRoundRect(
                        color = colors.chamberFill,
                        topLeft = center - Offset(orbitalRadius, orbitalRadius),
                        size = Size(2f * orbitalRadius, 2f * orbitalRadius),
                        cornerRadius = CornerRadius(orbitalCorner),
                    )
                    drawRoundRect(
                        color = Color(0x33000000),
                        topLeft = center - Offset(shadow, shadow),
                        size = Size(2f * shadow, 2f * shadow),
                        cornerRadius = CornerRadius(shadowCorner),
                        style = Stroke(2.5f * rim),
                    )
                    drawRoundRect(
                        brush =
                            Brush.verticalGradient(
                                colors = listOf(colors.conduitRimTop, colors.conduitRimBottom),
                                startY = center.y - orbitalRadius,
                                endY = center.y + orbitalRadius,
                            ),
                        topLeft = center - Offset(orbitalRadius, orbitalRadius),
                        size = Size(2f * orbitalRadius, 2f * orbitalRadius),
                        cornerRadius = CornerRadius(orbitalCorner),
                        style = Stroke(1.5f * rim),
                    )
                } else if (isSplitChamber) {
                    val rtl = layoutDirection == LayoutDirection.Rtl
                    val chamberLeft = if (rtl) size.width - chamberWidth else 0f
                    val seamX = if (rtl) size.width - chamberWidth else chamberWidth
                    val shadowX = if (rtl) seamX + 1.25f * rim else seamX - 1.25f * rim
                    drawRect(
                        color = colors.chamberFill,
                        topLeft = Offset(chamberLeft, 0f),
                        size = Size(chamberWidth, size.height),
                    )
                    drawLine(
                        color = Color(0x2E000000),
                        start = Offset(shadowX, 0f),
                        end = Offset(shadowX, size.height),
                        strokeWidth = 2.5f * rim,
                    )
                    drawLine(
                        brush =
                            Brush.verticalGradient(
                                colors = listOf(colors.conduitRimTop, colors.conduitRimBottom),
                                startY = 0f,
                                endY = size.height,
                            ),
                        start = Offset(seamX, 0f),
                        end = Offset(seamX, size.height),
                        strokeWidth = 1.5f * rim,
                    )
                }
                drawPath(
                    outerPath,
                    Brush.verticalGradient(
                        colors = listOf(colors.topGlint, Color.Transparent),
                        startY = 0f,
                        endY = (size.height * 0.45f).coerceAtLeast(1f),
                    ),
                    style = Stroke(2 * rim),
                )
                drawPath(outerPath, colors.outerRim, style = Stroke(3 * rim))
            }
        }
    }
}
