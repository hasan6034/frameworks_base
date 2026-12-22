/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.shared

/**
 * The app on screen, as the island sees it.
 *
 * With gesture navigation the home task is moved to the front as soon as a swipe up starts,
 * about a second before the app has gone. Until then the app still counts as on screen
 * ([isHolding]), or its pill would appear while the finger is still dragging its window.
 */
data class ForegroundApp(
    val packageName: String? = null,
    /** The home app, already reported but not yet shown for [packageName]. */
    val nextPackage: String? = null,
    val isHolding: Boolean = false,
)

fun ForegroundApp.movedToFront(newPackage: String?, isHome: Boolean): ForegroundApp =
    if (isHome && packageName != null && packageName != newPackage) {
        ForegroundApp(packageName, newPackage, isHolding = true)
    } else {
        ForegroundApp(newPackage)
    }

/** The swipe is over (or took too long): home is what is on screen. */
fun ForegroundApp.released(): ForegroundApp = if (isHolding) ForegroundApp(nextPackage) else this

/** [closing]'s window has started closing. */
fun ForegroundApp.leaving(closing: String): ForegroundApp =
    if (packageName == closing) ForegroundApp(nextPackage) else this
