/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.common.ui.drawable

import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import com.android.internal.graphics.drawable.AlphaQsFaces
import com.android.internal.graphics.drawable.BackgroundBlurDrawable
import com.android.systemui.res.R

/**
 * What a View of the compact volume panel is to the QS package. A package draws its buttons; the
 * panel's body and the backgrounds around the buttons keep a plain fill of its neutral.
 */
enum class AlphaQsView {
    Body,
    Button,
}

/**
 * Keep the native drawable hierarchy and GradientDrawable's animated colour/corner API. [qs] is
 * set for the compact volume panel, which follows the QS package.
 */
fun View.applyAlphaStyleBackground(qs: AlphaQsView? = null) {
    if (
        !resources.getBoolean(R.bool.alpha_style_applied) ||
            !resources.getBoolean(R.bool.alpha_slider_bevel) &&
                !resources.getBoolean(R.bool.alpha_style_terrace) &&
                !resources.getBoolean(R.bool.alpha_style_channel) &&
                !resources.getBoolean(R.bool.alpha_style_atmos) &&
                !resources.getBoolean(R.bool.alpha_style_filament) &&
                !resources.getBoolean(R.bool.alpha_style_dashboard) &&
                !resources.getBoolean(R.bool.alpha_dashboard_glass)
    )
        return
    // A drawable with a blur layer was built in code for this View alone, and the blur has no
    // state to copy; only one inflated from resources shares its state.
    background =
        background
            ?.let { if (it.hasBlurLayer()) it else it.mutate() }
            ?.withAlphaMaterial(context, qs)
}

private fun Drawable.hasBlurLayer(): Boolean =
    this is LayerDrawable &&
        (0 until numberOfLayers).any { getDrawable(it) is BackgroundBlurDrawable }

/**
 * The compact volume panel's body, for the expanded volume sheet that opens from it: [surface] is
 * the panel's native fill and [corner] the sheet's. Null keeps the sheet's own plain fill.
 */
fun Context.alphaVolumeSheetBody(surface: Int, corner: Float): Drawable? {
    if (
        !resources.getBoolean(R.bool.alpha_style_applied) ||
            !resources.getBoolean(R.bool.alpha_style_filament)
    )
        return null
    val body =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = corner
            setColor(alphaQsFaces()?.face(AlphaQsFaces.TILE, false, true) ?: surface)
        }
    return body.withAlphaMaterial(this, AlphaQsView.Body)
}

private fun Drawable.withAlphaMaterial(context: Context, qs: AlphaQsView?): Drawable =
    when (this) {
        is AlphaOwnBackground,
        is AlphaGlassBackground,
        is AlphaQsBackground -> this
        is GradientDrawable ->
            if (shape == GradientDrawable.RECTANGLE && color != null) {
                val faces = if (qs != null) context.alphaQsFaces() else null
                when {
                    qs == AlphaQsView.Button && faces?.hasViewMaterial() == true ->
                        AlphaQsBackground(faces, this)
                    qs == AlphaQsView.Body && faces?.isFlat == true -> this
                    qs == AlphaQsView.Body &&
                        faces?.hasViewMaterial() == true &&
                        context.resources.getBoolean(R.bool.alpha_style_filament) ->
                        AlphaQsBackground(faces, this)
                    context.resources.getBoolean(R.bool.alpha_dashboard_glass) ->
                        AlphaGlassBackground(
                            context,
                            this,
                            if (qs != null) context.alphaQsFaces() else null,
                        )
                    else -> context.createAlphaOwnLook()?.let { AlphaOwnBackground(it, this) } ?: this
                }
            } else this
        is InsetDrawable -> apply { drawable = drawable?.withAlphaMaterial(context, qs) }
        is LayerDrawable ->
            apply {
                for (index in 0 until numberOfLayers) {
                    if (getId(index) != android.R.id.mask) {
                        setDrawable(index, getDrawable(index).withAlphaMaterial(context, qs))
                    }
                }
            }
        else -> this
    }

/** The style's own edge over the native fill, which keeps its animated color and corners. */
private class AlphaOwnBackground(private val own: AlphaQsFaces, source: GradientDrawable) :
    GradientDrawable() {
    private val corners = FloatArray(4)

    init {
        shape = RECTANGLE
        color = source.color
        source.cornerRadii?.let { cornerRadii = it } ?: run { cornerRadius = source.cornerRadius }
        setSize(source.intrinsicWidth, source.intrinsicHeight)
        alpha = source.alpha
    }

    override fun draw(canvas: Canvas) {
        super.draw(canvas)
        if (bounds.isEmpty) return
        val radii = cornerRadii
        for (i in 0 until 4) corners[i] = radii?.get(2 * i) ?: cornerRadius
        val saved = canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        own.drawOwnPanel(
            canvas,
            bounds.width().toFloat(),
            bounds.height().toFloat(),
            corners,
            color?.defaultColor ?: 0,
            alpha,
        )
        canvas.restoreToCount(saved)
    }
}
