/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.common.ui.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.unit.LayoutDirection
import com.android.internal.R as InternalR
import com.android.internal.graphics.drawable.AlphaQsFaces
import com.android.systemui.common.ui.drawable.createAlphaOwnLook
import kotlin.math.min

/** A face of a QS package. A package lights a button its own way, and a tile another. */
enum class AlphaQsPart(internal val id: Int) {
    Tile(AlphaQsFaces.TILE),
    WideTile(AlphaQsFaces.WIDE_TILE),
    Button(AlphaQsFaces.BUTTON),
    Media(AlphaQsFaces.MEDIA),
    /** The sound control's bar. */
    Bar(AlphaQsFaces.BAR),
    /** The selected sound mode. */
    Knob(AlphaQsFaces.KNOB),
    /** What a tile's icon sits on. */
    Key(AlphaQsFaces.KEY),
    /** The media card's edge, over its artwork. */
    Rim(AlphaQsFaces.RIM),
}

/**
 * The QS package in force: the faces that go with the style's QS slider. Null outside QS, and for a
 * QS choice that keeps the style's own faces.
 */
val LocalAlphaQsPackage = staticCompositionLocalOf<AlphaQsPackage?> { null }

class AlphaQsPackage internal constructor(private val faces: AlphaQsFaces) {
    /** Whether a tile's icon sits on a [AlphaQsPart.Key]. */
    val hasIconKey: Boolean
        get() = faces.hasIconKey()

    /** Whether a large tile is cut in two, its icon's piece and its labels', [splitGap] apart. */
    val hasSplitTile: Boolean
        get() = faces.hasSplitTile()

    /** The gap between a split tile's pieces, in pixels. */
    val splitGap: Float
        get() = faces.splitGap()

    /** The color of a face, for a transition that starts from it. */
    fun face(part: AlphaQsPart, on: Boolean, enabled: Boolean = true): Color =
        Color(faces.face(part.id, on, enabled))

    /** The color of icons and text on a face. */
    fun ink(part: AlphaQsPart, on: Boolean, enabled: Boolean = true): Color =
        Color(faces.ink(part.id, on, enabled))

    /**
     * Draws a face [width] by [height] at the scope's origin. A split package cuts a
     * [AlphaQsPart.WideTile] [splitAt] pixels from its start; 0 draws it whole.
     */
    fun draw(
        scope: DrawScope,
        part: AlphaQsPart,
        width: Float,
        height: Float,
        radius: Float,
        on: Boolean,
        enabled: Boolean,
        splitAt: Float = 0f,
    ) {
        scope.drawIntoCanvas {
            val canvas = it.nativeCanvas
            val save = canvas.save()
            if (scope.layoutDirection == LayoutDirection.Rtl) {
                canvas.translate(width, 0f)
                canvas.scale(-1f, 1f)
            }
            faces.draw(canvas, part.id, width, height, radius, on, enabled, splitAt)
            canvas.restoreToCount(save)
        }
    }
}

/** A root of QS. Inside it the style's QS choice draws the faces; outside it the style does. */
@Composable
fun AlphaQsScope(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val design = integerResource(InternalR.integer.alpha_style_qs)
    val family = integerResource(InternalR.integer.alpha_style_variation) / 10
    val glass = alphaGlassMaterial()
    val pack =
        remember(context, configuration, design, glass) {
            AlphaQsFaces.create(context.resources, context.theme, design)?.let { faces ->
                faces.setGlass(
                    glass?.coat ?: 1f,
                    glass?.solid ?: true,
                    glass?.reflection ?: 0f,
                    glass?.glint ?: 0f,
                )
                AlphaQsPackage(faces)
            }
        }
    val ownHolder =
        remember(context, configuration, family, pack) {
            if (pack != null) null else AlphaOwnLookHolder(context.createAlphaOwnLook())
        }
    CompositionLocalProvider(
        LocalAlphaQsPackage provides pack,
        LocalAlphaOwnLookHolder provides ownHolder,
        content = content,
    )
}

/** [native] on a button that a QS package lights with an ink of its own. */
@Composable
@ReadOnlyComposable
fun alphaQsInk(
    native: Color,
    active: Boolean,
    enabled: Boolean = true,
    part: AlphaQsPart = AlphaQsPart.Button,
): Color = LocalAlphaQsPackage.current?.ink(part, active, enabled) ?: native

/**
 * The package's face inside [shape], which replaces the style's surface. [splitAt] places a split
 * package's cut, in pixels from the face's start.
 */
internal fun Modifier.alphaQsFace(
    pack: AlphaQsPackage,
    shape: Shape,
    part: AlphaQsPart,
    on: Boolean,
    enabled: Boolean,
    splitAt: (DrawScope.() -> Float)? = null,
): Modifier = drawWithCache {
    val radius = shape.createOutline(size, layoutDirection, this).cornerRadius()
    if (part == AlphaQsPart.Rim) {
        onDrawWithContent {
            drawContent()
            pack.draw(this, part, size.width, size.height, radius, on, enabled)
        }
    } else {
        onDrawBehind {
            val cut = splitAt?.takeIf { pack.hasSplitTile }?.invoke(this) ?: 0f
            pack.draw(this, part, size.width, size.height, radius, on, enabled, cut)
        }
    }
}

private fun Outline.cornerRadius(): Float =
    when (this) {
        is Outline.Rounded -> roundRect.topLeftCornerRadius.x
        is Outline.Rectangle -> 0f
        // A path has no corner to read. QS draws its faces in rounded rectangles.
        is Outline.Generic -> min(bounds.width, bounds.height) / 2f
    }
