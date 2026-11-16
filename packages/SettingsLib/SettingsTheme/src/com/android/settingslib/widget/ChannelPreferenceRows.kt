/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.settingslib.widget

import android.app.UiModeManager
import android.content.Context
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
import android.util.SparseBooleanArray
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.preference.PreferenceViewHolder
import com.android.settingslib.color.TintColors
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
        val marginStart = (view.layoutParams as? ViewGroup.MarginLayoutParams)?.marginStart
        val marginEnd = (view.layoutParams as? ViewGroup.MarginLayoutParams)?.marginEnd
        fun restore() {
            view.layoutParams = view.layoutParams.apply {
                width = this@SavedView.width
                height = this@SavedView.height
                if (this is ViewGroup.MarginLayoutParams) {
                    marginStart?.let { this.marginStart = it }
                    marginEnd?.let { this.marginEnd = it }
                }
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
        var moved: View? = null
        var movedIndex = 0
        fun restore() {
            row.background = background
            row.backgroundTintList = tint
            row.setPaddingRelative(padding[0], padding[1], padding[2], padding[3])
            row.clipToOutline = clip
            moved?.let { view ->
                (view.parent as? ViewGroup)?.let {
                    it.removeView(view)
                    it.addView(view, minOf(movedIndex, it.childCount))
                }
            }
            children.forEach { it.restore() }
        }
    }

    @JvmStatic
    fun restore(holder: PreferenceViewHolder) {
        val row = holder.itemView
        (row.getTag(R.id.settingslib_channel_original) as? Original)?.restore()
        row.setTag(R.id.settingslib_channel_original, null)
    }

    private val iconSides = SparseBooleanArray()

    /**
     * The lane behind a row's glyph: the authored accent washed 12% into [face], as
     * ChannelPlaneDrawable draws its band. Where that leaves the glyph under the contrast level's
     * floor, or under what it has on the face if that is less, the wash darkens or lightens away
     * from the glyph and keeps its hue; it never fades back into the face.
     */
    @JvmStatic
    fun laneColor(context: Context, face: Int): Int {
        val ink = context.getColor(R.color.settingslib_channel_text)
        val contrast = context.getSystemService(UiModeManager::class.java)?.contrast ?: 0f
        val floor = if (contrast > 0.5f) 7.0 else if (contrast > 0f) 5.5 else 4.5
        return TintColors.withInk(context.getColor(R.color.settingslib_channel_accent),
            0.12f, face, ink, floor)
    }

    /**
     * Whether a preference layout puts its icon frame at the row's start. A row can end with
     * its icon instead, as the volume sliders do. Measured once per layout, left to right, on
     * an unbound copy.
     */
    @JvmStatic
    fun iconLeads(context: Context, layout: Int): Boolean {
        val known = iconSides.indexOfKey(layout)
        if (known >= 0) return iconSides.valueAt(known)
        return measureIconSide(context, layout).also { iconSides.put(layout, it) }
    }

    private fun measureIconSide(context: Context, layout: Int): Boolean {
        val width = 1000
        return try {
            val sample = LayoutInflater.from(context).inflate(layout, null, false)
            val frame = sample.findViewById<View>(androidx.preference.R.id.icon_frame)
                ?: sample.findViewById(android.R.id.icon_frame) ?: return true
            frame.visibility = View.VISIBLE
            sample.layoutDirection = View.LAYOUT_DIRECTION_LTR
            sample.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            sample.layout(0, 0, width, sample.measuredHeight)
            var center = frame.width / 2f
            var view: View? = frame
            while (view != null && view !== sample) {
                center += view.left
                view = view.parent as? View
            }
            center < width / 2f
        } catch (e: RuntimeException) {
            // A layout that can't stand alone is taken to lead with its icon, as every row was.
            true
        }
    }

    /**
     * The group's lane [trails] when its icons end their rows, as the volume sliders' do: it
     * runs down the row's end, where those icons are, as a start lane does in a mirrored
     * locale. [iconLeads] says which side the row's own icon frame is on; a frame on the
     * other side from the lane keeps its place. A [hosted] row, a [ChannelLaneHost], draws
     * its own lane and content inset.
     */
    fun bind(holder: PreferenceViewHolder, position: Int, icons: Boolean, trails: Boolean,
             hasIcon: Boolean, selected: Boolean, iconLeads: Boolean, hosted: Boolean) {
        if (position == 0) return
        // Ordinary LinearLayout rows, such as the sliders, belong to the group as well: left
        // out, they keep a card without the group's lane or band and its content inset.
        bindRow(holder, position, icons, trails, hasIcon, selected, false, iconLeads, hosted)
    }

    /** Homepage glyphs are unplated by their owner before using the same group geometry. */
    @JvmStatic
    fun bindHomepage(holder: PreferenceViewHolder, position: Int, icons: Boolean,
                     hasIcon: Boolean, selected: Boolean) =
        bindHomepage(holder, position, icons, hasIcon, selected, 0)

    /**
     * As [bindHomepage], with the glyph in a well of its owner's: [well] is its size in pixels,
     * or 0 for none. The well takes the glyph's place in the lane, and the glyph keeps its size
     * inside it.
     */
    @JvmStatic
    fun bindHomepage(holder: PreferenceViewHolder, position: Int, icons: Boolean,
                     hasIcon: Boolean, selected: Boolean, well: Int) {
        if (position == 0) return
        bindRow(holder, position, icons, false, hasIcon, selected, true, true, false, well)
    }

    private fun bindRow(holder: PreferenceViewHolder, position: Int, icons: Boolean,
                        trails: Boolean, hasIcon: Boolean, selected: Boolean, homepage: Boolean,
                        iconLeads: Boolean, hosted: Boolean, well: Int = 0) {
        val row = holder.itemView
        val context = row.context
        val res = row.resources
        val filament = res.getBoolean(R.bool.settingslib_filament_groups)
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
        // What the lane holds: the glyph, or the well around it. A well starts where the glyph
        // would, clear of a variation's leading line, and the content keeps its place.
        val box = maxOf(glyph, well)
        val inLane = iconLeads != trails
        val slot = (lane - glyph) / 2
        val after = maxOf(0, lane - slot - box)
        // A trailing frame beside a start lane stays the layout's own. A start frame beside a
        // trailing lane holds no icon, or the group's lane would lead.
        val frame = if (!iconLeads && !trails) null
            else holder.findViewById(androidx.preference.R.id.icon_frame)
                ?: holder.findViewById(android.R.id.icon_frame)
        val icon = if (!inLane) null else holder.findViewById(android.R.id.icon) as? ImageView
        val original = Original(row, listOfNotNull(frame, icon).distinct().map { SavedView(it) })
        row.setTag(R.id.settingslib_channel_original, original)
        if (frame != null) {
            frame.visibility = if (icons && inLane) View.VISIBLE else View.GONE
            frame.minimumWidth = box
            frame.minimumHeight = box
            frame.setPadding(0, 0, 0, 0)
            frame.layoutParams = frame.layoutParams.apply {
                width = box
                if (this is ViewGroup.MarginLayoutParams) {
                    if (trails) marginStart = after + gap else marginEnd = after + gap
                }
            }
        }
        // A control that leads its row, as a selector's radio does, would take the lane from
        // the icon: the icon moves to the row's start and the control follows it.
        val parent = frame?.parent as? ViewGroup
        if (icons && iconLeads && parent != null && parent === row) {
            val index = parent.indexOfChild(frame)
            if ((0 until index).any { parent.getChildAt(it).visibility == View.VISIBLE }) {
                original.moved = frame
                original.movedIndex = index
                parent.removeViewAt(index)
                parent.addView(frame, 0)
            }
        }
        if (icons && icon != null) {
            icon.visibility = if (hasIcon) View.VISIBLE else View.INVISIBLE
            icon.layoutParams = icon.layoutParams.apply { width = box; height = box }
            if (box > glyph) {
                val inset = (box - glyph) / 2
                icon.setPaddingRelative(inset, inset, inset, inset)
            }
            // Tint a copy of a vector glyph. Pushing the tint through the ImageView
            // sticks, and clearing it calls setTintList(null). A signal icon is a
            // layer whose bars reject that and lose their own tint. A trailing icon is
            // swapped in place by its row, as a slider mutes, so it keeps its own tint.
            val source = icon.drawable
            if (!homepage && !trails && source is android.graphics.drawable.VectorDrawable) {
                val normal = context.getColorStateList(R.color.settingslib_preference_icon_tint)
                val copy = source.constantState?.newDrawable(res, context.theme)?.mutate()
                    ?: source.mutate()
                copy.setTintList(ColorStateList.valueOf(normal.getColorForState(
                    if (row.isEnabled) intArrayOf(android.R.attr.state_enabled) else intArrayOf(),
                    normal.defaultColor)))
                icon.setImageDrawable(copy)
            }
        }
        val laneInset = when {
            hosted -> if (trails) lane else 0
            icons && frame != null && inLane -> slot
            else -> lane + gap
        }
        val openInset = if (hosted) 0 else gap
        row.backgroundTintList = null
        row.clipToOutline = false
        val panel = context.getColor(R.color.settingslib_channel_panel)
        val control = context.getColor(R.color.settingslib_channel_control)
        val laneColor = laneColor(context, panel)
        val face = if (selected) context.getColor(R.color.settingslib_channel_active) else panel
        val radius = res.getDimension(R.dimen.settingslib_channel_group_radius)
        val line = context.getColor(R.color.settingslib_channel_line)
        val stroke = res.displayMetrics.density
        // A variation's card replaces the face, the lane and the filament; Filament's
        // variations draw their own divider too.
        val variation = VariationSurfaces.variation(res)
        val surfaces = VariationSurfaces.drawable(context, "card")
            ?.takeIf { VariationSurfaces.has(variation) }
            ?.let { card ->
                Surfaces(card,
                    if (VariationSurfaces.drawsDivider(variation))
                        VariationSurfaces.drawable(context, "divider") else null,
                    VariationSurfaces.dividerHeight(variation, res))
            }
        // Resolve the actual glyph center at draw time: summaries can change row height,
        // and some native layouts top-align the icon instead of centering it.
        val iconRef = java.lang.ref.WeakReference(icon)
        val rowRef = java.lang.ref.WeakReference(row)
        val glyphCenter: () -> Float? = {
            val target = iconRef.get()
            val root = rowRef.get()
            if (target == null || root == null || target.height == 0) null else {
                var y = target.height / 2f
                var view: View? = target
                while (view != null && view !== root) {
                    y += view.top - view.scrollY
                    view = view.parent as? View
                }
                if (view === root) y else null
            }
        }
        fun segment(mask: Boolean) = Segment(position, outerStart.toFloat(),
            outerEnd.toFloat(), lane.toFloat(), gap.toFloat(), radius, face, laneColor,
            line, control, stroke, mask, filament, icons, trails, hasIcon, glyph.toFloat(),
            glyphCenter, surfaces)
        // Clearing the tint leaves mHasTintList set, so setBackground mutates this ripple.
        // The segment has to clone; a child with no constant state is reused while it
        // already belongs to the ripple, and that shared owner is the homepage flicker.
        row.background = RippleDrawable(context.getColorStateList(R.color.settingslib_channel_ripple),
            segment(false), segment(true))
        row.setPaddingRelative(outerStart + if (trails) openInset else laneInset, 0,
            outerEnd + if (trails) laneInset else openInset, 0)
    }

    /** The variation's card, and its divider where it draws one. */
    private class Surfaces(val card: Drawable, val divider: Drawable?, val dividerHeight: Float)

    private class Segment(
        val position: Int, val start: Float, val end: Float,
        val lane: Float, val gap: Float, val radius: Float, val face: Int, val laneColor: Int,
        val line: Int, val control: Int, val stroke: Float, val mask: Boolean,
        val filament: Boolean, val icons: Boolean, val trails: Boolean, val hasIcon: Boolean,
        val glyph: Float, val glyphCenter: () -> Float?, val surfaces: Surfaces?,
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
        override fun onLayoutDirectionChanged(layoutDirection: Int) = true
        override fun draw(canvas: Canvas) {
            // The row resolves its direction once attached, after it was bound; its background
            // gets the resolved direction then.
            val rtl = layoutDirection == View.LAYOUT_DIRECTION_RTL
            val laneRight = rtl != trails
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
            if (!mask && surfaces != null) {
                drawSurfaces(canvas, surfaces, rtl, laneRight, last)
                return
            }
            paint.style = Paint.Style.FILL
            paint.color = if (mask) Color.WHITE else face
            paint.alpha = drawAlpha
            canvas.drawPath(path, paint)
            if (mask) return
            val save = canvas.save()
            if (!filament) canvas.clipPath(path)
            paint.color = if (filament) line else laneColor
            paint.alpha = drawAlpha
            if (filament) {
                val x = if (laneRight) rect.right - lane / 2 else rect.left + lane / 2
                val y = glyphCenter()?.coerceIn(rect.top, rect.bottom) ?: rect.centerY()
                val top = if (first && icons) y else rect.top
                val bottom = if (last && icons) y else rect.bottom
                paint.strokeWidth = stroke
                if (hasIcon) {
                    val halfSlot = glyph / 2 + 4 * stroke
                    if (y - halfSlot > top) canvas.drawLine(x, top, x, y - halfSlot, paint)
                    if (bottom > y + halfSlot) canvas.drawLine(x, y + halfSlot, x, bottom, paint)
                } else canvas.drawLine(x, top, x, bottom, paint)
            } else {
                canvas.drawRect(if (laneRight) rect.right - lane else rect.left, rect.top,
                    if (laneRight) rect.right else rect.left + lane, rect.bottom, paint)
            }
            if (!last) {
                paint.color = line
                canvas.drawRect(rect.left + if (laneRight) gap else lane + gap,
                    rect.bottom - stroke, rect.right - if (laneRight) lane + gap else gap,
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
        private fun drawSurfaces(canvas: Canvas, s: Surfaces, rtl: Boolean, laneRight: Boolean,
                                 last: Boolean) {
            val direction = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            s.card.setBounds(rect.left.toInt(), rect.top.toInt(), rect.right.toInt(),
                rect.bottom.toInt())
            s.card.setLayoutDirection(direction)
            s.card.setState(intArrayOf(android.R.attr.state_enabled,
                VariationSurfaces.place(position)))
            s.card.alpha = drawAlpha
            s.card.draw(canvas)
            if (!last) {
                val left = rect.left + if (laneRight) gap else lane + gap
                val right = rect.right - if (laneRight) lane + gap else gap
                val divider = s.divider
                if (divider != null) {
                    divider.setBounds(left.toInt(), (rect.bottom - s.dividerHeight).toInt(),
                        right.toInt(), rect.bottom.toInt())
                    divider.setLayoutDirection(direction)
                    divider.setState(intArrayOf(android.R.attr.state_enabled))
                    divider.draw(canvas)
                } else {
                    paint.style = Paint.Style.FILL
                    paint.color = line
                    paint.alpha = drawAlpha
                    canvas.drawRect(left, rect.bottom - stroke, right, rect.bottom, paint)
                }
            }
            if (state.contains(android.R.attr.state_focused) ||
                    state.contains(android.R.attr.state_activated)) {
                paint.color = control
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2 * stroke
                canvas.drawPath(path, paint)
            }
        }

        override fun setAlpha(alpha: Int) { drawAlpha = alpha; invalidateSelf() }
        override fun setColorFilter(filter: ColorFilter?) { paint.colorFilter = filter; invalidateSelf() }
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** Snapshot so a ripple mutate clones the face instead of aliasing the live one. */
    private class SegmentState(segment: Segment) : Drawable.ConstantState() {
        private val position = segment.position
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
        private val filament = segment.filament
        private val icons = segment.icons
        private val trails = segment.trails
        private val hasIcon = segment.hasIcon
        private val glyph = segment.glyph
        private val glyphCenter = segment.glyphCenter
        private val surfaces = segment.surfaces
        private val alpha = segment.drawAlpha

        override fun newDrawable(): Drawable = newDrawable(null)

        override fun newDrawable(res: Resources?): Drawable =
            Segment(position, start, end, lane, gap, radius, face, laneColor,
                line, control, stroke, mask, filament, icons, trails, hasIcon, glyph,
                glyphCenter, surfaces).also { it.drawAlpha = alpha }

        override fun getChangingConfigurations() = 0
    }
}
