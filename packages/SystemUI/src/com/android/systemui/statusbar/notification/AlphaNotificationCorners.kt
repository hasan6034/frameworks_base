/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.notification

import android.content.res.Resources
import androidx.annotation.DimenRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.Dp
import com.android.internal.R as InternalR
import com.android.systemui.res.R
import kotlin.math.min

/**
 * A notification card's corners under the shape: the shape's group corner, as the QS media card
 * takes, and AOSP's own while Stock keeps the native shape. A stacked card's small joining corner
 * stays AOSP's, never rounder than the card.
 */
object AlphaNotificationCorners {
    @DimenRes
    private fun corner(res: Resources): Int =
        if (res.getBoolean(InternalR.bool.alpha_theme_aosp)) R.dimen.notification_corner_radius
        else InternalR.dimen.alpha_shape_group

    @JvmStatic fun radius(res: Resources): Float = res.getDimension(corner(res))

    @JvmStatic fun radiusPixelSize(res: Resources): Int = res.getDimensionPixelSize(corner(res))

    @JvmStatic
    fun smallRadius(res: Resources): Float =
        min(res.getDimension(R.dimen.notification_corner_radius_small), radius(res))

    @Composable
    fun radius(): Dp =
        dimensionResource(
            if (booleanResource(InternalR.bool.alpha_theme_aosp)) R.dimen.notification_corner_radius
            else InternalR.dimen.alpha_shape_group
        )
}
