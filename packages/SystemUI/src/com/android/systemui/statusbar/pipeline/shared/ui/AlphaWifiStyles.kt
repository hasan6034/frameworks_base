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
import com.android.settingslib.graph.AlphaSignalCanvasHolder
import com.android.settingslib.graph.AlphaStatusBarIcons
import com.android.settingslib.graph.drawAlphaWifi
import kotlin.math.roundToInt

/** Lightweight Drawable wrapper for legacy ImageView status bar Wi-Fi slots. */
class AlphaWifiDrawable(private val context: Context) : Drawable() {
    private val holder = AlphaSignalCanvasHolder()
    private var style: Int = AlphaStatusBarIcons.WIFI_STYLE_CAPSULE_FAN
    private var wifiLevel: Int = 0
    private var showExclamation: Boolean = false
    private var tintColor: Int = Color.WHITE
    private var drawableAlpha: Int = 255

    fun update(style: Int, level: Int, showExclamation: Boolean) {
        val clamped = level.coerceIn(0, 4)
        if (
            this.style != style ||
                this.wifiLevel != clamped ||
                this.showExclamation != showExclamation
        ) {
            this.style = style
            this.wifiLevel = clamped
            this.showExclamation = showExclamation
            invalidateSelf()
        }
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val effectiveColor = applyDrawableAlpha(tintColor, drawableAlpha)
        val save = canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        drawAlphaWifi(
            canvas = canvas,
            width = b.width().toFloat(),
            height = b.height().toFloat(),
            style = style,
            level = wifiLevel,
            showExclamation = showExclamation,
            color = effectiveColor,
            holder = holder,
            useSaveLayer = showExclamation,
        )
        canvas.restoreToCount(save)
    }

    override fun getIntrinsicWidth(): Int =
        TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,
                16.5f,
                context.resources.displayMetrics,
            )
            .roundToInt()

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
