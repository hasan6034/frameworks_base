/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.settingslib.spa.framework.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Alloy's row bevel, in the same numbers [alloy_overlays.face] and [alloy_overlays.row] write.
 * check-alloy.py fails if those literals move and this object does not.
 */
internal object AlloyBevel {
    /** Inset of a face from a group's outer edge. */
    val RowInset = 5.dp

    /** Inset of a face from an open edge. Two of these are the gap of tray between faces. */
    val RowJoint = 2.5.dp

    /** Rim, the face inset inside it, and the outline. */
    val Rim = 1.dp
}

/**
 * The shade under a Terrace group. The card keeps its place; the ledge is the bottom
 * corners extruded by [SettingsStyle.groupLedge], with the card clipped back out.
 */
internal fun Modifier.groupLedge(
    style: SettingsStyle,
    enabled: Boolean,
    bottomRadius: Dp,
): Modifier {
    if (!enabled || style.groupLedge <= 0.dp || style.groupLedgeColor.alpha <= 0f) return this
    return drawBehind {
        val ledge = style.groupLedge.toPx()
        val radius = bottomRadius.toPx()
        val cardBottom = size.height - ledge
        val corners = CornerRadius(radius)
        val card = Path().apply {
            addRoundRect(
                RoundRect(
                    0f, cardBottom - radius, size.width, cardBottom,
                    bottomLeftCornerRadius = corners,
                    bottomRightCornerRadius = corners,
                )
            )
        }
        val extruded = Path().apply {
            addRoundRect(
                RoundRect(
                    0f, cardBottom - radius, size.width, size.height,
                    bottomLeftCornerRadius = corners,
                    bottomRightCornerRadius = corners,
                )
            )
        }
        val visible = Path().apply { op(extruded, card, PathOperation.Difference) }
        drawPath(visible, style.groupLedgeColor)
    }
}

/**
 * One Alloy row face: a top-lit rim, the panel inset by the rim, a satin wash along the
 * drawable's top-right to bottom-left, and a 1dp outline. A disabled row keeps the rim and
 * drops the satin, as the generator's disabled face does.
 */
internal fun Modifier.alloyRow(style: SettingsStyle, enabled: Boolean): Modifier =
    bevelFace(style, style.faceRadius, style.groupFill, enabled)

/**
 * Alloy's bevel at [radius]: a top-lit rim, [fill] inset by the rim, the satin wash, and the
 * outline. A disabled face keeps the rim and drops the satin.
 */
internal fun Modifier.bevelFace(
    style: SettingsStyle,
    radius: Dp,
    fill: Color,
    enabled: Boolean,
    ink: Color = style.alloyInk,
): Modifier = drawBehind { drawBevelFace(style, Offset.Zero, size, radius.toPx(), fill, enabled, ink) }

/** [bevelFace] for a face of [faceSize] at [topLeft], such as a switch's track or handle. */
internal fun DrawScope.drawBevelFace(
    style: SettingsStyle,
    topLeft: Offset,
    faceSize: Size,
    radiusPx: Float,
    fill: Color,
    enabled: Boolean,
    ink: Color = style.alloyInk,
) {
    if (!fill.isSpecified) return
    translate(topLeft.x, topLeft.y) {
        val corner = CornerRadius(radiusPx, radiusPx)
        drawRoundRect(fill, size = faceSize, cornerRadius = corner)
        val highlight = style.alloyRimHighlight
        val shadow = style.alloyRimShadow
        if (highlight.isSpecified && shadow.isSpecified) {
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(highlight, shadow), 0f, faceSize.height),
                size = faceSize,
                cornerRadius = corner,
            )
        }
        val rim = AlloyBevel.Rim.toPx()
        val inner = (radiusPx - rim).coerceAtLeast(0f)
        val innerSize = Size(
            (faceSize.width - rim * 2).coerceAtLeast(0f),
            (faceSize.height - rim * 2).coerceAtLeast(0f),
        )
        val satin = if (enabled) satinEndpoints(fill, ink, style.alloySatin) else null
        if (satin != null) {
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(satin.first, satin.second),
                    start = Offset(faceSize.width - rim, rim),
                    end = Offset(rim, faceSize.height - rim),
                ),
                topLeft = Offset(rim, rim),
                size = innerSize,
                cornerRadius = CornerRadius(inner, inner),
            )
        } else {
            drawRoundRect(
                fill,
                topLeft = Offset(rim, rim),
                size = innerSize,
                cornerRadius = CornerRadius(inner, inner),
            )
        }
        val outline = style.alloyOutline
        if (outline.isSpecified && rim > 0f) {
            val half = rim / 2f
            drawRoundRect(
                outline,
                topLeft = Offset(half, half),
                size = Size(faceSize.width - rim, faceSize.height - rim),
                cornerRadius = CornerRadius((radiusPx - half).coerceAtLeast(0f)),
                style = Stroke(rim),
            )
        }
    }
}

/** Atmos's button coat: the overlay's fill and unified gradient border, and a clear disabled face. */
internal fun Modifier.atmosCoat(
    fill: Color,
    edge: Color,
    radius: Dp,
    enabled: Boolean,
    topLight: Color = Color.Unspecified,
): Modifier =
    drawBehind { drawAtmosCoat(fill, edge, radius.toPx(), enabled, topLight) }

private fun DrawScope.drawAtmosCoat(
    fill: Color,
    edge: Color,
    radiusPx: Float,
    enabled: Boolean,
    topLight: Color = Color.Unspecified,
) {
    val corner = CornerRadius(radiusPx, radiusPx)
    if (enabled && fill.isSpecified) drawRoundRect(fill, cornerRadius = corner)
    drawGradientRim(
        radius = radiusPx,
        edge = edge,
        topLight = if (enabled) topLight else Color.Unspecified,
        width = AlloyBevel.Rim.toPx(),
    )
}

/**
 * One unified perimeter gradient border inset cleanly inside the bounds, carrying [topLight]
 * composited over [edge] along the top and top corners and fading smoothly into [edge] by [reach].
 */
internal fun DrawScope.drawGradientRim(
    radius: Float,
    edge: Color,
    topLight: Color = Color.Unspecified,
    width: Float = 1.dp.toPx(),
    reach: Float = AtmosGlintReach,
) {
    if (!edge.isSpecified && !topLight.isSpecified) return
    val half = width / 2f
    val w = (size.width - width).coerceAtLeast(0f)
    val h = (size.height - width).coerceAtLeast(0f)
    if (w <= 0f || h <= 0f) return
    val clamped = radius.coerceAtMost(size.minDimension / 2f)
    val corner = CornerRadius((clamped - half).coerceAtLeast(0f))
    val base = if (edge.isSpecified) edge else Color.Transparent
    val top = if (topLight.isSpecified) topLight.compositeOver(base) else base
    if (top != base) {
        drawRoundRect(
            brush = Brush.verticalGradient(
                0f to top,
                reach to base,
                1f to base,
            ),
            topLeft = Offset(half, half),
            size = Size(w, h),
            cornerRadius = corner,
            style = Stroke(width),
        )
    } else if (edge.isSpecified) {
        drawRoundRect(
            color = edge,
            topLeft = Offset(half, half),
            size = Size(w, h),
            cornerRadius = corner,
            style = Stroke(width),
        )
    }
}

/** Terrace's action tile: clear, with the outline colour. */
internal fun Modifier.outlinedFace(edge: Color, radius: Dp): Modifier = drawBehind {
    if (!edge.isSpecified) return@drawBehind
    val width = AlloyBevel.Rim.toPx()
    val half = width / 2f
    drawRoundRect(
        edge,
        topLeft = Offset(half, half),
        size = Size(size.width - width, size.height - width),
        cornerRadius = CornerRadius((radius.toPx() - half).coerceAtLeast(0f)),
        style = Stroke(width),
    )
}

/**
 * Alloy's raised icon, Atmos's coat, or Terrace's outline, at [radius]; under a variation, its
 * outlined button. Stock keeps AOSP's button. An app's own tiles take it at the shape's control
 * corner.
 */
@Composable
fun Modifier.styleIconFace(
    style: SettingsStyle,
    enabled: Boolean,
    radius: Dp = style.buttonRadius,
): Modifier =
    if (style.hasVariationSurfaces && !style.variationOverOwnBody) {
        variationSurface(VariationSurface.Outlined, enabled, radius)
    } else if (style.variationOverOwnBody) {
        // Under Dashboard glass variations, keep only Choice 0's translucent coat fill; the
        // variation surface paints the unified perimeter rim so no second border stacks under it.
        val coat =
            if (style.glassPanes && enabled) {
                dashboardGlassCoat(style, enabled = true, radius = radius, drawBorder = false)
            } else Modifier
        coat.variationSurface(VariationSurface.Outlined, enabled, radius)
    } else {
        ownIconFace(style, enabled, radius)
    }

private fun Modifier.ownIconFace(style: SettingsStyle, enabled: Boolean, radius: Dp): Modifier =
    when {
    style.alloy -> bevelFace(style, radius, style.groupFill, enabled)
    style.glassPanes -> dashboardGlassCoat(style, enabled, radius)
    style.atmosButton.alpha > 0f -> atmosCoat(
        style.atmosButton,
        if (enabled) style.atmosButtonEdge else style.disabledTrack,
        radius,
        enabled,
        topLight = style.groupHighlight,
    )
    style.buttons != null -> outlinedFace(
        if (enabled) style.buttons.outline else style.disabledTrack,
        radius,
    )
    else -> this
}

/**
 * A filled button's face. Dialogs use Atmos's dialog coat; Terrace stands on its ledge. Under a
 * variation, the variation's filled button.
 */
@Composable
fun Modifier.styleFilledFace(style: SettingsStyle, enabled: Boolean): Modifier =
    if (style.hasVariationSurfaces) {
        variationSurface(VariationSurface.Filled, enabled, style.buttonRadius)
    } else ownFilledFace(style, enabled)

/** The style's own filled face, on the button's visible face. */
private fun Modifier.ownFilledFace(style: SettingsStyle, enabled: Boolean): Modifier {
    val paints =
        style.alloy || style.glassPanes || style.atmosDialog.alpha > 0f || style.groupLedge > 0.dp
    if (!paints) return this
    return drawBehind {
        onButtonFace {
            when {
                style.alloy -> drawBevelFace(
                    style, Offset.Zero, size, style.buttonRadius.toPx(),
                    if (enabled) style.control else style.disabledSurface,
                    enabled,
                    if (enabled) style.onControl else style.onDisabledSurface,
                )
                style.glassPanes -> drawGlassAccent(style, enabled)
                style.atmosDialog.alpha > 0f -> drawAtmosAccent(style, enabled)
                else -> drawTerraceFilled(style, enabled)
            }
        }
    }
}

/** How far down a lit border its top neutral light fades into the base edge. */
private const val AtmosGlintReach = 0.5f

/**
 * Atmos's accent action, as its overlay's satin drawable draws it: the accent on the page, lit
 * from its top right as far as its label keeps its tier, inside a unified perimeter gradient
 * border whose top carries the neutral light into the edge. Disabled, only its edge.
 */
private fun DrawScope.drawAtmosAccent(style: SettingsStyle, enabled: Boolean) {
    val radius = style.buttonRadius.toPx()
    if (!enabled) {
        drawAtmosCoat(Color.Unspecified, style.disabledTrack, radius, false)
        return
    }
    val face = style.controlOnPage
    if (!face.isSpecified) return
    val corner = CornerRadius(radius, radius)
    val satin = satinEndpoints(face, style.filledInk, style.atmosAccentSatin.alpha)
    if (satin == null) {
        drawRoundRect(face, cornerRadius = corner)
    } else {
        drawRoundRect(
            Brush.linearGradient(
                listOf(satin.first, satin.second),
                start = Offset(size.width, 0f),
                end = Offset(0f, size.height),
            ),
            cornerRadius = corner,
        )
    }
    drawGradientRim(
        radius = radius,
        edge = style.atmosAccentEdge,
        topLight = style.atmosAccentGlint,
        width = 1.dp.toPx(),
        reach = AtmosGlintReach,
    )
}

/** Dashboard glass's accent action: the accent lit by its satin inside a unified gradient border. */
private fun DrawScope.drawGlassAccent(style: SettingsStyle, enabled: Boolean) {
    val accent = style.control
    if (!enabled || !accent.isSpecified) return
    val radius = style.buttonRadius.toPx()
    val corner = CornerRadius(radius, radius)
    val satin = endpoint(accent, style.onControl, Color.White, style.atmosAccentSatin.alpha)
    drawRoundRect(brush = Brush.verticalGradient(listOf(satin, accent)), cornerRadius = corner)
    drawGradientRim(
        radius = radius,
        edge = style.atmosAccentEdge.compositeOver(accent),
        topLight = style.atmosAccentGlint,
        width = 1.dp.toPx(),
        reach = AtmosGlintReach,
    )
}

/** Dashboard glass's secondary action: the coat, diagonal 315° sheen, and unified gradient rim. */
internal fun Modifier.dashboardGlassCoat(
    style: SettingsStyle,
    enabled: Boolean,
    radius: Dp = style.buttonRadius,
    drawBorder: Boolean = true,
): Modifier =
    drawBehind {
        val radiusPx = radius.toPx()
        val corner = CornerRadius(radiusPx, radiusPx)
        if (enabled) {
            drawRoundRect(style.atmosButton, cornerRadius = corner)
            if (style.atmosButtonSheen.isSpecified) {
                drawRoundRect(
                    brush = Brush.linearGradient(
                        listOf(style.atmosButtonSheen, Color.Transparent),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    ),
                    cornerRadius = corner,
                )
            }
        }
        if (drawBorder) {
            drawGradientRim(
                radius = radiusPx,
                edge = style.atmosButtonEdge,
                topLight = if (enabled) style.groupHighlight else Color.Unspecified,
                width = 1.dp.toPx(),
            )
        }
    }

/** Whether [styleIconFace] paints a face, rather than leaving AOSP's button. */
fun SettingsStyle.paintsIconButtons(): Boolean =
    alloy || atmosButton.alpha > 0f || buttons != null || hasVariationSurfaces

internal fun SettingsStyle.paintsFilledButtons(): Boolean =
    alloy || atmosDialog.alpha > 0f || groupLedge > 0.dp || hasVariationSurfaces

/**
 * Terrace's filled button. The ledge is the same 3dp as the group ledge, drawn inside the
 * button: the inset colour below, the control colour above it.
 */
private fun DrawScope.drawTerraceFilled(style: SettingsStyle, enabled: Boolean) {
    val radiusPx = style.buttonRadius.toPx()
    val corner = CornerRadius(radiusPx, radiusPx)
    if (!enabled) {
        if (style.disabledSurface.isSpecified) drawRoundRect(style.disabledSurface, cornerRadius = corner)
        return
    }
    val ledge = style.groupLedge.toPx()
    if (ledge > 0f && style.inset.isSpecified) {
        drawRoundRect(style.inset, cornerRadius = corner)
    }
    if (style.control.isSpecified) {
        drawRoundRect(
            style.control,
            size = Size(size.width, (size.height - ledge).coerceAtLeast(0f)),
            cornerRadius = corner,
        )
    }
}

/**
 * The generator's ContrastSafeSatinDrawable: blend the face toward white and black up to
 * [strength], and stop where the foreground would fall out of its contrast tier.
 */
private fun satinEndpoints(face: Color, ink: Color, strength: Float): Pair<Color, Color>? {
    if (!ink.isSpecified || strength <= 0f) return null
    return endpoint(face, ink, Color.White, strength) to endpoint(face, ink, Color.Black, strength)
}

private fun endpoint(face: Color, ink: Color, light: Color, strength: Float): Color {
    val fillLabel = isLabelInk(ink)
    val floor = if (fillLabel) labelFloor(labelContrast(ink, face))
        else contrastFloor(contrast(ink, face))
    var alpha = Math.round(255f * strength.coerceIn(0f, 1f))
    while (alpha > 0) {
        val candidate = blend(face, light, alpha / 255f)
        val actual = if (fillLabel) labelContrast(ink, candidate) else contrast(ink, candidate)
        if (actual >= floor) return candidate
        alpha--
    }
    return face
}

/**
 * A fill's label as the framework's palette gives it: white, black or a near-black tint of the
 * fill's hue (L* 10.5 and under). Neutral text has equal channels and is never one.
 */
private fun isLabelInk(ink: Color): Boolean {
    if (ink.alpha < 1f) return false
    if (ink == Color.White || ink == Color.Black) return true
    val argb = ink.toArgb()
    val red = (argb shr 16) and 255
    val green = (argb shr 8) and 255
    if (red == green && green == (argb and 255)) return false
    val y = ink.luminance()
    val lstar = if (y > 216f / 24389f) 116f * Math.cbrt(y.toDouble()).toFloat() - 16f
        else y * 24389f / 27f
    return lstar <= 10.5f
}

private fun labelFloor(actual: Double): Double {
    for (tier in doubleArrayOf(75.0, 67.5, 54.0)) if (actual >= tier) return tier
    return actual
}

private fun labelContrast(ink: Color, face: Color): Double {
    val foreground = screenLuminance(ink)
    val background = screenLuminance(face)
    if (kotlin.math.abs(background - foreground) < 0.0005) return 0.0
    val sapc = if (background > foreground)
        (background.pow(0.56) - foreground.pow(0.57)) * 1.14
    else (foreground.pow(0.62) - background.pow(0.65)) * 1.14
    return if (sapc < 0.1) 0.0 else (sapc - 0.027) * 100
}

private fun screenLuminance(color: Color): Double {
    val y = 0.2126729 * color.red.toDouble().pow(2.4)
        + 0.7151522 * color.green.toDouble().pow(2.4)
        + 0.0721750 * color.blue.toDouble().pow(2.4)
    return if (y > 0.022) y else y + (0.022 - y).pow(1.414)
}

private fun contrastFloor(actual: Double): Double {
    for (tier in doubleArrayOf(7.0, 5.5, 4.5, 3.5, 3.0)) {
        if (actual >= tier - 0.1) return min(actual, tier)
    }
    return actual
}

private fun contrast(foreground: Color, background: Color): Double {
    val lighter = max(luminance(foreground), luminance(background))
    val darker = min(luminance(foreground), luminance(background))
    return (lighter + 0.05) / (darker + 0.05)
}

private fun luminance(color: Color): Double =
    0.2126 * srgb(color.red) + 0.7152 * srgb(color.green) + 0.0722 * srgb(color.blue)

private fun srgb(channel: Float): Double {
    val c = channel.toDouble().coerceIn(0.0, 1.0)
    return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
}

private fun blend(base: Color, over: Color, ratio: Float): Color {
    val t = ratio.coerceIn(0f, 1f)
    val keep = 1f - t
    return Color(
        red = base.red * keep + over.red * t,
        green = base.green * keep + over.green * t,
        blue = base.blue * keep + over.blue * t,
        alpha = base.alpha * keep + over.alpha * t,
    )
}
