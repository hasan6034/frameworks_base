/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.globalactions

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.LayoutDirection
import com.android.internal.R as InternalR
import com.android.internal.graphics.drawable.AlphaHexagon
import com.android.internal.graphics.drawable.AlphaQsFaces
import com.android.systemui.common.ui.drawable.alphaQsFaces
import com.android.systemui.common.ui.drawable.createAlphaOwnLook
import com.android.systemui.res.R
import kotlin.math.min
import kotlin.math.sqrt
import org.lineageos.internal.util.PowerMenuLayout

/**
 * Honeycomb's face for one action: the style's QS button in its Variation, drawn as the
 * flat-topped hexagon its bounds hold, rounded to [corner]. Emergency is that button lit, in the
 * palette's red. Under Stock, the stacked actions' fill, or Emergency's.
 */
class HexFaceDrawable(context: Context, private val emergency: Boolean, private val corner: Float) :
    Drawable() {
    private val packaged = context.alphaQsFaces()
    private val faces =
        (packaged ?: context.createAlphaOwnLook())?.apply {
            setHexagon(true)
            if (emergency) useRed(context.resources, context.theme)
        }
    private val fill: Int
    /** The color of the icon and label on this face. */
    val ink: Int
    private val outline = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val radii = FloatArray(4)
    private var round = 0f
    private var alpha = 255

    init {
        val faces = faces
        when {
            faces == null -> {
                fill =
                    if (emergency) context.getColor(R.color.global_actions_lite_emergency_background)
                    else
                        (context.getDrawable(R.drawable.global_actions_stack_pill)
                                as? GradientDrawable)
                            ?.color
                            ?.defaultColor ?: context.getColor(InternalR.color.alpha_role_panel)
                ink =
                    context.getColor(
                        if (emergency) R.color.global_actions_lite_emergency_icon
                        else R.color.global_actions_lite_button_icon
                    )
            }
            emergency -> {
                fill = faces.accent()
                ink = faces.onAccent()
            }
            else -> {
                fill = faces.face(AlphaQsFaces.BUTTON, false, true)
                ink = faces.ink(AlphaQsFaces.BUTTON, false, true)
            }
        }
    }

    override fun onBoundsChange(bounds: Rect) {
        round = PowerMenuLayout.hexCorner(min(bounds.width() / 2f, bounds.height() / SQRT3), corner)
        AlphaHexagon.inscribe(
            outline,
            bounds.left.toFloat(),
            bounds.top.toFloat(),
            bounds.right.toFloat(),
            bounds.bottom.toFloat(),
            round,
        )
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val save =
            if (alpha < 255) canvas.saveLayerAlpha(b.left.toFloat(), b.top.toFloat(),
                b.right.toFloat(), b.bottom.toFloat(), alpha)
            else canvas.save()
        val faces = faces
        if (faces == null) {
            paint.color = fill
            canvas.drawPath(outline, paint)
        } else {
            val w = b.width().toFloat()
            val h = b.height().toFloat()
            val rtl = layoutDirection == LayoutDirection.RTL
            canvas.translate(b.left.toFloat(), b.top.toFloat())
            if (packaged == null) {
                radii.fill(round)
                // No chamber of its own for the icon, which stands over its label.
                faces.drawOwn(canvas, AlphaQsFaces.BUTTON, w, h, radii, fill, ink, emergency,
                    true, true, false, rtl)
            } else {
                if (rtl) {
                    canvas.translate(w, 0f)
                    canvas.scale(-1f, 1f)
                }
                if (emergency) {
                    faces.drawSurface(canvas, AlphaQsFaces.BUTTON, w, h, round, true, fill)
                } else {
                    faces.draw(canvas, AlphaQsFaces.BUTTON, w, h, round, false, true)
                }
            }
        }
        canvas.restoreToCount(save)
    }

    override fun getOutline(outline: Outline) {
        outline.setPath(this.outline)
    }

    override fun setAlpha(alpha: Int) {
        this.alpha = alpha
        invalidateSelf()
    }

    override fun getAlpha(): Int = alpha

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private companion object {
        val SQRT3 = sqrt(3f)
    }
}
