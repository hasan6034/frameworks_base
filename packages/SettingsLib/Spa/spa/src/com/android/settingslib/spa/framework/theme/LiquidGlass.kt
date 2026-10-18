/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.spa.framework.theme

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.Drawable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireView
import kotlin.math.roundToInt

/**
 * A pop-up's face under Dashboard glass: the framework's liquid glass, the activity behind the
 * pop-up's window blurred and bent at the rim, under [coat]. The face's corner is the style's
 * popup radius. Other styles, and a platform without the drawable, draw nothing here.
 */
internal fun Modifier.liquidGlass(style: SettingsStyle, coat: Color): Modifier =
    if (style.glassPanes) this then LiquidGlassElement(coat) else this

// A node, not a composable factory: a dialog's or a menu's modifier is built in the caller's
// composition, where LocalView is the activity's view. The node finds the pop-up window's view,
// where it is laid out, and the drawable records the activity only from another window.
private data class LiquidGlassElement(val coat: Color) : ModifierNodeElement<LiquidGlassNode>() {
    override fun create() = LiquidGlassNode(coat)

    override fun update(node: LiquidGlassNode) = node.update(coat)
}

private class LiquidGlassNode(private var coat: Color) :
    Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    private var glass: Drawable? = null

    override fun onAttach() {
        val view = requireView()
        glass = view.context.liquidGlass()?.also {
            it.callback = view
            it.setTint(coat.toArgb())
        }
    }

    override fun onDetach() {
        glass?.callback = null
        glass = null
    }

    fun update(coat: Color) {
        this.coat = coat
        glass?.setTint(coat.toArgb())
        invalidateDraw()
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val glass = glass ?: return
        // Bounds in the view's coordinates, where the drawable reads the window position.
        val origin = coordinates.positionInRoot()
        val left = origin.x.roundToInt()
        val top = origin.y.roundToInt()
        glass.setBounds(left, top, left + coordinates.size.width, top + coordinates.size.height)
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        glass?.let { glass ->
            drawIntoCanvas {
                val canvas = it.nativeCanvas
                val saved = canvas.save()
                canvas.translate(-glass.bounds.left.toFloat(), -glass.bounds.top.toFloat())
                glass.draw(canvas)
                canvas.restoreToCount(saved)
            }
        }
        drawContent()
    }
}

@SuppressLint("DiscouragedApi", "UseCompatLoadingForDrawables")
private fun Context.liquidGlass(): Drawable? {
    val id = resources.getIdentifier("alpha_liquid_glass", "drawable", "android")
    return if (id == 0) null else getDrawable(id)?.mutate()
}
