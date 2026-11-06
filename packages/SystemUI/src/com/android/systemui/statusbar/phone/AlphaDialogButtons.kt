/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.phone

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CompoundButton
import com.android.internal.R as InternalR
import com.android.systemui.common.ui.drawable.applyAlphaStyleBackground
import com.android.systemui.res.R

/**
 * A style's dialog buttons, as the volume panel's: the shape's button corner instead of the theme's
 * pill, and the style's face, neutral for an outlined button and the accent for a filled one.
 */
internal object AlphaDialogButtons {
    @JvmStatic
    fun apply(root: View) {
        if (!root.resources.getBoolean(R.bool.alpha_style_applied)) return
        visit(root, root.resources.getDimension(InternalR.dimen.alpha_shape_button))
    }

    private fun visit(view: View, corner: Float) {
        if (view is Button && view !is CompoundButton) style(view, corner)
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) visit(view.getChildAt(i), corner)
        }
    }

    private fun style(button: Button, corner: Float) {
        val background = button.background ?: return
        val faces = ripple(background) ?: return
        if ((0 until faces.numberOfLayers).any { faces.getDrawable(it) !is GradientDrawable })
            return
        // Mutating clones the ripple's layers, so they are read again.
        val ripple = ripple(background.mutate()) ?: return
        val neutral = button.context.getColor(InternalR.color.materialColorSurfaceContainer)
        for (i in 0 until ripple.numberOfLayers) {
            val face = ripple.getDrawable(i) as GradientDrawable
            face.cornerRadius = corner
            if (
                ripple.getId(i) != android.R.id.mask &&
                    Color.alpha(face.color?.defaultColor ?: 0) == 0
            ) {
                face.color = ColorStateList.valueOf(neutral)
            }
        }
        // The style's face has no padding of its own; the text keeps the button's.
        val start = button.paddingStart
        val top = button.paddingTop
        val end = button.paddingEnd
        val bottom = button.paddingBottom
        button.applyAlphaStyleBackground()
        button.setPaddingRelative(start, top, end, bottom)
    }

    /** The dialog buttons' ripple, alone or inset. */
    private fun ripple(drawable: Drawable): RippleDrawable? =
        when (drawable) {
            is RippleDrawable -> drawable
            is InsetDrawable -> drawable.drawable as? RippleDrawable
            else -> null
        }
}
