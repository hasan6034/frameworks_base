/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.spa.framework.theme

import android.annotation.SuppressLint
import android.app.UiModeManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CheckboxColors
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButtonColors
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
    val channel: Boolean = false,
    val filament: Boolean = false,
    /** Dashboard: groups and containers are edged cards on the panel, without Channel's lanes. */
    val dashboard: Boolean = false,
    /** Dashboard glass keeps its clear page, with glass panes only when transparency is allowed. */
    val dashboardGlass: Boolean = false,
    /** The group perimeter, where it isn't the hairline between rows. */
    val groupEdge: Color = Color.Unspecified,
    val panel: Color = Color.Unspecified,
    val channelLaneWidth: Dp = 56.dp,
    val channelBandWidth: Dp = 6.dp,
    val channelContentGap: Dp = 16.dp,
    val channelGlyphSize: Dp = 24.dp,
    val channelContrastFloor: Double = 4.5,
    val summary: Color = Color.Unspecified,
    val track: Color = Color.Unspecified,
    val boundary: Color = Color.Unspecified,
    /**
     * Alloy's switch, which Atmos and Dashboard draw too: the checked track keeps its unchecked
     * fill inside an accent edge, and the accent moves to the handle.
     */
    val switchRail: Boolean = false,
    /**
     * The style draws its own switch, as its View switch does: the track at
     * [switchTrackRadius] and a fixed handle at [switchThumbRadius], not Material's pill.
     */
    val switchShapes: Boolean = false,
    /**
     * The switch the selection draws: 0 for the style's own, otherwise a design that the
     * switch's part drawables draw, in View pages and here alike.
     */
    val switchDesign: Int = 0,
    /**
     * The selected variation, family × 10 + choice; 0 under Stock. Choices 1 and 2 draw their
     * groups, buttons and dividers from the framework's table ([variationSurface]).
     */
    val variation: Int = 0,
    val disabledControl: Color = Color.Unspecified,
    val switchTrackRadius: Dp = 16.dp,
    val switchThumbRadius: Dp = 12.dp,
    val card: Color = Color.Unspecified,
    val glass: Boolean = false,
    val groupLedge: Dp = 0.dp,
    val groupLedgeColor: Color = Color.Unspecified,
    val alloy: Boolean = false,
    val alloyTray: Color = Color.Unspecified,
    val alloyTrayEdge: Color = Color.Unspecified,
    val alloyRimHighlight: Color = Color.Unspecified,
    val alloyRimShadow: Color = Color.Unspecified,
    val alloyOutline: Color = Color.Unspecified,
    val alloySatin: Float = 0f,
    val alloyInk: Color = Color.Unspecified,
    val faceRadius: Dp = 12.dp,
    val progressRadius: Dp = 28.dp,
    val buttonRadius: Dp = 360.dp,
    val cardRadius: Dp = 42.dp,
    val bannerRadius: Dp = 28.dp,
    val popupRadius: Dp = 24.dp,
    val control: Color = Color.Unspecified,
    /** The accent fitted as a fill on the page: Atmos's filled button. */
    val controlOnPage: Color = Color.Unspecified,
    val active: Color = Color.Unspecified,
    /**
     * A filled button's label: under a variation with its own buttons, its filled button's ink,
     * which the theme controller writes; else the label on a control on the page.
     */
    val filledInk: Color = Color.Unspecified,
    /** The accent as authored, the seed of the Channel lanes' wash. */
    val accent: Color = Color.Unspecified,
    /** The accent as a mark with no label: radios, checks, filled tracks, focus edges. */
    val mark: Color = Color.Unspecified,
    /** A glyph inside the mark, such as a checkbox's check. */
    val onMark: Color = Color.Unspecified,
    val onControl: Color = Color.Unspecified,
    val inset: Color = Color.Unspecified,
    val text: Color = Color.Unspecified,
    val disabledSurface: Color = Color.Unspecified,
    val onDisabledSurface: Color = Color.Unspecified,
    val disabledTrack: Color = Color.Unspecified,
    val atmosButton: Color = Color.Unspecified,
    val atmosButtonEdge: Color = Color.Unspecified,
    val atmosDialog: Color = Color.Unspecified,
    val atmosWell: Color = Color.Unspecified,
    val atmosCard: Color = Color.Unspecified,
    val atmosSwitchEdge: Color = Color.Unspecified,
    val atmosButtonSheen: Color = Color.Unspecified,
    val atmosAccentEdge: Color = Color.Unspecified,
    val atmosAccentGlint: Color = Color.Unspecified,
    val atmosAccentSatin: Color = Color.Unspecified,
    val cardElevation: Dp = 0.dp,
    val popupElevation: Dp = 0.dp,
    val sliderTrackHeight: Dp = 16.dp,
    val sliderThumbWidth: Dp = 4.dp,
    val sliderThumbHeight: Dp = 44.dp,
    val sliderThumbGap: Dp = 6.dp,
    val sliderThumb: Color = Color.Unspecified,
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
) {
    /** Dashboard glass while transparency is allowed: its glass panes, popups and controls. */
    val glassPanes: Boolean
        get() = dashboardGlass && glass

    /** Dialogs, menus and cards are painted on the panel with no elevation. */
    val paintsContainers: Boolean
        get() = channel || dashboard && !glassPanes

    /** Dialogs, menus and cards take the style's face: the panel, or Dashboard glass's coats. */
    val paintsContainerFaces: Boolean
        get() = paintsContainers || glassPanes

    /** A style's radios are its mark, as its View radios are; Stock keeps Material's. */
    @Composable
    fun radioButtonColors(): RadioButtonColors =
        if (buttons == null) RadioButtonDefaults.colors()
        else RadioButtonDefaults.colors(
            selectedColor = mark.takeOrElse { MaterialTheme.colorScheme.primary })

    /** A style's checkboxes are its mark, with the mark's own check ink. */
    @Composable
    fun checkboxColors(): CheckboxColors =
        if (buttons == null) CheckboxDefaults.colors()
        else CheckboxDefaults.colors(
            checkedColor = mark.takeOrElse { MaterialTheme.colorScheme.primary },
            checkmarkColor = onMark.takeOrElse { MaterialTheme.colorScheme.onPrimary },
        )

    /** Glass popups need the heavier pane coat; opaque styles use their regular panel. */
    val popupFill: Color
        get() = if (glassPanes) atmosDialog else panel
}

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
internal fun rememberSettingsStyle(): SettingsStyle {
    val context = LocalContext.current
    val uiModeManager = context.getSystemService(UiModeManager::class.java)
    var contrast by remember(context) {
        mutableStateOf(uiModeManager?.contrast ?: 0f)
    }
    DisposableEffect(context, uiModeManager) {
        val contrastListener = UiModeManager.ContrastChangeListener { newContrast ->
            contrast = newContrast
        }
        uiModeManager?.addContrastChangeListener(context.mainExecutor, contrastListener)
        onDispose { uiModeManager?.removeContrastChangeListener(contrastListener) }
    }
    return remember(context, contrast) { context.getSettingsStyle(contrast) }
}

private fun Context.getSettingsStyle(contrast: Float): SettingsStyle {
    val default = SettingsStyle()
    // Atmos's glass: the host lights the page behind a clear SPA page, and the Settings
    // overlay's coats paint the panes. Its solid variant keeps the opaque values.
    val atmos = localBool("alpha_style_atmos")
    val atmosGlass = atmos && !localBool("alpha_style_atmos_solid")
    val dashboardGlass = localBool("settingslib_dashboard_glass")
    // Dashboard glass draws no blur, so only contrast above medium turns it solid, as it turns
    // Atmos into Atmos Solid.
    val glass = atmosGlass || dashboardGlass && contrast <= 0.5f
    val glassPanes = dashboardGlass && glass
    // Solid Dashboard glass draws opaque Dashboard. Every other style reads its overlay's
    // coats, which Atmos Solid makes opaque.
    val glassFallback = dashboardGlass && !glass
    // Alloy's Settings overlay supplies the rim. Transparent means another style.
    val trayEdge = localColor("alpha_alloy_tray_edge")
    val alloy = trayEdge.alpha > 0f
    val buttonRadius = androidDp("alpha_style_expressive_button_radius", default.buttonRadius)
    val channel = localBool("settingslib_channel_groups")
    val filament = localBool("settingslib_filament_groups")
    val dashboard = localBool("settingslib_dashboard_groups")
    return SettingsStyle(
        channel = channel,
        filament = filament,
        dashboard = dashboard,
        dashboardGlass = dashboardGlass,
        groupEdge = if (dashboard) androidColor("alpha_role_edge") else Color.Unspecified,
        panel = if (glassPanes) localColor("alpha_atmos_glass")
            else if (channel || dashboard) androidColor("alpha_role_panel") else Color.Unspecified,
        channelLaneWidth = localDp("settingslib_channel_lane_width", default.channelLaneWidth),
        channelBandWidth = localDp("settingslib_channel_band_width", default.channelBandWidth),
        channelContentGap = localDp("settingslib_channel_content_gap", default.channelContentGap),
        channelGlyphSize = localDp("settingslib_channel_glyph_size", default.channelGlyphSize),
        channelContrastFloor = if (contrast > 0.5f) 7.0 else if (contrast > 0f) 5.5 else 4.5,
        summary = androidColor("alpha_role_sub"),
        track = androidColor("alpha_role_track"),
        card = androidColor("alpha_role_panel"),
        boundary = androidColor("alpha_role_boundary"),
        switchRail = alloy || atmos || dashboard,
        switchShapes = localBool("settingslib_switch_shapes"),
        switchDesign = androidInt("alpha_style_switch"),
        variation = androidInt("alpha_style_variation"),
        disabledControl = androidColor("alpha_role_disabled_control"),
        switchTrackRadius = androidDp("alpha_shape_switch_track", default.switchTrackRadius),
        switchThumbRadius = androidDp("alpha_shape_switch_thumb", default.switchThumbRadius),
        groupRadius = androidDp("alpha_style_group_radius", default.groupRadius),
        groupJointRadius = androidDp("alpha_style_group_joint_radius", default.groupJointRadius),
        groupGap = androidDp("alpha_style_group_gap", default.groupGap),
        groupBorder = androidDp("alpha_style_group_border", default.groupBorder),
        groupDivider = androidDp("alpha_style_group_divider", default.groupDivider),
        groupDividerInsetIcon =
            androidDp("alpha_style_group_divider_inset_icon", default.groupDividerInsetIcon),
        groupDividerInset = androidDp("alpha_style_group_divider_inset", default.groupDividerInset),
        groupFill = if (filament) androidColor("alpha_role_page")
            else if (channel) androidColor("alpha_role_panel")
            else if (glass) localColor("alpha_atmos_glass")
            else if (dashboardGlass) androidColor("alpha_role_panel")
            else androidColor("alpha_choice_group_fill"),
        groupLine = if (glass) localColor("alpha_atmos_edge") else androidColor("alpha_role_line"),
        groupDividerLine = if (glass) localColor("alpha_atmos_divider") else Color.Unspecified,
        groupHighlight = if (glass) localColor("alpha_atmos_highlight") else Color.Unspecified,
        glass = glass,
        groupLedge = androidDp("alpha_style_group_ledge", default.groupLedge),
        groupLedgeColor = androidColor("alpha_style_group_ledge_color"),
        alloy = alloy,
        alloyTray = if (alloy) androidColor("alpha_role_inset") else Color.Unspecified,
        alloyTrayEdge = if (alloy) trayEdge else Color.Unspecified,
        alloyRimHighlight = if (alloy) localColor("alpha_alloy_inactive_highlight")
            else Color.Unspecified,
        alloyRimShadow = if (alloy) localColor("alpha_alloy_inactive_shadow")
            else Color.Unspecified,
        alloyOutline = if (alloy) localColor("alpha_alloy_outline_inactive")
            else Color.Unspecified,
        alloySatin = if (alloy) localFloat("alpha_alloy_satin_strength") else 0f,
        alloyInk = if (alloy) androidColor("alpha_role_sub") else Color.Unspecified,
        faceRadius = androidDp("alpha_shape_control", default.faceRadius),
        progressRadius = androidDp("alpha_shape_progress", default.progressRadius),
        buttonRadius = buttonRadius,
        cardRadius = androidDp("alpha_style_card_radius", default.cardRadius),
        bannerRadius = androidDp("alpha_style_banner_radius", default.bannerRadius),
        popupRadius = androidDp("alpha_style_popup_radius", default.popupRadius),
        control = androidColor("alpha_role_control"),
        controlOnPage = androidColor("alpha_role_control_on_page"),
        active = androidColor("alpha_role_active"),
        filledInk = androidColor("alpha_role_filled_ink"),
        accent = androidColor("alpha_role_accent"),
        mark = androidColor(if (atmos || dashboardGlass)
            "alpha_role_glass_mark" else "alpha_role_mark"),
        onMark = androidColor(if (atmos || dashboardGlass)
            "alpha_role_on_glass_mark" else "alpha_role_on_mark"),
        onControl = androidColor("alpha_role_on_control"),
        inset = androidColor("alpha_role_inset"),
        text = androidColor("alpha_role_text"),
        disabledSurface = androidColor("alpha_role_disabled_surface"),
        onDisabledSurface = androidColor("alpha_role_on_disabled_surface"),
        disabledTrack = androidColor("alpha_role_disabled_track"),
        atmosButton = if (glassFallback) Color.Unspecified else localColor("alpha_atmos_button"),
        atmosButtonEdge =
            if (glassFallback) Color.Unspecified else localColor("alpha_atmos_button_edge"),
        atmosDialog = if (glassFallback) Color.Unspecified else localColor("alpha_atmos_dialog"),
        atmosCard = if (glassPanes) localColor("alpha_atmos_card") else Color.Unspecified,
        atmosWell = if (glassPanes) localColor("alpha_atmos_well") else Color.Unspecified,
        atmosSwitchEdge =
            if (glassPanes) localColor("alpha_atmos_switch_edge") else Color.Unspecified,
        atmosButtonSheen =
            if (glassPanes) localColor("alpha_atmos_button_sheen") else Color.Unspecified,
        atmosAccentEdge =
            if (glassPanes || atmos) localColor("alpha_atmos_accent_edge") else Color.Unspecified,
        atmosAccentGlint =
            if (glassPanes || atmos) localColor("alpha_atmos_accent_glint") else Color.Unspecified,
        atmosAccentSatin =
            if (glassPanes || atmos) localColor("alpha_atmos_accent_satin") else Color.Unspecified,
        cardElevation = if (glassPanes) 4.dp else 0.dp,
        popupElevation =
            if (glassPanes) localDp("settingslib_dialog_elevation", 12.dp) else 0.dp,
        sliderTrackHeight = androidDp("alpha_style_slider_track_height", default.sliderTrackHeight),
        sliderThumbWidth = androidDp("alpha_style_slider_thumb_width", default.sliderThumbWidth),
        sliderThumbHeight = androidDp("alpha_style_slider_thumb_height", default.sliderThumbHeight),
        sliderThumbGap = androidDp("alpha_style_slider_thumb_gap", default.sliderThumbGap),
        // Handles stay light even when a light accent pairs with dark text. AOSP keeps its ink.
        sliderThumb = if (androidBool("alpha_theme_aosp", true)) Color.Unspecified
            else Color.White,
        page = if (channel) androidColor("alpha_role_page")
            else if (glass || dashboardGlass) Color.Transparent else Color.Unspecified,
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
            buttonRadius
                .takeIf { channel || it < PillRadius }
                ?.let {
                    SettingsButtonStyle(
                        shape = RoundedCornerShape(it),
                        label = androidColor("alpha_choice_button_label"),
                        outline = androidColor("alpha_choice_button_outline"),
                    )
                },
        // A rail's track is the style's own: Atmos's coat, Alloy's well.
        switchTrack = if (glassPanes || localBool("alpha_style_atmos"))
                localColor("alpha_atmos_switch_track")
            else if (alloy) androidColor("alpha_role_inset")
            else androidColor("alpha_choice_switch_track"),
    )
}

/** A style's corner, or [fallback] under Stock with Native. */
fun SettingsStyle.cornerOr(fallback: Shape, radius: Dp): Shape =
    if (buttons != null) RoundedCornerShape(radius) else fallback

/** Filled-button colours. A painted face is transparent so the face shows through. */
@Composable
fun SettingsStyle.filledButtonColors(): ButtonColors {
    // The variation's face is drawn behind a clear button, with its package's ink.
    if (hasVariationSurfaces) return ButtonDefaults.buttonColors(
        containerColor = Color.Transparent,
        contentColor = filledInk.takeOrElse { MaterialTheme.colorScheme.onPrimary },
        disabledContainerColor = Color.Transparent,
        disabledContentColor = onDisabledSurface.takeOrElse { text.copy(alpha = 0.38f) },
    )
    if (channel || glassPanes) return ButtonDefaults.buttonColors(
        // Dashboard glass paints its accent face behind a clear button.
        containerColor = if (glassPanes) Color.Transparent else control,
        contentColor = onControl,
        disabledContainerColor = disabledSurface,
        disabledContentColor = text.copy(alpha = 0.38f),
    )
    if (!paintsFilledButtons()) return ButtonDefaults.buttonColors()
    // Atmos's filled face is the accent on the page, labelled with the filled ink.
    val atmosAccent = atmosDialog.alpha > 0f
    val content =
        when {
            atmosAccent -> filledInk
            alloy || groupLedge > 0.dp -> onControl
            else -> text
        }.takeOrElse { MaterialTheme.colorScheme.onPrimary }
    return ButtonDefaults.buttonColors(
        containerColor = Color.Transparent,
        contentColor = content,
        disabledContainerColor = Color.Transparent,
        disabledContentColor = if (alloy || groupLedge > 0.dp || atmosAccent) onDisabledSurface
            else content.copy(alpha = 0.38f),
    )
}

/** The page behind SPA's content: clear over Atmos's lit page, otherwise AOSP's. */
@Composable
fun settingsPageColor(): Color =
    if (LocalPageBackdrop.current != null) Color.Transparent
    else LocalSettingsStyle.current.page.takeOrElse { MaterialTheme.colorScheme.settingsBackground }

/** AOSP's buttons are pills: the button radius knob's value under Stock. */
private val PillRadius = 360.dp

private fun Context.androidDp(name: String, default: Dp): Dp {
    @SuppressLint("DiscouragedApi")
    val id = resources.getIdentifier(name, "dimen", "android")
    if (id == 0) return default
    return (resources.getDimension(id) / resources.displayMetrics.density).dp
}

private fun Context.localDp(name: String, default: Dp): Dp {
    @SuppressLint("DiscouragedApi")
    val id = resources.getIdentifier(name, "dimen", packageName)
    return if (id == 0) default else (resources.getDimension(id) / resources.displayMetrics.density).dp
}

private fun Context.androidColor(name: String): Color = namedColor(name, "android")

/** A color merged into this app, including a style overlay of a SettingsLib resource. */
private fun Context.localColor(name: String): Color = namedColor(name, packageName)

private fun Context.namedColor(name: String, pkg: String): Color {
    @SuppressLint("DiscouragedApi")
    val id = resources.getIdentifier(name, "color", pkg)
    return if (id == 0) Color.Unspecified else Color(getColor(id))
}

private fun Context.localFloat(name: String): Float {
    @SuppressLint("DiscouragedApi")
    val id = resources.getIdentifier(name, "dimen", packageName)
    if (id == 0) return 0f
    val value = android.util.TypedValue()
    resources.getValue(id, value, true)
    return if (value.type == android.util.TypedValue.TYPE_FLOAT) value.float else 0f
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

private fun Context.androidBool(name: String, default: Boolean): Boolean {
    @SuppressLint("DiscouragedApi")
    val id = resources.getIdentifier(name, "bool", "android")
    return if (id == 0) default else resources.getBoolean(id)
}
