/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.screenshot.ui

import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import com.android.internal.R as InternalR
import com.android.systemui.common.ui.drawable.applyAlphaStyleBackground
import com.android.systemui.res.R

/**
 * The pill buttons of the screenshot and clipboard editors on the shape layer: the shape's corners
 * instead of AOSP's pills. Under a style they also take its material, a filled button the control
 * colour and an outlined or secondary one the panel's.
 */
internal object AlphaOverlayButtons {
    /** A button filled with the palette's primary. */
    @JvmStatic
    fun filled(button: TextView) =
        style(button, InternalR.color.alpha_role_control, InternalR.color.alpha_role_on_control)

    /** An outlined or secondary button. */
    @JvmStatic
    fun neutral(button: TextView) =
        style(button, InternalR.color.alpha_role_panel, InternalR.color.alpha_role_text)

    /** The long screenshot's floating edit button. */
    @JvmStatic
    fun floating(button: ImageView) {
        val res = button.resources
        if (res.getBoolean(InternalR.bool.alpha_theme_aosp)) return
        val styled = res.getBoolean(R.bool.alpha_style_applied)
        val context = button.context
        val face = if (styled) context.getColor(InternalR.color.alpha_role_control) else null
        button.applyAlphaShape(res.getDimension(InternalR.dimen.alpha_shape_group), true, face)
        if (styled) {
            button.imageTintList =
                ColorStateList.valueOf(context.getColor(InternalR.color.alpha_role_on_control))
        }
    }

    private fun style(button: TextView, face: Int, ink: Int) {
        val res = button.resources
        if (res.getBoolean(InternalR.bool.alpha_theme_aosp)) return
        val styled = res.getBoolean(R.bool.alpha_style_applied)
        val context = button.context
        // The layout tints the face with the palette's primary.
        if (styled) button.backgroundTintList = null
        button.applyAlphaShape(
            res.getDimension(InternalR.dimen.alpha_shape_button),
            true,
            if (styled) context.getColor(face) else null,
        )
        if (styled) button.setTextColor(context.getColor(ink))
    }
}

/**
 * Gives this view's shape background [corner], and [face] if set; [material] then wraps it in the
 * style's material. The view keeps its padding.
 */
internal fun View.applyAlphaShape(corner: Float, material: Boolean = false, face: Int? = null) {
    val original = background ?: return
    if (shapes(original).isEmpty()) return
    // Mutating gives this view its own copies, so the shapes are found again.
    for (shape in shapes(original.mutate())) {
        shape.cornerRadius = corner
        if (face != null) shape.color = ColorStateList.valueOf(face)
    }
    // A clipped view follows its background's outline.
    invalidateOutline()
    if (!material) return
    val start = paddingStart
    val top = paddingTop
    val end = paddingEnd
    val bottom = paddingBottom
    applyAlphaStyleBackground()
    setPaddingRelative(start, top, end, bottom)
}

private fun shapes(drawable: Drawable): List<GradientDrawable> =
    when (drawable) {
        is GradientDrawable -> listOf(drawable)
        is InsetDrawable -> drawable.drawable?.let(::shapes).orEmpty()
        is LayerDrawable ->
            (0 until drawable.numberOfLayers).flatMap { shapes(drawable.getDrawable(it)) }
        else -> emptyList()
    }
