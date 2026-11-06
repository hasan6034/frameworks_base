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
import androidx.compose.ui.graphics.Brush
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
fun isAlphaAtmos(): Boolean =
    booleanResource(R.bool.alpha_style_applied) && booleanResource(R.bool.alpha_style_atmos)

internal data class AtmosSurfaceColors(
    val bodyTop: Color,
    val bodyBottom: Color,
    val haloBloomTop: Color,
    val haloBloomBottom: Color,
    val innerHaloTop: Color,
    val innerHaloBottom: Color,
    val lumenRimTop: Color,
    val lumenRimBottom: Color,
)

internal fun atmosColors(
    face: Int,
    foreground: Int,
    accent: Int,
    chip: Int,
    edge: Int,
    active: Boolean,
    enabled: Boolean,
): AtmosSurfaceColors {
    if (!enabled) {
        return AtmosSurfaceColors(
            bodyTop = Color(face),
            bodyBottom = Color(face),
            haloBloomTop = Color(ColorUtils.setAlphaComponent(edge, 0x22)),
            haloBloomBottom = Color(ColorUtils.setAlphaComponent(edge, 0x10)),
            innerHaloTop = Color(ColorUtils.blendARGB(face, edge, 0.24f)),
            innerHaloBottom = Color(ColorUtils.blendARGB(face, edge, 0.16f)),
            lumenRimTop = Color(ColorUtils.blendARGB(face, edge, 0.34f)),
            lumenRimBottom = Color(ColorUtils.blendARGB(face, edge, 0.24f)),
        )
    }
    if (active) {
        val body = satin(face, foreground, 0.18f)
        return AtmosSurfaceColors(
            bodyTop = body?.first ?: Color(face),
            bodyBottom = Color(face),
            haloBloomTop = Color(0x48FFFFFF),
            haloBloomBottom = Color(0x24FFFFFF),
            innerHaloTop = Color(ColorUtils.blendARGB(face, 0xFFFFFFFF.toInt(), 0.56f)),
            innerHaloBottom = Color(ColorUtils.blendARGB(face, 0xFFFFFFFF.toInt(), 0.26f)),
            lumenRimTop = Color(ColorUtils.blendARGB(face, 0xFFFFFFFF.toInt(), 0.80f)),
            lumenRimBottom = Color(ColorUtils.blendARGB(face, 0xFFFFFFFF.toInt(), 0.48f)),
        )
    }
    val body = satin(face, foreground, 0.14f)
    val bloomTint = ColorUtils.blendARGB(chip, accent, 0.35f)
    val rimTint =
        ColorUtils.blendARGB(
            ColorUtils.blendARGB(face, accent, 0.34f),
            0xFFFFFFFF.toInt(),
            0.38f,
        )
    return AtmosSurfaceColors(
        bodyTop = body?.first ?: Color(face),
        bodyBottom = Color(face),
        haloBloomTop = Color(ColorUtils.setAlphaComponent(bloomTint, 0x62)),
        haloBloomBottom = Color(ColorUtils.setAlphaComponent(bloomTint, 0x2E)),
        innerHaloTop = Color(ColorUtils.blendARGB(face, accent, 0.38f)),
        innerHaloBottom = Color(ColorUtils.blendARGB(face, edge, 0.30f)),
        lumenRimTop = Color(rimTint),
        lumenRimBottom = Color(ColorUtils.blendARGB(face, edge, 0.48f)),
    )
}

/**
 * Atmos's Lumen Dual-Halo (Option B) inside the owner's shape:
 * - Contrast-bounded luminous satin body gradient.
 * - Soft 4.5dp (3dp on compact controls) perimeter halo bloom band framed by a fine concentric
 *   inner halo filament.
 * - Crisp 1.5dp accent-tinted (or white when active) outer Lumen rim.
 */
@Composable
fun Modifier.alphaAtmosSurface(
    shape: Shape,
    face: Color,
    foreground: Color,
    active: Boolean = false,
    enabled: Boolean = true,
): Modifier {
    if (!isAlphaAtmos()) return this
    val accent = colorResource(InternalR.color.alpha_role_accent)
    val chip = colorResource(InternalR.color.alpha_role_chip)
    val edge = colorResource(InternalR.color.alpha_role_boundary)
    val fill = face.copy(alpha = 1f)
    val colors =
        remember(fill, foreground, accent, chip, edge, active, enabled) {
            atmosColors(
                face = fill.toArgb(),
                foreground = foreground.toArgb(),
                accent = accent.toArgb(),
                chip = chip.toArgb(),
                edge = edge.toArgb(),
                active = active,
                enabled = enabled,
            )
        }
    return drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this@drawWithCache)
        val outerPath = Path().apply { addOutline(outline) }
        val haloStep = (if (size.minDimension >= 48.dp.toPx()) 4.5.dp else 3.dp).toPx()
        val innerHaloPath = insetOutlinePath(outline, size, haloStep)
        val rim = 1.dp.toPx()
        onDrawBehind {
            clipPath(outerPath) {
                drawPath(
                    outerPath,
                    Brush.verticalGradient(
                        colors = listOf(colors.bodyTop, colors.bodyBottom),
                        startY = 0f,
                        endY = size.height.coerceAtLeast(1f),
                    ),
                )
                drawPath(
                    outerPath,
                    Brush.verticalGradient(
                        colors = listOf(colors.haloBloomTop, colors.haloBloomBottom),
                        startY = 0f,
                        endY = size.height.coerceAtLeast(1f),
                    ),
                    style = Stroke(2f * haloStep),
                )
                drawPath(
                    innerHaloPath,
                    Brush.verticalGradient(
                        colors = listOf(colors.innerHaloTop, colors.innerHaloBottom),
                        startY = haloStep,
                        endY = (size.height - haloStep).coerceAtLeast(haloStep + 1f),
                    ),
                    style = Stroke(1.25f * rim),
                )
                drawPath(
                    outerPath,
                    Brush.verticalGradient(
                        colors = listOf(colors.lumenRimTop, colors.lumenRimBottom),
                        startY = 0f,
                        endY = size.height.coerceAtLeast(1f),
                    ),
                    style = Stroke(3f * rim),
                )
            }
        }
    }
}
