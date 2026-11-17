/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.common.ui.drawable

import android.app.UiModeManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.view.WindowManager
import com.android.internal.R as InternalR
import com.android.internal.graphics.ColorUtils
import com.android.internal.graphics.drawable.AlphaQsFaces
import com.android.systemui.res.R

/**
 * Native volume owns the blur and its single veil; this adds only the reflective edge, which
 * Dashboard glass's own look paints.
 */
internal class AlphaGlassBackground(
    context: Context,
    source: GradientDrawable,
    private val qs: AlphaQsFaces? = null,
) : GradientDrawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val corners = FloatArray(4)
    private val own = context.createAlphaOwnLook()
    private val panel = context.getColor(InternalR.color.alpha_role_panel)
    private val accent = context.getColor(InternalR.color.alpha_role_control)
    private val primary = context.getColor(InternalR.color.materialColorPrimary)
    private val coat = context.resources.getFloat(R.dimen.alpha_glass_coat)
    private val wellShare = context.resources.getFloat(R.dimen.alpha_glass_well_share)
    private val reflection = context.resources.getFloat(R.dimen.alpha_glass_reflection)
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
        val radii = cornerRadii
        val solid = uiMode.contrast > 0.5f || !windows.isCrossWindowBlurEnabled
        val fill = color?.getColorForState(state, color!!.defaultColor) ?: panel
        if (solid) {
            path.reset()
            path.addRoundRect(rect, radii ?: FloatArray(8) { cornerRadius }, Path.Direction.CW)
            paint.style = Paint.Style.FILL
            paint.color =
                if (qs != null) ColorUtils.setAlphaComponent(fill, 255)
                else if (fill == accent || fill == primary) fill else panel
            paint.alpha = alpha
            canvas.drawPath(path, paint)
        } else {
            super.draw(canvas)
        }
        val look = own ?: return
        for (i in 0 until 4) corners[i] = radii?.get(2 * i) ?: cornerRadius
        look.setGlass(coat, solid, reflection, glint, wellShare)
        val saved = canvas.save()
        canvas.translate(rect.left, rect.top)
        look.drawOwnPanel(canvas, rect.width(), rect.height(), corners, fill, alpha)
        canvas.restoreToCount(saved)
    }
}
