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

import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.VectorDrawable
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.widget.ImageView
import android.widget.RadioButton
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceGroupAdapter
import androidx.preference.PreferenceViewHolder
import androidx.preference.TwoStatePreference
import androidx.recyclerview.widget.RecyclerView
import com.android.settingslib.widget.theme.R

/**
 * This is an extension over [PreferenceGroupAdapter] that allows creating visual sections for
 * preferences. It sets the following drawable states on item views when they are a
 * [DrawableStateLayout]:
 * - [android.R.attr.state_single] if the item is the only one in a section
 * - [android.R.attr.state_first] if the item is the first one in a section
 * - [android.R.attr.state_middle] if the item is neither the first one or the last one in a section
 * - [android.R.attr.state_last] if the item is the last one in a section
 *
 * Note that [androidx.preference.PreferenceManager.PreferenceComparisonCallback] isn't supported
 * (yet).
 */
@SuppressLint("RestrictedApi")
open class SettingsPreferenceGroupAdapter @JvmOverloads constructor(
    preferenceGroup: PreferenceGroup,
    private val footerDataMap: Map<String, FooterData> = emptyMap(),
) : PreferenceGroupAdapter(preferenceGroup) {

    private data class RowBackground(
        val drawable: Drawable?, val tint: ColorStateList?, val activated: Boolean,
    )

    private data class RadioTint(val tint: ColorStateList?)

    private val mPreferenceGroup = preferenceGroup
    private var mItemPositionStates = intArrayOf()
    private var mChannelIconLanes = booleanArrayOf()
    private var mChannelTrailingLanes = booleanArrayOf()
    private var mNormalPaddingStart = 0
    private var mGroupPaddingStart = 0
    private var mNormalPaddingEnd = 0
    private var mGroupPaddingEnd = 0
    @DrawableRes private var mLegacyBackgroundRes: Int

    private val mHandler = Handler(Looper.getMainLooper())

    private val syncRunnable = Runnable { updatePreferencesList() }

    init {
        val context = preferenceGroup.context
        mNormalPaddingStart =
            context.resources.getDimensionPixelSize(R.dimen.settingslib_expressive_space_small1)
        mGroupPaddingStart = mNormalPaddingStart * 2
        mNormalPaddingEnd =
            context.resources.getDimensionPixelSize(R.dimen.settingslib_expressive_space_small1)
        mGroupPaddingEnd = mNormalPaddingEnd * 2
        val outValue = TypedValue()
        context.theme.resolveAttribute(
            android.R.attr.selectableItemBackground,
            outValue,
            true, /* resolveRefs */
        )
        mLegacyBackgroundRes = outValue.resourceId
        updatePreferencesList()
    }

    override fun onPreferenceHierarchyChange(preference: Preference) {
        super.onPreferenceHierarchyChange(preference)

        if (SettingsThemeHelper.isExpressiveTheme(preference.context)) {
            // Post after super class has posted their sync runnable to update preferences.
            mHandler.removeCallbacks(syncRunnable)
            mHandler.post(syncRunnable)
        }
    }

    /**
     * Public API to refresh a specific preference.
     * This fixes the timing issue where data is added after the view is created.
     */
    fun notifyPreferenceChanged(preference: Preference) {
        val index = getPreferenceAdapterPosition(preference)

        if (index != RecyclerView.NO_POSITION) {
            notifyItemChanged(index)
        }
    }

    @SuppressLint("RestrictedApi")
    override fun onBindViewHolder(holder: PreferenceViewHolder, position: Int) {
        (holder.itemView.getTag(R.id.settingslib_category_original_background) as? RowBackground)?.let {
            holder.itemView.background = it.drawable
            holder.itemView.backgroundTintList = it.tint
            holder.itemView.isActivated = it.activated
            holder.itemView.setTag(R.id.settingslib_category_original_background, null)
        }
        (holder.findViewById(android.R.id.checkbox) as? RadioButton)?.let { radio ->
            (radio.getTag(R.id.settingslib_radio_original_tint) as? RadioTint)?.let {
                radio.buttonTintList = it.tint
                radio.isActivated = false
                radio.setTag(R.id.settingslib_radio_original_tint, null)
            }
        }
        ChannelPreferenceRows.restore(holder)
        // A row that lays itself out takes its group's lane before its content is bound. Its
        // icon leads, so beside a trailing lane it has none.
        val trails = mChannelTrailingLanes.getOrElse(position) { false }
        (getItem(position) as? ChannelLaneHost)?.setChannelLane(
            if (channelGroups() && (mItemPositionStates.getOrNull(position) ?: 0) != 0)
                mChannelIconLanes.getOrElse(position) { false } && !trails else null)
        super.onBindViewHolder(holder, position)

        if (SettingsThemeHelper.isExpressiveTheme(holder.itemView.context)) {
            updateBackground(holder, position)
            applyStyleColors(holder, position)
            if (channelGroups() && mItemPositionStates.getOrNull(position) != 0) {
                val preference = getItem(position)
                ChannelPreferenceRows.bind(holder, mItemPositionStates.getOrElse(position) { 0 },
                    mChannelIconLanes.getOrElse(position) { false }, trails,
                    if (trails) trailingIcon(preference) else leadingIcon(preference),
                    activatesRow(holder, position), iconLeads(preference),
                    preference is ChannelLaneHost)
            }
            (holder.itemView as? PreferenceCategoryHeader)?.bind(joinsCategory(position))
        }
        val preference = getItem(position)
        val footerData = preference?.key?.let { footerDataMap[it] }
        bindFooter(holder, footerData)
    }

    private fun channelGroups() = mPreferenceGroup.context.resources.getBoolean(
        R.bool.settingslib_channel_groups)

    private fun iconLeads(preference: Preference?) = preference == null ||
        ChannelPreferenceRows.iconLeads(preference.context, preference.layoutResource)

    private fun leadingIcon(preference: Preference?) =
        preference?.icon != null && iconLeads(preference)

    private fun trailingIcon(preference: Preference?) =
        preference?.icon != null && !iconLeads(preference)

    override fun onPreferenceChange(preference: Preference) {
        super.onPreferenceChange(preference)
        if (channelGroups()) {
            // An icon can change without a hierarchy change. Rebind its entire logical group,
            // including rows outside the viewport; never infer width from attached children.
            mHandler.removeCallbacks(syncRunnable)
            mHandler.post(syncRunnable)
        }
    }

    private fun updatePreferencesList() {
        if (!SettingsThemeHelper.isExpressiveTheme(mPreferenceGroup.context)) {
            return
        }

        val oldItemPositionStates = mItemPositionStates
        mItemPositionStates = buildItemPositionStates()
        if (channelGroups()) {
            val flags = mItemPositionStates.map { state ->
                when (state) {
                    android.R.attr.state_first -> ChannelGroupPolicy.FIRST
                    android.R.attr.state_last -> ChannelGroupPolicy.LAST
                    android.R.attr.state_single -> ChannelGroupPolicy.FIRST or ChannelGroupPolicy.LAST
                    android.R.attr.state_middle -> ChannelGroupPolicy.MIDDLE
                    else -> 0
                }
            }.toIntArray()
            // A group's lane runs on the side its icons are on: the start, or the end when
            // every icon in the group ends its row, as the volume sliders' do.
            val leading = ChannelGroupPolicy.iconLanes(flags,
                BooleanArray(itemCount) { leadingIcon(getItem(it)) })
            val trailing = ChannelGroupPolicy.iconLanes(flags,
                BooleanArray(itemCount) { trailingIcon(getItem(it)) })
            val lanes = BooleanArray(itemCount) { leading[it] || trailing[it] }
            val trails = BooleanArray(itemCount) { !leading[it] && trailing[it] }
            val lanesChanged = !mChannelIconLanes.contentEquals(lanes) ||
                !mChannelTrailingLanes.contentEquals(trails)
            mChannelIconLanes = lanes
            mChannelTrailingLanes = trails
            if (lanesChanged) notifyItemRangeChanged(0, itemCount)
            else notifyOnlyChangedItems(oldItemPositionStates, mItemPositionStates)
        } else if (categoryTabMode() != 0) {
            // Category visibility/parent changes can alter the header join without changing
            // first/single position states. Rebind the small preference list after the sync.
            notifyItemRangeChanged(0, itemCount)
        } else if (!(mItemPositionStates contentEquals oldItemPositionStates)) {
            notifyOnlyChangedItems(oldItemPositionStates, mItemPositionStates)
        }
    }

    /** Notify any registered observers if the new list's items changed. */
    private fun notifyOnlyChangedItems(oldList: IntArray, newList: IntArray) {
        val minLength = minOf(oldList.size, newList.size)

        for (position in 0 until minLength) {
            if (oldList[position] != newList[position]) {
                notifyItemChanged(position)
            }
        }

        // If the remaining items are from the new list, notify about all of them
        val remainingItems = newList.size - minLength

        if (remainingItems > 0) {
            notifyItemRangeChanged(minLength, remainingItems)
        }
    }

    private fun buildItemPositionStates(): IntArray {
        val itemCount = itemCount
        val itemPositionStates = IntArray(itemCount)

        var prevItemIndex = -2
        var previousParent: Preference? = null
        var currentParent: Preference? = null
        var itemSkipped = true
        for (i in 0..<itemCount) {
            val preference = getItem(i)!!
            // If the preference is a group divider, skip this index (resulting in new group)
            if (isGroupDivider(preference)) {
                itemPositionStates[i] = 0
                itemSkipped = true
                continue
            }
            // Ignore if the preference is ChainedMixin
            if (preference is ChainedMixin) {
                itemPositionStates[i] = 0
                continue
            }

            // Start a new group if any of the following are true:
            //     - We're at the first index
            //     - We've skipped an index
            //     - We've hit an expanded Expandable parent
            //     - We've changed parent (except: if parent is null, or we hit an Expandable child)
            previousParent = currentParent
            val parent = preference.parent
            if (parent !is ChainedMixin) {
                currentParent = parent
            }
            val isExpandedParent = preference is Expandable && preference.isExpanded()
            val isExpandedChild = currentParent is Expandable && currentParent.isExpanded()
            val changedParent = previousParent != currentParent && currentParent != null
            if (itemSkipped || isExpandedParent || (changedParent && !isExpandedChild)) {
                closeGroup(itemPositionStates, prevItemIndex)
                itemPositionStates[i] = android.R.attr.state_first
                prevItemIndex = i
            } else {
                // Otherwise, continue current group
                itemPositionStates[i] = android.R.attr.state_middle
                prevItemIndex = i
            }
            itemSkipped = false
        }
        // Close current group
        closeGroup(itemPositionStates, prevItemIndex)
        return itemPositionStates
    }

    private fun closeGroup(itemPositionStates: IntArray, i: Int) {
        if (i >= 0) {
            itemPositionStates[i] =
                when (itemPositionStates[i]) {
                    0 -> 0
                    android.R.attr.state_first -> android.R.attr.state_single
                    else -> android.R.attr.state_last
                }
        }
    }

    private fun categoryTabMode() = mPreferenceGroup.context.resources.getInteger(
        R.integer.settingslib_preference_category_tab)

    /**
     * Only join a normal, titled category to the card-backed group it heads: its own first
     * visible child or, when it shows none, the sibling rows that follow it. AOSP's Apps page
     * heads "Default apps" and the rows after it with an empty "General" category.
     */
    internal fun joinsCategory(position: Int): Boolean {
        if (categoryTabMode() == 0 || position < 0 || position + 1 >= itemCount) return false
        val category = getItem(position) as? PreferenceCategory ?: return false
        if (category.title.isNullOrEmpty() ||
                category.layoutResource != R.layout.settingslib_expressive_preference_category) {
            return false
        }
        val next = getItem(position + 1) ?: return false
        val first = mItemPositionStates.getOrNull(position + 1)
        return (next.parent === category || next.parent === category.parent) &&
            (first == android.R.attr.state_first || first == android.R.attr.state_single)
    }

    /** True when the row at [position] continues into the next row of the same group. */
    internal fun joinsNextRow(position: Int): Boolean {
        val state = mItemPositionStates.getOrNull(position) ?: return false
        return state == android.R.attr.state_first || state == android.R.attr.state_middle
    }

    /** True when the row at [position] is the last row of its group. */
    internal fun endsGroup(position: Int): Boolean {
        val state = mItemPositionStates.getOrNull(position) ?: return false
        return state == android.R.attr.state_last || state == android.R.attr.state_single
    }

    /**
     * On for a style whose row backgrounds fill the selected row of a radio list
     * (res/values/alpha_style.xml). A switch or checkbox is on or off, and its widget shows it;
     * only a radio button marks the one choice of its list.
     */
    private fun activatesRow(holder: PreferenceViewHolder, position: Int): Boolean {
        val preference = getItem(position) ?: return false
        val res = holder.itemView.resources
        return res.getBoolean(R.bool.settingslib_preference_activate_selected) &&
            preference.isEnabled && isSelected(preference, holder)
    }

    private fun isSelected(preference: Preference, holder: PreferenceViewHolder): Boolean {
        val radio = holder.findViewById(android.R.id.checkbox) as? RadioButton ?: return false
        return if (preference is TwoStatePreference) preference.isChecked else radio.isChecked
    }

    /**
     * A style may paint rows with its own colors (res/values/alpha_style.xml). Glyphs take the
     * icon tint; app icons and other pictures keep their own colors. On a row the style fills
     * as selected, the text and glyph are activated, so their colors can match that fill. Its
     * radio button takes the glyph's color there: the control color can sit on that fill at
     * under 3:1.
     *
     * Only rows on a group's card and category titles take them: a card, banner or switch bar
     * paints its own surface, and its text is paired with that surface.
     */
    private fun applyStyleColors(holder: PreferenceViewHolder, position: Int) {
        val context = holder.itemView.context
        if (!context.resources.getBoolean(R.bool.settingslib_preference_style_colors)) return
        val preference = getItem(position) ?: return
        if (preference !is PreferenceCategory && mItemPositionStates.getOrNull(position) == 0) {
            return
        }
        val activated = activatesRow(holder, position)
        val title = if (preference is PreferenceCategory) {
            R.color.settingslib_preference_category_title_color
        } else {
            R.color.settingslib_preference_title_color
        }
        (holder.findViewById(android.R.id.title) as? TextView)?.let {
            it.setTextColor(context.getColorStateList(title))
            it.isActivated = activated
        }
        (holder.findViewById(android.R.id.summary) as? TextView)?.let {
            it.setTextColor(context.getColorStateList(R.color.settingslib_preference_summary_color))
            it.isActivated = activated
        }
        (holder.findViewById(android.R.id.icon) as? ImageView)?.let { icon ->
            icon.isActivated = activated
            if (icon.drawable is VectorDrawable) {
                icon.imageTintList =
                    context.getColorStateList(R.color.settingslib_preference_icon_tint)
            } else if (icon.imageTintList != null) {
                icon.imageTintList = null
            }
        }
        (holder.findViewById(android.R.id.checkbox) as? RadioButton)?.takeIf { activated }?.let {
            it.setTag(R.id.settingslib_radio_original_tint, RadioTint(it.buttonTintList))
            it.buttonTintList = context.getColorStateList(R.color.settingslib_preference_icon_tint)
            it.isActivated = true
        }
    }

    /** handle roundCorner background */
    private fun updateBackground(holder: PreferenceViewHolder, position: Int) {
        val v = holder.itemView
        // The header owns its measured tab and optional panel; generic row binding must not
        // replace its padding or repaint the face with a background tint.
        if (v is PreferenceCategoryHeader && categoryTabMode() != 0) return
        val drawableStateLayout = holder.itemView as? DrawableStateLayout
        if (joinsCategory(position - 1)) {
            v.setTag(R.id.settingslib_category_original_background,
                RowBackground(v.background, v.backgroundTintList, v.isActivated))
            v.backgroundTintList = null
            v.isActivated = activatesRow(holder, position)
            if (drawableStateLayout != null) {
                v.setBackgroundResource(R.drawable.settingslib_category_joined_stateful)
            }
        }
        if (position < mItemPositionStates.size &&
                drawableStateLayout != null && mItemPositionStates[position] != 0) {
            if (v.background == null) {
                // Make sure the stateful drawable is set for expressive UI
                v.setBackgroundResource(R.drawable.settingslib_round_background_stateful)
            }

            val background = v.background
            if (background != null) {
                val backgroundPadding = Rect()
                background.getPadding(backgroundPadding)
                // We can't remove the padding set in XML because the same layout was also
                // used when expressive theme isn't enabled, or when expressive theme is enabled
                // but this adapter isn't used. Hence, we have to do setPaddingRelative() here
                // to apply the padding from the background.
                v.setPadding(
                    backgroundPadding.left,
                    backgroundPadding.top,
                    backgroundPadding.right,
                    backgroundPadding.bottom,
                )
            }
            val iconFrame =
                holder.findViewById(androidx.preference.R.id.icon_frame)
                    ?: holder.findViewById(android.R.id.icon_frame)
            val hasIconSpace = iconFrame != null && iconFrame.visibility != View.GONE
            val states = stateSetOf(mItemPositionStates[position], hasIconSpace)
            drawableStateLayout.extraDrawableState =
                if (activatesRow(holder, position)) states + android.R.attr.state_activated
                else states
        } else { // Handle the background of the preferences that are group divider
            val backgroundRes = getRoundCornerDrawableRes(position, isSelected = false)
            val (paddingStart, paddingEnd) = getStartEndPadding(position)
            v.clipToOutline = backgroundRes != 0
            // Cache the current vertical padding. We must do this before calling
            // setBackgroundResource, because that method resets the View's padding
            // to the drawable's intrinsic padding.
            val paddingTop = v.paddingTop
            val paddingBottom = v.paddingBottom
            v.setBackgroundResource(backgroundRes)
            // A style's group background can pad wider than the group padding, as Alloy's rim
            // does. A grouped row moves in by the difference: a group-padded row then matches a
            // DrawableStateLayout row above, and a hosted Compose row's own inset follows.
            val stylePadding = Rect()
            if (takesStyleInset(position) &&
                    v.resources.getBoolean(R.bool.alpha_style_applied) &&
                    v.background?.getPadding(stylePadding) == true) {
                v.setPadding(
                    paddingStart + maxOf(0, stylePadding.left - mGroupPaddingStart),
                    paddingTop,
                    paddingEnd + maxOf(0, stylePadding.right - mGroupPaddingEnd),
                    paddingBottom,
                )
                return
            }
            // Restore the preserved vertical padding and apply the calculated horizontal padding.
            v.setPaddingRelative(paddingStart, paddingTop, paddingEnd, paddingBottom)
        }
    }

    /** Rows inside a group's background; [getStartEndPadding] pads each side alike. */
    private fun takesStyleInset(position: Int): Boolean {
        val item = getItem(position)
        return mItemPositionStates.getOrElse(position) { 0 } != 0 &&
            item !is OnScreenWidgetMixin &&
            !(item is NormalPaddingMixin && item is GroupSectionDividerMixin)
    }

    private fun getStartEndPadding(position: Int): Pair<Int, Int> {
        val item = getItem(position)
        if (position >= mItemPositionStates.size) {
            Log.e(TAG, "IndexOutOfBounds: ${item?.title} in $position")
            return 0 to 0
        }
        val positionState = mItemPositionStates[position]
        return when {
            // This item handles edge to edge itself
            item is NormalPaddingMixin && item is GroupSectionDividerMixin -> 0 to 0
            // Item is placed directly on screen needs to have extra padding
            item is OnScreenWidgetMixin -> {
                val extraPadding = item.context.resources.getDimensionPixelSize(
                    R.dimen.settingslib_expressive_space_extrasmall4)
                mNormalPaddingStart + extraPadding to mNormalPaddingEnd + extraPadding
            }

            // This item should have normal padding if either:
            // - this item's positionState == 0 (which denotes that it is a section divider item
            //   such as a GroupSectionDividerMixin or PreferenceCategory), or
            // - this preference is a NormalPaddingMixin.
            positionState == 0 || item is NormalPaddingMixin ->
                mNormalPaddingStart to mNormalPaddingEnd

            // Other items are suppose to have group padding.
            else -> mGroupPaddingStart to mGroupPaddingEnd
        }
    }

    @DrawableRes
    @JvmOverloads
    protected fun getRoundCornerDrawableRes(
        position: Int,
        isSelected: Boolean,
        isHighlighted: Boolean = false,
    ): Int {
        if (position !in mItemPositionStates.indices) {
            return 0
        }
        val positionState = mItemPositionStates[position]
        if (joinsCategory(position - 1)) {
            return if (positionState == android.R.attr.state_single) {
                if (isHighlighted) R.drawable.settingslib_category_joined_single_highlighted
                else R.drawable.settingslib_category_joined_single
            } else {
                if (isHighlighted) R.drawable.settingslib_category_joined_top_highlighted
                else R.drawable.settingslib_category_joined_top
            }
        }
        return when (positionState) {
            // preference is the first of the section
            android.R.attr.state_first -> {
                if (isSelected) R.drawable.settingslib_round_background_top_selected
                else if (isHighlighted) R.drawable.settingslib_round_background_top_highlighted
                else R.drawable.settingslib_round_background_top
            }
            // preference is in the center of the section
            android.R.attr.state_middle -> {
                if (isSelected) R.drawable.settingslib_round_background_center_selected
                else if (isHighlighted) R.drawable.settingslib_round_background_center_highlighted
                else R.drawable.settingslib_round_background_center
            }
            // preference is the last of the section
            android.R.attr.state_last -> {
                if (isSelected) R.drawable.settingslib_round_background_bottom_selected
                else if (isHighlighted) R.drawable.settingslib_round_background_bottom_highlighted
                else R.drawable.settingslib_round_background_bottom
            }
            // preference is the only one in the section
            android.R.attr.state_single -> {
                if (isSelected) R.drawable.settingslib_round_background_selected
                else if (isHighlighted) R.drawable.settingslib_round_background_highlighted
                else R.drawable.settingslib_round_background
            }
            // preference is not part of a section
            else -> 0
        }
    }

    protected fun isGroupDivider(preference: Preference) =
        preference is GroupSectionDividerMixin || preference is PreferenceCategory
                || preference is SpacePreference

    companion object {
        private val TAG = "SettingsPrefGroupAdapter"
        private val STATE_SET_NONE = intArrayOf()
        private val STATE_SET_SINGLE = intArrayOf(android.R.attr.state_single)
        private val STATE_SET_FIRST = intArrayOf(android.R.attr.state_first)
        private val STATE_SET_MIDDLE = intArrayOf(android.R.attr.state_middle)
        private val STATE_SET_LAST = intArrayOf(android.R.attr.state_last)
        private val STATE_SET_SINGLE_HAS_ICON_SPACE =
            intArrayOf(android.R.attr.state_single, R.attr.state_has_icon_space)
        private val STATE_SET_FIRST_HAS_ICON_SPACE =
            intArrayOf(android.R.attr.state_first, R.attr.state_has_icon_space)
        private val STATE_SET_MIDDLE_HAS_ICON_SPACE =
            intArrayOf(android.R.attr.state_middle, R.attr.state_has_icon_space)
        private val STATE_SET_LAST_HAS_ICON_SPACE =
            intArrayOf(android.R.attr.state_last, R.attr.state_has_icon_space)

        private fun stateSetOf(
            positionState: Int,
            hasIconSpace: Boolean
        ): IntArray =
            when {
                positionState == android.R.attr.state_single ->
                    if (hasIconSpace) STATE_SET_SINGLE_HAS_ICON_SPACE else STATE_SET_SINGLE
                positionState == android.R.attr.state_first ->
                    if (hasIconSpace) STATE_SET_FIRST_HAS_ICON_SPACE else STATE_SET_FIRST
                positionState == android.R.attr.state_middle ->
                    if (hasIconSpace) STATE_SET_MIDDLE_HAS_ICON_SPACE else STATE_SET_MIDDLE
                positionState == android.R.attr.state_last ->
                    if (hasIconSpace) STATE_SET_LAST_HAS_ICON_SPACE else STATE_SET_LAST
                else -> error(positionState)
            }
    }
}
