/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
import com.android.systemui.axdynamicbar.shared.ClockButton
import com.android.systemui.axdynamicbar.shared.NOW_BAR_PEEK
import com.android.systemui.axdynamicbar.shared.clockButton
import com.android.systemui.axdynamicbar.shared.nowBarBehind
import com.android.systemui.axdynamicbar.shared.nowBarDragDepth
import com.android.systemui.axdynamicbar.shared.nowBarFront
import com.android.systemui.axdynamicbar.shared.nowBarLeavingPose
import com.android.systemui.axdynamicbar.shared.nowBarNext
import com.android.systemui.axdynamicbar.shared.nowBarPose
import com.android.systemui.axdynamicbar.shared.nowBarSize
import com.android.systemui.axdynamicbar.shared.nowBarSwipe
import kotlin.math.abs

private fun near(a: Float, b: Float) = abs(a - b) < 0.05f

fun main() {
    // Which card is in front.
    val none = emptyList<String>()
    fun front(keys: List<String>, before: List<String>, current: String?, earlier: String? = null, first: String? = null) =
        nowBarFront(keys, before, current, earlier, first)
    check(front(listOf("a", "b"), none, null) == "a") { "the first one" }
    check(front(listOf("a", "b"), none, null, first = "b") == "b") { "what the pill showed when the screen locked" }
    check(front(listOf("a", "b"), none, null, first = "x") == "a") { "unless the lock screen has no card for it" }
    check(front(listOf("a", "b"), listOf("a", "b"), "b", first = "a") == "b") { "the user's choice stays" }
    check(front(listOf("n", "a", "b"), listOf("a", "b"), "b") == "n") { "a new one shows itself" }
    check(front(listOf("a", "b", "n"), listOf("a", "b"), "a") == "n") { "wherever it ranks" }
    check(front(listOf("a", "b"), listOf("a", "b", "n"), "n", earlier = "a") == "a") { "gone: back to the one before it" }
    check(front(listOf("a", "c"), listOf("a", "b", "c"), "b") == "c") { "or the one behind it" }
    check(front(listOf("a"), listOf("a", "b"), "b", earlier = "x") == "a") { "gone from the end" }
    check(front(none, listOf("a"), "a") == null) { "nothing left" }

    check(nowBarNext(listOf("a", "b", "c"), "c", true) == "a") { "round the pile" }
    check(nowBarNext(listOf("a", "b", "c"), "a", false) == "c") { "and back" }
    check(nowBarNext(listOf("a"), "a", true) == null) { "a single card has no next" }
    check(nowBarBehind(listOf("a", "b"), "b") == "a") { "the card peeking out" }
    check(nowBarBehind(listOf("a"), "a") == null) { "nothing behind a single card" }

    // Where a card lies.
    check(nowBarPose(0f).let { it.offsetY == 0f && it.scale == 1f && it.alpha == 1f && it.contentAlpha == 1f }) { "in front" }
    check(nowBarPose(1f).let { it.offsetY == NOW_BAR_PEEK && it.scale < 1f && it.alpha == 1f && it.contentAlpha == 0f }) { "peeks out, blank" }
    check(nowBarPose(2f).alpha == 0f) { "no third edge" }

    // A swiped card goes on from under the finger, over the top, and ends as the card behind.
    val drag = -30f
    val start = nowBarDragDepth(drag)
    check(start > 0f && start < 1f)
    check(near(nowBarLeavingPose(start, start, drag, -1, true).offsetY, drag)) { "no jump on release" }
    check(nowBarLeavingPose(0.6f, start, drag, -1, true).offsetY < -20f) { "still up on its way" }
    check(nowBarLeavingPose(1f, start, drag, -1, true) == nowBarPose(1f)) { "ends behind" }
    check(nowBarLeavingPose(1f, start, drag, -1, false).alpha == 0f) { "ends hidden under another" }
    check(nowBarLeavingPose(0.5f, 0f, 0f, 1, true).offsetY > 20f) { "or below, swiped down" }

    // A swipe needs distance or speed.
    check(nowBarSwipe(-10f, 0f) == 0) { "too short" }
    check(nowBarSwipe(-30f, 0f) == -1) { "up" }
    check(nowBarSwipe(30f, 0f) == 1) { "down" }
    check(nowBarSwipe(-10f, -600f) == -1) { "a flick" }
    check(nowBarSwipe(-30f, 600f) == 0) { "taken back" }

    // Small between the shortcuts, wide over them.
    val small = nowBarSize(0f, 411f, 76f)
    val wide = nowBarSize(1f, 411f, 76f)
    check(small.width <= 411f - 2 * 76f && small.height == 48f) { "clear of the shortcuts" }
    check(wide.width > 380f && wide.width < 411f && wide.height > small.height) { "nearly the screen" }
    check(nowBarSize(0.5f, 411f, 76f).width.let { it > small.width && it < wide.width })
    check(nowBarSize(1f, 900f, 76f).width <= 460f) { "not across a tablet" }

    // Clock's buttons, whose names are in the user's language.
    check(clockButton(0, 2, paused = false, isTimer = true) == ClockButton.PAUSE)
    check(clockButton(1, 2, paused = false, isTimer = true) == ClockButton.ADD_MINUTE)
    check(clockButton(0, 2, paused = true, isTimer = true) == ClockButton.RESUME)
    check(clockButton(1, 2, paused = true, isTimer = false) == ClockButton.RESET)
    check(clockButton(1, 2, paused = false, isTimer = false) == ClockButton.LAP)
    check(clockButton(0, 1, paused = false, isTimer = true) == ClockButton.RESET) { "two timers: resets both" }

    println("NowBar: front, order, poses, swipe, sizes, clock buttons passed")
}
