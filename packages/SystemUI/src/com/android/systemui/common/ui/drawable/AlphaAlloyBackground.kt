/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.common.ui.drawable

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import com.android.systemui.res.R

/** Keep the native drawable hierarchy and GradientDrawable's animated colour/corner API. */
fun View.applyAlphaStyleBackground() {
    if (
        !resources.getBoolean(R.bool.alpha_style_applied) ||
            !resources.getBoolean(R.bool.alpha_slider_bevel) &&
                !resources.getBoolean(R.bool.alpha_dashboard_glass)
    )
        return
    background = background?.mutate()?.withAlphaMaterial(context)
}

private fun Drawable.withAlphaMaterial(context: Context): Drawable =
    when (this) {
        is AlphaAlloyBackground,
        is AlphaGlassBackground -> this
        is GradientDrawable ->
            if (shape == GradientDrawable.RECTANGLE && color != null) {
                if (context.resources.getBoolean(R.bool.alpha_dashboard_glass))
                    AlphaGlassBackground(context, this)
                else AlphaAlloyBackground(context, this)
            } else this
        is InsetDrawable -> apply { drawable = drawable?.withAlphaMaterial(context) }
        is LayerDrawable ->
            apply {
                for (index in 0 until numberOfLayers) {
                    if (getId(index) != android.R.id.mask) {
                        setDrawable(index, getDrawable(index).withAlphaMaterial(context))
                    }
                }
            }
        else -> this
    }

/** A rim, not an extra translucent face; the native window still owns its blur and veil. */
private class AlphaAlloyBackground(context: Context, source: GradientDrawable) :
    GradientDrawable() {
    private val rim = context.resources.displayMetrics.density
    private val light = context.getColor(R.color.alpha_alloy_inactive_highlight)
    private val shadow = context.getColor(R.color.alpha_alloy_inactive_shadow)
    private val edge = context.getColor(R.color.alpha_alloy_outline_inactive)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    init {
        shape = RECTANGLE
        color = source.color
        source.cornerRadii?.let { cornerRadii = it } ?: run { cornerRadius = source.cornerRadius }
        setSize(source.intrinsicWidth, source.intrinsicHeight)
        alpha = source.alpha
    }

    override fun draw(canvas: Canvas) {
        super.draw(canvas)
        val rect = RectF(bounds)
        if (rect.isEmpty) return
        val radii = cornerRadii ?: FloatArray(8) { cornerRadius }
        path.reset()
        path.addRoundRect(rect, radii, Path.Direction.CW)
        val saved = canvas.save()
        canvas.clipPath(path)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4 * rim
        paint.alpha = alpha
        paint.shader =
            LinearGradient(
                rect.left,
                rect.top,
                rect.left,
                rect.bottom,
                light,
                shadow,
                Shader.TileMode.CLAMP,
            )
        canvas.drawPath(path, paint)
        paint.shader = null
        paint.color = edge
        paint.alpha = ((edge ushr 24) * alpha + 127) / 255
        paint.strokeWidth = 2 * rim
        canvas.drawPath(path, paint)
        canvas.restoreToCount(saved)
    }
}
