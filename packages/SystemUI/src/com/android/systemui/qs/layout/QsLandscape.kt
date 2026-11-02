/* Copyright (C) 2026 The AlphaDroid Project. SPDX-License-Identifier: Apache-2.0 */
package com.android.systemui.qs.layout

import kotlin.math.roundToInt

/** A16's 32dp landscape cap, with room for text enlarged by the system font setting. */
internal fun qsLandscapeHeaderHeight(
    normalHeight: Int,
    density: Float,
    fontScale: Float,
    landscape: Boolean,
): Int {
    if (!landscape) return normalHeight
    val cap = (32f * density * fontScale.coerceAtLeast(1f)).roundToInt()
    return normalHeight.coerceAtMost(cap)
}
