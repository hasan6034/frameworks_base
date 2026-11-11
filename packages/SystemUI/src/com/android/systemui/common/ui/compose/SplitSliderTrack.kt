/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.common.ui.compose

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import com.android.internal.graphics.drawable.SplitTrackPath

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
): Path =
    SplitTrackPath.create(
            segment.left,
            segment.top,
            segment.right,
            segment.bottom,
            minOf(outer, track.minDimension / 2f),
            inside,
            vertical,
            atStart,
            inset,
        )
        .asComposePath()
