/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
import com.android.systemui.axdynamicbar.shared.IslandLanding
import com.android.systemui.axdynamicbar.shared.IslandRect
import com.android.systemui.axdynamicbar.shared.cornerOf
import com.android.systemui.axdynamicbar.shared.pillAlphaAt
import com.android.systemui.axdynamicbar.shared.rectAt
import com.android.systemui.axdynamicbar.shared.scaledBy
import com.android.systemui.axdynamicbar.shared.settle
import kotlin.math.abs

private fun near(a: Float, b: Float, tolerance: Float = 0.01f) = abs(a - b) <= tolerance

fun main() {
    // The spring itself: starts where told with the speed told, ends on the target.
    check(settle(10f, 100f, 0f, 7f, 0f) == 10f) { "starts at from" }
    check(near(settle(10f, 100f, 0f, 7f, 5f), 100f)) { "ends at to" }
    val dt = 0.0001f
    check(near((settle(0f, 0f, 50f, 7f, dt)) / dt, 50f, 1f)) { "leaves with the given velocity" }
    var last = 10f
    for (i in 1..200) {
        val now = settle(10f, 100f, 0f, 7f, i / 100f)
        check(now >= last && now <= 100f) { "never turns back or overshoots from rest" }
        last = now
    }

    val dock = IslandRect(150f, 4f, 256f, 37f)
    val from = IslandRect(80f, 150f, 330f, 510f)
    val landing = IslandLanding("p", 1_000L, 1f, from, 0f, 0f, omegaX = 12.6f, omegaY = 10.9f, omegaSize = 13.8f)
    val start = landing.rectAt(dock, 0f)
    check(near(start.left, from.left) && near(start.top, from.top) &&
        near(start.right, from.right) && near(start.bottom, from.bottom)) { "starts as the app's window" }
    val end = landing.rectAt(dock, IslandLanding.DURATION_MS / 1000f)
    check(near(end.left, dock.left, 0.5f) && near(end.top, dock.top, 0.5f) &&
        near(end.width, dock.width, 0.5f) && near(end.height, dock.height, 0.5f)) { "docked when it is over" }
    // The size settles before the climb is over: a pill below the camera first, then up onto it.
    val mid = landing.rectAt(dock, 0.3f)
    check(mid.height < 80f && mid.top > dock.top + 20f) { "a pill below the camera first" }
    check(landing.rectAt(dock, -1f) == start) { "a clock slightly behind does not run it backwards" }

    // Same wall time, half the animation time at 2x duration scale.
    check(landing.secondsAt(1_500L) == 0.5f)
    check(landing.copy(durationScale = 2f).secondsAt(1_500L) == 0.25f) { "follows the animator duration scale" }
    check(landing.copy(durationScale = 0f).secondsAt(1_000L) > 100f) { "animations off: already there" }

    check(landing.pillAlphaAt(0f) == 0f) { "the window is itself at first" }
    check(landing.pillAlphaAt(0.1f) == 0f && landing.pillAlphaAt(0.2f) == 1f) { "black pill by 0.2 s" }
    val soon = landing.rectAt(dock, 0.5f)
    check(soon.top - dock.top < 5f && soon.height - dock.height < 5f) { "as good as docked after half a second" }
    check(IslandLanding.DURATION_MS <= 1200L) { "and over soon after" }

    check(cornerOf(106f, 33f) == 16.5f) { "a pill has round ends" }
    check(cornerOf(200f, 300f) == IslandLanding.MAX_CORNER) { "a tall shape is a rounded rectangle" }

    val half = landing.copy(velocityY = -10f).scaledBy(0.5f)
    check(half.from == IslandRect(40f, 75f, 165f, 255f) && half.velocityY == -5f) { "px to dp" }
    println("IslandLanding: spring, start, dock, order, clock, duration scale, fade, corner, scale passed")
}
