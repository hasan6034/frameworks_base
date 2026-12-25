/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

import com.android.systemui.axdynamicbar.shared.*
import kotlin.math.abs

fun main() {
    fun near(a: Float, b: Float) = abs(a - b) < 0.01f
    val card = IslandRect(26f, 50f, 385f, 170f)

    check(pulledCard(card, 0f, opens = true) == card) { "not pulled" }
    check(pulledCard(card, -40f, opens = true) == card) { "pushed up it keeps its shape" }

    val half = pulledCard(card, 48f, opens = true)
    check(near(half.top, 50f) && near(half.bottom, 218f)) { "it follows the finger: $half" }
    check(near(half.width, 359f - 4.8f) && near(half.centerX, card.centerX)) { "a little narrower: $half" }
    val far = pulledCard(card, 300f, opens = true)
    check(near(far.width, 359f - 9.6f)) { "but never much: $far" }

    val stiff = pulledCard(card, 400f, opens = false)
    check(stiff.bottom > 190f && stiff.bottom <= 196f) { "without an app it only gives a little: $stiff" }

    check(!opensWindow(96f, opens = true) && opensWindow(97f, opens = true)) { "threshold" }
    check(!opensWindow(400f, opens = false)) { "nothing to open" }
    println("IslandPullTest: all passed")
}
