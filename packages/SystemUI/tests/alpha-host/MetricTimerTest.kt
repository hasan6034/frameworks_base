/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
import com.android.systemui.axdynamicbar.shared.MetricClock
import com.android.systemui.axdynamicbar.shared.metricClock

fun main() {
    // A17's Google Clock posts timers and stopwatches as MetricStyle TimeDifference values.
    val nowWall = 1_000_000L
    val nowElapsed = 50_000L
    check(metricClock(null, 170_000L, null, nowWall, nowElapsed) == MetricClock(1_120_000L, 170_000L, false)) {
        "running, by elapsed realtime: ends 120 s from now"
    }
    check(metricClock(1_300_000L, null, null, nowWall, nowElapsed) == MetricClock(1_300_000L, 350_000L, false)) {
        "running, by wall time"
    }
    check(metricClock(null, null, 45_000L, nowWall, nowElapsed) == MetricClock(1_045_000L, 95_000L, true, pausedMs = 45_000L)) {
        "paused: 45 s left, frozen"
    }
    check(metricClock(null, null, null, nowWall, nowElapsed) == null) { "no time at all" }
    println("MetricTimer: elapsed, wall, paused, empty passed")
}
