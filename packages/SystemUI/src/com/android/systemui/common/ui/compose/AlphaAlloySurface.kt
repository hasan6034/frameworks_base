/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.common.ui.compose

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.dimensionResource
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
