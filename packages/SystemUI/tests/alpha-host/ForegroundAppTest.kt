/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
import com.android.systemui.axdynamicbar.shared.ForegroundApp
import com.android.systemui.axdynamicbar.shared.leaving
import com.android.systemui.axdynamicbar.shared.movedToFront
import com.android.systemui.axdynamicbar.shared.released

fun main() {
    val music = ForegroundApp("music")
    // Home is moved to the front when a swipe up starts, long before the app has gone.
    val dragging = music.movedToFront("home", isHome = true)
    check(dragging.packageName == "music" && dragging.isHolding) { "the app stays on screen while dragged" }
    check(dragging.movedToFront("home", isHome = true) == dragging) { "told twice" }
    check(dragging.released() == ForegroundApp("home")) { "gone once released" }
    check(dragging.movedToFront("music", isHome = false) == music) { "swipe cancelled: back in the app" }
    check(dragging.movedToFront("maps", isHome = false) == ForegroundApp("maps")) { "quick switch" }
    check(dragging.leaving("music") == ForegroundApp("home")) { "closing into the island releases it" }
    check(dragging.leaving("maps") == dragging) { "another app's closing does not" }
    check(music.leaving("music") == ForegroundApp(null)) { "closing before home was reported" }
    check(ForegroundApp("home").movedToFront("home", isHome = true) == ForegroundApp("home")) { "home to home" }
    check(ForegroundApp(null).movedToFront("home", isHome = true) == ForegroundApp("home")) { "nothing to hold" }
    check(music.released() == music) { "nothing held, nothing released" }
    check(music.movedToFront("maps", isHome = false) == ForegroundApp("maps")) { "plain switch" }
    println("ForegroundApp: hold, release, cancel, quick switch, leaving passed")
}
