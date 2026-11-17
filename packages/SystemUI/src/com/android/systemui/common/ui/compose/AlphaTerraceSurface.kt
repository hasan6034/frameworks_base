/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.common.ui.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.booleanResource
import com.android.systemui.res.R

@Composable
@ReadOnlyComposable
fun isAlphaTerrace(): Boolean =
    booleanResource(R.bool.alpha_style_applied) && booleanResource(R.bool.alpha_style_terrace)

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
