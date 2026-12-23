/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.alpha

/** Settings.Secure.QS_PANEL_BLUR_INTENSITY when unset: full blur, as in A16. */
const val QS_PANEL_BLUR_INTENSITY_DEFAULT = 100

/** The shade's blur radius at the user's intensity, 0 to 100 percent of [radiusPx]. */
fun qsBlurRadius(radiusPx: Int, intensityPercent: Int): Int =
    radiusPx * intensityPercent.coerceIn(0, 100) / 100
