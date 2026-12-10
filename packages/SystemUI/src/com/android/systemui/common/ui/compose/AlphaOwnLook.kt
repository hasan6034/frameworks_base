/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.common.ui.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.integerResource
import com.android.internal.R as InternalR
import com.android.internal.graphics.drawable.AlphaQsFaces
import com.android.systemui.common.ui.drawable.createAlphaOwnLook
import kotlin.math.min

/**
 * Shared own-look handle provided by [AlphaQsScope] so every tile/control in QS reuses one
 * [AlphaQsFaces] instance instead of resolving 23 theme colors per tile.
 */
internal class AlphaOwnLookHolder(val faces: AlphaQsFaces?)

internal val LocalAlphaOwnLookHolder = staticCompositionLocalOf<AlphaOwnLookHolder?> { null }

/**
 * The applied style's own look, which the framework paints in each surface's own colors, its
 * accent the companion inside [AlphaCompanion]. Null under Stock.
 */
@Composable
fun alphaOwnLook(): AlphaQsFaces? {
    val companion = LocalAlphaCompanion.current
    if (!companion) {
        LocalAlphaOwnLookHolder.current?.let { return it.faces }
    }
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val family = integerResource(InternalR.integer.alpha_style_variation) / 10
    return remember(context, configuration, family, companion) {
        context.createAlphaOwnLook()?.apply {
            if (companion) useCompanion(context.resources, context.theme)
        }
    }
}

/**
 * The own look's [part] inside [shape], in [face] and [foreground]. Dashboard glass's takes the
 * [glass] it is drawn with now.
 */
internal fun Modifier.alphaOwnSurface(
    own: AlphaQsFaces,
    shape: Shape,
    face: Color,
    foreground: Color,
    active: Boolean,
    enabled: Boolean,
    iconTile: Boolean,
    part: AlphaQsPart,
    glass: AlphaGlassMaterial? = null,
): Modifier {
    val fill = face.toArgb()
    val ink = foreground.toArgb()
    return drawWithCache {
        val radii = shape.createOutline(size, layoutDirection, this).cornerRadii()
        val paint: DrawScope.() -> Unit = {
            glass?.let { own.setGlass(it.coat, it.solid, it.reflection, it.glint, it.wellShare) }
            drawIntoCanvas {
                own.drawOwn(
                    it.nativeCanvas,
                    part.id,
                    size.width,
                    size.height,
                    radii,
                    fill,
                    ink,
                    active,
                    enabled,
                    iconTile,
                )
            }
        }
        if (part == AlphaQsPart.Rim) {
            onDrawWithContent {
                drawContent()
                paint()
            }
        } else {
            onDrawBehind(paint)
        }
    }
}

/** An outline's corners from the top left, clockwise. A path's are read as fully round. */
private fun Outline.cornerRadii(): FloatArray =
    when (this) {
        is Outline.Rounded ->
            with(roundRect) {
                floatArrayOf(
                    topLeftCornerRadius.x,
                    topRightCornerRadius.x,
                    bottomRightCornerRadius.x,
                    bottomLeftCornerRadius.x,
                )
            }
        is Outline.Rectangle -> FloatArray(4)
        is Outline.Generic -> FloatArray(4) { min(bounds.width, bounds.height) / 2f }
    }
