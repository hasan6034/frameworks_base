/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.volume.dialog.ui.utils

import androidx.compose.ui.util.lerp
import android.view.View
import org.lineageos.internal.util.VolumePanelLayout

/** How far a side deck's card slides in from the screen's edge, and Top canopy's settles in. */
private const val SIDE_SLIDE_DP = 30f
private const val CANOPY_RISE_DP = 14f

/**
 * Pops a deck's card in from the screen's edge it sits on, or settles it into place around its
 * centre for Top canopy, growing as it comes: [fraction] runs from 0, hidden, to 1, shown. The
 * card's tag is the layout.
 */
internal fun View.applyDeckEntrance(fraction: Float, isLeft: Boolean) {
    val shown = fraction.coerceAtLeast(0f)
    val density = resources.displayMetrics.density
    alpha = (shown * 1.6f).coerceIn(0f, 1f)
    val scale: Float
    if (tag == VolumePanelLayout.TOP_CANOPY) {
        pivotX = width / 2f
        pivotY = height / 2f
        translationY = (1f - shown) * -CANOPY_RISE_DP * density
        scale = lerp(0.92f, 1f, shown)
    } else {
        pivotX = if (isLeft) 0f else width.toFloat()
        pivotY = height / 2f
        translationX = (1f - shown) * (if (isLeft) -SIDE_SLIDE_DP else SIDE_SLIDE_DP) * density
        scale = lerp(0.9f, 1f, shown)
    }
    scaleX = scale
    scaleY = scale
}
