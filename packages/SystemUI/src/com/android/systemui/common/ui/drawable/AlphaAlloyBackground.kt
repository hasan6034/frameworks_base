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
import com.android.internal.R as InternalR
import com.android.internal.graphics.ColorUtils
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
    background = background?.mutate()?.withAlphaMaterial(context, qs)
}

private fun Drawable.withAlphaMaterial(context: Context, qs: AlphaQsView?): Drawable =
    when (this) {
        is AlphaAlloyBackground,
        is AlphaTerraceBackground,
        is AlphaChannelBackground,
        is AlphaAtmosBackground,
        is AlphaFilamentBackground,
        is AlphaDashboardBackground,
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
                    context.resources.getBoolean(R.bool.alpha_style_terrace) ->
                        AlphaTerraceBackground(context, this)
                    context.resources.getBoolean(R.bool.alpha_style_channel) ->
                        AlphaChannelBackground(context, this)
                    context.resources.getBoolean(R.bool.alpha_style_atmos) ->
                        AlphaAtmosBackground(context, this)
                    context.resources.getBoolean(R.bool.alpha_style_filament) ->
                        AlphaFilamentBackground(context, this)
                    context.resources.getBoolean(R.bool.alpha_style_dashboard) ->
                        AlphaDashboardBackground(context, this)
                    else -> AlphaAlloyBackground(context, this)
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

private class AlphaFilamentBackground(context: Context, source: GradientDrawable) :
    GradientDrawable() {
    private val rim = context.resources.displayMetrics.density
    private val accent = context.getColor(InternalR.color.alpha_role_accent)
    private val boundary = context.getColor(InternalR.color.alpha_role_boundary)
    private val line = context.getColor(InternalR.color.alpha_role_line)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val outerPath = Path()
    private val innerPath = Path()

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
        val outerBorder = ColorUtils.blendARGB(boundary, accent, 0.28f)
        val innerFilament = ColorUtils.blendARGB(line, 0x00000000, 0.35f)
        val radii = cornerRadii ?: FloatArray(8) { cornerRadius }
        outerPath.reset()
        outerPath.addRoundRect(rect, radii, Path.Direction.CW)
        val step = 4.5f * rim
        val innerRect =
            RectF(
                rect.left + step,
                rect.top + step,
                (rect.right - step).coerceAtLeast(rect.left + step),
                (rect.bottom - step).coerceAtLeast(rect.top + step),
            )
        val innerRadii = FloatArray(8) { i -> (radii[i] - step).coerceAtLeast(0f) }
        innerPath.reset()
        innerPath.addRoundRect(innerRect, innerRadii, Path.Direction.CW)
        val saved = canvas.save()
        canvas.clipPath(outerPath)
        paint.style = Paint.Style.STROKE
        paint.alpha = alpha
        paint.strokeWidth = 1.25f * rim
        paint.color = innerFilament
        canvas.drawPath(innerPath, paint)
        paint.strokeWidth = 4f * rim
        paint.color = outerBorder
        canvas.drawPath(outerPath, paint)
        canvas.restoreToCount(saved)
    }
}

private class AlphaDashboardBackground(context: Context, source: GradientDrawable) :
    GradientDrawable() {
    private val rim = context.resources.displayMetrics.density
    private val boundary = context.getColor(InternalR.color.alpha_role_boundary)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val outerPath = Path()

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
        outerPath.reset()
        outerPath.addRoundRect(rect, radii, Path.Direction.CW)
        val saved = canvas.save()
        canvas.clipPath(outerPath)
        // Top bevel highlight (inset 0 2px 0)
        paint.style = Paint.Style.FILL
        paint.shader =
            LinearGradient(
                rect.left,
                rect.top,
                rect.left,
                rect.top + 3f * rim,
                0x38FFFFFF,
                0x00FFFFFF,
                Shader.TileMode.CLAMP,
            )
        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + 3f * rim, paint)
        // Bottom bevel shadow (inset 0 -2px 0)
        paint.shader =
            LinearGradient(
                rect.left,
                rect.bottom - 3f * rim,
                rect.left,
                rect.bottom,
                0x00000000,
                0x52000000,
                Shader.TileMode.CLAMP,
            )
        canvas.drawRect(rect.left, rect.bottom - 3f * rim, rect.right, rect.bottom, paint)
        // Perimeter micro-rim (1.5dp)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        val outerRim = ColorUtils.setAlphaComponent(boundary, 140)
        paint.color = outerRim
        paint.alpha = ((outerRim ushr 24) * alpha + 127) / 255
        paint.strokeWidth = 3f * rim
        canvas.drawPath(outerPath, paint)
        canvas.restoreToCount(saved)
    }
}

private class AlphaAtmosBackground(context: Context, source: GradientDrawable) :
    GradientDrawable() {
    private val rim = context.resources.displayMetrics.density
    private val accent = context.getColor(InternalR.color.alpha_role_accent)
    private val chip = context.getColor(InternalR.color.alpha_role_chip)
    private val boundary = context.getColor(InternalR.color.alpha_role_boundary)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val outerPath = Path()
    private val innerPath = Path()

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
        val baseColor = color?.defaultColor ?: 0
        val bloomTint = ColorUtils.blendARGB(chip, accent, 0.35f)
        val bloomTop = ColorUtils.setAlphaComponent(bloomTint, 0x58)
        val bloomBottom = ColorUtils.setAlphaComponent(bloomTint, 0x28)
        val innerTop = ColorUtils.blendARGB(baseColor, accent, 0.38f)
        val innerBottom = ColorUtils.blendARGB(baseColor, boundary, 0.30f)
        val rimTop =
            ColorUtils.blendARGB(
                ColorUtils.blendARGB(baseColor, accent, 0.34f),
                0xFFFFFFFF.toInt(),
                0.38f,
            )
        val rimBottom = ColorUtils.blendARGB(baseColor, boundary, 0.48f)
        val radii = cornerRadii ?: FloatArray(8) { cornerRadius }
        outerPath.reset()
        outerPath.addRoundRect(rect, radii, Path.Direction.CW)
        val step = 4.5f * rim
        val innerRect =
            RectF(
                rect.left + step,
                rect.top + step,
                (rect.right - step).coerceAtLeast(rect.left + step),
                (rect.bottom - step).coerceAtLeast(rect.top + step),
            )
        val innerRadii = FloatArray(8) { i -> (radii[i] - step).coerceAtLeast(0f) }
        innerPath.reset()
        innerPath.addRoundRect(innerRect, innerRadii, Path.Direction.CW)
        val saved = canvas.save()
        canvas.clipPath(outerPath)
        paint.style = Paint.Style.STROKE
        paint.alpha = alpha
        paint.strokeWidth = 2f * step
        paint.shader =
            LinearGradient(
                rect.left,
                rect.top,
                rect.left,
                rect.bottom,
                bloomTop,
                bloomBottom,
                Shader.TileMode.CLAMP,
            )
        canvas.drawPath(outerPath, paint)
        paint.strokeWidth = 1.25f * rim
        paint.shader =
            LinearGradient(
                innerRect.left,
                innerRect.top,
                innerRect.left,
                innerRect.bottom,
                innerTop,
                innerBottom,
                Shader.TileMode.CLAMP,
            )
        canvas.drawPath(innerPath, paint)
        paint.strokeWidth = 3f * rim
        paint.shader =
            LinearGradient(
                rect.left,
                rect.top,
                rect.left,
                rect.bottom,
                rimTop,
                rimBottom,
                Shader.TileMode.CLAMP,
            )
        canvas.drawPath(outerPath, paint)
        paint.shader = null
        canvas.restoreToCount(saved)
    }
}

private class AlphaChannelBackground(context: Context, source: GradientDrawable) :
    GradientDrawable() {
    private val rim = context.resources.displayMetrics.density
    private val boundary = context.getColor(InternalR.color.alpha_role_boundary)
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
        val baseColor = color?.defaultColor ?: 0
        val outerEdge = ColorUtils.blendARGB(baseColor, boundary, 0.46f)
        val topGlint = ColorUtils.blendARGB(baseColor, 0xFFFFFFFF.toInt(), 0.24f)
        val radii = cornerRadii ?: FloatArray(8) { cornerRadius }
        path.reset()
        path.addRoundRect(rect, radii, Path.Direction.CW)
        val saved = canvas.save()
        canvas.clipPath(path)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f * rim
        paint.alpha = alpha
        paint.shader =
            LinearGradient(
                rect.left,
                rect.top,
                rect.left,
                rect.centerY(),
                topGlint,
                0x00FFFFFF,
                Shader.TileMode.CLAMP,
            )
        canvas.drawPath(path, paint)
        paint.shader = null
        paint.color = outerEdge
        paint.alpha = ((outerEdge ushr 24) * alpha + 127) / 255
        paint.strokeWidth = 3f * rim
        canvas.drawPath(path, paint)
        canvas.restoreToCount(saved)
    }
}

private class AlphaTerraceBackground(context: Context, source: GradientDrawable) :
    GradientDrawable() {
    private val rim = context.resources.displayMetrics.density
    private val boundary = context.getColor(InternalR.color.alpha_role_boundary)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val outerPath = Path()
    private val innerPath = Path()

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
        val baseColor = color?.defaultColor ?: 0
        val outerEdge = ColorUtils.blendARGB(baseColor, boundary, 0.48f)
        val innerTop = ColorUtils.blendARGB(baseColor, 0xFFFFFFFF.toInt(), 0.22f)
        val innerBottom = ColorUtils.blendARGB(baseColor, boundary, 0.36f)
        val radii = cornerRadii ?: FloatArray(8) { cornerRadius }
        outerPath.reset()
        outerPath.addRoundRect(rect, radii, Path.Direction.CW)
        val step = 4f * rim
        val innerRect =
            RectF(
                rect.left + step,
                rect.top + step,
                (rect.right - step).coerceAtLeast(rect.left + step),
                (rect.bottom - step).coerceAtLeast(rect.top + step),
            )
        val innerRadii = FloatArray(8) { i -> (radii[i] - step).coerceAtLeast(0f) }
        innerPath.reset()
        innerPath.addRoundRect(innerRect, innerRadii, Path.Direction.CW)
        val saved = canvas.save()
        canvas.clipPath(outerPath)
        paint.style = Paint.Style.STROKE
        paint.shader = null
        paint.color = outerEdge
        paint.alpha = ((outerEdge ushr 24) * alpha + 127) / 255
        paint.strokeWidth = 4f * rim
        canvas.drawPath(outerPath, paint)
        paint.strokeWidth = rim
        paint.alpha = alpha
        paint.shader =
            LinearGradient(
                innerRect.left,
                innerRect.top,
                innerRect.left,
                innerRect.bottom,
                innerTop,
                innerBottom,
                Shader.TileMode.CLAMP,
            )
        canvas.drawPath(innerPath, paint)
        canvas.restoreToCount(saved)
    }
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
