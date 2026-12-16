/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.pipeline.shared.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.View
import com.android.settingslib.graph.AlphaSignalCanvasHolder
import com.android.settingslib.graph.AlphaStatusBarIcons
import com.android.settingslib.graph.drawAlphaSignal
import kotlin.math.roundToInt

internal fun applyDrawableAlpha(color: Int, drawableAlpha: Int): Int {
    val combinedAlpha = ((Color.alpha(color) * drawableAlpha + 127) / 255).coerceIn(0, 255)
    return (color and 0x00FFFFFF) or (combinedAlpha shl 24)
}

/** Lightweight Drawable wrapper for legacy ImageView status bar mobile signal slots. */
class AlphaSignalDrawable(private val context: Context) : Drawable() {
    private val holder = AlphaSignalCanvasHolder()
    private var style: Int = AlphaStatusBarIcons.SIGNAL_STYLE_OUTLINE_STEPS
    private var signalLevel: Int = 0
    private var numberOfBars: Int = 4
    private var showExclamation: Boolean = false
    private var tintColor: Int = Color.WHITE
    private var drawableAlpha: Int = 255

    fun update(style: Int, level: Int, numberOfBars: Int, showExclamation: Boolean): Boolean {
        val clampedBars = numberOfBars.coerceIn(4, 5)
        val sizeChanged = this.numberOfBars != clampedBars
        val changed =
            this.style != style ||
                this.signalLevel != level ||
                sizeChanged ||
                this.showExclamation != showExclamation
        if (changed) {
            this.style = style
            this.signalLevel = level
            this.numberOfBars = clampedBars
            this.showExclamation = showExclamation
            invalidateSelf()
        }
        return sizeChanged
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val effectiveColor = applyDrawableAlpha(tintColor, drawableAlpha)
        val rtl = layoutDirection == View.LAYOUT_DIRECTION_RTL
        val save = canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        drawAlphaSignal(
            canvas = canvas,
            width = b.width().toFloat(),
            height = b.height().toFloat(),
            style = style,
            level = signalLevel,
            numberOfBars = numberOfBars,
            showExclamation = showExclamation,
            color = effectiveColor,
            rtl = rtl,
            holder = holder,
            useSaveLayer = showExclamation,
        )
        canvas.restoreToCount(save)
    }

    override fun getIntrinsicWidth(): Int {
        val sp = if (numberOfBars == 5) 18.5f else 17.0f
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,
                sp,
                context.resources.displayMetrics,
            )
            .roundToInt()
    }

    override fun getIntrinsicHeight(): Int =
        TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,
                12.0f,
                context.resources.displayMetrics,
            )
            .roundToInt()

    override fun setAlpha(alpha: Int) {
        if (drawableAlpha != alpha) {
            drawableAlpha = alpha
            invalidateSelf()
        }
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        holder.paint.colorFilter = colorFilter
        invalidateSelf()
    }

    override fun setTint(tint: Int) {
        if (tintColor != tint) {
            tintColor = tint
            invalidateSelf()
        }
    }

    override fun setTintList(tint: ColorStateList?) {
        val resolved = tint?.getColorForState(state, tint.defaultColor) ?: Color.WHITE
        setTint(resolved)
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
