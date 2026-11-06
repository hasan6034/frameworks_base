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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import com.android.internal.R as InternalR
import com.android.internal.graphics.ColorUtils
import com.android.systemui.res.R

@Composable
@ReadOnlyComposable
fun isAlphaTerrace(): Boolean =
    booleanResource(R.bool.alpha_style_applied) && booleanResource(R.bool.alpha_style_terrace)

internal data class TerraceSurfaceColors(
    val outerFill: Color,
    val outerRim: Color,
    val innerTop: Color,
    val innerBottom: Color,
    val innerRimTop: Color,
    val innerRimBottom: Color,
)

internal fun terraceColors(
    face: Int,
    foreground: Int,
    edge: Int,
    active: Boolean,
    enabled: Boolean,
): TerraceSurfaceColors {
    if (!enabled) {
        return TerraceSurfaceColors(
            outerFill = Color(ColorUtils.blendARGB(face, 0xFF000000.toInt(), 0.14f)),
            outerRim = Color(ColorUtils.blendARGB(face, edge, 0.28f)),
            innerTop = Color(face),
            innerBottom = Color(face),
            innerRimTop = Color(ColorUtils.blendARGB(face, 0xFFFFFFFF.toInt(), 0.10f)),
            innerRimBottom = Color(ColorUtils.blendARGB(face, edge, 0.20f)),
        )
    }
    if (active) {
        val island = satin(face, foreground, 0.18f)
        return TerraceSurfaceColors(
            outerFill = Color(ColorUtils.blendARGB(face, 0xFF000000.toInt(), 0.30f)),
            outerRim = Color(ColorUtils.blendARGB(face, 0xFFFFFFFF.toInt(), 0.52f)),
            innerTop = island?.first ?: Color(face),
            innerBottom = island?.second ?: Color(face),
            innerRimTop = Color(ColorUtils.blendARGB(face, 0xFFFFFFFF.toInt(), 0.48f)),
            innerRimBottom = Color(ColorUtils.blendARGB(face, 0xFF000000.toInt(), 0.22f)),
        )
    }
    val island = satin(face, foreground, 0.12f)
    return TerraceSurfaceColors(
        outerFill = Color(ColorUtils.blendARGB(face, 0xFF000000.toInt(), 0.16f)),
        outerRim = Color(ColorUtils.blendARGB(face, edge, 0.46f)),
        innerTop = island?.first ?: Color(face),
        innerBottom = Color(face),
        innerRimTop = Color(ColorUtils.blendARGB(face, 0xFFFFFFFF.toInt(), 0.20f)),
        innerRimBottom = Color(ColorUtils.blendARGB(face, edge, 0.36f)),
    )
}

/**
 * Terrace's Concentric Stepped Dish (Option B) inside the owner's shape: a sculpted outer terrace
 * perimeter with a 2dp contour rim framing a raised inner island whose satin lighting stays
 * within the foreground's APCA/WCAG contrast tier.
 */
@Composable
fun Modifier.alphaTerraceSurface(
    shape: Shape,
    face: Color,
    foreground: Color,
    active: Boolean = false,
    enabled: Boolean = true,
): Modifier {
    if (!isAlphaTerrace()) return this
    val edge = colorResource(InternalR.color.alpha_role_boundary)
    val fill = face.copy(alpha = 1f)
    val colors =
        remember(fill, foreground, edge, active, enabled) {
            terraceColors(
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
        val step = (if (size.minDimension >= 48.dp.toPx()) 5.dp else 3.5.dp).toPx()
        val innerPath = insetOutlinePath(outline, size, step)
        val rim = 1.dp.toPx()
        onDrawBehind {
            clipPath(outerPath) {
                drawPath(outerPath, colors.outerFill)
                drawPath(
                    outerPath,
                    Brush.verticalGradient(listOf(Color(0x28000000), Color.Transparent)),
                    style = Stroke(3 * rim),
                )
                drawPath(outerPath, colors.outerRim, style = Stroke(4 * rim))
                drawPath(innerPath, Color(0x24000000), style = Stroke(2 * rim))
                clipPath(innerPath) {
                    drawPath(
                        innerPath,
                        Brush.verticalGradient(
                            listOf(colors.innerTop, colors.innerBottom),
                            startY = step,
                            endY = (size.height - step).coerceAtLeast(step + 1f),
                        ),
                    )
                    drawPath(
                        innerPath,
                        Brush.verticalGradient(
                            listOf(colors.innerRimTop, colors.innerRimBottom),
                            startY = step,
                            endY = (size.height - step).coerceAtLeast(step + 1f),
                        ),
                        style = Stroke(2 * rim),
                    )
                }
            }
        }
    }
}

internal fun insetOutlinePath(
    outline: Outline,
    size: Size,
    inset: Float,
): Path =
    Path().apply {
        when (outline) {
            is Outline.Rounded -> {
                val rr = outline.roundRect
                addRoundRect(
                    RoundRect(
                        left = rr.left + inset,
                        top = rr.top + inset,
                        right = (rr.right - inset).coerceAtLeast(rr.left + inset),
                        bottom = (rr.bottom - inset).coerceAtLeast(rr.top + inset),
                        topLeftCornerRadius = shrinkCorner(rr.topLeftCornerRadius, inset),
                        topRightCornerRadius = shrinkCorner(rr.topRightCornerRadius, inset),
                        bottomRightCornerRadius = shrinkCorner(rr.bottomRightCornerRadius, inset),
                        bottomLeftCornerRadius = shrinkCorner(rr.bottomLeftCornerRadius, inset),
                    )
                )
            }
            is Outline.Rectangle -> {
                val r = outline.rect
                addRect(
                    Rect(
                        left = r.left + inset,
                        top = r.top + inset,
                        right = (r.right - inset).coerceAtLeast(r.left + inset),
                        bottom = (r.bottom - inset).coerceAtLeast(r.top + inset),
                    )
                )
            }
            is Outline.Generic -> {
                addPath(outline.path)
                val sx = ((size.width - 2f * inset) / size.width).coerceAtLeast(0f)
                val sy = ((size.height - 2f * inset) / size.height).coerceAtLeast(0f)
                val m =
                    Matrix().apply {
                        translate(size.width / 2f, size.height / 2f)
                        scale(sx, sy)
                        translate(-size.width / 2f, -size.height / 2f)
                    }
                transform(m)
            }
        }
    }

internal fun shrinkCorner(corner: CornerRadius, inset: Float): CornerRadius =
    CornerRadius(
        (corner.x - inset).coerceAtLeast(0f),
        (corner.y - inset).coerceAtLeast(0f),
    )
