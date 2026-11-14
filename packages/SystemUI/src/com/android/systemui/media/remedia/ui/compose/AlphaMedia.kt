/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.media.remedia.ui.compose

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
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
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.dp
import com.android.internal.R as InternalR
import com.android.internal.graphics.ColorUtils
import com.android.systemui.common.ui.compose.AlphaQsPart
import com.android.systemui.common.ui.compose.LocalAlphaQsPackage
import com.android.systemui.common.ui.compose.alphaGlassMaterial
import com.android.systemui.common.ui.compose.alphaQsFace
import com.android.systemui.common.ui.compose.insetOutlinePath
import com.android.systemui.common.ui.compose.isAlphaAlloy
import com.android.systemui.common.ui.compose.isAlphaAtmos
import com.android.systemui.common.ui.compose.isAlphaChannel
import com.android.systemui.common.ui.compose.isAlphaDashboard
import com.android.systemui.common.ui.compose.isAlphaFilament
import com.android.systemui.common.ui.compose.isAlphaTerrace
import com.android.systemui.res.R

internal val LocalMediaInk = staticCompositionLocalOf { Color.White }
internal val LocalMediaArtwork = staticCompositionLocalOf { true }

@Composable
internal fun alphaMediaEnabled() =
    booleanResource(R.bool.alpha_style_applied) && booleanResource(R.bool.alpha_media_style)

/** Over artwork the content stays white on its scrim; without it, the palette's text. */
@Composable
internal fun alphaMediaInk(artwork: Boolean): Color =
    if (alphaMediaEnabled() && !artwork) colorResource(InternalR.color.alpha_role_text)
    else Color.White

@Composable
internal fun alphaMediaShape(native: Shape, control: Boolean = false): Shape =
    if (booleanResource(InternalR.bool.alpha_theme_aosp)) native
    else
        RoundedCornerShape(
            dimensionResource(
                if (control) InternalR.dimen.alpha_shape_control
                else InternalR.dimen.alpha_shape_group
            )
        )

/** Artwork already owns a protective scrim. Add only the material's edge above that image. */
@Composable
internal fun Modifier.alphaMediaRim(): Modifier {
    if (!alphaMediaEnabled()) return this
    val shape = alphaMediaShape(RoundedCornerShape(32.dp))
    LocalAlphaQsPackage.current?.let {
        return alphaQsFace(it, shape, AlphaQsPart.Rim, on = false, enabled = true)
    }
    val alloy = isAlphaAlloy()
    val terrace = isAlphaTerrace()
    val channel = isAlphaChannel()
    val atmos = isAlphaAtmos()
    val filament = isAlphaFilament()
    val dashboard = isAlphaDashboard()
    val glass = alphaGlassMaterial()
    val light = colorResource(R.color.alpha_alloy_inactive_highlight)
    val shadow = colorResource(R.color.alpha_alloy_inactive_shadow)
    val accent = colorResource(InternalR.color.alpha_role_accent)
    val chip = colorResource(InternalR.color.alpha_role_chip)
    val line = colorResource(InternalR.color.alpha_role_line)
    val edge =
        colorResource(
            when {
                alloy -> R.color.alpha_alloy_outline_inactive
                terrace || channel || atmos || filament || dashboard ->
                    InternalR.color.alpha_role_boundary
                else -> InternalR.color.alpha_role_edge
            }
        )
    return drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this@drawWithCache)
        val path = Path().apply { addOutline(outline) }
        val innerPath =
            when {
                terrace -> insetOutlinePath(outline, size, 5.dp.toPx())
                atmos || filament -> insetOutlinePath(outline, size, 4.5.dp.toPx())
                else -> null
            }
        val rim = 1.dp.toPx()
        onDrawWithContent {
            drawContent()
            clipPath(path) {
                // The outer half of each stroke is clipped; its inner half is the rim.
                if (alloy) {
                    drawPath(
                        path,
                        Brush.verticalGradient(listOf(light, shadow)),
                        style = Stroke(4 * rim),
                    )
                } else if (terrace && innerPath != null) {
                    drawPath(path, edge, style = Stroke(4 * rim))
                    drawPath(
                        innerPath,
                        Brush.verticalGradient(
                            listOf(Color(0x48FFFFFF), edge.copy(alpha = 0.55f)),
                        ),
                        style = Stroke(rim),
                    )
                } else if (channel) {
                    drawPath(
                        path,
                        Brush.verticalGradient(
                            listOf(Color(0x42FFFFFF), Color.Transparent),
                            0f,
                            size.height / 2,
                        ),
                        style = Stroke(2 * rim),
                    )
                    drawPath(path, edge, style = Stroke(3 * rim))
                } else if (atmos && innerPath != null) {
                    drawPath(
                        path,
                        Brush.verticalGradient(
                            listOf(chip.copy(alpha = 0.36f), chip.copy(alpha = 0.16f)),
                        ),
                        style = Stroke(9 * rim),
                    )
                    drawPath(
                        innerPath,
                        Brush.verticalGradient(
                            listOf(accent.copy(alpha = 0.55f), edge.copy(alpha = 0.45f)),
                        ),
                        style = Stroke(1.25f * rim),
                    )
                    drawPath(
                        path,
                        Brush.verticalGradient(
                            listOf(Color(0x99FFFFFF), accent.copy(alpha = 0.65f)),
                        ),
                        style = Stroke(3 * rim),
                    )
                } else if (filament && innerPath != null) {
                    val outerBorder =
                        Color(ColorUtils.blendARGB(edge.toArgb(), accent.toArgb(), 0.28f))
                    val innerColor =
                        Color(ColorUtils.blendARGB(line.toArgb(), 0x00000000, 0.35f))
                    drawPath(innerPath, innerColor, style = Stroke(1.25f * rim))
                    drawPath(path, outerBorder, style = Stroke(4 * rim))
                } else if (dashboard) {
                    drawPath(
                        path,
                        Brush.verticalGradient(
                            listOf(Color(0x38FFFFFF), Color.Transparent),
                            0f,
                            3f * rim,
                        ),
                        style = Stroke(3 * rim),
                    )
                    drawPath(
                        path,
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0x52000000)),
                            size.height - 3f * rim,
                            size.height,
                        ),
                        style = Stroke(3 * rim),
                    )
                    drawPath(path, edge.copy(alpha = 0.55f), style = Stroke(3 * rim))
                } else if (glass != null && !glass.solid) {
                    drawPath(
                        path,
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = glass.glint), Color.Transparent),
                            0f,
                            size.height / 2,
                        ),
                        style = Stroke(2 * rim),
                    )
                }
                if (!terrace && !channel && !atmos && !filament && !dashboard) {
                    drawPath(path, edge, style = Stroke(2 * rim))
                }
            }
        }
    }
}
