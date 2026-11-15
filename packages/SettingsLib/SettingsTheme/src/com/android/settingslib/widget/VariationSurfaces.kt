/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.settingslib.widget

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Resources
import android.graphics.drawable.Drawable

/**
 * The selected variation's surfaces for rows this library draws in code: Channel's and Filament's
 * rows and the list's dividers. The framework draws them, as its `alpha_surface_*` drawables; this
 * library may not link the framework's internals, so it reaches them by name. Rows drawn from
 * resources take them through the style overlays instead.
 */
internal object VariationSurfaces {
    /** The selected variation, family × 10 + choice; 0 under Stock. */
    @SuppressLint("DiscouragedApi")
    fun variation(res: Resources): Int {
        val id = res.getIdentifier("alpha_style_variation", "integer", "android")
        return if (id == 0) 0 else res.getInteger(id)
    }

    /** Whether the variation draws its own surfaces: every style's choices 1 and 2. */
    fun has(variation: Int): Boolean = variation / 10 in 1..7 && variation % 10 in 1..2

    /** Only Filament's and Dashboard's variations draw their own dividers. */
    fun drawsDivider(variation: Int): Boolean = has(variation) && variation / 10 in 5..6

    /** Dashboard's dividers run the group's full width. */
    fun dividerFullWidth(variation: Int): Boolean = has(variation) && variation / 10 == 6

    /** The divider's height in pixels: Lit well's is a 3dp rail. */
    fun dividerHeight(variation: Int, res: Resources): Float =
        (if (variation == 51) 3f else 1f) * res.displayMetrics.density

    /** The framework's drawable for a surface: card, well, filled, outlined or divider. */
    @SuppressLint("DiscouragedApi", "UseCompatLoadingForDrawables")
    fun drawable(context: Context, surface: String): Drawable? {
        val id = context.resources.getIdentifier("alpha_surface_$surface", "drawable", "android")
        return if (id == 0) null else context.getDrawable(id)
    }

    /** A row's place in its group, as the drawable state that tells the surface. */
    fun place(position: Int): Int =
        when (position) {
            android.R.attr.state_first,
            android.R.attr.state_middle,
            android.R.attr.state_last -> position
            else -> android.R.attr.state_single
        }
}
