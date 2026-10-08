/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.settingslib.widget

import android.app.UiModeManager
import android.content.res.ColorStateList
import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.graphics.ColorUtils
import androidx.preference.PreferenceViewHolder
import com.android.settingslib.widget.theme.R

/** Contiguous, opaque segments of a Channel group. Only first/last rows have outer corners. */
object ChannelPreferenceRows {
    private class SavedView(val view: View) {
        val width = view.layoutParams.width
        val height = view.layoutParams.height
        val minWidth = view.minimumWidth
        val minHeight = view.minimumHeight
        val start = view.paddingStart
        val end = view.paddingEnd
        val top = view.paddingTop
        val bottom = view.paddingBottom
        val visible = view.visibility
        val margin = (view.layoutParams as? ViewGroup.MarginLayoutParams)?.marginEnd
        fun restore() {
            view.layoutParams = view.layoutParams.apply {
                width = this@SavedView.width
                height = this@SavedView.height
                if (this is ViewGroup.MarginLayoutParams && margin != null) marginEnd = margin
            }
            view.minimumWidth = minWidth
            view.minimumHeight = minHeight
            view.setPaddingRelative(start, top, end, bottom)
            view.visibility = visible
        }
    }

    private class Original(val row: View, val children: List<SavedView>) {
        val background = row.background
        val tint = row.backgroundTintList
        val padding = intArrayOf(row.paddingStart, row.paddingTop, row.paddingEnd, row.paddingBottom)
        val clip = row.clipToOutline
        fun restore() {
            row.background = background
            row.backgroundTintList = tint
            row.setPaddingRelative(padding[0], padding[1], padding[2], padding[3])
            row.clipToOutline = clip
            children.forEach { it.restore() }
        }
    }

    @JvmStatic
    fun restore(holder: PreferenceViewHolder) {
        val row = holder.itemView
        (row.getTag(R.id.settingslib_channel_original) as? Original)?.restore()
        row.setTag(R.id.settingslib_channel_original, null)
    }

    fun bind(holder: PreferenceViewHolder, position: Int, icons: Boolean,
             hasIcon: Boolean, selected: Boolean) {
        if (position == 0 || holder.itemView !is DrawableStateLayout) return
        bindRow(holder, position, icons, hasIcon, selected, false)
    }

    /** Homepage glyphs are unplated by their owner before using the same group geometry. */
    @JvmStatic
    fun bindHomepage(holder: PreferenceViewHolder, position: Int, icons: Boolean,
                     hasIcon: Boolean, selected: Boolean) {
        if (position == 0) return
        bindRow(holder, position, icons, hasIcon, selected, true)
    }

    private fun bindRow(holder: PreferenceViewHolder, position: Int, icons: Boolean,
                        hasIcon: Boolean, selected: Boolean, homepage: Boolean) {
        val row = holder.itemView
        val context = row.context
        val res = row.resources
        fun dimen(id: Int) = res.getDimensionPixelSize(id)
        fun themeInset(attr: Int): Int {
            val value = TypedValue()
            return if (context.theme.resolveAttribute(attr, value, true))
                TypedValue.complexToDimensionPixelSize(value.data, res.displayMetrics) else 0
        }
        val outerStart = themeInset(android.R.attr.listPreferredItemPaddingStart)
        val outerEnd = themeInset(android.R.attr.listPreferredItemPaddingEnd)
        val lane = dimen(if (icons) R.dimen.settingslib_channel_lane_width
            else R.dimen.settingslib_channel_band_width)
        val gap = dimen(R.dimen.settingslib_channel_content_gap)
        val glyph = dimen(R.dimen.settingslib_channel_glyph_size)
        val frame = holder.findViewById(androidx.preference.R.id.icon_frame)
            ?: holder.findViewById(android.R.id.icon_frame)
        val icon = holder.findViewById(android.R.id.icon) as? ImageView
        row.setTag(R.id.settingslib_channel_original, Original(row,
            listOfNotNull(frame, icon).distinct().map { SavedView(it) }))
        if (frame != null) {
            frame.visibility = if (icons) View.VISIBLE else View.GONE
            frame.minimumWidth = glyph
            frame.minimumHeight = glyph
            frame.setPadding(0, 0, 0, 0)
            frame.layoutParams = frame.layoutParams.apply {
                width = glyph
                if (this is ViewGroup.MarginLayoutParams) marginEnd = (lane - glyph) / 2 + gap
            }
        }
        if (icons && icon != null) {
            icon.visibility = if (hasIcon) View.VISIBLE else View.INVISIBLE
            icon.layoutParams = icon.layoutParams.apply { width = glyph; height = glyph }
            // Tint a copy of a vector glyph. Pushing the tint through the ImageView
            // sticks, and clearing it calls setTintList(null). A signal icon is a
            // layer whose bars reject that and lose their own tint.
            val source = icon.drawable
            if (!homepage && source is android.graphics.drawable.VectorDrawable) {
                val normal = context.getColorStateList(R.color.settingslib_preference_icon_tint)
                val copy = source.constantState?.newDrawable(res, context.theme)?.mutate()
                    ?: source.mutate()
                copy.setTintList(ColorStateList.valueOf(normal.getColorForState(
                    if (row.isEnabled) intArrayOf(android.R.attr.state_enabled) else intArrayOf(),
                    normal.defaultColor)))
                icon.setImageDrawable(copy)
            }
        }
        val contentStart = if (icons && frame != null) (lane - glyph) / 2 else lane + gap
        row.backgroundTintList = null
        row.clipToOutline = false
        val panel = context.getColor(R.color.settingslib_channel_panel)
        val ink = context.getColor(R.color.settingslib_channel_text)
        val control = context.getColor(R.color.settingslib_channel_control)
        // A quiet accent wash, the same 0.12 ChannelPlaneDrawable uses on containers.
        // Never reduce normal glyph contrast below its original floor.
        val contrast = context.getSystemService(UiModeManager::class.java)?.contrast ?: 0f
        val floor = minOf(if (contrast > 0.5f) 7.0 else if (contrast > 0f) 5.5 else 4.5,
            ColorUtils.calculateContrast(ink, panel))
        var amount = 0.12f
        var laneColor = ColorUtils.blendARGB(panel, control, amount)
        while (amount > 0f && ColorUtils.calculateContrast(ink, laneColor) < floor) {
            amount = (amount - 0.01f).coerceAtLeast(0f)
            laneColor = ColorUtils.blendARGB(panel, control, amount)
        }
        val rtl = row.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val face = if (selected) context.getColor(R.color.settingslib_channel_active) else panel
        val radius = res.getDimension(R.dimen.settingslib_channel_group_radius)
        val line = context.getColor(R.color.settingslib_channel_line)
        val stroke = res.displayMetrics.density
        fun segment(mask: Boolean) = Segment(position, rtl, outerStart.toFloat(),
            outerEnd.toFloat(), lane.toFloat(), gap.toFloat(), radius, face, laneColor,
            line, control, stroke, mask)
        // Clearing the tint leaves mHasTintList set, so setBackground mutates this ripple.
        // The segment has to clone; a child with no constant state is reused while it
        // already belongs to the ripple, and that shared owner is the homepage flicker.
        row.background = RippleDrawable(context.getColorStateList(R.color.settingslib_channel_ripple),
            segment(false), segment(true))
        row.setPaddingRelative(outerStart + contentStart, 0, outerEnd + gap, 0)
    }

    private class Segment(
        val position: Int, val rtl: Boolean, val start: Float, val end: Float,
        val lane: Float, val gap: Float, val radius: Float, val face: Int, val laneColor: Int,
        val line: Int, val control: Int, val stroke: Float, val mask: Boolean,
    ) : Drawable() {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val path = Path()
        val rect = RectF()
        var drawAlpha = 255
        var outlined = false
        override fun isStateful() = !mask
        override fun onStateChange(state: IntArray): Boolean {
            if (mask) return false
            val next = state.contains(android.R.attr.state_focused)
                    || state.contains(android.R.attr.state_activated)
            if (next == outlined) return false
            outlined = next
            invalidateSelf()
            return true
        }
        override fun getConstantState(): Drawable.ConstantState = SegmentState(this)
        override fun draw(canvas: Canvas) {
            rect.set(bounds.left + if (rtl) end else start, bounds.top.toFloat(),
                bounds.right - if (rtl) start else end, bounds.bottom.toFloat())
            if (rect.width() <= 0 || rect.height() <= 0) return
            val first = position == android.R.attr.state_first || position == android.R.attr.state_single
            val last = position == android.R.attr.state_last || position == android.R.attr.state_single
            // Corners may extend through the whole end row; they do not restart in middle rows.
            val r = minOf(radius, rect.width() / 2, rect.height())
            val top = if (first) r else 0f
            val bottom = if (last) r else 0f
            path.reset()
            path.addRoundRect(rect, floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom),
                Path.Direction.CW)
            paint.style = Paint.Style.FILL
            paint.color = if (mask) Color.WHITE else face
            paint.alpha = drawAlpha
            canvas.drawPath(path, paint)
            if (mask) return
            val save = canvas.save()
            canvas.clipPath(path)
            paint.color = laneColor
            paint.alpha = drawAlpha
            canvas.drawRect(if (rtl) rect.right - lane else rect.left, rect.top,
                if (rtl) rect.right else rect.left + lane, rect.bottom, paint)
            if (!last) {
                paint.color = line
                canvas.drawRect(rect.left + if (rtl) gap else lane + gap,
                    rect.bottom - stroke, rect.right - if (rtl) lane + gap else gap,
                    rect.bottom, paint)
            }
            if (state.contains(android.R.attr.state_focused) ||
                    state.contains(android.R.attr.state_activated)) {
                paint.color = control
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2 * stroke
                canvas.drawPath(path, paint)
            }
            canvas.restoreToCount(save)
        }
        override fun setAlpha(alpha: Int) { drawAlpha = alpha; invalidateSelf() }
        override fun setColorFilter(filter: ColorFilter?) { paint.colorFilter = filter; invalidateSelf() }
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** Snapshot so a ripple mutate clones the face instead of aliasing the live one. */
    private class SegmentState(segment: Segment) : Drawable.ConstantState() {
        private val position = segment.position
        private val rtl = segment.rtl
        private val start = segment.start
        private val end = segment.end
        private val lane = segment.lane
        private val gap = segment.gap
        private val radius = segment.radius
        private val face = segment.face
        private val laneColor = segment.laneColor
        private val line = segment.line
        private val control = segment.control
        private val stroke = segment.stroke
        private val mask = segment.mask
        private val alpha = segment.drawAlpha

        override fun newDrawable(): Drawable = newDrawable(null)

        override fun newDrawable(res: Resources?): Drawable =
            Segment(position, rtl, start, end, lane, gap, radius, face, laneColor,
                line, control, stroke, mask).also { it.drawAlpha = alpha }

        override fun getChangingConfigurations() = 0
    }
}
