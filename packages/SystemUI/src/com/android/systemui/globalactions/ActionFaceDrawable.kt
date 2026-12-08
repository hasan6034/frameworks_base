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
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.LayoutDirection
import com.android.internal.R as InternalR
import com.android.internal.graphics.drawable.AlphaHexagon
import com.android.internal.graphics.drawable.AlphaOutline
import com.android.internal.graphics.drawable.AlphaQsFaces
import com.android.systemui.common.ui.drawable.alphaQsFaces
import com.android.systemui.common.ui.drawable.createAlphaOwnLook
import com.android.systemui.res.R
import kotlin.math.min
import kotlin.math.sqrt
import org.lineageos.internal.util.PowerMenuLayout
import org.lineageos.internal.util.PowerMenuOrbit

/**
 * The face of one power menu action: the style's QS button in its Variation, drawn in the
 * action's shape and rounded to [corner]. Emergency is that button lit, in the palette's red.
 * Under Stock, the stacked actions' fill, or Emergency's.
 *
 * Honeycomb's face is the flat-topped hexagon its bounds hold, a [rectangle] face the rounded
 * rectangle of a panel's action. An Orbital face is the sector or hub [setOrbit] places, which
 * may move and change shape past the bounds while the menus trade places. A [notification] face
 * is one of the notification shade's buttons, drawn as the notifications are.
 */
class ActionFaceDrawable
@JvmOverloads
constructor(
    context: Context,
    private val emergency: Boolean,
    private val corner: Float,
    private val rectangle: Boolean = false,
    notification: Boolean = false,
) : Drawable() {
    private val packaged = context.alphaQsFaces()
    private val faces =
        (packaged ?: context.createAlphaOwnLook())?.apply {
            setOutline(if (rectangle) null else AlphaOutline.HEXAGON)
            setNotificationButtons(notification)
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

    private var orbit: PowerMenuOrbit.Shape? = null
    private var contour: AlphaOutline? = null
    private var mirrored: AlphaOutline? = null
    private var mirror = false
    private var dx = 0f
    private var dy = 0f
    private var scale = 1f
    private var pivotX = 0f
    private var pivotY = 0f
    private val box = RectF()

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

    /**
     * Draws [shape], whose points (x, y) lie at (x + [dx], y + [dy]) in these bounds, or at
     * (dx - x, y + dy) when [mirror]ed. The shape is read at every draw, so changing it and
     * invalidating moves the face.
     */
    fun setOrbit(shape: PowerMenuOrbit.Shape, mirror: Boolean, dx: Float, dy: Float) {
        if (orbit !== shape) {
            contour = shape.outline(false)
            mirrored = shape.outline(true)
        }
        orbit = shape
        this.mirror = mirror
        this.dx = dx
        this.dy = dy
        invalidateSelf()
    }

    /** Scales the face by [scale] round ([x], [y]) in its bounds. */
    fun setFaceScale(scale: Float, x: Float, y: Float) {
        this.scale = scale
        pivotX = x
        pivotY = y
        invalidateSelf()
    }

    override fun onBoundsChange(bounds: Rect) {
        if (orbit != null) return
        if (rectangle) {
            round = min(corner, min(bounds.width(), bounds.height()) / 2f)
            outline.reset()
            outline.addRoundRect(RectF(bounds), round, round, Path.Direction.CW)
            return
        }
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
        val shape = orbit
        if (shape == null) {
            drawCell(canvas)
            return
        }
        val b = bounds
        shape.bounds(box)
        val left = b.left + if (mirror) dx - box.right else dx + box.left
        val top = b.top + dy + box.top
        val w = box.width()
        val h = box.height()
        if (w <= 0f || h <= 0f || alpha == 0) return
        val round = shape.corner(corner)
        val save = canvas.save()
        if (scale != 1f) canvas.scale(scale, scale, b.left + pivotX, b.top + pivotY)
        if (alpha < 255) canvas.saveLayerAlpha(left, top, left + w, top + h, alpha)
        val faces = faces
        if (faces == null) {
            trace(outline, b)
            paint.color = fill
            canvas.drawPath(outline, paint)
        } else {
            canvas.translate(left, top)
            if (packaged == null) {
                faces.setOutline(if (mirror) mirrored else contour)
                radii.fill(round)
                faces.drawOwn(canvas, AlphaQsFaces.BUTTON, w, h, radii, fill, ink, emergency,
                    true, false)
            } else {
                // The faces light from the start side: drawn flipped, the shape flips back.
                faces.setOutline(contour)
                if (mirror) {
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

    /** Honeycomb's hexagon, or a panel's [rectangle], in the bounds. */
    private fun drawCell(canvas: Canvas) {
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
                faces.drawOwn(canvas, AlphaQsFaces.BUTTON, w, h, radii, fill, ink, emergency,
                    true, false)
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
        if (orbit != null) trace(this.outline, bounds)
        outline.setPath(this.outline)
    }

    /**
     * The Orbital shape alone, filled, as a ripple's mask. A ripple clips what it holds to its
     * bounds, which an Orbital face moves past, so the face lies under the ripple instead.
     */
    fun mask(): Drawable =
        object : Drawable() {
            private val path = Path()
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

            override fun draw(canvas: Canvas) {
                trace(path, bounds)
                canvas.drawPath(path, paint)
            }

            override fun setAlpha(alpha: Int) {}

            override fun setColorFilter(colorFilter: ColorFilter?) {}

            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }

    /** Sets [path] to the Orbital shape as it lies in [bounds], unscaled. */
    private fun trace(path: Path, bounds: Rect) {
        path.reset()
        val shape = orbit ?: return
        shape.addTo(path, 0f, shape.corner(corner), bounds.left + dx, bounds.top + dy,
            if (mirror) -1f else 1f, 1f)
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
