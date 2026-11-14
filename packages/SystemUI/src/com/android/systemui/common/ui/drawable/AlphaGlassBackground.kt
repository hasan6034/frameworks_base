/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.common.ui.drawable

import android.app.UiModeManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.view.WindowManager
import com.android.internal.R as InternalR
import com.android.internal.graphics.ColorUtils
import com.android.internal.graphics.drawable.AlphaQsFaces
import com.android.systemui.res.R

/** Native volume owns the blur and its single veil; this adds only the reflective edge. */
internal class AlphaGlassBackground(
    private val context: Context,
    source: GradientDrawable,
    private val qs: AlphaQsFaces? = null,
) : GradientDrawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rim = context.resources.displayMetrics.density
    private val panel = context.getColor(InternalR.color.alpha_role_panel)
    private val accent = context.getColor(InternalR.color.alpha_role_control)
    private val primary = context.getColor(InternalR.color.materialColorPrimary)
    private val edge = context.getColor(InternalR.color.alpha_role_edge)
    private val glint = context.resources.getFloat(R.dimen.alpha_glass_glint)
    private val uiMode = context.getSystemService(UiModeManager::class.java)
    private val windows = context.getSystemService(WindowManager::class.java)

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
        path.reset()
        path.addRoundRect(rect, cornerRadii ?: FloatArray(8) { cornerRadius }, Path.Direction.CW)
        val solid = uiMode.contrast > 0.5f || !windows.isCrossWindowBlurEnabled
        val fill = color?.getColorForState(state, color!!.defaultColor) ?: panel
        if (solid) {
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color =
                if (qs != null) ColorUtils.setAlphaComponent(fill, 255)
                else if (fill == accent || fill == primary) fill else panel
            paint.alpha = alpha
            canvas.drawPath(path, paint)
        } else {
            super.draw(canvas)
        }
        val saved = canvas.save()
        canvas.clipPath(path)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2 * rim
        paint.shader = null
        paint.color = edge
        paint.alpha = ((edge ushr 24) * alpha + 127) / 255
        canvas.drawPath(path, paint)
        if (!solid) {
            paint.shader =
                LinearGradient(
                    rect.left,
                    rect.top,
                    rect.left,
                    rect.centerY(),
                    Color.WHITE,
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            paint.alpha = (alpha * glint).toInt()
            canvas.drawPath(path, paint)
            paint.shader = null
        }
        canvas.restoreToCount(saved)
    }
}
