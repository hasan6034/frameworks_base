/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.spa.framework.theme

import android.graphics.Canvas
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The page a host activity paints behind SPA. With one provided, SPA's page is clear over it,
 * and a bar that content scrolls under paints the part of this page it covers instead of a flat
 * bar colour.
 */
fun interface PageBackdrop {
    /**
     * Paints the part of the page under a [width] by [height] rectangle whose top-left is at
     * [left], [top] in the window, into [canvas] at its origin, at [alpha] from 0 to 1.
     */
    fun draw(canvas: Canvas, left: Float, top: Float, width: Float, height: Float, alpha: Float)
}

/** The host's page, or null when SPA paints its own. */
val LocalPageBackdrop = staticCompositionLocalOf<PageBackdrop?> { null }
