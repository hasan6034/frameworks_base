/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.shared

/**
 * A timer or stopwatch read from a MetricStyle notification (A17's Google Clock posts them that
 * way, with no title and no chronometer view): the wall-clock time its count reaches zero, the
 * same instant in elapsed realtime, and whether it is paused. For a paused count the instants
 * are what they would be if it resumed now, and [pausedMs] is the time it stands at.
 */
data class MetricClock(
    val zeroWallMs: Long,
    val zeroElapsedMs: Long,
    val isPaused: Boolean,
    val pausedMs: Long? = null,
)

/**
 * The [MetricClock] of a `Notification.MetricStyle.TimeDifference`: it carries exactly one of a
 * wall-clock zero time, an elapsed-realtime zero, or (paused) the duration from zero.
 */
fun metricClock(
    zeroTimeMs: Long?,
    zeroElapsedMs: Long?,
    pausedMs: Long?,
    nowWallMs: Long,
    nowElapsedMs: Long,
): MetricClock? =
    when {
        pausedMs != null -> MetricClock(nowWallMs + pausedMs, nowElapsedMs + pausedMs, true, pausedMs)
        zeroTimeMs != null ->
            MetricClock(zeroTimeMs, nowElapsedMs + (zeroTimeMs - nowWallMs), false)
        zeroElapsedMs != null ->
            MetricClock(nowWallMs + (zeroElapsedMs - nowElapsedMs), zeroElapsedMs, false)
        else -> null
    }

// ---- Android-only below ----

/** A MetricStyle notification's critical metric: its label and its TimeDifference, if any. */
internal data class NotificationMetric(
    val label: String?,
    val clock: MetricClock?,
    val countDown: Boolean,
)

private const val EXTRA_METRICS = "android.metrics"
private const val EXTRA_METRICS_CRITICAL_INDEX = "android.metrics.criticalIndex"
private const val TYPE_TIME_DIFFERENCE = 1

/** Reads the critical metric out of [extras] (the keys of Notification.MetricStyle), or null. */
internal fun readNotificationMetric(extras: android.os.Bundle): NotificationMetric? {
    val metrics =
        extras.getParcelableArrayList(EXTRA_METRICS, android.os.Bundle::class.java)
            ?.takeIf { it.isNotEmpty() } ?: return null
    val index = extras.getInt(EXTRA_METRICS_CRITICAL_INDEX, 0).coerceIn(0, metrics.size - 1)
    val metric = metrics[index]
    val value = metric.getBundle("value")
    val clock =
        value?.takeIf { it.getInt("_type") == TYPE_TIME_DIFFERENCE }?.let {
            metricClock(
                zeroTimeMs = if (it.containsKey("zeroTime")) it.getLong("zeroTime") else null,
                zeroElapsedMs =
                    if (it.containsKey("zeroElapsedRealtime")) it.getLong("zeroElapsedRealtime")
                    else null,
                pausedMs = if (it.containsKey("pausedDuration")) it.getLong("pausedDuration") else null,
                nowWallMs = System.currentTimeMillis(),
                nowElapsedMs = android.os.SystemClock.elapsedRealtime(),
            )
        }
    return NotificationMetric(
        label = metric.getString("label")?.takeIf { it.isNotBlank() },
        clock = clock,
        countDown = value?.getBoolean("countDown") ?: false,
    )
}
