/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.screenshot.ui

import android.content.res.ColorStateList
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import com.android.internal.R as InternalR
import com.android.systemui.res.R
import kotlin.math.max

/**
 * The screenshot shelf on the shape layer: its action chips, their bar and the preview's frame take
 * the shape's corners instead of AOSP's pills. Under a style they also take its material, and the
 * chips the control colour instead of the palette's secondary.
 */
internal object AlphaScreenshotShelf {
    /** The bar, the preview and its frame, once the shelf is inflated. */
    fun applyFrames(shelf: View) {
        val res = shelf.resources
        if (res.getBoolean(InternalR.bool.alpha_theme_aosp)) return
        val group = res.getDimension(InternalR.dimen.alpha_shape_group)
        val button = res.getDimension(InternalR.dimen.alpha_shape_button)
        // The preview sits inside its frame's border.
        val preview = max(group - res.getDimension(R.dimen.overlay_border_width), 0f)
        shelf.requireViewById<View>(R.id.actions_container_background).applyAlphaShape(group, true)
        shelf.requireViewById<View>(R.id.actions_container).applyAlphaShape(button)
        shelf.requireViewById<View>(R.id.screenshot_preview_border).applyAlphaShape(group, true)
        shelf.requireViewById<View>(R.id.screenshot_preview).applyAlphaShape(preview)
        shelf.requireViewById<View>(R.id.screenshot_preview_blur).applyAlphaShape(preview)
        shelf.requireViewById<View>(R.id.screenshot_message_container).applyAlphaShape(group, true)
    }

    /** A new action chip, once bound, unless its action brought a background of its own. */
    fun applyChip(chip: View) {
        val res = chip.resources
        if (res.getBoolean(InternalR.bool.alpha_theme_aosp)) return
        val styled = res.getBoolean(R.bool.alpha_style_applied)
        val face = if (styled) chip.context.getColor(InternalR.color.alpha_role_control) else null
        chip.applyAlphaShape(res.getDimension(InternalR.dimen.alpha_shape_button), true, face)
        if (!styled) return
        val ink =
            ColorStateList.valueOf(chip.context.getColor(InternalR.color.alpha_role_on_control))
        val icon = chip.requireViewById<ImageView>(R.id.overlay_action_chip_icon)
        // An app's own icon is drawn untinted.
        if (icon.imageTintList != null) icon.imageTintList = ink
        chip.requireViewById<TextView>(R.id.overlay_action_chip_text).setTextColor(ink)
    }
}
