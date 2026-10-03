/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.spa.framework.theme

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.takeOrElse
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
    val groupDividerLine: Color = Color.Unspecified,
    val groupHighlight: Color = Color.Unspecified,
    val glass: Boolean = false,
    val page: Color = Color.Unspecified,
    val bar: Color = Color.Unspecified,
    val categoryTitle: Color = Color.Unspecified,
    val categoryTab: Int = 0,
    val categoryTabGap: Dp = 0.dp,
    val categoryTabRadiusInset: Dp = 0.dp,
    val categoryTabJoint: Dp = 0.dp,
    val categoryTabPaddingHorizontal: Dp = 16.dp,
    val categoryTabPaddingVertical: Dp = 8.dp,
    val categoryTabFill: Color = Color.Unspecified,
    val categoryTabLabel: Color = Color.Unspecified,
    val categoryTabEdge: Color = Color.Unspecified,
    val barActions: Color = Color.Unspecified,
    val buttons: SettingsButtonStyle? = null,
    val switchTrack: Color = Color.Unspecified,
)

/**
 * The style's buttons, when it draws its own; null under Stock, where SPA draws AOSP's. [label]
 * is the label of text and outlined buttons and [outline] the edge of outlined ones.
 */
@Immutable
data class SettingsButtonStyle(
    val shape: Shape,
    val label: Color = Color.Unspecified,
    val outline: Color = Color.Unspecified,
) {
    @Composable
    fun labelColor(): Color = label.takeOrElse { MaterialTheme.colorScheme.primary }

    @Composable
    fun textColors(): ButtonColors = ButtonDefaults.textButtonColors(contentColor = labelColor())

    @Composable
    fun outlinedColors(): ButtonColors =
        ButtonDefaults.outlinedButtonColors(contentColor = labelColor())

    @Composable
    fun outlinedBorder(enabled: Boolean): BorderStroke =
        BorderStroke(
            width = 1.dp,
            color =
                if (enabled) outline.takeOrElse { MaterialTheme.colorScheme.outlineVariant }
                else MaterialTheme.colorScheme.onSurface.copy(alpha = DisabledOutlineAlpha),
        )

    private companion object {
        const val DisabledOutlineAlpha = 0.12f
    }
}

val LocalSettingsStyle = staticCompositionLocalOf { SettingsStyle() }

@Composable
internal fun rememberSettingsStyle(): SettingsStyle = rememberContext(Context::getSettingsStyle)

private fun Context.getSettingsStyle(): SettingsStyle {
    val default = SettingsStyle()
    // Atmos's glass: the host lights the page behind a clear SPA page, and the Settings
    // overlay's coats paint the panes. Its solid variant keeps the opaque values.
    val glass = localBool("alpha_style_atmos") && !localBool("alpha_style_atmos_solid")
    return SettingsStyle(
        groupRadius = androidDp("alpha_style_group_radius", default.groupRadius),
        groupJointRadius = androidDp("alpha_style_group_joint_radius", default.groupJointRadius),
        groupGap = androidDp("alpha_style_group_gap", default.groupGap),
        groupBorder = androidDp("alpha_style_group_border", default.groupBorder),
        groupDivider = androidDp("alpha_style_group_divider", default.groupDivider),
        groupDividerInsetIcon =
            androidDp("alpha_style_group_divider_inset_icon", default.groupDividerInsetIcon),
        groupDividerInset = androidDp("alpha_style_group_divider_inset", default.groupDividerInset),
        groupFill = if (glass) localColor("alpha_atmos_glass")
            else androidColor("alpha_choice_group_fill"),
        groupLine = if (glass) localColor("alpha_atmos_edge") else androidColor("alpha_role_line"),
        groupDividerLine = if (glass) localColor("alpha_atmos_divider") else Color.Unspecified,
        groupHighlight = if (glass) localColor("alpha_atmos_highlight") else Color.Unspecified,
        glass = glass,
        page = if (glass) Color.Transparent else Color.Unspecified,
        bar = if (glass) localColor("alpha_atmos_bar") else Color.Unspecified,
        categoryTitle = androidColor("alpha_choice_category_title"),
        categoryTab = androidInt("alpha_style_category_tab"),
        categoryTabGap = androidDp("alpha_style_category_tab_gap", default.categoryTabGap),
        categoryTabRadiusInset = androidDp("alpha_style_category_tab_radius_inset",
            default.categoryTabRadiusInset),
        categoryTabJoint = androidDp("alpha_style_category_tab_joint", default.categoryTabJoint),
        categoryTabPaddingHorizontal = androidDp("alpha_style_category_tab_padding_horizontal",
            default.categoryTabPaddingHorizontal),
        categoryTabPaddingVertical = androidDp("alpha_style_category_tab_padding_vertical",
            default.categoryTabPaddingVertical),
        // The Settings overlay owns this paint. Alloy's cap is the group well;
        // Terrace and a later tab keep the accent. A host without these colors
        // keeps the accent roles.
        categoryTabFill = localColor("settingslib_preference_category_tab_fill")
            .takeOrElse { androidColor("alpha_role_control") },
        categoryTabLabel = localColor("settingslib_preference_category_tab_label")
            .takeOrElse { androidColor("alpha_role_on_control") },
        // Alloy's tray edge. Transparent on Stock and Terrace, so their caps stay solid.
        categoryTabEdge = localColor("settingslib_preference_category_tab_edge"),
        barActions = androidColor("alpha_choice_bar_actions"),
        buttons =
            androidDp("alpha_style_expressive_button_radius", PillRadius)
                .takeIf { it < PillRadius }
                ?.let {
                    SettingsButtonStyle(
                        shape = RoundedCornerShape(it),
                        label = androidColor("alpha_choice_button_label"),
                        outline = androidColor("alpha_choice_button_outline"),
                    )
                },
        switchTrack = androidColor("alpha_choice_switch_track"),
    )
}

/** The page behind SPA's content: clear over Atmos's lit page, otherwise AOSP's. */
@Composable
fun settingsPageColor(): Color =
    LocalSettingsStyle.current.page.takeOrElse { MaterialTheme.colorScheme.settingsBackground }

/** AOSP's buttons are pills: the button radius knob's value under Stock. */
private val PillRadius = 360.dp

private fun Context.androidDp(name: String, default: Dp): Dp {
    @SuppressLint("DiscouragedApi")
    val id = resources.getIdentifier(name, "dimen", "android")
    if (id == 0) return default
    return (resources.getDimension(id) / resources.displayMetrics.density).dp
}

private fun Context.androidColor(name: String): Color = namedColor(name, "android")

/** A color merged into this app, including a style overlay of a SettingsLib resource. */
private fun Context.localColor(name: String): Color = namedColor(name, packageName)

private fun Context.namedColor(name: String, pkg: String): Color {
    @SuppressLint("DiscouragedApi")
    val id = resources.getIdentifier(name, "color", pkg)
    return if (id == 0) Color.Unspecified else Color(getColor(id))
}

private fun Context.localBool(name: String): Boolean {
    @SuppressLint("DiscouragedApi")
    val id = resources.getIdentifier(name, "bool", packageName)
    return id != 0 && resources.getBoolean(id)
}

private fun Context.androidInt(name: String): Int {
    @SuppressLint("DiscouragedApi")
    val id = resources.getIdentifier(name, "integer", "android")
    return if (id == 0) 0 else resources.getInteger(id)
}
