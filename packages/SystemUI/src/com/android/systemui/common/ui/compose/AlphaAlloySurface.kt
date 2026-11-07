/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.common.ui.compose

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.dp
import com.android.internal.R as InternalR
import com.android.systemui.res.R

@Composable
@ReadOnlyComposable
fun isAlphaAlloy(): Boolean =
    booleanResource(R.bool.alpha_style_applied) && booleanResource(R.bool.alpha_slider_bevel)

/** Preserve native button geometry only for the untouched AOSP combination. */
@Composable
fun alphaButtonShape(native: Shape): Shape =
    if (booleanResource(InternalR.bool.alpha_theme_aosp)) native
    else RoundedCornerShape(dimensionResource(InternalR.dimen.alpha_shape_button))

/** A panel keeps its native geometry under the native shape, else takes the group corner. */
@Composable
fun alphaPanelShape(native: Shape): Shape =
    if (booleanResource(InternalR.bool.alpha_shape_native)) native
    else RoundedCornerShape(dimensionResource(InternalR.dimen.alpha_shape_group))

/**
 * Alloy's surface inside the owner's shape. The owner keeps its fill, input, layout and animation;
 * lighting is fitted against the actual foreground rather than changing the shared accent.
 */
@Composable
fun Modifier.alphaAlloySurface(
    shape: Shape,
    face: Color,
    foreground: Color,
    active: Boolean = false,
    enabled: Boolean = true,
): Modifier {
    if (!isAlphaAlloy()) return this
    val light =
        colorResource(
            if (active) R.color.alpha_alloy_active_highlight
            else R.color.alpha_alloy_inactive_highlight
        )
    val shadow =
        colorResource(
            if (active) R.color.alpha_alloy_active_shadow else R.color.alpha_alloy_inactive_shadow
        )
    val edge =
        colorResource(
            if (active) R.color.alpha_alloy_outline_active else R.color.alpha_alloy_outline_inactive
        )
    val strength = LocalContext.current.resources.getFloat(R.dimen.alpha_alloy_satin_strength)
    // Alloy is opaque even when the native owner supplies a translucent surface-effect role.
    val fill = face.copy(alpha = 1f)
    val lighting =
        remember(fill, foreground, strength, enabled) {
            if (enabled) satin(fill.toArgb(), foreground.toArgb(), strength) else null
        }
    return drawWithCache {
        val path =
            Path().apply {
                addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache))
            }
        val rim = 1.dp.toPx()
        onDrawBehind {
            clipPath(path) {
                drawPath(path, fill)
                if (lighting != null) {
                    drawPath(
                        path,
                        Brush.linearGradient(
                            listOf(lighting.first, lighting.second),
                            Offset.Zero,
                            Offset(size.width, size.height),
                        ),
                    )
                }
                if (enabled) {
                    // The outer half of each stroke is clipped; its inner half is the rim.
                    drawPath(
                        path,
                        Brush.verticalGradient(listOf(light, shadow)),
                        style = Stroke(4 * rim),
                    )
                }
                drawPath(path, edge, style = Stroke(2 * rim))
            }
        }
    }
}
