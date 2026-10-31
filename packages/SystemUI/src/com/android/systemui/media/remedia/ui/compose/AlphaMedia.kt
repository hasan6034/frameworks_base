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
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.dp
import com.android.internal.R as InternalR
import com.android.systemui.common.ui.compose.alphaGlassMaterial
import com.android.systemui.common.ui.compose.isAlphaAlloy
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
    val alloy = isAlphaAlloy()
    val glass = alphaGlassMaterial()
    val light = colorResource(R.color.alpha_alloy_inactive_highlight)
    val shadow = colorResource(R.color.alpha_alloy_inactive_shadow)
    val edge =
        colorResource(
            if (alloy) R.color.alpha_alloy_outline_inactive else InternalR.color.alpha_role_edge
        )
    return drawWithCache {
        val path =
            Path().apply {
                addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache))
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
                drawPath(path, edge, style = Stroke(2 * rim))
            }
        }
    }
}
