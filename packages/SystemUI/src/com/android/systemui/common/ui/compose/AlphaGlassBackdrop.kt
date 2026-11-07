/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.common.ui.compose

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.dimensionResource
import com.android.internal.graphics.drawable.BackgroundBlurDrawable
import com.android.systemui.res.R
import kotlin.math.roundToInt

/** Whether glass is translucent now: a coat over a blurred backdrop, not its solid fallback. */
@Composable fun alphaGlassBlurs(): Boolean = alphaGlassMaterial()?.solid == false

/**
 * Blurs what lies behind [shape] at [alpha], for a glass face drawn inside a window larger than it,
 * such as the screen recorder's panels: a dialog's window is its face, so its blur is the window's.
 * The radius is the glass dialogs'. Nothing while glass is solid. Composed where it is applied, so
 * a pop-up's content blurs behind the pop-up's window.
 */
fun Modifier.alphaGlassBackdrop(shape: Shape, alpha: () -> Float = { 1f }): Modifier = composed {
    val view = LocalView.current
    // The blur registers for the frames that send its region before the next pre-draw, so it is
    // made with the composition or on attach: one made in a draw sends none from a still window.
    var blur by remember(view) { mutableStateOf(view.viewRootImpl?.createBackgroundBlurDrawable()) }
    DisposableEffect(view) {
        val listener =
            object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    if (blur == null) blur = v.viewRootImpl?.createBackgroundBlurDrawable()
                }

                override fun onViewDetachedFromWindow(v: View) {}
            }
        view.addOnAttachStateChangeListener(listener)
        onDispose {
            view.removeOnAttachStateChangeListener(listener)
            blur?.setBlurRadius(0)
        }
    }
    val radius = dimensionResource(R.dimen.volume_dialog_background_surface_blur_radius)
    val blurs = alphaGlassBlurs()
    val drawable: BackgroundBlurDrawable? = blur
    SideEffect { if (!blurs) drawable?.setBlurRadius(0) }
    if (drawable == null || !blurs) return@composed Modifier
    Modifier.drawBehind {
        drawable.setBlurRadius(radius.roundToPx())
        when (val outline = shape.createOutline(size, layoutDirection, this)) {
            is Outline.Rounded ->
                with(outline.roundRect) {
                    drawable.setCornerRadius(
                        topLeftCornerRadius.x,
                        topRightCornerRadius.x,
                        bottomLeftCornerRadius.x,
                        bottomRightCornerRadius.x,
                    )
                }
            else -> drawable.setCornerRadius(0f)
        }
        drawable.alpha = (alpha().coerceIn(0f, 1f) * 255).roundToInt()
        drawable.setBounds(0, 0, size.width.roundToInt(), size.height.roundToInt())
        drawIntoCanvas { drawable.draw(it.nativeCanvas) }
    }
}
