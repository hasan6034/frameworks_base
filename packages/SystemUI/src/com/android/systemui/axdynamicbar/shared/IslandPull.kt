/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.shared

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/*
 * An open card pulled down, HyperOS-style: it grows with the finger, and past a point turns into
 * a window of its app. All in dp.
 */

/** Pulled further than this, the card becomes the window. */
const val PULL_DISTANCE = 96f
/** A card without an app gives way by this much at the very most. */
private const val STIFF_PULL = 26f
private const val STIFF_SCALE = 60f
/** How much narrower the card gets, per dp it is pulled. */
private const val NARROWING = 0.1f

/** The [card] pulled down by [pull]; [opens] is whether there is a window to open. */
fun pulledCard(card: IslandRect, pull: Float, opens: Boolean): IslandRect {
    if (pull <= 0f) return card
    val longer = if (opens) pull else STIFF_PULL * (1f - exp(-pull / STIFF_SCALE))
    val inset = min(longer, PULL_DISTANCE) * NARROWING / 2f
    return IslandRect(card.left + inset, card.top, max(card.left, card.right - inset), card.bottom + longer)
}

fun opensWindow(pull: Float, opens: Boolean): Boolean = opens && pull > PULL_DISTANCE
