/* Copyright (C) 2026 The AlphaDroid Project. SPDX-License-Identifier: Apache-2.0 */
package com.android.systemui.qs.layout

/**
 * How far a drawn handle moves from the thumb's position on the track, so that a handle longer than
 * the thumb stays inside the slider at both limits. The slider is one thumb longer than its track.
 */
internal fun qsSliderHandleShift(
    position: Float,
    track: Float,
    handle: Float,
    thumb: Float,
): Float {
    val inset = ((handle - thumb) / 2).coerceAtLeast(0f)
    return position.coerceIn(inset, (track - inset).coerceAtLeast(inset)) - position
}

/** Keep the last user value separate from animated/externally reported slider state. */
internal class QsSliderGesture {
    var pointerDown = false
    private var pending: Float? = null

    fun change(value: Float) {
        pending = value
    }

    fun finish(): Float? = pending.also { pending = null }
}
