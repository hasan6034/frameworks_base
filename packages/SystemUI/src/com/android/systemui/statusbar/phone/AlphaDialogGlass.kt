/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.phone

import android.app.UiModeManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import android.view.ViewRootImpl
import android.view.Window
import android.view.WindowManager
import com.android.internal.R as InternalR
import com.android.internal.graphics.ColorUtils
import com.android.internal.graphics.drawable.BackgroundBlurDrawable
import com.android.settingslib.Utils
import com.android.systemui.res.R
import java.util.function.Consumer

/**
 * The window face of a dialog under a style that blurs: the blur, then the face at the style's
 * coat. Solid under high contrast or without cross-window blur. Windows without a panel face, like
 * bottom sheets and the volume panel, draw their own surface and are left alone.
 */
class AlphaDialogGlass(private val window: Window) {
    private val context: Context
        get() = window.context

    private val blur = DialogBlur(window)
    private var view: View? = null
    private var background: Drawable? = null
    private var face: GradientDrawable? = null
    private var started = false
    private var listening = false
    private val contrastListener = UiModeManager.ContrastChangeListener { paint() }
    private val blurListener = Consumer<Boolean> { paint() }

    init {
        window.decorView.addOnAttachStateChangeListener(
            object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) = blur.attach()

                override fun onViewDetachedFromWindow(v: View) {}
            }
        )
    }

    /** [view] holds the face: the decor, or the view the dialog transition moved it to. */
    fun update(view: View) {
        this.view = view
        if (view.background !== background && !wrap(view)) {
            background = null
            face = null
            blur.radius = 0
        }
        paint()
        updateListeners()
    }

    private fun wrap(view: View): Boolean {
        val inset = view.background?.mutate() as? InsetDrawable ?: return false
        val gradient = inset.drawable as? GradientDrawable ?: return false
        if (Color.alpha(fill()) == 0) return false
        val padding = Rect().also { inset.getPadding(it) }
        val glass =
            InsetDrawable(
                LayerDrawable(arrayOf(blur, gradient)),
                padding.left,
                padding.top,
                padding.right,
                padding.bottom,
            )
        if (view === window.decorView) {
            window.setBackgroundDrawable(glass)
        } else {
            view.background = glass
        }
        background = glass
        face = gradient
        blur.face = gradient
        return true
    }

    private fun fill(): Int =
        Utils.getColorAttrDefaultColor(context, android.R.attr.colorBackground)

    private fun paint() {
        val face = face ?: return
        val translucent = isTranslucent(context)
        face.setColor(
            if (translucent) {
                ColorUtils.setAlphaComponent(
                    context.getColor(InternalR.color.alpha_role_panel),
                    Math.round(255 * context.resources.getFloat(R.dimen.alpha_glass_coat)),
                )
            } else {
                fill()
            }
        )
        blur.radius =
            if (translucent) {
                // The volume panel's blur, the other SystemUI pop-up with a glass face.
                context.resources.getDimensionPixelSize(
                    R.dimen.volume_dialog_background_surface_blur_radius
                )
            } else {
                0
            }
        view?.invalidate()
    }

    fun start() {
        started = true
        updateListeners()
    }

    fun stop() {
        started = false
        updateListeners()
    }

    private fun updateListeners() {
        val listen =
            started && face != null && context.resources.getBoolean(InternalR.bool.alpha_style_blur)
        if (listen == listening) return
        listening = listen
        val uiMode = context.getSystemService(UiModeManager::class.java)
        val windowManager = context.getSystemService(WindowManager::class.java)
        if (listen) {
            uiMode.addContrastChangeListener(context.mainExecutor, contrastListener)
            windowManager.addCrossWindowBlurEnabledListener(context.mainExecutor, blurListener)
        } else {
            uiMode.removeContrastChangeListener(contrastListener)
            windowManager.removeCrossWindowBlurEnabledListener(blurListener)
        }
    }

    companion object {
        @JvmStatic
        fun isTranslucent(context: Context): Boolean =
            context.resources.getBoolean(InternalR.bool.alpha_style_blur) &&
                context.getSystemService(UiModeManager::class.java).contrast <= 0.5f &&
                context.getSystemService(WindowManager::class.java).isCrossWindowBlurEnabled
    }
}

/**
 * The dialog transition draws the background at the animated bounds, then puts the old bounds and
 * alpha back before the frame is sent. The blur takes its position from what the frame holds, so
 * it only hears about the bounds and alpha that were drawn, and grows with the dialog.
 */
private class DialogBlur(private val window: Window) : Drawable() {
    private var root: ViewRootImpl? = null
    private var blur: BackgroundBlurDrawable? = null
    private var fade = 0xFF

    var face: GradientDrawable? = null

    var radius = 0
        set(value) {
            field = value
            attach()
            blur?.setBlurRadius(value)
        }

    /**
     * The blur registers for the frames that send its region before the next pre-draw, so it has to
     * exist before a draw: a window that draws only once would otherwise never send one.
     */
    fun attach() {
        if (radius == 0) return
        val currentRoot = window.decorView.viewRootImpl ?: return
        if (root !== currentRoot) {
            root = currentRoot
            blur = currentRoot.createBackgroundBlurDrawable().also { it.setBlurRadius(radius) }
        }
    }

    override fun draw(canvas: Canvas) {
        if (radius == 0 || fade == 0 || root !== window.decorView.viewRootImpl) return
        val blur = blur ?: return
        blur.alpha = fade
        face?.let {
            val radii = it.cornerRadii
            if (radii != null) {
                blur.setCornerRadius(radii[0], radii[2], radii[6], radii[4])
            } else {
                blur.setCornerRadius(it.cornerRadius)
            }
        }
        blur.bounds = bounds
        blur.draw(canvas)
    }

    override fun setAlpha(alpha: Int) {
        fade = alpha
    }

    override fun getAlpha(): Int = fade

    override fun setColorFilter(colorFilter: ColorFilter?) {}

    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    // The layer takes the first outline it finds, and the face's is the rounded one.
    override fun getOutline(outline: Outline) {
        outline.setEmpty()
    }
}
