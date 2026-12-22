/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
import com.android.systemui.axdynamicbar.shared.HeldTimer
import com.android.systemui.axdynamicbar.shared.heldTimer
import com.android.systemui.axdynamicbar.shared.pausedCount
import com.android.systemui.axdynamicbar.shared.saysPaused
import com.android.systemui.axdynamicbar.shared.timerEndElapsed

private const val CLOCK = "com.google.android.deskclock"

private fun alarm(whenElapsed: Long, pkg: String, tag: String) =
    """
    |    ELAPSED_WAKEUP #5: Alarm{2e86782 type 2 origWhen $whenElapsed whenElapsed $whenElapsed $pkg}
    |      tag=*walarm*:$tag
    |      type=ELAPSED_WAKEUP origWhen=+4m48s62ms window=0 repeatInterval=0 count=0 flags=0x5
    |"""
        .trimMargin()

fun main() {
    val expired = "com.android.deskclock.action.TIMER_EXPIRED"
    val packages = setOf(CLOCK)
    val history =
        """
        |      #1: Reason=alarm_cancelled elapsed=-8m59s593ms rtc=2026-12-22 21:03:41.882
        |        Snapshot:
        |          type=ELAPSED_WAKEUP tag=*walarm*:$expired
        |"""
            .trimMargin()
    fun end(dump: String) = timerEndElapsed(dump, packages, nowElapsed = 1_000L)

    check(end(alarm(841_619, CLOCK, expired) + history) == 841_619L) { "a running timer" }
    check(end(history) == null) { "a cancelled timer is only history" }
    check(end("") == null) { "nothing to read" }
    check(end(alarm(9_000, CLOCK, "com.android.deskclock.action.UPDATE_ALARM_INSTANCES")) == null) {
        "Clock's other alarms are not timers"
    }
    check(end(alarm(9_000, "com.other", expired)) == null) { "another app's alarm" }
    check(end(alarm(9_000, CLOCK, expired) + alarm(5_000, CLOCK, expired)) == 5_000L) {
        "of two timers the one that ends first"
    }
    check(end(alarm(900, CLOCK, expired)) == null) { "already over" }

    check(heldTimer(null, false, 60_000) == HeldTimer.SHOW) { "started inside Clock" }
    check(heldTimer(60_000, false, 60_400) == HeldTimer.KEEP) { "the same one, measured again" }
    check(heldTimer(60_000, false, 120_000) == HeldTimer.SHOW) { "a minute added" }
    check(heldTimer(60_000, true, 60_000) == HeldTimer.SHOW) { "resumed" }
    check(heldTimer(60_000, false, null) == HeldTimer.DROP) { "cancelled inside Clock" }
    check(heldTimer(60_000, true, null) == HeldTimer.KEEP) { "a paused timer has no alarm" }
    check(heldTimer(null, false, null) == HeldTimer.KEEP) { "no timer at all" }
    // A paused count stands still, however often Clock posts it again.
    check(pausedCount(258_233L, null, 999L) == 258_233L) { "as the notification says" }
    check(pausedCount(null, null, 61_000L) == 61_000L) { "what was on the clock when it paused" }
    check(pausedCount(null, 61_000L, 30_000L) == 61_000L) { "posted again: still the same" }
    check(pausedCount(null, null, -5L) == null) { "over, or unknown" }
    check(saysPaused("Zamanlayıcı duraklatıldı", "Duraklatıldı")) { "no need to say it twice" }
    check(!saysPaused("Çay", "Duraklatıldı")) { "a timer with a name of its own" }

    println("ClockTimer: alarm list, started, extended, cancelled and paused timers passed")
}
