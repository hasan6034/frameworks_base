/*
 * Copyright (C) 2024 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.settingslib.widget

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.CallSuper
import androidx.annotation.DrawableRes
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceScreen
import androidx.recyclerview.widget.RecyclerView
import com.android.settingslib.widget.theme.R
import kotlin.math.roundToInt

/** Base class for Settings to use PreferenceFragmentCompat */
abstract class SettingsBasePreferenceFragment : PreferenceFragmentCompat() {

    val footerDataMap = mutableMapOf<String, FooterData>()
    protected open val isPreferenceSpacingEnabled = true

    @CallSuper
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val root = super.onCreateView(inflater, container, savedInstanceState)
        if (showsWindowPage()) root.setBackgroundColor(Color.TRANSPARENT)
        return root
    }

    override fun onCreateRecyclerView(
        inflater: LayoutInflater, parent: ViewGroup, savedInstanceState: Bundle?
    ): RecyclerView {
        val list = super.onCreateRecyclerView(inflater, parent, savedInstanceState)
        if (showsWindowPage()) list.setBackgroundColor(Color.TRANSPARENT)
        return list
    }

    /** Atmos and Dashboard glass paint the window. The list has to stay clear of that page. */
    private fun showsWindowPage(): Boolean =
        resources.getBoolean(R.bool.alpha_style_atmos) ||
            resources.getBoolean(R.bool.settingslib_dashboard_glass)

    @CallSuper
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (SettingsThemeHelper.isExpressiveTheme(requireContext())) {
            // This null check is to fix b/412578060 on our side;
            // If this will be resolved in the future in PreferenceFragmentCompat this can be removed
            if (listView != null) {
                // Don't allow any divider in between the preferences in expressive design.
                setDivider(null)
            }
            if (isPreferenceSpacingEnabled) {
                listView?.addItemDecoration(MarginItemDecoration())
            }
        }

        preferenceScreen?.let { screen ->
            recursiveInitializePreferences(screen)
        }
    }

    override fun setPreferenceScreen(preferenceScreen: PreferenceScreen?) {
        super.setPreferenceScreen(preferenceScreen)
        if (preferenceScreen != null && view != null) {
            recursiveInitializePreferences(preferenceScreen)
        }
    }

    /**
     * Recursive helper to find preferences even inside Categories or nested Groups.
     */
    private fun recursiveInitializePreferences(group: PreferenceGroup) {
        val count = group.preferenceCount
        for (i in 0 until count) {
            val preference = group.getPreference(i)

            if (preference is CustomAnimated) {
                listView?.itemAnimator = null
            }

            // 1. Initialize our custom preference
            if (preference is FragmentAttachablePreference) {
                preference.onFragmentViewCreated(viewLifecycleOwner)
            }

            // 2. If it's a group (like PreferenceCategory), dive deeper
            if (preference is PreferenceGroup) {
                recursiveInitializePreferences(preference)
            }
        }
    }

    override fun onCreateAdapter(preferenceScreen: PreferenceScreen): RecyclerView.Adapter<*> {
        if (SettingsThemeHelper.isExpressiveTheme(requireContext())) {
            return SettingsPreferenceGroupAdapter(preferenceScreen, footerDataMap)
        }
        return super.onCreateAdapter(preferenceScreen)
    }

    /**
     * Attaches a clickable footer to a preference and handles the UI refresh.
     *
     * The footer text will appear below the preference content and will be clickable.
     *
     * @param preferenceKey The key of the [Preference] to attach the footer to.
     * @param text The text to display in the footer.
     * @param listener The [View.OnClickListener] to be invoked when the footer is clicked.
     */
     fun attachFooter(
        preferenceKey: String,
        text: CharSequence,
        listener: View.OnClickListener?,
    ) {
        val data = FooterData(text = FooterData.TextContent(text, listener))
        attachFooter(preferenceKey, data)
    }

    /**
     * Attaches an image-only footer to a preference, using a drawable resource ID.
     *
     * The image will appear below the preference content. The `ImageView`'s width will match the
     * preference width (respecting its parent's padding), and its height will adjust to maintain
     * the drawable's aspect ratio. For best results and a consistent user experience, provide a
     * pre-scaled [DrawableRes] with a reasonable aspect ratio (e.g., 4:1 or similar wide formats).
     * Avoid using very tall images, which may lead to unexpectedly large preference items.
     *
     * @param preferenceKey The key of the [Preference] to attach the footer to.
     * @param imageRes The drawable resource ID for the image.
     * @param description Optional content description for the image (important for accessibility).
     */
    @JvmOverloads
    fun attachFooter(
        preferenceKey: String,
        @DrawableRes imageRes: Int,
        description: String? = null,
    ) {
        val imageContent = FooterData.ImageContent(imageRes = imageRes, description = description)
        val data = FooterData(image = imageContent)
        attachFooter(preferenceKey, data)
    }

    /**
     * Attaches an image-only footer to a preference, using a [Drawable] object.
     *
     * The image will appear below the preference content. The `ImageView`'s width will match the
     * preference width (respecting its parent's padding), and its height will adjust to maintain
     * the drawable's aspect ratio. For best results and a consistent user experience, provide a
     * pre-scaled [Drawable] with a reasonable aspect ratio (e.g., 4:1 or similar wide formats).
     * Avoid using very tall images, which may lead to unexpectedly large preference items.
     *
     * @param preferenceKey The key of the [Preference] to attach the footer to.
     * @param drawable The [Drawable] to be displayed.
     * @param description Optional content description for the image (important for accessibility).
     */
    @JvmOverloads
    fun attachFooter(
        preferenceKey: String,
        drawable: Drawable,
        description: String? = null,
    ) {
        val imageContent = FooterData.ImageContent(imageDrawable = drawable, description = description)
        val data = FooterData(image = imageContent)
        attachFooter(preferenceKey, data)
    }

    /**
     * Attaches a footer with both an image (from a drawable resource ID) and clickable text to a preference.
     *
     * The image will appear above the text, and both will be below the preference content. The
     * `ImageView`'s width will match the preference width (respecting its parent's padding), and
     * its height will adjust to maintain the drawable's aspect ratio. For best results and a
     * consistent user experience, provide a pre-scaled [DrawableRes] with a reasonable aspect
     * ratio (e.g., 4:1 or similar wide formats). Avoid using very tall images, which may lead to
     * unexpectedly large preference items.
     *
     * @param preferenceKey The key of the [Preference] to attach the footer to.
     * @param imageRes The drawable resource ID for the image.
     * @param text The text to display in the footer.
     * @param listener The [View.OnClickListener] for the text.
     */
    @JvmOverloads
    fun attachFooter(
        preferenceKey: String,
        @DrawableRes imageRes: Int,
        description: String? = null,
        text: CharSequence,
        listener: View.OnClickListener?,
    ) {
        val imageContent = FooterData.ImageContent(imageRes = imageRes, description = description)
        val textContent = FooterData.TextContent(text, listener)
        val data = FooterData(image = imageContent, text = textContent)
        attachFooter(preferenceKey, data)
    }

    /**
     * Attaches a footer with both an image (from a [Drawable] object) and clickable text to a preference.
     *
     * The image will appear above the text, and both will be below the preference content. The
     * `ImageView`'s width will match the preference width (respecting its parent's padding), and
     * its height will adjust to maintain the drawable's aspect ratio. For best results and a
     * consistent user experience, provide a pre-scaled [Drawable] with a reasonable aspect
     * ratio (e.g., 4:1 or similar wide formats). Avoid using very tall images, which may lead to
     * unexpectedly large preference items.
     *
     * @param preferenceKey The key of the [Preference] to attach the footer to.
     * @param drawable The [Drawable] to be displayed.
     * @param text The text to display in the footer.
     * @param listener The [View.OnClickListener] for the text.
     */
    @JvmOverloads
    fun attachFooter(
        preferenceKey: String,
        drawable: Drawable,
        description: String? = null,
        text: CharSequence,
        listener: View.OnClickListener?,
    ) {
        val imageContent = FooterData.ImageContent(imageDrawable = drawable, description = description)
        val textContent = FooterData.TextContent(text, listener)
        val data = FooterData(image = imageContent, text = textContent)
        attachFooter(preferenceKey, data)
    }

    private fun attachFooter(preferenceKey: String, data: FooterData) {
        footerDataMap[preferenceKey] = data
        val adapter = listView?.adapter as? SettingsPreferenceGroupAdapter
        if (adapter != null) {
            val preference = findPreference<Preference>(preferenceKey)
            if (preference != null) {
                adapter.notifyPreferenceChanged(preference)
            }
        }
    }


    /**
     * Attaches a clickable footer to a preference.
     *
     * @param preference The object [Preference] to attach the footer to.
     * @param text The text to display in the footer.
     * @param listener The [View.OnClickListener] to be invoked when the footer is clicked.
     */
    fun attachFooter(preference: Preference, text: CharSequence, listener: View.OnClickListener) {
        if (findPreference<Preference>(preference.key) == null) {
            return
        }
        attachFooter(preference.key, text, listener)
    }

    /** Handles the display of custom dialogs for preferences. */
    override fun onDisplayPreferenceDialog(preference: Preference) {
        // Check if the preference implements the generic interface
        if (preference is FragmentAttachablePreference) {
            // Now ListDialogSwitcherPreference will execute its dialog-showing logic
            preference.displayCustomDialog(this, preference.key)
        } else {
            super.onDisplayPreferenceDialog(preference)
        }
    }

    internal class MarginItemDecoration() : RecyclerView.ItemDecoration() {
        override fun getItemOffsets(
            outRect: Rect,
            view: View,
            parent: RecyclerView,
            state: RecyclerView.State,
        ) {
            val viewHolder = parent.getChildViewHolder(view)
            val position = viewHolder.bindingAdapterPosition

            val dimensionResId =
                (parent.adapter as? SettingsPreferenceGroupAdapter)?.let { adapter ->
                    if (adapter.getItem(position) is ChainedMixin) {
                        R.dimen.settingslib_expressive_space_none
                    } else if (adapter.joinsNextRow(position)) {
                        // A style can join a group's rows into one card (alpha_style.xml).
                        R.dimen.settingslib_preference_group_row_gap
                    } else {
                        R.dimen.settingslib_expressive_space_extrasmall1
                    }
                }
                    ?: if ((parent.adapter as? GroupRowSpacing)?.joinsNextRow(position) == true) {
                        // The homepage adapter is not a SettingsPreferenceGroupAdapter. A row
                        // that continues its group still uses the style's gap, which is 0 where
                        // the group's background is one piece.
                        R.dimen.settingslib_preference_group_row_gap
                    } else {
                        R.dimen.settingslib_expressive_space_extrasmall1
                    }

            with(outRect) {
                bottom = view.resources.getDimensionPixelSize(dimensionResId)
            }
            // A header includes its own split. Do not insert AOSP's extra row gap here.
            if ((parent.adapter as? SettingsPreferenceGroupAdapter)?.joinsCategory(position) == true) {
                outRect.bottom = 0
            }
            // A style can stand a group on a ledge and rule off each category (alpha_style.xml).
            val adapter = parent.adapter as? SettingsPreferenceGroupAdapter ?: return
            val res = view.resources
            if (adapter.endsGroup(position)) {
                outRect.bottom +=
                    res.getDimensionPixelSize(R.dimen.settingslib_preference_group_ledge)
            }
            if (res.getDimension(R.dimen.settingslib_preference_category_rule) > 0f &&
                    hasTitledCategory(adapter, position)) {
                outRect.top =
                    res.getDimensionPixelSize(R.dimen.settingslib_preference_category_rule_space)
            }
        }

        private val ledgePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rulePaint = Paint()
        private val cardPath = Path()
        private val ledgePath = Path()
        private val bottomCorners = FloatArray(8)

        /** A style can draw a ledge below each group and a rule above each category title. */
        override fun onDraw(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
            val adapter = parent.adapter as? SettingsPreferenceGroupAdapter ?: return
            val res = parent.resources
            val ledge = res.getDimension(R.dimen.settingslib_preference_group_ledge)
            val rule = res.getDimension(R.dimen.settingslib_preference_category_rule)
            if (ledge <= 0f && rule <= 0f) return
            val ledgeColor =
                parent.context.getColor(R.color.settingslib_preference_group_ledge_color)
            rulePaint.color =
                parent.context.getColor(R.color.settingslib_preference_row_divider_color)
            if (ledge > 0f) {
                val radius = res.getDimension(R.dimen.settingslib_preference_corner_radius)
                bottomCorners.fill(radius, 4)
            }
            val rtl = parent.layoutDirection == View.LAYOUT_DIRECTION_RTL
            for (i in 0 until parent.childCount) {
                val child = parent.getChildAt(i)
                val position = parent.getChildAdapterPosition(child)
                val drawsLedge = ledge > 0f && adapter.endsGroup(position)
                val drawsRule = rule > 0f && hasTitledCategory(adapter, position)
                if (!drawsLedge && !drawsRule) continue
                // Cards and category titles are inset by the list item paddings.
                val paddingStart =
                    themeDimension(child, android.R.attr.listPreferredItemPaddingStart)
                val paddingEnd = themeDimension(child, android.R.attr.listPreferredItemPaddingEnd)
                val left = child.left + if (rtl) paddingEnd else paddingStart
                val right = child.right - if (rtl) paddingStart else paddingEnd
                if (drawsLedge) {
                    // The card's bottom edge moved down by the ledge, shown only below the card.
                    val bottom = child.bottom + child.translationY
                    val top = bottom - bottomCorners[4] - ledge
                    cardPath.rewind()
                    cardPath.addRoundRect(
                        left, top, right, bottom, bottomCorners, Path.Direction.CW)
                    ledgePath.rewind()
                    ledgePath.addRoundRect(
                        left, top + ledge, right, bottom + ledge, bottomCorners, Path.Direction.CW)
                    ledgePaint.color = ledgeColor
                    ledgePaint.alpha = (Color.alpha(ledgeColor) * child.alpha).roundToInt()
                    canvas.save()
                    canvas.clipOutPath(cardPath)
                    canvas.drawPath(ledgePath, ledgePaint)
                    canvas.restore()
                }
                if (drawsRule) {
                    val top = child.top + child.translationY
                    canvas.drawRect(left, top, right, top + rule, rulePaint)
                }
            }
        }

        private fun hasTitledCategory(adapter: SettingsPreferenceGroupAdapter, position: Int) =
            position >= 0 &&
                (adapter.getItem(position) as? PreferenceCategory)?.title.isNullOrEmpty() == false

        private val dividerPaint = Paint()
        private var variationDivider: android.graphics.drawable.Drawable? = null
        private var variationDividerFor = -1

        /**
         * A style can draw an inset divider between two rows of one group (alpha_style.xml).
         * The homepage adapter is not a [SettingsPreferenceGroupAdapter]. It reports the same
         * join through [GroupRowSpacing]. A height of 0 still draws nothing.
         */
        override fun onDrawOver(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
            val grouped = parent.adapter as? SettingsPreferenceGroupAdapter
            val homepage = if (grouped == null) parent.adapter as? GroupRowSpacing else null
            if (grouped == null && homepage == null) return
            val res = parent.resources
            // Dashboard's variations draw their own divider, the group's full width. Channel's
            // and Filament's rows draw theirs (ChannelPreferenceRows).
            val variation = VariationSurfaces.variation(res)
            val surface = if (VariationSurfaces.dividerFullWidth(variation)) {
                if (variationDividerFor != variation) {
                    variationDivider = VariationSurfaces.drawable(parent.context, "divider")
                    variationDividerFor = variation
                }
                variationDivider
            } else null
            val height = if (surface != null) VariationSurfaces.dividerHeight(variation, res)
                else res.getDimension(R.dimen.settingslib_preference_row_divider_height)
            if (height <= 0f) return
            // The homepage glass board sets an ink hairline while blur is on. A missing tag,
            // and every other list, keeps the style's divider color.
            val line = parent.getTag(R.id.settingslib_row_divider_override) as? Int
                ?: parent.context.getColor(R.color.settingslib_preference_row_divider_color)
            dividerPaint.color = line
            // The color stays opaque. Terrace's category outline reads it. The stroke
            // takes the style's opacity.
            dividerPaint.alpha = (Color.alpha(line) *
                res.getFloat(R.dimen.settingslib_preference_row_divider_alpha)).roundToInt()
            val insetIcon = res.getDimension(R.dimen.settingslib_preference_divider_inset_icon)
            val inset = res.getDimension(R.dimen.settingslib_preference_divider_inset)
            val rtl = parent.layoutDirection == View.LAYOUT_DIRECTION_RTL
            for (i in 0 until parent.childCount) {
                val child = parent.getChildAt(i)
                val position = parent.getChildAdapterPosition(child)
                val continues = when {
                    grouped != null -> grouped.joinsNextRow(position - 1)
                    else -> homepage?.joinsNextRow(position - 1) == true
                }
                if (position <= 0 || !continues) continue
                // The row's background insets its card by the list item paddings.
                val paddingStart =
                    themeDimension(child, android.R.attr.listPreferredItemPaddingStart)
                val paddingEnd = themeDimension(child, android.R.attr.listPreferredItemPaddingEnd)
                // Typed nullable: inferred as View, Kotlin asserts the fallback, and some rows
                // have neither icon frame.
                val iconFrame: View? = child.findViewById(androidx.preference.R.id.icon_frame)
                    ?: child.findViewById(android.R.id.icon_frame)
                var startInset = inset
                var endInset = inset
                if (iconFrame != null && iconFrame.visibility != View.GONE) {
                    if (iconFrame.width > 0 && child.width > 0) {
                        val iconStart = offsetOn(child, iconFrame).toFloat()
                        val iconEnd = iconStart + iconFrame.width
                        val iconMid = iconStart + iconFrame.width / 2f
                        val onStart = if (rtl) iconMid > child.width / 2f
                            else iconMid < child.width / 2f
                        // Subpages keep the fixed icon inset. The homepage icon column is
                        // wider, so its line starts at the column when that runs past 56dp.
                        // A style whose line spans the row (an inset of 0) spans it there too.
                        var clear = insetIcon
                        if (homepage != null && insetIcon > 0f) {
                            val pastIcon = if (onStart) {
                                if (rtl) child.width - paddingStart - iconStart
                                else iconEnd - paddingStart
                            } else {
                                if (rtl) iconEnd - paddingEnd
                                else child.width - paddingEnd - iconStart
                            }
                            clear = maxOf(insetIcon, pastIcon)
                        }
                        if (onStart) startInset = clear else endInset = clear
                    } else {
                        startInset = insetIcon
                    }
                }
                if (surface != null) {
                    startInset = 0f
                    endInset = 0f
                }
                val left = child.left +
                    if (rtl) paddingEnd + endInset else paddingStart + startInset
                val right = child.right -
                    if (rtl) paddingStart + startInset else paddingEnd + endInset
                val top = child.top + child.translationY
                if (surface != null) {
                    surface.setBounds(left.toInt(), top.toInt(), right.toInt(),
                        (top + height).toInt())
                    surface.setState(intArrayOf(android.R.attr.state_enabled))
                    surface.draw(canvas)
                } else {
                    canvas.drawRect(left, top, right, top + height, dividerPaint)
                }
            }
        }

        /** Position of [view] along [ancestor]'s width, after nested parents. */
        private fun offsetOn(ancestor: View, view: View): Int {
            var x = 0
            var current = view
            while (current !== ancestor) {
                x += current.left
                val parent = current.parent as? View ?: return x
                current = parent
            }
            return x
        }

        private fun themeDimension(view: View, attr: Int): Float {
            val value = TypedValue()
            if (!view.context.theme.resolveAttribute(attr, value, true)) return 0f
            return value.getDimension(view.resources.displayMetrics)
        }
    }
}
