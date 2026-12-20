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
import com.android.systemui.axdynamicbar.shared.topCutoutOrNull

fun main() {
    val cam = IslandRect(195f, 10f, 215f, 30f) // 20dp hole, centre 205
    val pill = compactPill(cam, 1f, 1f, 0f, 0f, screenWidth = 411f)
    check(pill.centerX == 205f) { "pill centred on the camera" }
    check(pill.centerX - pill.left == pill.right - pill.centerX) { "wings equal" }
    check(pill.width == 20f + 2 * 4f + 2 * IslandDimens.WING) { "fixed wing, content never widens it" }
    check(pill.top == 6f && pill.height == 30f) { "pad around the hole, min height 30" }
    val moved = compactPill(cam, 1f, 1f, 3f, 0f, 411f)
    check(moved.centerX == 208f) { "user offset moves the centre" }
    val scaled = compactPill(cam, 1.5f, 1f, 0f, 0f, 411f)
    check(scaled.centerX == 205f && scaled.width == 30f + 8f + 2 * IslandDimens.WING) { "scale is around the centre" }
    val edge = compactPill(cam, 1f, 1f, 400f, 0f, 411f)
    check(edge.left >= 0f && edge.right <= 411f) { "never pushed off screen" }
    val b = compactBubble(pill, 411f)!!
    check(b.left == pill.right + 6f && b.top == pill.top && b.width == pill.height && b.height == pill.height) {
        "bubble beside"
    }
    check(compactBubble(compactPill(cam, 1f, 1f, 130f, 0f, 411f), 411f) == null) { "no room, no bubble" }
    val eb = expandedBubble(pill, 411f)
    check(eb.right == 403f && eb.top == pill.top) { "open bubble at the right edge" }
    val card = expandedCard(pill, 411f, 120f, eb)
    check(card.centerX == 205f && card.top == pill.top && card.height == 120f) { "card grows down from the pill" }
    check(card.right <= eb.left - 6f) { "card leaves room for the bubble" }
    check(expandedCard(pill, 411f, 120f, null).width == 411f - 16f) { "alone: full width minus margins" }
    check(topCutoutOrNull(null, 411f, 40f) == null) { "no cutout" }
    check(topCutoutOrNull(IslandRect(0f, 180f, 20f, 220f), 411f, 40f) == null) { "side cutout (landscape)" }
    check(topCutoutOrNull(cam, 411f, 40f) == cam) { "top cutout kept" }
    println("IslandGeometry: centre, equal wings, offset, scale, clamp, bubble, card, cutout passed")
}
