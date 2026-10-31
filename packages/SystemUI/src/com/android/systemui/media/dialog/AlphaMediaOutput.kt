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
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import com.android.internal.R as InternalR
import com.android.internal.graphics.ColorUtils
import com.android.internal.graphics.drawable.BackgroundBlurDrawable
import com.android.systemui.res.R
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

private fun Context.alphaOutputStyled(): Boolean =
    resources.getBoolean(R.bool.alpha_style_applied) &&
        resources.getBoolean(R.bool.alpha_media_style)

private fun Context.alphaOutputGlassStyle(): Boolean =
    alphaOutputStyled() && resources.getBoolean(R.bool.alpha_dashboard_glass)

/** Glass is solid under high contrast or without cross-window blur, as on the media card. */
private fun Context.alphaOutputTranslucent(): Boolean =
    alphaOutputGlassStyle() &&
        getSystemService(UiModeManager::class.java).contrast <= 0.5f &&
        getSystemService(WindowManager::class.java).isCrossWindowBlurEnabled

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
 * The media card's shape and material on the output switcher. The window background is the glass
 * face because the dialog transition animates it; the dialog's own view carries the blur.
 */
internal class AlphaMediaOutput(private val context: Context, private val refresh: () -> Unit) {
    private val face = GradientDrawable()
    private var blur: BackgroundBlurDrawable? = null
    private var blurShown = false
    private var rim: Drawable? = null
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
        rim = Rim(context, radius).also { view.foreground = it }
        if (!context.alphaOutputGlassStyle() || window == null) return

        val inset = Rect().also { window.decorView.background?.getPadding(it) }
        face.cornerRadius = radius
        window.setBackgroundDrawable(
            InsetDrawable(face, inset.left, inset.top, inset.right, inset.bottom)
        )
        view.addOnAttachStateChangeListener(
            object : View.OnAttachStateChangeListener {
                private val blurVisibility =
                    ViewTreeObserver.OnPreDrawListener {
                        updateBlurVisibility(view)
                        true
                    }

                override fun onViewAttachedToWindow(v: View) {
                    if (blur == null) {
                        val drawable = v.viewRootImpl.createBackgroundBlurDrawable()
                        drawable.setCornerRadius(radius)
                        blur = drawable
                        // Detached first, or the view unhooks the surface from the layer.
                        val surface = v.background
                        v.background = null
                        v.background = LayerDrawable(arrayOf(drawable, surface))
                        paint()
                    }
                    v.viewTreeObserver.addOnPreDrawListener(blurVisibility)
                }

                override fun onViewDetachedFromWindow(v: View) {
                    v.viewTreeObserver.removeOnPreDrawListener(blurVisibility)
                }
            }
        )
        paint()
    }

    /**
     * The dialog transition hides the content and moves it into a ghost through transition
     * visibility, which drawables never hear about. The blur follows whether the content is shown
     * in place, so it neither stays off after the launch nor trails the ghost on the way out.
     */
    private fun updateBlurVisibility(view: View) {
        val drawable = blur ?: return
        val shown = view.isShown
        if (shown == blurShown) return
        blurShown = shown
        drawable.setVisible(shown, false)
        if (shown) {
            // Its outline is only built while visible, and bounds set while hidden leave it empty,
            // which draws nothing.
            drawable.bounds = drawable.copyBounds()
            drawable.invalidateSelf()
        }
    }

    fun start() {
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
        paint()
        refresh()
    }

    private fun paint() {
        val translucent = context.alphaOutputTranslucent()
        val panel = context.getColor(InternalR.color.alpha_role_panel)
        val coat = if (translucent) context.alphaOutputCoat(panel) else panel
        face.setColor(coat)
        // The blur drawable paints with SRC over the window's face, so it repeats the coat.
        blur?.setColor(coat)
        blur?.setBlurRadius(
            if (translucent) {
                // The volume panel's blur, the other SystemUI pop-up with a glass face.
                context.resources.getDimensionPixelSize(
                    R.dimen.volume_dialog_background_surface_blur_radius
                )
            } else {
                0
            }
        )
        rim?.invalidateSelf()
    }
}

/** The media card's rim above the content: Alloy's bevel or the glass glint, then the edge. */
private class Rim(private val context: Context, private val radius: Float) : Drawable() {
    private val alloy = context.resources.getBoolean(R.bool.alpha_slider_bevel)
    private val dp = context.resources.displayMetrics.density
    private val light = context.getColor(R.color.alpha_alloy_inactive_highlight)
    private val shadow = context.getColor(R.color.alpha_alloy_inactive_shadow)
    private val glint =
        ColorUtils.setAlphaComponent(
            Color.WHITE,
            Math.round(255 * context.resources.getFloat(R.dimen.alpha_glass_glint)),
        )
    private val edge =
        context.getColor(
            if (alloy) R.color.alpha_alloy_outline_inactive else InternalR.color.alpha_role_edge
        )
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val path = Path()
    private var bevel: Shader? = null
    private var sheen: Shader? = null

    override fun onBoundsChange(bounds: Rect) {
        val rect = RectF(bounds)
        path.reset()
        path.addRoundRect(rect, radius, radius, Path.Direction.CW)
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
        sheen =
            LinearGradient(
                rect.left,
                rect.top,
                rect.left,
                rect.centerY(),
                glint,
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        val saved = canvas.save()
        canvas.clipPath(path)
        // The outer half of each stroke is clipped; its inner half is the rim.
        val shader = if (alloy) bevel else if (context.alphaOutputTranslucent()) sheen else null
        if (shader != null) {
            paint.color = Color.BLACK
            paint.shader = shader
            paint.strokeWidth = (if (alloy) 4 else 2) * dp
            canvas.drawPath(path, paint)
            paint.shader = null
        }
        paint.color = edge
        paint.strokeWidth = 2 * dp
        canvas.drawPath(path, paint)
        canvas.restoreToCount(saved)
    }

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(colorFilter: ColorFilter?) {}

    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
