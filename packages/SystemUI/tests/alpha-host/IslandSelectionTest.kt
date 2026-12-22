/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
import com.android.systemui.axdynamicbar.shared.IslandInput
import com.android.systemui.axdynamicbar.shared.IslandMode
import com.android.systemui.axdynamicbar.shared.IslandSelection
import com.android.systemui.axdynamicbar.shared.ModeStep
import com.android.systemui.axdynamicbar.shared.cycle
import com.android.systemui.axdynamicbar.shared.nextMode
import com.android.systemui.axdynamicbar.shared.pinned
import com.android.systemui.axdynamicbar.shared.reselect
import com.android.systemui.axdynamicbar.shared.swap

fun main() {
    val s0 = reselect(listOf("call", "media", "timer"), emptyList(), IslandSelection())
    check(s0.mainId == "call" && s0.secondId == "media") { "priority order" }
    val s1 = swap(listOf("call", "media", "timer"), s0)
    check(s1.mainId == "media" && s1.secondId == "call" && s1.manualMainId == "media") { "real swap" }
    check(reselect(listOf("call", "media", "timer"), listOf("call", "media", "timer"), s1).mainId == "media") {
        "manual kept"
    }
    val s2 = reselect(listOf("alarm", "call", "media", "timer"), listOf("call", "media", "timer"), s1)
    check(s2.mainId == "alarm" && s2.secondId == "media" && s2.manualMainId == null) {
        "new higher event takes main, old main to bubble"
    }
    val s3 = reselect(listOf("call", "timer"), listOf("call", "media", "timer"), s1)
    check(s3.mainId == "call" && s3.secondId == "timer" && s3.manualMainId == null) { "manual event ended" }
    check(
        cycle(listOf("a", "b", "c"), reselect(listOf("a", "b", "c"), emptyList(), IslandSelection()), 1).let {
            it.mainId == "b" && it.secondId == "a"
        }
    ) { "cycle" }
    check(cycle(listOf("a", "b", "c"), IslandSelection("a", "b"), -1).mainId == "c") { "cycle wraps" }
    check(reselect(listOf("only"), emptyList(), IslandSelection()).secondId == null) { "one event: no bubble" }
    val landed = pinned(listOf("timer", "music"), "music")
    check(landed == IslandSelection("music", "timer", "music")) { "the app that closed into the pill has it" }
    check(reselect(listOf("timer", "music"), listOf("timer", "music"), landed).mainId == "music") { "and keeps it" }
    check(reselect(emptyList(), listOf("a"), IslandSelection("a")).mainId == null) { "nothing left" }
    check(nextMode(IslandMode.COMPACT, IslandInput.Tap).mode == IslandMode.EXPANDED) { "tap opens" }
    check(nextMode(IslandMode.COMPACT, IslandInput.AlertArrived) == ModeStep(IslandMode.ALERT, true)) {
        "alert grows the pill"
    }
    check(nextMode(IslandMode.ALERT, IslandInput.AlertArrived) == ModeStep(IslandMode.ALERT, true)) {
        "second alert restarts timer"
    }
    check(nextMode(IslandMode.ALERT, IslandInput.AlertTimeout).mode == IslandMode.COMPACT) { "alert shrinks back" }
    check(nextMode(IslandMode.ALERT, IslandInput.Tap).mode == IslandMode.EXPANDED) { "tap alert opens card" }
    check(nextMode(IslandMode.EXPANDED, IslandInput.AlertArrived).mode == IslandMode.EXPANDED) {
        "open card ignores alerts"
    }
    check(nextMode(IslandMode.EXPANDED, IslandInput.EventsChanged(0)).mode == IslandMode.HIDDEN) {
        "card closes when nothing left"
    }
    check(nextMode(IslandMode.ALERT, IslandInput.EventsChanged(0)).mode == IslandMode.ALERT) {
        "alert survives empty list"
    }
    check(nextMode(IslandMode.HIDDEN, IslandInput.EventsChanged(2)).mode == IslandMode.COMPACT) { "appears" }
    println("IslandSelection: priority, swap, manual, new event, ended, cycle, modes passed")
}
