/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.common.ui.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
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
fun isAlphaFilament(): Boolean =
    booleanResource(R.bool.alpha_style_applied) && booleanResource(R.bool.alpha_style_filament)

internal data class FilamentSurfaceColors(
    val body: Color,
    val outerBorder: Color,
    val innerFilament: Color,
    val innerStrokeWidth: Float,
)

internal fun filamentColors(
    face: Int,
    accent: Int,
    edge: Int,
    line: Int,
    active: Boolean,
    enabled: Boolean,
    innerStrokeWidth: Float,
): FilamentSurfaceColors {
    if (!enabled) {
        return FilamentSurfaceColors(
            body = Color(face),
            outerBorder = Color(ColorUtils.blendARGB(face, edge, 0.30f)),
            innerFilament = Color(ColorUtils.blendARGB(face, edge, 0.18f)),
            innerStrokeWidth = innerStrokeWidth,
        )
    }
    if (active) {
        return FilamentSurfaceColors(
            body = Color(accent),
            outerBorder = Color(ColorUtils.blendARGB(accent, 0xFFFFFFFF.toInt(), 0.60f)),
            innerFilament = Color(0x6BFFFFFF), // rgba(255, 255, 255, 0.42)
            innerStrokeWidth = innerStrokeWidth * 1.5f,
        )
    }
    return FilamentSurfaceColors(
        body = Color(face),
        outerBorder = Color(ColorUtils.blendARGB(edge, accent, 0.28f)),
        innerFilament = Color(ColorUtils.blendARGB(line, 0x00000000, 0.35f)), // line 65%, transparent 35%
        innerStrokeWidth = innerStrokeWidth,
    )
}

/**
 * Filament's Concentric Twin-Filament (Option B) inside the owner's shape:
 * - Solid tonal body fill (panel when inactive, accent when active).
 * - Precision 2dp outer border (edge blended with accent when inactive, 60% white when active).
 * - Fine concentric inner filament ring inset by 3.5dp body-color gap (4.5dp on controls, 3.5dp on compact).
 */
@Composable
fun Modifier.alphaFilamentSurface(
    shape: Shape,
    face: Color,
    foreground: Color,
    active: Boolean = false,
    enabled: Boolean = true,
): Modifier {
    if (!isAlphaFilament()) return this
    val accent = colorResource(InternalR.color.alpha_role_accent)
    val edge = colorResource(InternalR.color.alpha_role_boundary)
    val line = colorResource(InternalR.color.alpha_role_line)
    val fill = face.copy(alpha = 1f)
    return drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this@drawWithCache)
        val outerPath = Path().apply { addOutline(outline) }
        val gap = (if (size.minDimension >= 48.dp.toPx()) 4.5.dp else 3.5.dp).toPx()
        val innerFilamentPath = insetOutlinePath(outline, size, gap)
        val rim = 1.dp.toPx()
        val colors =
            filamentColors(
                face = fill.toArgb(),
                accent = accent.toArgb(),
                edge = edge.toArgb(),
                line = line.toArgb(),
                active = active,
                enabled = enabled,
                innerStrokeWidth = rim,
            )
        val outerBorderWidth = 2.dp.toPx()
        onDrawBehind {
            clipPath(outerPath) {
                // Solid body
                drawPath(outerPath, colors.body)
                // Inner concentric filament ring
                drawPath(
                    innerFilamentPath,
                    colors.innerFilament,
                    style = Stroke(colors.innerStrokeWidth),
                )
                // Outer precision reticle border (clipped so double-width gives exact 2dp inside)
                drawPath(
                    outerPath,
                    colors.outerBorder,
                    style = Stroke(outerBorderWidth * 2f),
                )
            }
        }
    }
}
