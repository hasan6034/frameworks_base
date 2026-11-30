/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.systemui.common.ui.drawable

import android.app.UiModeManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import android.view.WindowManager
import com.android.internal.R as InternalR
import com.android.internal.graphics.drawable.AlphaQsFaces
import com.android.systemui.res.R

/** Recolour only content layers, preserving native ripple masks and transition ownership. */
internal fun Drawable.setQsFill(color: Int) {
    when (this) {
        is GradientDrawable -> setColor(color)
        is InsetDrawable -> drawable?.setQsFill(color)
        is LayerDrawable ->
            for (index in 0 until numberOfLayers) {
                if (getId(index) != android.R.id.mask) getDrawable(index).setQsFill(color)
            }
    }
}

/**
 * The applied style's own look, which the framework paints. Alloy's material and Dashboard
 * glass's coat are this app's overlay's.
 */
internal fun Context.createAlphaOwnLook(): AlphaQsFaces? =
    AlphaQsFaces.createOwn(
            resources,
            theme,
            resources.getInteger(InternalR.integer.alpha_style_variation) / 10,
        )
        ?.apply {
            if (resources.getBoolean(R.bool.alpha_slider_bevel)) {
                setAlloyMaterial(
                    getColor(R.color.alpha_alloy_active_highlight),
                    getColor(R.color.alpha_alloy_active_shadow),
                    getColor(R.color.alpha_alloy_inactive_highlight),
                    getColor(R.color.alpha_alloy_inactive_shadow),
                    getColor(R.color.alpha_alloy_outline_active),
                    getColor(R.color.alpha_alloy_outline_inactive),
                    resources.getFloat(R.dimen.alpha_alloy_satin_strength),
                )
            }
            if (resources.getBoolean(R.bool.alpha_dashboard_glass)) {
                setGlass(
                    resources.getFloat(R.dimen.alpha_glass_coat),
                    glassSolid(),
                    resources.getFloat(R.dimen.alpha_glass_reflection),
                    resources.getFloat(R.dimen.alpha_glass_glint),
                    resources.getFloat(R.dimen.alpha_glass_well_share),
                )
            }
        }

/** QS colours for the compact View dialog, including the consumer's live glass fallback. */
internal fun Context.alphaQsFaces(): AlphaQsFaces? =
    AlphaQsFaces.create(resources, theme)?.also { faces ->
        if (faces.isGlass) {
            faces.setGlass(
                resources.getFloat(R.dimen.alpha_glass_coat),
                glassSolid(),
                resources.getFloat(R.dimen.alpha_glass_reflection),
                resources.getFloat(R.dimen.alpha_glass_glint),
            )
        }
    }

/** Glass drawn opaque: outside Dashboard glass, at high contrast, or without window blur. */
private fun Context.glassSolid(): Boolean =
    !resources.getBoolean(R.bool.alpha_dashboard_glass) ||
        getSystemService(UiModeManager::class.java).contrast > .5f ||
        !getSystemService(WindowManager::class.java).isCrossWindowBlurEnabled

/** Retains GradientDrawable's animated colour/corners and the native blur layer's casts. */
internal class AlphaQsBackground(private val faces: AlphaQsFaces, source: GradientDrawable) :
    GradientDrawable() {
    private val path = Path()

    init {
        shape = RECTANGLE
        color = source.color
        source.cornerRadii?.let { cornerRadii = it } ?: run { cornerRadius = source.cornerRadius }
        setSize(source.intrinsicWidth, source.intrinsicHeight)
        alpha = source.alpha
    }

    override fun draw(canvas: Canvas) {
        val rect = RectF(bounds)
        if (rect.isEmpty) return
        val fill = color?.getColorForState(state, color!!.defaultColor) ?: return
        val radii = cornerRadii ?: FloatArray(8) { cornerRadius }
        path.reset()
        path.addRoundRect(rect, radii, Path.Direction.CW)
        val save = canvas.saveLayerAlpha(rect, alpha)
        canvas.clipPath(path)
        canvas.translate(rect.left, rect.top)
        if (layoutDirection == View.LAYOUT_DIRECTION_RTL) {
            canvas.translate(rect.width(), 0f)
            canvas.scale(-1f, 1f)
        }
        faces.drawSurface(
            canvas,
            AlphaQsFaces.BUTTON,
            rect.width(),
            rect.height(),
            // An edge follows the corner; the clip above holds any other corner.
            radii[0],
            fill != faces.face(AlphaQsFaces.BUTTON, false, true),
            fill,
        )
        canvas.restoreToCount(save)
    }
}
