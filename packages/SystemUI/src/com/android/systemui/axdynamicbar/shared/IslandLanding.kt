/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.shared

import kotlin.math.exp
import kotlin.math.min

/**
 * An app closing into the island, HyperOS-style: its window shrinks into the black pill, which
 * climbs onto the camera.
 *
 * Launcher moves the window and SystemUI draws the pill over it. Both follow the same critically
 * damped springs from the same instant, so they stay together without a call per frame: Launcher
 * sends this once, and [rectAt] is a plain function of time.
 *
 * Lengths are in the unit of [from] (px as sent, dp once [scaledBy]); velocities are per second.
 */
data class IslandLanding(
    val packageName: String,
    /** [android.os.SystemClock.uptimeMillis] of the window's first frame. */
    val startUptimeMs: Long,
    /** The animator duration scale Launcher's springs run at. */
    val durationScale: Float,
    /** The app's window as the finger let go of it. */
    val from: IslandRect,
    val velocityX: Float,
    val velocityY: Float,
    val omegaX: Float,
    val omegaY: Float,
    val omegaSize: Float,
) {
    /** Animation time at [uptimeMs], in seconds. */
    fun secondsAt(uptimeMs: Long): Float =
        if (durationScale <= 0f) SETTLED_SECONDS
        else (uptimeMs - startUptimeMs) / 1000f / durationScale

    companion object {
        /** By then the pill is on the camera, to a fraction of a dp. */
        const val DURATION_MS = 1200L
        /** Corner of a shape too tall to have round ends, dp. Launcher rounds the window alike. */
        const val MAX_CORNER = 36f
        /** The pill fades in over the window between these size progresses. */
        const val PILL_IN_START = 0.45f
        const val PILL_IN_END = 0.70f
        private const val SETTLED_SECONDS = 1000f
    }
}

/**
 * The apps that close into the island. Those in [insteadOfPip] do so even when they would go into
 * a picture-in-picture window otherwise.
 */
data class LandingApps(
    val packages: Set<String> = emptySet(),
    val insteadOfPip: Set<String> = emptySet(),
)

/** A critically damped spring with angular frequency [omega], [t] seconds after leaving [from]. */
fun settle(from: Float, to: Float, velocity: Float, omega: Float, t: Float): Float {
    val x0 = from - to
    return to + (x0 + (velocity + omega * x0) * t) * exp(-omega * t)
}

/** How far the window has shrunk into the pill, 0..1. */
fun IslandLanding.sizeProgressAt(t: Float): Float = settle(0f, 1f, 0f, omegaSize, t.coerceAtLeast(0f))

/** The shape [t] seconds in, on its way to [dock]. */
fun IslandLanding.rectAt(dock: IslandRect, t: Float): IslandRect {
    val time = t.coerceAtLeast(0f)
    val progress = sizeProgressAt(time)
    val width = from.width + (dock.width - from.width) * progress
    val height = from.height + (dock.height - from.height) * progress
    val centerX = settle(from.centerX, dock.centerX, velocityX, omegaX, time)
    val top = settle(from.top, dock.top, velocityY, omegaY, time)
    return IslandRect(centerX - width / 2f, top, centerX + width / 2f, top + height)
}

fun IslandLanding.pillAlphaAt(t: Float): Float =
    ((sizeProgressAt(t) - IslandLanding.PILL_IN_START) /
            (IslandLanding.PILL_IN_END - IslandLanding.PILL_IN_START))
        .coerceIn(0f, 1f)

fun cornerOf(width: Float, height: Float): Float =
    min(min(width, height) / 2f, IslandLanding.MAX_CORNER)

fun IslandLanding.scaledBy(factor: Float): IslandLanding =
    copy(
        from =
            IslandRect(from.left * factor, from.top * factor, from.right * factor, from.bottom * factor),
        velocityX = velocityX * factor,
        velocityY = velocityY * factor,
    )
