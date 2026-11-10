/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.common.ui.compose

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * A track end cut at the thumb, with a small fillet at the cut. Once the cut enters the outer
 * corner, the fillet follows that circle instead of squeezing it into the segment's bounds. Fill,
 * border and inset filament all use this contour.
 */
internal fun splitSegmentPath(
    track: Size,
    segment: Rect,
    outer: Float,
    inside: Float,
    vertical: Boolean,
    atStart: Boolean,
    inset: Float = 0f,
): Path {
    val rect =
        Rect(
            segment.left + inset,
            segment.top + inset,
            segment.right - inset,
            segment.bottom - inset,
        )
    val path = Path()
    if (rect.isEmpty) return path
    val length = if (vertical) rect.height else rect.width
    val thickness = if (vertical) rect.width else rect.height
    val far = (minOf(outer, track.minDimension / 2f) - inset).coerceAtLeast(0f)
    val near = (inside - inset).coerceAtLeast(0f).coerceAtMost(thickness / 2f)
    if (length < 2f * near) return path

    // Work from the outer end toward the thumb, then map to either axis and either track end.
    fun point(along: Float, across: Float): Offset =
        if (vertical) {
            Offset(rect.left + across, if (atStart) rect.top + along else rect.bottom - along)
        } else {
            Offset(if (atStart) rect.left + along else rect.right - along, rect.top + across)
        }
    fun line(along: Float, across: Float) {
        val p = point(along, across)
        path.lineTo(p.x, p.y)
    }
    fun arc(along: Float, across: Float, radius: Float, start: Float, sweep: Float) {
        if (radius <= 0f) {
            line(along, across)
            return
        }
        val center = point(along, across)
        val angle =
            when {
                vertical && atStart -> 90f - start
                vertical -> start - 90f
                atStart -> start
                else -> 180f - start
            }
        val direction = if (vertical == atStart) -1f else 1f
        path.arcTo(
            Rect(center - Offset(radius, radius), Size(radius * 2f, radius * 2f)),
            angle,
            sweep * direction,
            forceMoveTo = false,
        )
    }

    val joinY: Float
    val joinAngle: Float
    if (length >= far + near) {
        joinY = near
        joinAngle = 270f
    } else {
        // Internal tangency: the fillet's center is (length - near, joinY), a distance
        // far - near from the outer circle's center (far, far). Neither radius changes.
        val dx = length - near - far
        val distance = far - near
        val dy = sqrt((distance * distance - dx * dx).coerceAtLeast(0f))
        joinY = far - dy
        joinAngle = 360f + Math.toDegrees(atan2(-dy, dx).toDouble()).toFloat()
    }
    val start = point(0f, far)
    path.moveTo(start.x, start.y)
    arc(far, far, far, 180f, joinAngle - 180f)
    arc(length - near, joinY, near, joinAngle, 360f - joinAngle)
    line(length, thickness - joinY)
    arc(length - near, thickness - joinY, near, 0f, 360f - joinAngle)
    arc(far, thickness - far, far, 360f - joinAngle, joinAngle - 180f)
    path.close()
    return path
}
