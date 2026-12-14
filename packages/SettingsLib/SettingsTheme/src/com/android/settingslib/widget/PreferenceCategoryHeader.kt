/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.settingslib.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import com.android.settingslib.widget.theme.R
import kotlin.math.roundToInt

/**
 * The category's measured label owns the tab; the adapter joins only its first normal child.
 * Mode zero leaves the original expressive LinearLayout, spacing and paint untouched.
 * No palette/style setting is read here: the selected object overlay supplies the recipe.
 */
class PreferenceCategoryHeader @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {
    private val mode get() = resources.getInteger(R.integer.settingslib_preference_category_tab)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()
    private val corners = FloatArray(8)
    private var label: LinearLayout? = null
    private var joined = false
    private var startInset = 0
    private var endInset = 0
    /** The selected variation's group card, open at the bottom; null where the style's own. */
    private val panelSurface by lazy {
        VariationSurfaces.drawable(context, "card")
            ?.takeIf { VariationSurfaces.has(VariationSurfaces.variation(resources)) }
            ?.apply {
                setState(intArrayOf(android.R.attr.state_enabled, android.R.attr.state_first))
            }
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        if (resources.getBoolean(R.bool.settingslib_filament_groups)) {
            findViewById<TextView>(android.R.id.title)?.apply {
                val density = resources.displayMetrics.density
                val marker = android.graphics.drawable.GradientDrawable().apply {
                    setColor(context.getColor(R.color.settingslib_channel_control))
                    setSize((20 * density).toInt(), (2 * density).toInt())
                }
                setCompoundDrawablesRelativeWithIntrinsicBounds(marker, null, null, null)
                compoundDrawablePadding = (16 * density).toInt()
            }
        }
        if (mode == 0) return
        backgroundTintList = null
        background = null
        setWillNotDraw(false)
        isAccessibilityHeading = true
        startInset = themeDimension(android.R.attr.listPreferredItemPaddingStart)
        endInset = themeDimension(android.R.attr.listPreferredItemPaddingEnd)
        val content = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        // Retain the real title, summary and icon views/IDs for Preference binding and a11y.
        while (childCount > 0) {
            val child = getChildAt(0)
            removeViewAt(0)
            if (child is RelativeLayout) {
                child.setPadding(0, 0, 0, 0)
                child.findViewById<TextView>(android.R.id.title)?.apply {
                    layoutParams.width = ViewGroup.LayoutParams.WRAP_CONTENT
                    setSingleLine(false)
                    maxLines = Int.MAX_VALUE
                    ellipsize = null
                }
                child.findViewById<TextView>(android.R.id.summary)?.apply {
                    setSingleLine(false)
                    maxLines = Int.MAX_VALUE
                    ellipsize = null
                }
                content.addView(child, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
            } else {
                content.addView(child)
            }
        }
        addView(content, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        label = content
    }

    /** Called after normal preference colors, which must not overwrite the on-tab pair. */
    internal fun bind(joinsRows: Boolean) {
        if (mode == 0) return
        joined = joinsRows
        backgroundTintList = null
        background = null
        val foreground = context.getColor(R.color.settingslib_preference_category_tab_label)
        findViewById<TextView>(android.R.id.title)?.setTextColor(foreground)
        findViewById<TextView>(android.R.id.summary)?.setTextColor(foreground)
        (findViewById<android.widget.ImageView>(android.R.id.icon))?.apply {
            if (drawable is android.graphics.drawable.VectorDrawable) {
                imageTintList = android.content.res.ColorStateList.valueOf(foreground)
            }
        }
        requestLayout()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (mode != 0) {
            val radius = dimen(R.dimen.settingslib_preference_corner_radius)
            val horizontal = dimen(R.dimen.settingslib_preference_category_tab_padding_horizontal)
            val vertical = dimen(R.dimen.settingslib_preference_category_tab_padding_vertical)
            label?.setPadding(horizontal, vertical, horizontal, vertical)
            // Reserve the far panel corner even with large fonts or a multi-line heading.
            // In Flowing mode the neutral header is joined to the row below; Folder adds
            // real clear pixels, without relying on drawable optical insets.
            setPaddingRelative(startInset,
                dimen(R.dimen.settingslib_expressive_space_small1),
                endInset + 2 * radius,
                if (joined) dimen(R.dimen.settingslib_preference_category_tab_gap) else 0)
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val content = label ?: return
        // An untitled category only hides its title; a recycled holder keeps the old text.
        val title = findViewById<TextView>(android.R.id.title)
        if (title == null || title.visibility != View.VISIBLE || title.text.isNullOrEmpty()) return
        val rtl = layoutDirection == View.LAYOUT_DIRECTION_RTL
        val left = (if (rtl) endInset else startInset).toFloat()
        val right = width - (if (rtl) startInset else endInset).toFloat()
        val top = content.top.toFloat()
        val bottom = content.bottom.toFloat()
        val groupRadius = resources.getDimension(R.dimen.settingslib_preference_corner_radius)
        val radius = minOf(groupRadius, (bottom - top) / 2f, content.width / 2f)
        val radiusInset = resources.getDimension(
            R.dimen.settingslib_preference_category_tab_radius_inset)
        val capRadius = minOf((groupRadius - radiusInset).coerceAtLeast(0f),
            (bottom - top) / 2f, content.width / 2f)
        val border = resources.getDimension(R.dimen.settingslib_preference_category_tab_border)
        // Work in logical start/end coordinates so all four corners mirror together.
        val save = canvas.save()
        if (rtl) {
            canvas.translate(width.toFloat(), 0f)
            canvas.scale(-1f, 1f)
        }
        val x = if (rtl) width - right else left
        val end = if (rtl) width - left else right
        if (mode == FLOWING && joined) {
            // The header is the top of the group's panel, and the tab sits inside it.
            val surface = panelSurface
            if (surface != null) {
                // The variation's card, as the rows under it draw theirs, at the header's corner.
                surface.setBounds(x.toInt(), top.toInt(), end.toInt(), height)
                surface.setLevel(radius.roundToInt())
                surface.draw(canvas)
            } else {
                corners.fill(0f)
                corners[0] = radius; corners[1] = radius
                corners[2] = radius; corners[3] = radius
                rect.set(x, top, end, height.toFloat())
                paint.color = context.getColor(R.color.settingslib_preference_row_divider_color)
                round(canvas)
                rect.set(x + border, top + border, end - border, height.toFloat())
                corners[0] = (radius - border).coerceAtLeast(0f); corners[1] = corners[0]
                corners[2] = corners[0]; corners[3] = corners[0]
                paint.color = context.getColor(R.color.settingslib_preference_category_panel)
                round(canvas)
            }
        }
        corners.fill(0f)
        corners[0] = capRadius; corners[1] = capRadius
        if (mode == FLOWING) {
            corners[4] = capRadius; corners[5] = capRadius // bottom-end = top-start
        } else {
            corners[2] = capRadius; corners[3] = capRadius
            val joint = resources.getDimension(R.dimen.settingslib_preference_category_tab_joint)
            for (i in 4..7) corners[i] = joint
        }
        rect.set(x, top, x + content.width, bottom)
        paint.style = Paint.Style.FILL
        paint.color = context.getColor(R.color.settingslib_preference_category_tab_fill)
        round(canvas)
        // Alloy's Folder cap is the tray continued: the same well and the same
        // 1dp edge. Terrace's accent cap stays a solid fill.
        val edge = context.getColor(R.color.settingslib_preference_category_tab_edge)
        if (mode == FOLDER && border > 0f && Color.alpha(edge) > 0) {
            val half = border / 2f
            rect.inset(half, half)
            for (i in corners.indices) corners[i] = (corners[i] - half).coerceAtLeast(0f)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = border
            paint.color = edge
            round(canvas)
            paint.style = Paint.Style.FILL
        }
        canvas.restoreToCount(save)
    }

    private fun round(canvas: Canvas) {
        path.rewind()
        path.addRoundRect(rect, corners, Path.Direction.CW)
        canvas.drawPath(path, paint)
    }

    private fun dimen(id: Int) = resources.getDimensionPixelSize(id)

    private fun themeDimension(attr: Int): Int {
        val value = TypedValue()
        return if (context.theme.resolveAttribute(attr, value, true)) {
            TypedValue.complexToDimensionPixelSize(value.data, resources.displayMetrics)
        } else 0
    }

    private companion object {
        const val FLOWING = 1
        const val FOLDER = 2
    }
}
