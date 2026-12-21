/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.ui.compose

import com.android.systemui.statusbar.chips.ui.model.Chronometer
import com.android.systemui.statusbar.chips.ui.model.OngoingActivityChipModel

/**
 * A16's `Content.Timer.startTimeMs`: the elapsed-realtime the chip's timer counts from (or, for a
 * countdown, to). A17 keeps a [Chronometer] instead; a paused one is mapped so that "now minus
 * start" gives its frozen duration at the moment of reading.
 */
internal val OngoingActivityChipModel.Content.Timer.startTimeMs: Long
    get() =
        when (val chronometer = value) {
            is Chronometer.Running -> chronometer.eventTime.asElapsedRealtime(timeSource)
            is Chronometer.Paused -> timeSource.elapsedRealtime() - chronometer.atDuration.toMillis()
        }

/** A16's `Content.Timer.isEventInFuture`: the timer counts down to [startTimeMs]. */
internal val OngoingActivityChipModel.Content.Timer.isEventInFuture: Boolean
    get() = (value as? Chronometer.Running)?.isCountdown == true
