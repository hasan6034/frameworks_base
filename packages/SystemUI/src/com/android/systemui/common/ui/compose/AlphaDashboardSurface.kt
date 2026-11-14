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
import androidx.compose.ui.unit.dp
import com.android.internal.R as InternalR
import com.android.internal.graphics.ColorUtils
import com.android.systemui.res.R
import kotlin.math.max
import kotlin.math.min

@Composable
@ReadOnlyComposable
fun isAlphaDashboard(): Boolean =
    booleanResource(R.bool.alpha_style_applied) && booleanResource(R.bool.alpha_style_dashboard)

internal data class DashboardSurfaceColors(
    val body: Color,
    val topBevel: Color,
    val bottomBevel: Color,
    val outerRim: Color,
    val chamberFill: Color,
    val chamberRim: Color,
)

internal fun dashboardColors(
    face: Int,
    ink: Int,
    edge: Int,
    line: Int,
    inset: Int,
    active: Boolean,
    enabled: Boolean,
): DashboardSurfaceColors {
    if (!enabled) {
        return DashboardSurfaceColors(
            body = Color(face),
            topBevel = Color(0x18FFFFFF),
            bottomBevel = Color(0x22000000),
            outerRim = Color(ColorUtils.blendARGB(face, edge, 0.25f)),
            chamberFill = Color(face),
            chamberRim = Color(ColorUtils.blendARGB(face, edge, 0.20f)),
        )
    }
    if (active) {
        return DashboardSurfaceColors(
            body = Color(face),
            topBevel = Color(0x73FFFFFF), // rgba(255, 255, 255, 0.45)
            bottomBevel = Color(0x59000000), // rgba(0, 0, 0, 0.35)
            outerRim = Color(0x4DFFFFFF), // rgba(255, 255, 255, 0.30)
            // The study's 18% white, as far as the glyph on it keeps its contrast tier.
            chamberFill = satin(face, ink, 0.18f)?.first ?: Color(face),
            chamberRim = Color(0x6BFFFFFF), // rgba(255, 255, 255, 0.42)
        )
    }
    return DashboardSurfaceColors(
        body = Color(face),
        topBevel = Color(0x38FFFFFF), // rgba(255, 255, 255, 0.22)
        bottomBevel = Color(0x52000000), // rgba(0, 0, 0, 0.32)
        outerRim = Color(ColorUtils.setAlphaComponent(edge, 140)), // color-mix(edge 55%, transparent)
        chamberFill = Color(inset),
        chamberRim = Color(line),
    )
}

/** The study's dish around a 1x1 tile's glyph. */
private val ChamberSize = 42.dp

/**
 * Dashboard's Cockpit Modules (Option B) inside the owner's shape: top and bottom bevels and a
 * 1.5dp micro-rim. A 1x1 tile ([iconTile]) also gets a chamber around its glyph, as round as the
 * tile's corner carried in to it and never squarer than a control. Wider tiles, their toggle wells
 * and controls stay one card.
 */
@Composable
fun Modifier.alphaDashboardSurface(
    shape: Shape,
    face: Color,
    foreground: Color,
    active: Boolean = false,
    enabled: Boolean = true,
    iconTile: Boolean = false,
): Modifier {
    if (!isAlphaDashboard()) return this
    val edge = colorResource(InternalR.color.alpha_role_boundary)
    val line = colorResource(InternalR.color.alpha_role_line)
    val inset = colorResource(InternalR.color.alpha_role_inset)
    val chamberCorner = dimensionResource(InternalR.dimen.alpha_shape_control)
    val fill = face.copy(alpha = 1f)
    val colors =
        remember(fill, foreground, edge, line, inset, active, enabled) {
            dashboardColors(
                face = fill.toArgb(),
                ink = foreground.toArgb(),
                edge = edge.toArgb(),
                line = line.toArgb(),
                inset = inset.toArgb(),
                active = active,
                enabled = enabled,
            )
        }
    return drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this@drawWithCache)
        val outerPath = Path().apply { addOutline(outline) }
        val rim = 1.dp.toPx()
        // A small tile keeps a margin of its own face around the chamber.
        val chamberSize = min(ChamberSize.toPx(), size.minDimension * 0.66f)
        val tileCorner = (outline as? Outline.Rounded)?.roundRect?.topLeftCornerRadius?.x ?: 0f
        val chamberInset = (size.minDimension - chamberSize) / 2f
        val chamberRadius =
            min(
                max(chamberCorner.toPx(), min(tileCorner, size.minDimension / 2f) - chamberInset),
                chamberSize / 2f,
            )
        val chamberRect =
            Rect(
                (size.width - chamberSize) / 2f,
                (size.height - chamberSize) / 2f,
                (size.width + chamberSize) / 2f,
                (size.height + chamberSize) / 2f,
            )
        val chamberStroke = 1.5f * rim
        onDrawBehind {
            clipPath(outerPath) {
                // 1. Solid tonal body
                drawPath(outerPath, colors.body)

                // 2. Cockpit chamber module
                if (iconTile) {
                    drawRoundRect(
                        colors.chamberFill,
                        topLeft = chamberRect.topLeft,
                        size = chamberRect.size,
                        cornerRadius = CornerRadius(chamberRadius),
                    )
                    // Inside the chamber, as the study's inset rim.
                    drawRoundRect(
                        colors.chamberRim,
                        topLeft =
                            chamberRect.topLeft + Offset(chamberStroke / 2f, chamberStroke / 2f),
                        size =
                            Size(
                                chamberRect.width - chamberStroke,
                                chamberRect.height - chamberStroke,
                            ),
                        cornerRadius = CornerRadius(max(chamberRadius - chamberStroke / 2f, 0f)),
                        style = Stroke(chamberStroke),
                    )
                }

                // 3. Top bevel highlight (inset 0 2px 0)
                drawRect(
                    Brush.verticalGradient(
                        colors = listOf(colors.topBevel, Color.Transparent),
                        startY = 0f,
                        endY = 3f * rim,
                    ),
                    topLeft = Offset.Zero,
                    size = Size(size.width, 3f * rim),
                )

                // 4. Bottom bevel shadow (inset 0 -2px 0)
                drawRect(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, colors.bottomBevel),
                        startY = size.height - 3f * rim,
                        endY = size.height,
                    ),
                    topLeft = Offset(0f, size.height - 3f * rim),
                    size = Size(size.width, 3f * rim),
                )

                // 5. Perimeter micro-rim (clipped so double-width gives 1.5dp inside)
                drawPath(
                    outerPath,
                    colors.outerRim,
                    style = Stroke(3f * rim),
                )
            }
        }
    }
}
