/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.spa.framework.theme

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.settingslib.spa.framework.compose.rememberContext

/**
 * The system style's values for SPA's objects: the framework's alpha_style_* knobs and
 * alpha_choice_* colors, read by name. Each default is AOSP's value, and so is each knob and
 * choice under the Stock style, so SPA then draws AOSP's objects. [Color.Unspecified] means the
 * Material role AOSP uses there.
 */
@Immutable
data class SettingsStyle(
    val groupRadius: Dp = SettingsRadius.large2,
    val groupJointRadius: Dp = SettingsRadius.extraSmall2,
    val groupGap: Dp = SettingsSpace.extraSmall1,
    val groupBorder: Dp = 0.dp,
    val groupDivider: Dp = 0.dp,
    val groupDividerInsetIcon: Dp = 56.dp,
    val groupDividerInset: Dp = 16.dp,
    val groupFill: Color = Color.Unspecified,
    val groupLine: Color = Color.Unspecified,
    val categoryTitle: Color = Color.Unspecified,
    val barActions: Color = Color.Unspecified,
)

val LocalSettingsStyle = staticCompositionLocalOf { SettingsStyle() }

@Composable
internal fun rememberSettingsStyle(): SettingsStyle = rememberContext(Context::getSettingsStyle)

private fun Context.getSettingsStyle(): SettingsStyle {
    val default = SettingsStyle()
    return SettingsStyle(
        groupRadius = androidDp("alpha_style_group_radius", default.groupRadius),
        groupJointRadius = androidDp("alpha_style_group_joint_radius", default.groupJointRadius),
        groupGap = androidDp("alpha_style_group_gap", default.groupGap),
        groupBorder = androidDp("alpha_style_group_border", default.groupBorder),
        groupDivider = androidDp("alpha_style_group_divider", default.groupDivider),
        groupDividerInsetIcon =
            androidDp("alpha_style_group_divider_inset_icon", default.groupDividerInsetIcon),
        groupDividerInset = androidDp("alpha_style_group_divider_inset", default.groupDividerInset),
        groupFill = androidColor("alpha_choice_group_fill"),
        groupLine = androidColor("alpha_role_line"),
        categoryTitle = androidColor("alpha_choice_category_title"),
        barActions = androidColor("alpha_choice_bar_actions"),
    )
}

private fun Context.androidDp(name: String, default: Dp): Dp {
    @SuppressLint("DiscouragedApi")
    val id = resources.getIdentifier(name, "dimen", "android")
    if (id == 0) return default
    return (resources.getDimension(id) / resources.displayMetrics.density).dp
}

private fun Context.androidColor(name: String): Color {
    @SuppressLint("DiscouragedApi")
    val id = resources.getIdentifier(name, "color", "android")
    return if (id == 0) Color.Unspecified else Color(getColor(id))
}
