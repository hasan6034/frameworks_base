/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.media.dialog

import android.app.Dialog
import android.app.UiModeManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.WindowManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.android.internal.R as InternalR
import com.android.internal.graphics.ColorUtils
import com.android.systemui.res.R
import com.android.systemui.statusbar.phone.AlphaDialogGlass
import com.google.android.material.button.MaterialButton
import java.util.function.Consumer

/** The shape layer's corner for [role]; the untouched AOSP combination keeps [native]. */
internal fun Context.alphaOutputCorner(native: Float, role: Int): Float =
    if (resources.getBoolean(InternalR.bool.alpha_theme_aosp)) native
    else resources.getDimension(role)

/** The artwork takes the card's corner, in [bitmap] pixels because the header scales it to fit. */
internal fun Context.alphaOutputArtworkCorner(bitmap: Bitmap, native: Float): Float {
    if (resources.getBoolean(InternalR.bool.alpha_theme_aosp)) return native
    val size = resources.getDimension(R.dimen.media_output_dialog_header_album_icon_size)
    return resources.getDimension(InternalR.dimen.alpha_shape_group) *
        maxOf(bitmap.width, bitmap.height) / size
}

/** Rounds a face, or a ripple's mask, with the shape layer's corner for [role]. */
internal fun Drawable.withAlphaOutputCorner(context: Context, role: Int): Drawable {
    if (context.resources.getBoolean(InternalR.bool.alpha_theme_aosp)) return this
    return mutate().also {
        val face = if (it is RippleDrawable) it.findDrawableByLayerId(android.R.id.mask) else it
        (face as? GradientDrawable)?.cornerRadius = context.resources.getDimension(role)
    }
}

internal fun Context.alphaOutputStyled(): Boolean =
    resources.getBoolean(R.bool.alpha_style_applied) &&
        resources.getBoolean(R.bool.alpha_media_style)

private fun Context.alphaOutputGlassStyle(): Boolean =
    alphaOutputStyled() && resources.getBoolean(R.bool.alpha_dashboard_glass)

/** Glass is solid under high contrast or without cross-window blur, as on the media card. */
private fun Context.alphaOutputTranslucent(): Boolean =
    alphaOutputGlassStyle() && AlphaDialogGlass.isTranslucent(this)

private fun Context.alphaOutputCoat(color: Int): Int =
    ColorUtils.setAlphaComponent(
        color,
        Math.round(255 * resources.getFloat(R.dimen.alpha_glass_coat)),
    )

internal fun alphaOutputColorScheme(context: Context): MediaOutputColorScheme =
    if (context.alphaOutputGlassStyle()) AlphaGlassColorScheme(context)
    else MediaOutputColorSchemeSystem(context)

/** Translucent glass has one coat, the window's face, so the container fills step aside. */
private class AlphaGlassColorScheme(private val context: Context) : MediaOutputColorScheme() {
    private val system = MediaOutputColorSchemeSystem(context)

    override fun getPrimary() = system.getPrimary()

    override fun getOnPrimary() = system.getOnPrimary()

    override fun getSecondary() = system.getSecondary()

    override fun getSecondaryContainer() = system.getSecondaryContainer()

    override fun getSurfaceContainer() =
        if (context.alphaOutputTranslucent()) Color.TRANSPARENT else system.getSurfaceContainer()

    override fun getSurfaceContainerHigh() =
        system.getSurfaceContainerHigh().let {
            if (context.alphaOutputTranslucent()) context.alphaOutputCoat(it) else it
        }

    override fun getOnSurface() = system.getOnSurface()

    override fun getOnSurfaceVariant() = system.getOnSurfaceVariant()

    override fun getOutline() = system.getOutline()

    override fun getOutlineVariant() = system.getOutlineVariant()
}

/**
 * The media card's shape and rim on the output switcher. Its glass face and blur are the ones every
 * dialog takes, from [AlphaDialogGlass].
 */
internal class AlphaMediaOutput(private val context: Context, private val refresh: () -> Unit) {
    private var rim: Drawable? = null
    private val owner = DialogOwner()
    private var listening = false
    private val contrastListener = UiModeManager.ContrastChangeListener { onSolidChanged() }
    private val blurListener = Consumer<Boolean> { onSolidChanged() }

    fun install(dialog: Dialog, view: View) {
        val res = context.resources
        val window = dialog.window
        val radius =
            context.alphaOutputCorner(
                res.getDimension(R.dimen.media_output_dialog_corner_radius),
                InternalR.dimen.alpha_shape_dialog,
            )
        if (!res.getBoolean(InternalR.bool.alpha_theme_aosp)) {
            // The window's own face lies under the dialog's and must not show past its corner.
            val windowFace = window?.decorView?.background?.mutate() as? InsetDrawable
            (windowFace?.drawable as? GradientDrawable)?.cornerRadius = radius
            (view.background?.mutate() as? GradientDrawable)?.cornerRadius = radius
            val footer = view.requireViewById<View>(R.id.dialog_footer)
            (footer.background?.mutate() as? GradientDrawable)?.cornerRadii =
                floatArrayOf(0f, 0f, 0f, 0f, radius, radius, radius, radius)
            val button = res.getDimension(InternalR.dimen.alpha_shape_button).toInt()
            view.requireViewById<MaterialButton>(R.id.connect_device).cornerRadius = button
            view.requireViewById<MaterialButton>(R.id.audio_sharing).cornerRadius = button
        }
        if (!context.alphaOutputStyled()) return
        // SystemUIDialog has no lifecycle, which the Compose device slider needs.
        view.setViewTreeLifecycleOwner(owner)
        view.setViewTreeSavedStateRegistryOwner(owner)
        rim = Rim(context, radius).also { view.foreground = it }
    }

    fun start() {
        owner.move(Lifecycle.State.RESUMED)
        if (listening || !context.alphaOutputGlassStyle()) return
        listening = true
        context
            .getSystemService(UiModeManager::class.java)
            .addContrastChangeListener(context.mainExecutor, contrastListener)
        context
            .getSystemService(WindowManager::class.java)
            .addCrossWindowBlurEnabledListener(context.mainExecutor, blurListener)
    }

    fun stop() {
        owner.move(Lifecycle.State.CREATED)
        if (!listening) return
        listening = false
        context
            .getSystemService(UiModeManager::class.java)
            .removeContrastChangeListener(contrastListener)
        context
            .getSystemService(WindowManager::class.java)
            .removeCrossWindowBlurEnabledListener(blurListener)
    }

    private fun onSolidChanged() {
        rim?.invalidateSelf()
        refresh()
    }
}

/** The dialog's lifecycle, created with it and resumed while it shows. */
private class DialogOwner : SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this).apply { performRestore(null) }

    init {
        registry.currentState = Lifecycle.State.CREATED
    }

    override val lifecycle: Lifecycle
        get() = registry

    override val savedStateRegistry: SavedStateRegistry
        get() = saved.savedStateRegistry

    fun move(state: Lifecycle.State) {
        registry.currentState = state
    }
}

/** The media card's rim above the content: Alloy's bevel, Terrace's stepped dish, or the glass glint, then the edge. */
private class Rim(private val context: Context, private val radius: Float) : Drawable() {
    private val alloy = context.resources.getBoolean(R.bool.alpha_slider_bevel)
    private val terrace = context.resources.getBoolean(R.bool.alpha_style_terrace)
    private val channel = context.resources.getBoolean(R.bool.alpha_style_channel)
    private val atmos = context.resources.getBoolean(R.bool.alpha_style_atmos)
    private val filament = context.resources.getBoolean(R.bool.alpha_style_filament)
    private val dashboard = context.resources.getBoolean(R.bool.alpha_style_dashboard)
    private val dp = context.resources.displayMetrics.density
    private val light = context.getColor(R.color.alpha_alloy_inactive_highlight)
    private val shadow = context.getColor(R.color.alpha_alloy_inactive_shadow)
    private val accent = context.getColor(InternalR.color.alpha_role_accent)
    private val chip = context.getColor(InternalR.color.alpha_role_chip)
    private val line = context.getColor(InternalR.color.alpha_role_line)
    private val glint =
        ColorUtils.setAlphaComponent(
            Color.WHITE,
            if (channel) 0x42
            else Math.round(255 * context.resources.getFloat(R.dimen.alpha_glass_glint)),
        )
    private val edge =
        context.getColor(
            when {
                alloy -> R.color.alpha_alloy_outline_inactive
                terrace || channel || atmos || filament || dashboard ->
                    InternalR.color.alpha_role_boundary
                else -> InternalR.color.alpha_role_edge
            }
        )
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val path = Path()
    private val innerPath = Path()
    private var bevel: Shader? = null
    private var sheen: Shader? = null
    private var innerTerrace: Shader? = null
    private var atmosBloom: Shader? = null
    private var atmosInner: Shader? = null
    private var atmosRim: Shader? = null

    override fun onBoundsChange(bounds: Rect) {
        val rect = RectF(bounds)
        path.reset()
        path.addRoundRect(rect, radius, radius, Path.Direction.CW)
        val step = 5f * dp
        val innerRect =
            RectF(
                rect.left + step,
                rect.top + step,
                (rect.right - step).coerceAtLeast(rect.left + step),
                (rect.bottom - step).coerceAtLeast(rect.top + step),
            )
        val innerRadius = (radius - step).coerceAtLeast(0f)
        innerPath.reset()
        innerPath.addRoundRect(innerRect, innerRadius, innerRadius, Path.Direction.CW)
        bevel =
            LinearGradient(
                rect.left,
                rect.top,
                rect.left,
                rect.bottom,
                light,
                shadow,
                Shader.TileMode.CLAMP,
            )
        val topGlassRim = ColorUtils.compositeColors(glint, edge)
        sheen =
            LinearGradient(
                rect.left,
                rect.top,
                rect.left,
                rect.bottom,
                intArrayOf(topGlassRim, edge, edge),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        innerTerrace =
            LinearGradient(
                innerRect.left,
                innerRect.top,
                innerRect.left,
                innerRect.bottom,
                0x48FFFFFF,
                ColorUtils.setAlphaComponent(edge, 140),
                Shader.TileMode.CLAMP,
            )
        val bloomTint = ColorUtils.blendARGB(chip, accent, 0.35f)
        atmosBloom =
            LinearGradient(
                rect.left,
                rect.top,
                rect.left,
                rect.bottom,
                ColorUtils.setAlphaComponent(bloomTint, 0x58),
                ColorUtils.setAlphaComponent(bloomTint, 0x28),
                Shader.TileMode.CLAMP,
            )
        atmosInner =
            LinearGradient(
                innerRect.left,
                innerRect.top,
                innerRect.left,
                innerRect.bottom,
                ColorUtils.setAlphaComponent(accent, 0x8C),
                ColorUtils.setAlphaComponent(edge, 0x73),
                Shader.TileMode.CLAMP,
            )
        atmosRim =
            LinearGradient(
                rect.left,
                rect.top,
                rect.left,
                rect.bottom,
                ColorUtils.blendARGB(accent, Color.WHITE, 0.45f),
                edge,
                Shader.TileMode.CLAMP,
            )
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        val saved = canvas.save()
        canvas.clipPath(path)
        // The outer half of each stroke is clipped; its inner half is the rim.
        if (terrace) {
            paint.shader = null
            paint.color = edge
            paint.strokeWidth = 4 * dp
            canvas.drawPath(path, paint)
            paint.shader = innerTerrace
            paint.strokeWidth = dp
            canvas.drawPath(innerPath, paint)
            paint.shader = null
            canvas.restoreToCount(saved)
            return
        }
        if (channel) {
            paint.color = Color.BLACK
            paint.shader = sheen
            paint.strokeWidth = 2 * dp
            canvas.drawPath(path, paint)
            paint.shader = null
            paint.color = edge
            paint.strokeWidth = 3 * dp
            canvas.drawPath(path, paint)
            canvas.restoreToCount(saved)
            return
        }
        if (atmos) {
            paint.color = Color.BLACK
            paint.shader = atmosBloom
            paint.strokeWidth = 9 * dp
            canvas.drawPath(path, paint)
            paint.shader = atmosInner
            paint.strokeWidth = 1.25f * dp
            canvas.drawPath(innerPath, paint)
            paint.shader = atmosRim
            paint.strokeWidth = 3 * dp
            canvas.drawPath(path, paint)
            paint.shader = null
            canvas.restoreToCount(saved)
            return
        }
        if (filament) {
            paint.shader = null
            paint.color = ColorUtils.blendARGB(line, Color.TRANSPARENT, 0.35f)
            paint.strokeWidth = 1.25f * dp
            canvas.drawPath(innerPath, paint)
            paint.color = ColorUtils.blendARGB(edge, accent, 0.28f)
            paint.strokeWidth = 4 * dp
            canvas.drawPath(path, paint)
            canvas.restoreToCount(saved)
            return
        }
        if (dashboard) {
            val rim = ColorUtils.setAlphaComponent(edge, 140)
            val span = (bounds.height().toFloat()).coerceAtLeast(1f)
            val reach = (radius.coerceAtLeast(8f * dp) / span).coerceAtMost(0.42f)
            paint.style = Paint.Style.STROKE
            paint.color = Color.BLACK
            paint.strokeWidth = 3 * dp
            paint.shader =
                LinearGradient(
                    bounds.left.toFloat(),
                    bounds.top.toFloat(),
                    bounds.left.toFloat(),
                    bounds.bottom.toFloat(),
                    intArrayOf(
                        ColorUtils.compositeColors(0x38FFFFFF, rim),
                        rim,
                        rim,
                        ColorUtils.compositeColors(0x52000000, rim),
                    ),
                    floatArrayOf(0f, reach, 1f - reach, 1f),
                    Shader.TileMode.CLAMP,
                )
            canvas.drawPath(path, paint)
            paint.shader = null
            canvas.restoreToCount(saved)
            return
        }
        if (alloy) {
            paint.color = Color.BLACK
            paint.shader = bevel
            paint.strokeWidth = 4 * dp
            canvas.drawPath(path, paint)
            paint.shader = null
            paint.color = edge
            paint.strokeWidth = 2 * dp
            canvas.drawPath(path, paint)
        } else if (context.alphaOutputTranslucent() && sheen != null) {
            paint.color = Color.BLACK
            paint.shader = sheen
            paint.strokeWidth = 2 * dp
            canvas.drawPath(path, paint)
            paint.shader = null
        } else {
            paint.shader = null
            paint.color = edge
            paint.strokeWidth = 2 * dp
            canvas.drawPath(path, paint)
        }
        canvas.restoreToCount(saved)
    }

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(colorFilter: ColorFilter?) {}

    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
