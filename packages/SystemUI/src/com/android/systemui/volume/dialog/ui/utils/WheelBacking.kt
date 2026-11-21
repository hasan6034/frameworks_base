/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.volume.dialog.ui.utils

import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import com.android.app.tracing.coroutines.launchTraced
import com.android.internal.graphics.ColorUtils
import com.android.internal.graphics.drawable.AlphaQsFaces
import com.android.internal.graphics.drawable.BackgroundBlurDrawable
import com.android.systemui.common.ui.drawable.alphaQsFaces
import com.android.systemui.res.R
import com.android.systemui.window.domain.interactor.WindowRootViewBlurInteractor
import kotlinx.coroutines.CoroutineScope

/**
 * Gives a Spine & wheel [view] the panel's backing in the shape of the wheel's visible half: the
 * panel's colour, with the window blur under it as the panel has. The disc's centre is on the
 * view's end edge, which meets the panel; VolumeWheel strokes only the curved outer arc.
 */
internal fun CoroutineScope.applyWheelBacking(
    view: View,
    showBlur: Boolean,
    blurInteractor: WindowRootViewBlurInteractor,
) {
    val radius = view.resources.getDimensionPixelSize(R.dimen.alpha_volume_wheel_radius).toFloat()
    applyDockedSideBacking(view, radius, showBlur, blurInteractor, "WheelBacking") { faces, blurred ->
        faces?.face(AlphaQsFaces.TILE, false, true)
            ?: view.context.getColor(
                if (blurred) R.color.volume_dialog_view_background_blur
                else R.color.volume_dialog_view_background_blur_fallback
            )
    }
}

/**
 * Gives a Spine & annex [view] a darker neutral backing with rounded outer corners and square inner
 * corners where it docks flush against the main spine.
 */
internal fun CoroutineScope.applyAnnexBacking(
    view: View,
    showBlur: Boolean,
    blurInteractor: WindowRootViewBlurInteractor,
) {
    val radius =
        minOf(
                view.resources.getDimensionPixelSize(R.dimen.volume_dialog_background_corner_radius),
                view.resources.getDimensionPixelSize(R.dimen.alpha_volume_annex_corner),
            )
            .toFloat()
    val isNight =
        (view.context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    val darkenRatio = if (isNight) 0.32f else 0.14f
    applyDockedSideBacking(view, radius, showBlur, blurInteractor, "AnnexBacking") { faces, blurred ->
        val base =
            faces?.face(AlphaQsFaces.TILE, false, true)
                ?: view.context.getColor(
                    if (blurred) R.color.volume_dialog_view_background_blur
                    else R.color.volume_dialog_view_background_blur_fallback
                )
        ColorUtils.blendARGB(base, Color.BLACK, darkenRatio)
    }
}

private fun CoroutineScope.applyDockedSideBacking(
    view: View,
    radius: Float,
    showBlur: Boolean,
    blurInteractor: WindowRootViewBlurInteractor,
    tag: String,
    resolveColor: (AlphaQsFaces?, Boolean) -> Int,
) {
    val faces = view.context.alphaQsFaces()
    val surface = GradientDrawable()
    var blur: BackgroundBlurDrawable? = null
    fun applySide() {
        val toLeft = view.layoutDirection != View.LAYOUT_DIRECTION_RTL
        // Top-left, top-right, bottom-right, bottom-left, each as x and y.
        val (left, right) = if (toLeft) radius to 0f else 0f to radius
        surface.cornerRadii = floatArrayOf(left, left, right, right, right, right, left, left)
        if (toLeft) blur?.setCornerRadius(radius, 0f, radius, 0f)
        else blur?.setCornerRadius(0f, radius, 0f, radius)
    }
    fun fill(blurred: Boolean) = surface.setColor(resolveColor(faces, blurred))
    view.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> applySide() }
    if (!showBlur) {
        applySide()
        fill(false)
        view.background = surface
        return
    }
    val blurDrawable = view.viewRootImpl.createBackgroundBlurDrawable()
    blur = blurDrawable
    applySide()
    view.background = LayerDrawable(arrayOf<Drawable>(blurDrawable, surface))
    launchTraced("$tag#isBlurCurrentlySupported") {
        blurInteractor.isBlurCurrentlySupported.collect { supported ->
            blurDrawable.setBlurRadius(
                if (supported) {
                    view.resources.getDimensionPixelSize(
                        R.dimen.volume_dialog_background_surface_blur_radius
                    )
                } else {
                    0
                }
            )
            fill(supported)
        }
    }
}
