/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
import com.android.systemui.axdynamicbar.shared.IslandDimens
import com.android.systemui.axdynamicbar.shared.IslandRect
import com.android.systemui.axdynamicbar.shared.compactBubble
import com.android.systemui.axdynamicbar.shared.compactPill
import com.android.systemui.axdynamicbar.shared.expandedBubble
import com.android.systemui.axdynamicbar.shared.expandedCard
import com.android.systemui.axdynamicbar.shared.openBubble
import com.android.systemui.axdynamicbar.shared.openCard
import com.android.systemui.axdynamicbar.shared.topCutoutOrNull

fun main() {
    val cam = IslandRect(195f, 10f, 215f, 30f) // 20dp hole, centre (205, 20)
    // Evolution X sizing: 10dp of black either side of the lens (gap at least 34), height the
    // hole plus 9 within 30..40, each side as wide as its content within 6..60, both sides equal.
    val pill = compactPill(cam, 1f, 1f, 0f, 0f, screenWidth = 411f, wing = 50f)
    check(pill.centerX == 205f) { "pill centred on the camera" }
    check(pill.centerX - pill.left == pill.right - pill.centerX) { "wings equal" }
    check(pill.width == 40f + 2 * 50f) { "gap = hole + 2 x 10, plus two equal wings" }
    check(pill.height == 30f && pill.top == 5f) { "height hole+9 raised to 30, centred on the hole" }
    check(compactPill(cam, 1f, 1f, 0f, 0f, 411f, wing = 100f).width == 40f + 2 * IslandDimens.SIDE_MAX) {
        "a wide side is capped"
    }
    check(compactPill(cam, 1f, 1f, 0f, 0f, 411f, wing = 0f).width == 40f + 2 * IslandDimens.SIDE_MIN) {
        "an empty side keeps a sliver"
    }
    val tiny = compactPill(IslandRect(200f, 10f, 210f, 20f), 1f, 1f, 0f, 0f, 411f, wing = 50f)
    check(tiny.width == 34f + 100f) { "a small hole still gets the minimum gap" }
    val tall = compactPill(IslandRect(195f, 0f, 215f, 40f), 1f, 1f, 0f, 0f, 411f, wing = 50f)
    check(tall.height == 40f && tall.top == 0f) { "height capped at 40, never above the screen" }
    // HyperOS's pill, on the 24 dp hole of the Xiaomi 13 Ultra: about 108 x 33 dp.
    val hyper = compactPill(IslandRect(193.7f, 6.3f, 217.7f, 30.3f), 1f, 1f, 0f, 0f, 411f, IslandDimens.SIDE_ESTIMATE)
    check(hyper.width in 104f..110f && hyper.height in 32.5f..33.5f) { "HyperOS's size" }
    val moved = compactPill(cam, 1f, 1f, 3f, 0f, 411f, wing = 50f)
    check(moved.centerX == 208f) { "user offset moves the centre" }
    val scaled = compactPill(cam, 1.5f, 1f, 0f, 0f, 411f, wing = 50f)
    check(scaled.centerX == 205f && scaled.width == 50f + 100f) { "scale is around the centre" }
    val edge = compactPill(cam, 1f, 1f, 400f, 0f, 411f, wing = 50f)
    check(edge.left >= 0f && edge.right <= 411f) { "never pushed off screen sideways" }
    check(compactPill(cam, 1f, 1f, 0f, -100f, 411f, wing = 50f).top == 0f) { "nor above it" }
    val b = compactBubble(pill, 411f)!!
    check(b.left == pill.right + 6f && b.top == pill.top && b.width == pill.height && b.height == pill.height) {
        "bubble beside"
    }
    check(compactBubble(compactPill(cam, 1f, 1f, 150f, 0f, 411f, wing = 50f), 411f) == null) { "no room, no bubble" }
    val eb = expandedBubble(pill, 411f)
    check(eb.right == 403f && eb.top == pill.top) { "open bubble at the right edge" }
    val card = expandedCard(pill, 411f, 120f, eb)
    check(card.centerX == 205f && card.top == pill.top && card.height == 120f) { "card grows down from the pill" }
    check(card.right <= eb.left - 6f) { "card leaves room for the bubble" }
    check(expandedCard(pill, 411f, 120f, null).width == 411f - 16f) { "alone: full width minus margins" }
    // The open card, as on HyperOS: its own surface below the camera and the status bar.
    val open = openCard(pill, statusBarHeight = 33f, screenWidth = 411f, contentHeight = 167f, bubble = null)
    check(open.top == pill.bottom + 13f && open.height == 167f) { "open card hangs below the pill's place" }
    check(open.left == 20f && open.right == 391f) { "20 dp from either edge" }
    check(openCard(pill, 50f, 411f, 167f, null).top == 63f) { "a taller status bar stays visible too" }
    val ob = openBubble(pill, 33f, 411f)
    check(ob.top == open.top && ob.right == 391f && ob.width == pill.height && ob.height == pill.height) {
        "second event's circle: level with the card, at its margin"
    }
    val beside = openCard(pill, 33f, 411f, 167f, ob)
    check(beside.left == 20f && beside.right == ob.left - 6f) { "card and circle fill the row between the margins" }
    check(topCutoutOrNull(null, 411f, 40f) == null) { "no cutout" }
    check(topCutoutOrNull(IslandRect(0f, 180f, 20f, 220f), 411f, 40f) == null) { "side cutout (landscape)" }
    check(topCutoutOrNull(cam, 411f, 40f) == cam) { "top cutout kept" }
    println("IslandGeometry: centre, equal wings, lens gap, side caps, height, offset, scale, clamp, bubble, card, cutout passed")
}
