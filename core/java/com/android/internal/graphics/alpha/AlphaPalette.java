/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.graphics.alpha;

import android.app.UiModeManager;
import android.content.Context;
import android.content.res.Configuration;
import android.text.TextUtils;

import com.android.internal.graphics.ColorUtils;
import com.android.internal.graphics.cam.Cam;
import com.android.internal.graphics.cam.CamUtils;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * Alpha color tokens. Dahlia, Tomato, Storm, Silhouette, Sunset, Summer, Evergreen,
 * Snowflake, Blossom, Misty, Dandelion, Kaleidoscope, Dusk, and Dashboard use this palette.
 * Monet does not.
 *
 * <p>Authored sheets anchor each palette. Completion pairs neutral foregrounds and controls
 * against their final surfaces at the system contrast level. A stored primary or secondary
 * recolors that role only when it is one of {@link #accentTones} and not the role's authored
 * default. Any other stored color, including the legacy global pair, leaves the sheet unchanged.
 * The checked switch handle keeps the control's hue, lighter by day and darker at night.
 * Text on that control stays black or white.
 * The page and the panel stay within bounds: the page near white or near black, the panel a
 * light or dark tone that is not saturated. A swatch outside them keeps its hue and moves inside.
 *
 * <p>Dashboard is pinned: it is a design study's colors as drawn. Its surfaces and edge hold at
 * every contrast level, and its inks, divider and accents at standard contrast. Higher contrast
 * completes the inks and accents against those surfaces, as for any sheet.
 *
 * <p>{@link #STYLE_GENTLE}, {@link #STYLE_PALE}, {@link #STYLE_HYBRID}, and {@link #STYLE_VIVID}
 * are retired ids. Reads of them resolve as Storm, Storm, Silhouette, and Tomato.
 *
 * <p>The public {@code system_accent*} and {@code system_neutral*} shades stay ordinary tonal
 * palettes, shade N at tone 100 - N / 10, because apps pick shades by index. The ramp key is
 * the appearance's control, companion, third hue, page and track: accent1 the control, accent2
 * the companion, accent3 the named third hue (or the companion), neutral1 the page, neutral2
 * the track. A chosen primary or secondary replaces the control or companion before the ramp
 * is built. Alpha paints reach components through the role colors.
 *
 * @hide
 */
public final class AlphaPalette {
    public static final String STYLE_DAHLIA = "alpha_dahlia";
    public static final String STYLE_TOMATO = "alpha_tomato";
    public static final String STYLE_STORM = "alpha_storm";
    public static final String STYLE_SILHOUETTE = "alpha_silhouette";
    public static final String STYLE_SUNSET = "alpha_sunset";
    public static final String STYLE_SUMMER = "alpha_summer";
    public static final String STYLE_EVERGREEN = "alpha_evergreen";
    public static final String STYLE_SNOWFLAKE = "alpha_snowflake";
    public static final String STYLE_BLOSSOM = "alpha_blossom";
    public static final String STYLE_MISTY = "alpha_misty";
    public static final String STYLE_DANDELION = "alpha_dandelion";
    public static final String STYLE_KALEIDOSCOPE = "alpha_kaleidoscope";
    public static final String STYLE_DUSK = "alpha_dusk";
    public static final String STYLE_DASHBOARD = "alpha_dashboard";
    public static final String STYLE_MONET = "monet";

    /** Retired. Reads as {@link #STYLE_STORM}. */
    public static final String STYLE_GENTLE = "alpha_gentle";
    /** Retired. Reads as {@link #STYLE_SILHOUETTE}. */
    public static final String STYLE_HYBRID = "alpha_hybrid";
    /** Retired. Reads as {@link #STYLE_TOMATO}. */
    public static final String STYLE_VIVID = "alpha_vivid";
    /** Retired. Reads as {@link #STYLE_STORM}. */
    public static final String STYLE_PALE = "alpha_pale";

    public static final int DEFAULT_PRIMARY = 0xFF17477F;
    public static final int DEFAULT_SECONDARY = 0xFF175C43;

    private static final String THEME_ROLE_PREFIX = "alpha_";

    /**
     * The theme roles, as overlay names: the resources are {@code system_<name>_light} and
     * {@code _dark}. Each one defaults to the AOSP role it stands for, so Monet colors them with
     * no Alpha code; an Alpha palette fills all of them.
     */
    public static final String[] THEME_ROLES = {
            "alpha_page", "alpha_panel", "alpha_active", "alpha_on_active", "alpha_inset",
            "alpha_track", "alpha_line", "alpha_edge", "alpha_boundary", "alpha_text",
            "alpha_action_text",
            "alpha_category_title", "alpha_sub",
            "alpha_disabled", "alpha_control", "alpha_control_on_page",
            "alpha_control_on_highlighted_panel", "alpha_on_control",
            "alpha_switch_thumb",
            "alpha_on_control_on_page",
            "alpha_disabled_surface",
            "alpha_on_disabled_surface",
            "alpha_disabled_track",
            "alpha_on_disabled_track",
            "alpha_disabled_control",

            "alpha_companion", "alpha_on_companion", "alpha_status", "alpha_on_status",
            "alpha_chip", "alpha_on_chip", "alpha_ripple", "alpha_error", "alpha_on_error",
            "alpha_error_container", "alpha_on_error_container",
    };

    private static final int INK_DARK = 0xFF1B1B1B;
    private static final int INK_LIGHT = 0xFFFFFFFF;
    /**
     * Error is red on every sheet: the sheet's own red, or Material's error hue, in the palette's
     * weight. It starts at the control's L*, within these bounds, and moves away from the
     * surfaces until it reads.
     */
    private static final float ERROR_HUE = 26f;
    private static final float ERROR_CHROMA = 60f;
    private static final float ERROR_MIN_LIGHT_LSTAR = 30f;
    private static final float ERROR_MAX_LIGHT_LSTAR = 45f;
    private static final float ERROR_MIN_DARK_LSTAR = 60f;
    private static final float ERROR_MAX_DARK_LSTAR = 75f;
    private static final float ERROR_CONTAINER_CHROMA = 16f;

    // page, panel, inset, active, track, boundary, line,
    // control, controlOnPage, onControl, companion, onCompanion,
    // status, onStatus, text, sub, accent3, error: the sheet's red, or 0 when it has none
    private static final int PAGE = 0;
    private static final int PANEL = 1;
    private static final int INSET = 2;
    private static final int ACTIVE = 3;
    private static final int TRACK = 4;
    private static final int BOUNDARY = 5;
    private static final int LINE = 6;
    private static final int CONTROL = 7;
    private static final int CONTROL_ON_PAGE = 8;
    private static final int ON_CONTROL = 9;
    private static final int COMPANION = 10;
    private static final int ON_COMPANION = 11;
    private static final int STATUS = 12;
    private static final int ON_STATUS = 13;
    private static final int TEXT = 14;
    private static final int SUB = 15;
    private static final int ACCENT3 = 16;
    private static final int ERROR = 17;

    // The dark-theme control is the sheet's bright red: the light theme's #731A17 disappears
    // into the dark panel. The dark selected row is the sheet's deepest red; #720505 sits at the
    // dark panel's lightness.
    private static final int[] DAHLIA_LIGHT = {
            0xFFEAE9E5, 0xFFC7C3BE, 0xFFB4AE97, 0xFFA67974, 0xFFAEAAAA, 0xFF767060, 0xFFAEAAAA,
            0xFF731A17, 0xFF731A17, INK_LIGHT, 0xFFA69C79, INK_DARK,
            0xFFA69C79, INK_DARK, INK_DARK, INK_DARK, 0xFFA69C79, 0};
    private static final int[] DAHLIA_DARK = {
            0xFF050609, 0xFF444454, 0xFF252A36, 0xFF3F0C0D, 0xFF767060, 0xFFAEAAAA, 0xFF434E4E,
            0xFFD42828, 0xFFD42828, INK_LIGHT, 0xFFA69C79, INK_DARK,
            0xFFA69C79, INK_DARK, INK_LIGHT, 0xFFC7C3BE, 0xFFA69C79, 0};

    private static final int[] TOMATO_LIGHT = {
            0xFFF1F2F1, 0xFFCEC2B3, 0xFFA09A82, 0xFFF8C4AF, 0xFF9FA4AB, 0xFF6E6967, 0xFF9FA4AB,
            0xFFC02813, 0xFF982718, INK_LIGHT, 0xFF897D52, INK_LIGHT,
            0xFFBAC494, INK_DARK, INK_DARK, INK_DARK, 0xFF90344C, 0};
    private static final int[] TOMATO_DARK = {
            0xFF40281E, 0xFF5D4D3A, 0xFF40281E, 0xFF874F3F, 0xFF6E6967, 0xFF9FA4AB, 0xFF6E6967,
            0xFFE25A05, 0xFFD65E2E, INK_LIGHT, 0xFF8C8CB4, INK_DARK,
            0xFFF18A31, INK_DARK, INK_LIGHT, 0xFFCEC2B3, 0xFF90344C, 0};

    private static final int[] STORM_LIGHT = {
            0xFFF2F0E8, 0xFFCAC7B8, 0xFFB9C2CC, 0xFF99A4B4, 0xFF9CACAB, 0xFF5C5C5A, 0xFF99A4B4,
            0xFF3F5665, 0xFF1C343F, INK_LIGHT, 0xFFAC9C7C, INK_DARK,
            0xFFD4A8C0, INK_DARK, INK_DARK, INK_DARK, 0xFFD4A8C0, 0};
    private static final int[] STORM_DARK = {
            0xFF1E2B2B, 0xFF3C3C3E, 0xFF1C343F, 0xFF445C5B, 0xFF5C5C5A, 0xFF9CACAB, 0xFF5C5C5A,
            0xFF5C748C, 0xFF5C748C, INK_LIGHT, 0xFF74949D, INK_DARK,
            0xFFD4A8C0, INK_DARK, INK_LIGHT, 0xFFB9C2CC, 0xFFD4A8C0, 0};

    private static final int[] SILHOUETTE_LIGHT = {
            0xFFEDF1F2, 0xFFAEC0CB, 0xFF9EA2A8, 0xFF94BCDC, 0xFF7D8892, 0xFF465569, 0xFF9EA2A8,
            0xFF4C74A4, 0xFF355680, INK_LIGHT, 0xFF449CA4, INK_LIGHT,
            0xFF7C9C8C, INK_DARK, INK_DARK, INK_DARK, 0xFF283C74, 0};
    private static final int[] SILHOUETTE_DARK = {
            0xFF040404, 0xFF151D29, 0xFF2E3340, 0xFF243859, 0xFF465569, 0xFF7D8892, 0xFF7D8892,
            0xFF6589A8, 0xFF4C74A4, INK_LIGHT, 0xFF449CA4, INK_LIGHT,
            0xFF7C9C8C, INK_DARK, INK_LIGHT, 0xFF9C8C8E, 0xFF283C74, 0};

    // A light-theme field is the sheet's olive, a step darker than the cards: #D2C584 sits at
    // their lightness.
    private static final int[] SUNSET_LIGHT = {
            0xFFD7DCC8, 0xFFB0AC86, 0xFFB0AC86, 0xFFF7E380, 0xFF71776C, 0xFF565437, 0xFF71776C,
            0xFFA7500E, 0xFF806516, INK_LIGHT, 0xFF3C8474, INK_LIGHT,
            0xFF0454B4, INK_LIGHT, INK_DARK, INK_DARK, 0xFF0454B4, 0};
    private static final int[] SUNSET_DARK = {
            0xFF080A0A, 0xFF3F4D50, 0xFF061A32, 0xFF194777, 0xFF565437, 0xFF71776C, 0xFF3F4D50,
            0xFFEBB619, 0xFFC6870F, INK_DARK, 0xFF1A72B9, INK_LIGHT,
            0xFF0454B4, INK_LIGHT, INK_LIGHT, 0xFFD7DCC8, 0xFF0454B4, 0};

    private static final int[] SUMMER_LIGHT = {
            0xFFD9E9EF, 0xFFB2D0E3, 0xFF8CACCF, 0xFFC8ECF8, 0xFF8CACCF, 0xFF286187, 0xFFB2D0E3,
            0xFF285FAB, 0xFF3770BA, INK_LIGHT, 0xFF35848C, INK_LIGHT,
            0xFF4F9CA4, INK_LIGHT, INK_DARK, INK_DARK, 0xFF35848C, 0};
    private static final int[] SUMMER_DARK = {
            0xFF286187, 0xFF3B7498, 0xFF3D839E, 0xFF4F8BCC, 0xFF547CAF, 0xFF8CACCF, 0xFF547CAF,
            0xFF5C9BD4, 0xFF438EBB, INK_DARK, 0xFF53A4C1, INK_DARK,
            0xFF4F94AC, INK_LIGHT, INK_LIGHT, 0xFFB2D0E3, 0xFF53A4C1, 0};

    private static final int[] EVERGREEN_LIGHT = {
            0xFFEBF2F2, 0xFFDDECB7, 0xFFABC58A, 0xFFDEF187, 0xFF728E70, 0xFF426057, 0xFF728E70,
            0xFF145404, 0xFF527920, INK_LIGHT, 0xFF385C8C, INK_LIGHT,
            0xFF90B649, INK_DARK, INK_DARK, INK_DARK, 0xFF0E274E, 0};
    private static final int[] EVERGREEN_DARK = {
            0xFF040404, 0xFF112C33, 0xFF253012, 0xFF405F3A, 0xFF203F06, 0xFF426057, 0xFF112C33,
            0xFF9ADD3C, 0xFFB4C424, INK_DARK, 0xFF6FA1EA, INK_DARK,
            0xFF6CAE1E, INK_DARK, INK_LIGHT, 0xFFA4A497, 0xFF0E274E, 0};

    // The sheet is blues and slate grays, so the companion is the steel gray. The near white, the
    // dark ground and the reds are sampled from the photo, beyond the printed swatches.
    private static final int[] SNOWFLAKE_LIGHT = {
            0xFFF0FAFA, 0xFFC4D8EF, 0xFFA9BDD7, 0xFF97ADC8, 0xFF96A7BA, 0xFF576673, 0xFFA9BDD7,
            0xFF58718C, 0xFF51677F, INK_LIGHT, 0xFF6B7580, INK_LIGHT,
            0xFF869FBC, INK_DARK, INK_DARK, INK_DARK, 0xFF6B7580, 0xFFE70504};
    private static final int[] SNOWFLAKE_DARK = {
            0xFF1E1E14, 0xFF313B40, 0xFF2D302F, 0xFF51677F, 0xFF5C6368, 0xFF96A7BA, 0xFF404B53,
            0xFF869FBC, 0xFF97ADC8, INK_DARK, 0xFFA9BDD7, INK_DARK,
            0xFF96A7BA, INK_DARK, INK_LIGHT, 0xFFC4D8EF, 0xFFA9BDD7, 0xFFF10504};

    // Lilac blossom on warm browns. The vivid purples, the lavender white and the leaf teal are
    // sampled from the photo; the printed swatches are the muted ones.
    private static final int[] BLOSSOM_LIGHT = {
            0xFFFBEEEA, 0xFFDCD2E6, 0xFFBAA5B6, 0xFFD2A0DC, 0xFFA489A5, 0xFF6B4855, 0xFFBAA5B6,
            0xFF8C1E82, 0xFF74426B, INK_LIGHT, 0xFF5F4A32, INK_LIGHT,
            0xFFCC9885, INK_DARK, INK_DARK, INK_DARK, 0xFF3C5050, 0};
    private static final int[] BLOSSOM_DARK = {
            0xFF1B100E, 0xFF53383A, 0xFF2D201B, 0xFF74426B, 0xFF926F8F, 0xFFBAA5B6, 0xFF6B4855,
            0xFFD2A0DC, 0xFFB464BE, INK_DARK, 0xFFCC9885, INK_DARK,
            0xFFE5BCB8, INK_DARK, INK_LIGHT, 0xFFEAD2D3, 0xFF3C5050, 0};

    // The pallid sheet: mist over slate, moss and ochre, all low in chroma. The mist tones are
    // sampled from the photo.
    private static final int[] MISTY_LIGHT = {
            0xFFD2D2E6, 0xFFC8CBDC, 0xFFB4B4C8, 0xFFA5ABC1, 0xFFA5A8AE, 0xFF606875, 0xFFB4B4C8,
            0xFF606875, 0xFF505A64, INK_LIGHT, 0xFF747049, INK_LIGHT,
            0xFF92917E, INK_DARK, INK_DARK, INK_DARK, 0xFF917C41, 0};
    private static final int[] MISTY_DARK = {
            0xFF1B181C, 0xFF43484E, 0xFF2C2C2C, 0xFF606875, 0xFF505A64, 0xFFA5A8AE, 0xFF505A64,
            0xFFA5ABC1, 0xFFB4B4C8, INK_DARK, 0xFF92917E, INK_DARK,
            0xFFA09682, INK_DARK, INK_LIGHT, 0xFFC8CBDC, 0xFF917C41, 0};

    // The neutral sheet: black and white, with a warm mauve gray and the seed head's cream. The
    // pure grays are sampled from the photo. A cream fill vanishes on the light panel, so the
    // light theme's status is the warm taupe.
    private static final int[] DANDELION_LIGHT = {
            0xFFFAFAFA, 0xFFDCDCDC, 0xFFCCCBCB, 0xFFBEBEBE, 0xFFACACB4, 0xFF5B5C5C, 0xFFCCCBCB,
            0xFF343333, 0xFF242323, INK_LIGHT, 0xFF746464, INK_LIGHT,
            0xFF645C54, INK_LIGHT, INK_DARK, INK_DARK, 0xFFDCDCB8, 0};
    private static final int[] DANDELION_DARK = {
            0xFF0A0A0A, 0xFF242323, 0xFF101010, 0xFF5B5C5C, 0xFF464646, 0xFFA0A0A0, 0xFF343333,
            0xFFDCDCDC, 0xFFE3E4E3, INK_DARK, 0xFF9C9B9B, INK_DARK,
            0xFFDCDCB8, INK_DARK, INK_LIGHT, 0xFFBEBEBE, 0xFFDCDCB8, 0};

    // The neon sheet's blue, red and violet stay recognizable in both appearances. The light
    // control and companion are the deeper versions of the photo's electric blue and red; the
    // dark ones are brighter, chromatic partners that clear the navy panel. Violet owns the
    // status and third accent. The sheet has no near white, so the light page is derived from
    // its lavender. Earlier magenta and blue remain optional picker tones; the reference's
    // cyan can be offered only if it stays distinct from those blues in both appearances.
    private static final int[] KALEIDOSCOPE_LIGHT = {
            0xFFB6B2FC, 0xFFB6B2FC, 0xFF8C8CFA, 0xFFC391F9, 0xFF8C8CFA, 0xFF43486C, 0xFF8C8CFA,
            0xFF0055D8, 0xFF0055D8, INK_LIGHT, 0xFFA50000, INK_LIGHT,
            0xFF5749C6, INK_LIGHT, INK_DARK, INK_DARK, 0xFF5749C6, 0xFFE10505};
    private static final int[] KALEIDOSCOPE_DARK = {
            0xFF091E23, 0xFF043379, 0xFF0A2832, 0xFF5749C6, 0xFF275464, 0xFF6EC8FA, 0xFF43486C,
            0xFF238DFF, 0xFF238DFF, INK_DARK, 0xFFFF3838, INK_DARK,
            0xFF8768FF, INK_DARK, INK_LIGHT, 0xFFB6B2FC, 0xFF8768FF, 0xFFFA0000};

    // The pastel sheet: peach, pink and dusty blue, with mauves and the photo's aqua. Nothing on
    // it is darker than L* 44, so the dark page is derived and the dark cards are that dusky
    // blue. A fill at the pink cards' lightness vanishes, so light status is the sky blue.
    private static final int[] DUSK_LIGHT = {
            0xFFFBC7B9, 0xFFEEC4C0, 0xFFD7C0C5, 0xFFA0BFCE, 0xFFC5BFC7, 0xFF466E8C, 0xFFD7C0C5,
            0xFF487C98, 0xFF466E8C, INK_LIGHT, 0xFF8282A0, INK_DARK,
            0xFF79B3C6, INK_DARK, INK_DARK, INK_DARK, 0xFF64C8D2, 0};
    private static final int[] DUSK_DARK = {
            0xFF466E8C, 0xFF466E8C, 0xFF487C98, 0xFF487C98, 0xFF92899F, 0xFFD7C0C5, 0xFF5094AC,
            0xFFFEC2B0, 0xFFFBC7B9, INK_DARK, 0xFFAAE6E6, INK_DARK,
            0xFFE4A3A3, INK_DARK, INK_LIGHT, 0xFFFBC7B9, 0xFF64C8D2, 0};

    // The dashboard study (design/settings-dashboard-materials-2026-10-11), pinned: page, cards,
    // fields and plates, ink, sub, the row divider, accent and its label, companion and success.
    // The selected row starts from the study's accent tint on a card; track, boundary and error
    // are completed as for any sheet. The study has no third hue, so accent3 is the companion.
    private static final int[] DASHBOARD_LIGHT = {
            0xFFF5F7FB, 0xFFFFFFFF, 0xFFEDF2F8, 0xFFDDE6F2, 0xFFCCCCCC, 0xFF9DAAB5, 0xFFD2DBE2,
            0xFF245CAA, 0xFF245CAA, 0xFFFFFFFF, 0xFF654FA1, INK_LIGHT,
            0xFF176947, INK_LIGHT, 0xFF17212A, 0xFF52606D, 0xFF654FA1, 0};
    private static final int[] DASHBOARD_DARK = {
            0xFF0D1318, 0xFF18212A, 0xFF202C36, 0xFF27374C, 0xFF303030, 0xFF3A4650, 0xFF2A343C,
            0xFF75A9FF, 0xFF75A9FF, 0xFF09213E, 0xFFA990FF, INK_DARK,
            0xFF75DDB9, INK_DARK, 0xFFF0F4F7, 0xFFBEC7D0, 0xFFA990FF, 0};
    /** The study's card perimeter, light and dark. Decorative: it has no contrast floor. */
    private static final int[] DASHBOARD_EDGE = {0xFF9DAAB5, 0xFF3A4650};

    private static final int DISABLED = 18;
    private static final int ON_ACTIVE = 19;
    private static final int ON_CONTROL_ON_PAGE = 20;
    private static final int ON_TRACK = 21;
    private static final int DISABLED_SURFACE = 22;
    private static final int ON_DISABLED_SURFACE = 23;
    private static final int DISABLED_TRACK = 24;
    private static final int ON_DISABLED_TRACK = 25;
    /** A pinned sheet keeps these as drawn at standard contrast. */
    private static final int[] PINNED_INKS = {
            TEXT, SUB, LINE, CONTROL, CONTROL_ON_PAGE, COMPANION, STATUS};

    private static final double[] LABEL_CONTRAST = {4.5, 5.5, 7.0};
    /** Disabled labels read at this contrast on the page and on the panel. */
    public static final double DISABLED_CONTRAST = 4.5;
    private static final double[] CONTROL_CONTRAST = {3.0, 3.5, 4.5};
    /**
     * A selected row's fill against the panel, at every contrast level. Its radio carries the
     * state and its text rises with the level. A floor that rose too found no fill on the
     * palette's side of the panel at high contrast, and flipped it to near white or near black.
     */
    public static final double SELECTED_CONTRAST = 1.5;
    /**
     * A container's perimeter against the page and the panel: a step firmer than the divider.
     * Decorative, so it has no label or control floor.
     */
    private static final double EDGE_CONTRAST = 1.8;
    /**
     * A sheet's light ground at least this light and no more tinted than this is near white as
     * it stands: the loosest are Sunset's #D7DCC8 (L* 86.9) and Summer's #D9E9EF (chroma 11.8).
     */
    private static final float LIGHT_PAGE_MIN_LSTAR = 86f;
    private static final float LIGHT_PAGE_MAX_CHROMA = 12f;
    /** A light page derived from a ground that isn't near white: a trace of its hue. */
    private static final float LIGHT_PAGE_LSTAR = 95f;
    private static final float LIGHT_PAGE_CHROMA = 6f;
    /** The dark page is near black, not black: at least this L* and this chroma. */
    public static final float DARK_PAGE_MIN_LSTAR = 3f;
    public static final float DARK_PAGE_MIN_CHROMA = 3f;
    /**
     * The panel is a light tone in light theme and a dark tone in dark theme, with more of the
     * palette than the page but no more than this chroma. Preference rows and Settings dialogs
     * draw it, so a mid-tone or saturated sheet swatch would color every screen.
     */
    public static final float LIGHT_PANEL_MIN_LSTAR = 80f;
    public static final float LIGHT_PANEL_MAX_LSTAR = 90f;
    public static final float DARK_PANEL_MIN_LSTAR = 12f;
    public static final float DARK_PANEL_MAX_LSTAR = 25f;
    public static final float PANEL_MAX_CHROMA = 16f;
    /**
     * The inset is a recessed well: it may carry more color than the panel, but a saturated
     * swatch there colors every tray, tab and field (Kaleidoscope's light well was chroma 43).
     */
    public static final float INSET_MAX_CHROMA = 26f;
    /** Below this chroma a swatch has no hue worth keeping. */
    private static final float NEUTRAL_CHROMA = 1.5f;
    /**
     * A sheet swatch at least this chromatic, and inside the accent lightness band, can be
     * offered as a primary or secondary. Page, panel, ink and pastel fills sit outside it.
     */
    private static final float ACCENT_MIN_CHROMA = 14f;
    private static final float ACCENT_MIN_LSTAR = 22f;
    private static final float ACCENT_MAX_LSTAR = 70f;
    /**
     * How far apart two offered fills have to be, in CAM16-UCS, in the worse of light and dark.
     * The last slot of a one-hue sheet may sit at the floor and still be a different fill.
     */
    private static final float ACCENT_TONE_GAP = 6f;
    private static final float ACCENT_TONE_FLOOR = 4.5f;
    private static final int ACCENT_TONE_MIN = 5;
    private static final int ACCENT_TONE_MAX = 6;
    /** A fitted fill outside this band is a pastel, a near-black, or gray, not an accent. */
    private static final float ACCENT_FIT_MIN_CHROMA = 10f;
    private static final float ACCENT_FIT_MIN_LSTAR = 18f;
    private static final float ACCENT_FIT_MAX_LSTAR = 68f;
    /** A step louder than the sheet, still short of a neon the sheet does not have. */
    private static final float ACCENT_LOUDER_CAP = 56f;
    /** Lightness steps that can survive contrast fitting as separate fills. */
    private static final float[] ACCENT_LEVELS = {18f, 26f, 34f, 42f, 50f};
    private static final int[] ACCENT_INDEXES = {
            CONTROL, CONTROL_ON_PAGE, COMPANION, STATUS, ACCENT3, ACTIVE};

    /**
     * Authored accent pairs, independent of the quiet surface sheets above. Each row is
     * {stored choice key, light seed, dark seed}; the first two rows are the defaults.
     * Keys retain every previously offered choice so an upgrade keeps the user's selection.
     * The displayed swatch is resolved from the pair, never from the key. Both picker rows
     * use the same pair: choosing a red as companion must not turn it into a pink.
     *
     * Hues follow the reference photographs and their sheets. Dusk keeps gentler blue,
     * mauve and peach accents; its containers remain pastel. The four deliberately subdued
     * palettes keep their original sheets and resolver path.
     */
    private static final int[][] DAHLIA_ACCENTS = {
            {0xFF731A17, 0xFFC42024, 0xFFE92F32},
            {0xFFA69C79, 0xFF5C5120, 0xFFB6A039},
            {0xFFA50110, 0xFF9E0C28, 0xFFFF4860},
            {0xFF72631A, 0xFF8D7000, 0xFFC4A400},
            {0xFF352C00, 0xFF7D4816, 0xFFC47B2B}};
    private static final int[][] TOMATO_ACCENTS = {
            {0xFFC02813, 0xFFC02813, 0xFFF04A24},
            {0xFF897D52, 0xFF6D761D, 0xFFACBD38},
            {0xFF90344C, 0xFFB1285B, 0xFFE74F88},
            {0xFF874F3F, 0xFFA04C24, 0xFFD77A3C},
            {0xFF982718, 0xFF8F2013, 0xFFFF6B4A},
            {0xFFF18A31, 0xFFC15A00, 0xFFF18A31}};
    private static final int[][] SILHOUETTE_ACCENTS = {
            {0xFF4C74A4, 0xFF275FAB, 0xFF398BDF},
            {0xFF449CA4, 0xFF087D85, 0xFF21AFB8},
            {0xFF7C9C8C, 0xFF36745D, 0xFF55B78E},
            {0xFF003236, 0xFF00555C, 0xFF008D9A},
            {0xFF243859, 0xFF273F83, 0xFF5474C7},
            {0xFF4E72D5, 0xFF4E59C6, 0xFF7A81F5}};
    private static final int[][] SUNSET_ACCENTS = {
            {0xFFA7500E, 0xFFA66D00, 0xFFEBA612},
            {0xFF194777, 0xFF0454B4, 0xFF268CF0},
            {0xFF672D00, 0xFF854011, 0xFFD57624},
            {0xFF806516, 0xFF897100, 0xFFC9AA12},
            {0xFF392A00, 0xFF685518, 0xFFA48A31},
            {0xFF3C8474, 0xFF247C68, 0xFF35AA8A}};
    private static final int[][] SUMMER_ACCENTS = {
            {0xFF285FAB, 0xFF285FAB, 0xFF248DED},
            {0xFF35848C, 0xFF007A82, 0xFF12B7BE},
            {0xFF003236, 0xFF00585E, 0xFF009699},
            {0xFF004260, 0xFF00678C, 0xFF16ABD9},
            {0xFF36507C, 0xFF344C9C, 0xFF617ED9}};
    private static final int[][] EVERGREEN_ACCENTS = {
            {0xFF145404, 0xFF246B0B, 0xFF73C92A},
            {0xFF385C8C, 0xFF245CAA, 0xFF438DF0},
            {0xFF6CAE1E, 0xFF4F7C08, 0xFF9CCD27},
            {0xFF405F3A, 0xFF2E6240, 0xFF42A86C},
            {0xFF0063B9, 0xFF007499, 0xFF17AFE5}};
    private static final int[][] BLOSSOM_ACCENTS = {
            {0xFF8C1E82, 0xFF9D218E, 0xFFD74ACB},
            {0xFF5F4A32, 0xFF99552E, 0xFFDD894F},
            {0xFFB16242, 0xFFB15247, 0xFFDE7668},
            {0xFF9D6D30, 0xFF9D6D30, 0xFFD6A443},
            {0xFF318383, 0xFF147A70, 0xFF37AD9F},
            {0xFF74426B, 0xFF723F93, 0xFFA76CCD}};
    private static final int[][] KALEIDOSCOPE_ACCENTS = {
            {0xFF0055D8, 0xFF0055D8, 0xFF238DFF},
            {0xFFA50000, 0xFFA50000, 0xFFFF3838},
            {0xFF006EC8, 0xFF006EAA, 0xFF009DDC},
            {0xFF00276C, 0xFF3645C6, 0xFF576FF8},
            {0xFF8768FF, 0xFF693CCD, 0xFF9460FF},
            {0xFFA51989, 0xFFA51989, 0xFFE14CCC}};
    private static final int[][] DUSK_ACCENTS = {
            {0xFF487C98, 0xFF276C90, 0xFF469FCC},
            {0xFF8282A0, 0xFF755DA6, 0xFFAB83D8},
            {0xFFB36046, 0xFFB36046, 0xFFE78B6B},
            {0xFF006E76, 0xFF00787F, 0xFF37B3B8},
            {0xFF0080AC, 0xFF005F82, 0xFF25ABD5},
            {0xFF6F71B1, 0xFF555EB0, 0xFF8490DF}};
    // Only the study's accent and companion until the pairs are tuned for this palette.
    private static final int[][] DASHBOARD_ACCENTS = {
            {0xFF245CAA, 0xFF245CAA, 0xFF75A9FF},
            {0xFF654FA1, 0xFF654FA1, 0xFFA990FF}};

    private static int[][] authoredAccents(String palette) {
        switch (palette) {
            case STYLE_DAHLIA: return DAHLIA_ACCENTS;
            case STYLE_TOMATO: return TOMATO_ACCENTS;
            case STYLE_SILHOUETTE: return SILHOUETTE_ACCENTS;
            case STYLE_SUNSET: return SUNSET_ACCENTS;
            case STYLE_SUMMER: return SUMMER_ACCENTS;
            case STYLE_EVERGREEN: return EVERGREEN_ACCENTS;
            case STYLE_BLOSSOM: return BLOSSOM_ACCENTS;
            case STYLE_KALEIDOSCOPE: return KALEIDOSCOPE_ACCENTS;
            case STYLE_DUSK: return DUSK_ACCENTS;
            case STYLE_DASHBOARD: return DASHBOARD_ACCENTS;
            default: return null;
        }
    }

    private static int pairedAccent(int[][] pairs, int stored, int defaultRow, boolean night) {
        for (int[] pair : pairs) {
            if (stored != 0 && (stored & 0xFFFFFF) == (pair[0] & 0xFFFFFF)) {
                return pair[night ? 2 : 1];
            }
        }
        return pairs[defaultRow][night ? 2 : 1];
    }

    private AlphaPalette() {}

    public static final class Tokens {
        public final int page;
        public final int panel;
        /** Fields and other containers set into a panel. */
        public final int inset;
        public final int text;
        public final int secondary;
        /** Disabled labels and glyphs. A gray, not a sheet swatch. */
        public final int disabled;
        public final int divider;
        /** A container's perimeter. */
        public final int edge;
        public final int boundary;
        public final int track;
        public final int onActive;
        public final int onControlOnPage;
        public final int onTrack;
        public final int disabledSurface;
        public final int onDisabledSurface;
        public final int disabledTrack;
        public final int onDisabledTrack;
        /** Quieter paint for disabled handles and filled track segments, not label ink. */
        public final int disabledControl;

        /** Label on the primary fill. */
        public final int onStrong;
        /** Checked switch thumb. The label on the control. */
        public final int switchThumb;
        /** Label on the companion fill. */
        public final int onCompanion;
        public final int primary;
        public final int companion;
        public final int controlOnPage;
        public final int controlOnPanel;
        /** A control on a raised material's brighter satin face. */
        public final int controlOnHighlightedPanel;
        public final int companionOnTrack;
        public final int statusOnPage;
        /** Fill of an ordinary preference row. The panel. */
        public final int rowPanel;
        /** Fill of an active or selected preference row. */
        public final int selectedPanel;
        /** Status fill, and its label. */
        public final int statusChip;
        public final int onStatusChip;
        /** Control-hue chip fill, and its label. */
        public final int primaryChip;
        public final int onPrimaryChip;
        /** Red, derived from the palette's control and surfaces. Not taken from the sheet. */
        public final int error;
        public final int onError;
        /** Key color of the accent3 ramp. Not a widget fill. */
        public final int accent3;
        /** Minimum contrast of the completed foreground pairs. */
        public final double labelContrast;

        private Tokens(int page, int panel, int inset, int text, int secondary, int disabled,
                int divider, int boundary, int track, int onStrong, int switchThumb,
                int onCompanion, int primary,
                int companion, int controlOnPage, int controlOnPanel,
                int controlOnHighlightedPanel, int companionOnTrack,
                int statusOnPage, int rowPanel, int selectedPanel, int statusChip,
                int onStatusChip, int primaryChip, int onPrimaryChip, int error, int onError,
                int accent3, double labelContrast, int onActive, int onControlOnPage,
                int onTrack, int disabledSurface, int onDisabledSurface, int disabledTrack,
                int onDisabledTrack, int disabledControl, int edge) {
            this.page = page;
            this.panel = panel;
            this.inset = inset;
            this.text = text;
            this.secondary = secondary;
            this.disabled = disabled;
            this.divider = divider;
            this.edge = edge;
            this.boundary = boundary;
            this.track = track;
            this.onActive = onActive;
            this.onControlOnPage = onControlOnPage;
            this.onTrack = onTrack;
            this.disabledSurface = disabledSurface;
            this.onDisabledSurface = onDisabledSurface;
            this.disabledTrack = disabledTrack;
            this.onDisabledTrack = onDisabledTrack;
            this.disabledControl = disabledControl;

            this.onStrong = onStrong;
            this.switchThumb = switchThumb;
            this.onCompanion = onCompanion;
            this.primary = primary;
            this.companion = companion;
            this.controlOnPage = controlOnPage;
            this.controlOnPanel = controlOnPanel;
            this.controlOnHighlightedPanel = controlOnHighlightedPanel;
            this.companionOnTrack = companionOnTrack;
            this.statusOnPage = statusOnPage;
            this.rowPanel = rowPanel;
            this.selectedPanel = selectedPanel;
            this.statusChip = statusChip;
            this.onStatusChip = onStatusChip;
            this.primaryChip = primaryChip;
            this.onPrimaryChip = onPrimaryChip;
            this.error = error;
            this.onError = onError;
            this.accent3 = accent3;
            this.labelContrast = labelContrast;
        }
    }

    /** True when {@code style} leaves the Monet engine running. An absent value does. */
    public static boolean usesMonet(String style) {
        return TextUtils.isEmpty(style) || STYLE_MONET.equals(style);
    }

    /** @return null when Monet should keep painting. */
    public static Tokens resolve(Context context) {
        final AlphaThemeSettings.Selection selection = AlphaThemeSettings.read(
                context.getContentResolver(), context.getUserId());
        if (!selection.alphaPalette) {
            return null;
        }
        final boolean night = (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        final UiModeManager uiModeManager = context.getSystemService(UiModeManager.class);
        final float contrast = uiModeManager != null ? uiModeManager.getContrast() : 0f;
        return resolve(selection.palette, selection.primary, selection.companion, night,
                contrast);
    }

    /**
     * Persistent accent-choice keys, shared by primary and secondary; empty for Monet.
     * Resolve a key to display its swatch: the key itself is not the appearance's color.
     * Authored pairs offer five or six choices with the defaults first. Subdued palettes
     * keep their generated fan of sheet hues. Unrecognized keys select the role default.
     */
    public static int[] accentTones(String style) {
        if (usesMonet(style)) {
            return new int[0];
        }
        final String palette = canonical(style);
        final int[][] pairs = authoredAccents(palette);
        if (pairs != null) {
            final int[] tones = new int[pairs.length];
            for (int i = 0; i < pairs.length; i++) tones[i] = pairs[i][0];
            return tones;
        }
        final int[] light = sheet(palette, false);
        final int[] dark = sheet(palette, true);
        final int[] lightBeds = lightAccentBeds(light);
        final int[] darkBeds = darkAccentBeds(light, dark);
        final ArrayList<AccentChoice> chosen = new ArrayList<>();
        // On its own row the default keeps the night sheet's color. On the other row the same
        // seed is fitted into both appearances, which is a different dark chip.
        final int controlLight = lightAccent(light[CONTROL], lightBeds);
        final int controlDark = lightAccent(dark[CONTROL], darkBeds);
        addChoice(chosen, new AccentChoice(light[CONTROL], controlLight, controlDark,
                controlLight, lightAccent(light[CONTROL], darkBeds)));
        final int companionLight = lightAccent(light[COMPANION], lightBeds);
        final int companionDark = lightAccent(dark[COMPANION], darkBeds);
        addChoice(chosen, new AccentChoice(light[COMPANION], companionLight,
                lightAccent(light[COMPANION], darkBeds), companionLight, companionDark));
        final ArrayList<Integer> extra = new ArrayList<>();
        for (int[] appearance : new int[][] {light, dark}) {
            for (int index : ACCENT_INDEXES) {
                final int color = 0xFF000000 | appearance[index];
                if (accentWeight(color)) {
                    extra.add(color);
                }
            }
        }
        while (chosen.size() < ACCENT_TONE_MAX) {
            int best = 0;
            float bestGap = ACCENT_TONE_GAP;
            boolean found = false;
            for (int color : extra) {
                if (hasChoice(chosen, color)) {
                    continue;
                }
                final AccentChoice candidate = fittedChoice(color, lightBeds, darkBeds);
                if (!fittedAccent(candidate.primaryLight) || !fittedAccent(candidate.primaryDark)) {
                    continue;
                }
                final float gap = nearestChoice(chosen, candidate);
                if (gap > bestGap) {
                    bestGap = gap;
                    best = color;
                    found = true;
                }
            }
            if (!found) {
                break;
            }
            chosen.add(fittedChoice(best, lightBeds, darkBeds));
        }
        if (chosen.size() < ACCENT_TONE_MAX) {
            synthesizeAccents(chosen, light, dark, lightBeds, darkBeds, ACCENT_TONE_GAP, false);
        }
        if (chosen.size() < ACCENT_TONE_MIN) {
            synthesizeAccents(chosen, light, dark, lightBeds, darkBeds, ACCENT_TONE_FLOOR, true);
        }
        sortChoices(chosen);
        final int[] tones = new int[chosen.size()];
        for (int i = 0; i < tones.length; i++) {
            tones[i] = chosen.get(i).seed;
        }
        return tones;
    }

    /** Stable key of the authored primary default. Zero also selects this pair. */
    public static int defaultPrimaryTone(String style) {
        if (usesMonet(style)) {
            return 0;
        }
        final int[][] pairs = authoredAccents(canonical(style));
        return pairs != null ? pairs[0][0]
                : 0xFF000000 | sheet(canonical(style), false)[CONTROL];
    }

    /** Stable key of the authored secondary default. Zero also selects this pair. */
    public static int defaultSecondaryTone(String style) {
        if (usesMonet(style)) {
            return 0;
        }
        final int[][] pairs = authoredAccents(canonical(style));
        return pairs != null ? pairs[1][0]
                : 0xFF000000 | sheet(canonical(style), false)[COMPANION];
    }

    /** True when {@code color} is one of {@link #accentTones}. */
    public static boolean isAccentTone(String style, int color) {
        final int rgb = color & 0xFFFFFF;
        for (int tone : accentTones(style)) {
            if ((tone & 0xFFFFFF) == rgb) {
                return true;
            }
        }
        return false;
    }

    /**
     * Complete the preset at the requested contrast. Authored accent pairs share their
     * appearance-specific seed on both picker rows. Subdued palettes retain their sheet
     * defaults and generated choices. An unrecognized stored key selects the role default.
     * Accent selection never changes the surface sheet.
     */
    public static Tokens resolve(String style, int primary, int secondary, boolean night,
            float contrast) {
        final String palette = canonical(style);
        final int[] base = sheet(palette, night);
        final int[] light = sheet(palette, false);
        final int[] authored = Arrays.copyOf(base, base.length);
        final int[][] pairs = authoredAccents(palette);
        if (pairs != null) {
            authored[CONTROL] = pairedAccent(pairs, primary, 0, night);
            authored[CONTROL_ON_PAGE] = authored[CONTROL];
            authored[COMPANION] = pairedAccent(pairs, secondary, 1, night);
        } else {
            final int[] tones = accentTones(palette);
            final int customPrimary = customAccent(tones, primary, defaultPrimaryTone(palette));
            final int customSecondary = customAccent(tones, secondary, defaultSecondaryTone(palette));
            if (customPrimary != 0) {
                authored[CONTROL] = customPrimary;
                authored[CONTROL_ON_PAGE] = customPrimary;
            }
            if (customSecondary != 0) authored[COMPANION] = customSecondary;
        }
        final boolean pinned = STYLE_DASHBOARD.equals(palette);
        final int lightPage = lightPage(light[PAGE]);
        final int page = pinned ? authored[PAGE]
                : night ? darkPage(authored[PAGE], lightPage) : lightPage;
        final int panel = pinned ? authored[PANEL] : panel(authored[PANEL], night);
        final int level = contrastLevel(contrast);
        final int[] sheet = complete(authored, page, panel, night, level, pairs != null, pinned);
        if (pinned && level == 0) {
            // The drawn label belongs to the drawn accent; a chosen companion keeps its ink.
            if (sheet[CONTROL] == base[CONTROL]) sheet[ON_CONTROL] = base[ON_CONTROL];
            if (sheet[CONTROL_ON_PAGE] == base[CONTROL]) sheet[ON_CONTROL_ON_PAGE] = base[ON_CONTROL];
        }
        final int onControl = sheet[ON_CONTROL];
        return new Tokens(
                page,
                panel,
                sheet[INSET],
                sheet[TEXT],
                sheet[SUB],
                sheet[DISABLED],
                sheet[LINE],
                sheet[BOUNDARY],
                sheet[TRACK],
                onControl,
                accentThumb(sheet[CONTROL], night, level),
                sheet[ON_COMPANION],
                sheet[CONTROL],
                sheet[COMPANION],
                sheet[CONTROL_ON_PAGE],
                sheet[CONTROL],
                fitAccent(sheet[CONTROL], new int[]{panel,
                                mix(panel, night ? 255 : 0, 20)},
                        CONTROL_CONTRAST[level] + 0.5, LABEL_CONTRAST[level], pairs != null),
                sheet[COMPANION],
                sheet[STATUS],
                panel,
                sheet[ACTIVE],
                sheet[STATUS],
                sheet[ON_STATUS],
                sheet[CONTROL],
                onControl,
                error(sheet[ERROR], sheet[CONTROL], page, panel, sheet[INSET], night, level),
                night ? 0xFF000000 : 0xFFFFFFFF,
                sheet[ACCENT3],
                LABEL_CONTRAST[level], sheet[ON_ACTIVE], sheet[ON_CONTROL_ON_PAGE],
                sheet[ON_TRACK], sheet[DISABLED_SURFACE], sheet[ON_DISABLED_SURFACE],
                sheet[DISABLED_TRACK], sheet[ON_DISABLED_TRACK],
                neutral(new int[]{sheet[DISABLED_TRACK]}, 1.5 + level * 0.1,
                        night ? 88 : 158),
                pinned ? DASHBOARD_EDGE[night ? 1 : 0]
                        : neutral(new int[]{page, panel}, EDGE_CONTRAST + level * 0.25,
                                night ? 100 : 160));
    }

    /**
     * Retired ids resolve as their successors: Gentle and Pale as Storm, Hybrid as Silhouette,
     * Vivid as Tomato. Anything else is returned unchanged.
     */
    private static String canonical(String style) {
        if (STYLE_GENTLE.equals(style) || STYLE_PALE.equals(style)) {
            return STYLE_STORM;
        }
        if (STYLE_HYBRID.equals(style)) {
            return STYLE_SILHOUETTE;
        }
        if (STYLE_VIVID.equals(style)) {
            return STYLE_TOMATO;
        }
        return style;
    }

    private static int[] sheet(String style, boolean night) {
        switch (style) {
            case STYLE_DAHLIA:
                return night ? DAHLIA_DARK : DAHLIA_LIGHT;
            case STYLE_TOMATO:
                return night ? TOMATO_DARK : TOMATO_LIGHT;
            case STYLE_STORM:
                return night ? STORM_DARK : STORM_LIGHT;
            case STYLE_SILHOUETTE:
                return night ? SILHOUETTE_DARK : SILHOUETTE_LIGHT;
            case STYLE_SUNSET:
                return night ? SUNSET_DARK : SUNSET_LIGHT;
            case STYLE_SUMMER:
                return night ? SUMMER_DARK : SUMMER_LIGHT;
            case STYLE_EVERGREEN:
                return night ? EVERGREEN_DARK : EVERGREEN_LIGHT;
            case STYLE_SNOWFLAKE:
                return night ? SNOWFLAKE_DARK : SNOWFLAKE_LIGHT;
            case STYLE_BLOSSOM:
                return night ? BLOSSOM_DARK : BLOSSOM_LIGHT;
            case STYLE_MISTY:
                return night ? MISTY_DARK : MISTY_LIGHT;
            case STYLE_DANDELION:
                return night ? DANDELION_DARK : DANDELION_LIGHT;
            case STYLE_KALEIDOSCOPE:
                return night ? KALEIDOSCOPE_DARK : KALEIDOSCOPE_LIGHT;
            case STYLE_DUSK:
                return night ? DUSK_DARK : DUSK_LIGHT;
            case STYLE_DASHBOARD:
                return night ? DASHBOARD_DARK : DASHBOARD_LIGHT;
            default:
                return night ? TOMATO_DARK : TOMATO_LIGHT;
        }
    }

    /**
     * @return the stored color when it is an offered accent and not this role's authored
     *         default, otherwise 0. Zero means the sheet seed stays.
     */
    private static int customAccent(int[] tones, int stored, int roleDefault) {
        if (stored == 0 || roleDefault == 0) {
            return 0;
        }
        final int color = stored | 0xFF000000;
        if ((color & 0xFFFFFF) == (roleDefault & 0xFFFFFF)) {
            return 0;
        }
        for (int tone : tones) {
            if ((tone & 0xFFFFFF) == (color & 0xFFFFFF)) {
                return tone | 0xFF000000;
            }
        }
        return 0;
    }

    /** Light, standard-contrast beds a control is fitted against. Independent of the accent. */
    private static int[] lightAccentBeds(int[] light) {
        return new int[] {
                lightPage(light[PAGE]),
                panel(light[PANEL], false),
                bed(light[INSET], false),
                0xFFCCCCCC};
    }

    /** Dark beds. A tone has to stay distinct here as well as in light. */
    private static int[] darkAccentBeds(int[] light, int[] dark) {
        return new int[] {
                darkPage(dark[PAGE], lightPage(light[PAGE])),
                panel(dark[PANEL], true),
                bed(dark[INSET], true),
                0xFF303030};
    }

    /** The fill this seed becomes on those beds. Same solver the control and companion use. */
    private static int lightAccent(int seed, int[] beds) {
        return fit(seed, beds, CONTROL_CONTRAST[0], LABEL_CONTRAST[0], 0);
    }

    private static boolean accentWeight(int color) {
        if (color == INK_DARK || color == INK_LIGHT) {
            return false;
        }
        if ((color & 0xFFFFFF) == 0 || (color & 0xFFFFFF) == 0xFFFFFF) {
            return false;
        }
        final float lstar = CamUtils.lstarFromInt(color);
        return Cam.fromInt(color).getChroma() >= ACCENT_MIN_CHROMA
                && lstar >= ACCENT_MIN_LSTAR && lstar <= ACCENT_MAX_LSTAR;
    }

    /**
     * A seed and the chip each row paints. A default keeps the night sheet's color on its own
     * row. The same seed on the other row is fitted in both appearances.
     */
    private static final class AccentChoice {
        final int seed;
        final int primaryLight;
        final int primaryDark;
        final int secondaryLight;
        final int secondaryDark;

        AccentChoice(int seed, int primaryLight, int primaryDark, int secondaryLight,
                int secondaryDark) {
            this.seed = seed | 0xFF000000;
            this.primaryLight = primaryLight;
            this.primaryDark = primaryDark;
            this.secondaryLight = secondaryLight;
            this.secondaryDark = secondaryDark;
        }
    }

    private static void addChoice(ArrayList<AccentChoice> choices, AccentChoice choice) {
        if (!hasChoice(choices, choice.seed)) {
            choices.add(choice);
        }
    }

    /** A seed that is not a role default paints the same fitted fill on either row. */
    private static AccentChoice fittedChoice(int seed, int[] lightBeds, int[] darkBeds) {
        final int fittedLight = lightAccent(seed, lightBeds);
        final int fittedDark = lightAccent(seed, darkBeds);
        return new AccentChoice(seed, fittedLight, fittedDark, fittedLight, fittedDark);
    }

    private static boolean hasChoice(ArrayList<AccentChoice> choices, int color) {
        final int rgb = color & 0xFFFFFF;
        for (AccentChoice choice : choices) {
            if ((choice.seed & 0xFFFFFF) == rgb) {
                return true;
            }
        }
        return false;
    }

    private static float hueDistance(float a, float b) {
        final float distance = Math.abs(a - b) % 360f;
        return Math.min(distance, 360f - distance);
    }

    /** CAM16-UCS distance. Hue on a gray does not count as a different color. */
    private static float camDistance(int a, int b) {
        final Cam first = Cam.fromInt(a);
        final Cam second = Cam.fromInt(b);
        final float j = first.getJstar() - second.getJstar();
        final float astar = first.getAstar() - second.getAstar();
        final float bstar = first.getBstar() - second.getBstar();
        return (float) Math.sqrt(j * j + astar * astar + bstar * bstar);
    }

    /**
     * How close this choice lands to one already offered. Both rows count, and so does the
     * worse appearance: a chip that matches another entry on either list is not a new tone.
     */
    private static float nearestChoice(ArrayList<AccentChoice> chosen, AccentChoice candidate) {
        float nearest = Float.MAX_VALUE;
        for (AccentChoice existing : chosen) {
            nearest = Math.min(nearest, Math.min(
                    Math.min(camDistance(candidate.primaryLight, existing.primaryLight),
                            camDistance(candidate.primaryDark, existing.primaryDark)),
                    Math.min(camDistance(candidate.secondaryLight, existing.secondaryLight),
                            camDistance(candidate.secondaryDark, existing.secondaryDark))));
        }
        return nearest;
    }

    /** The fitted fill is an accent: chromatic, and neither a pastel nor a near-black. */
    private static boolean fittedAccent(int color) {
        if ((color & 0xFFFFFF) == 0 || (color & 0xFFFFFF) == 0xFFFFFF) {
            return false;
        }
        final float lstar = CamUtils.lstarFromInt(color);
        return Cam.fromInt(color).getChroma() >= ACCENT_FIT_MIN_CHROMA
                && lstar >= ACCENT_FIT_MIN_LSTAR && lstar <= ACCENT_FIT_MAX_LSTAR;
    }

    /**
     * Fill remaining accent slots with tone steps of the sheet's own hues. Pastels donate a
     * hue and are not offered themselves. A louder chroma of that hue is tried when lightness
     * steps land on the same fill. {@code clearerStep} adds one further step, used only when a
     * one-hue sheet is still short of five.
     */
    private static void synthesizeAccents(ArrayList<AccentChoice> chosen, int[] light, int[] dark,
            int[] lightBeds, int[] darkBeds, float gap, boolean clearerStep) {
        final ArrayList<float[]> anchors = new ArrayList<>();
        for (int[] appearance : new int[][] {light, dark}) {
            for (int index : ACCENT_INDEXES) {
                final int color = 0xFF000000 | appearance[index];
                if (color == INK_DARK || color == INK_LIGHT || (color & 0xFFFFFF) == 0) {
                    continue;
                }
                final Cam cam = Cam.fromInt(color);
                if (cam.getChroma() < 10f) {
                    continue;
                }
                boolean merged = false;
                for (float[] anchor : anchors) {
                    if (hueDistance(anchor[0], cam.getHue()) <= 18f) {
                        if (cam.getChroma() > anchor[1]) {
                            anchor[0] = cam.getHue();
                            anchor[1] = Math.min(cam.getChroma(), 84f);
                        }
                        merged = true;
                        break;
                    }
                }
                if (!merged) {
                    anchors.add(new float[] {cam.getHue(), Math.min(cam.getChroma(), 84f)});
                }
            }
        }
        if (anchors.isEmpty()) {
            final Cam cam = Cam.fromInt(light[CONTROL]);
            anchors.add(new float[] {cam.getHue(), Math.max(cam.getChroma(), 16f)});
        }
        boolean progressed = true;
        for (int pass = 0; pass < 8 && chosen.size() < ACCENT_TONE_MAX && progressed; pass++) {
            progressed = false;
            for (float[] anchor : anchors) {
                if (chosen.size() >= ACCENT_TONE_MAX) {
                    break;
                }
                int best = 0;
                float bestGap = gap;
                boolean found = false;
                final float louder = Math.min(ACCENT_LOUDER_CAP, Math.max(anchor[1] + 18f, 34f));
                final float clearer = Math.min(ACCENT_LOUDER_CAP, anchor[1] + 32f);
                final float quieter = Math.max(18f, anchor[1] - 16f);
                final float[] chromas;
                if (clearerStep) {
                    // A one-hue sheet may need a softer step as well as a louder one.
                    chromas = new float[] {quieter, anchor[1], louder,
                            (louder + clearer) / 2f, clearer};
                } else if (louder - anchor[1] >= 8f) {
                    chromas = new float[] {anchor[1], louder};
                } else {
                    chromas = new float[] {anchor[1]};
                }
                for (float chroma : chromas) {
                    for (float lstar : ACCENT_LEVELS) {
                        int tone = Cam.getInt(anchor[0], chroma, lstar);
                        if (!synthesizedUsable(tone, anchor[0])) {
                            tone = Cam.getInt(anchor[0], chroma * 0.7f, lstar);
                        }
                        if (!synthesizedUsable(tone, anchor[0]) || hasChoice(chosen, tone)) {
                            continue;
                        }
                        final AccentChoice candidate = fittedChoice(tone, lightBeds, darkBeds);
                        if (!fittedAccent(candidate.primaryLight)
                                || !fittedAccent(candidate.primaryDark)) {
                            continue;
                        }
                        final float distance = nearestChoice(chosen, candidate);
                        if (distance > bestGap) {
                            bestGap = distance;
                            best = tone;
                            found = true;
                        }
                    }
                }
                if (found) {
                    chosen.add(fittedChoice(best, lightBeds, darkBeds));
                    progressed = true;
                }
            }
        }
    }

    private static boolean synthesizedUsable(int tone, float hue) {
        final Cam cam = Cam.fromInt(tone);
        return cam.getChroma() >= ACCENT_MIN_CHROMA - 2f
                && hueDistance(cam.getHue(), hue) <= 28f;
    }

    /** Hue order of the light fill, lightest of a hue first, so the list reads as a fan. */
    private static void sortChoices(ArrayList<AccentChoice> choices) {
        for (int i = 1; i < choices.size(); i++) {
            final AccentChoice choice = choices.get(i);
            int j = i;
            while (j > 0 && fittedOrder(choices.get(j - 1).primaryLight, choice.primaryLight) > 0) {
                choices.set(j, choices.get(j - 1));
                j--;
            }
            choices.set(j, choice);
        }
    }

    private static int fittedOrder(int a, int b) {
        final float hueA = Cam.fromInt(a).getHue();
        final float hueB = Cam.fromInt(b).getHue();
        if (hueDistance(hueA, hueB) > 8f && Float.compare(hueA, hueB) != 0) {
            return Float.compare(hueA, hueB);
        }
        return Float.compare(CamUtils.lstarFromInt(b), CamUtils.lstarFromInt(a));
    }

    /**
     * The light theme's page: near white with a trace of the palette. A sheet's lightest swatch
     * can be a pale color rather than a near white.
     */
    private static int lightPage(int swatch) {
        final Cam cam = Cam.fromInt(swatch);
        final float lstar = CamUtils.lstarFromInt(swatch);
        if (lstar >= LIGHT_PAGE_MIN_LSTAR && cam.getChroma() <= LIGHT_PAGE_MAX_CHROMA) {
            return swatch;
        }
        return Cam.getInt(cam.getHue(), Math.min(cam.getChroma(), LIGHT_PAGE_CHROMA),
                Math.max(lstar, LIGHT_PAGE_LSTAR));
    }

    /**
     * The dark theme's page: near black with a trace of the palette, as the light page is near
     * white with one. It sits no further from black than the light page sits from white, and
     * carries no more chroma, but it is never black: at least {@link #DARK_PAGE_MIN_LSTAR} and
     * {@link #DARK_PAGE_MIN_CHROMA}. The hue is the sheet's dark ground, or the light page's where
     * that ground is neutral, so a neutral sheet keeps a neutral dark page. A sheet's darkest
     * swatch can be a mid-dark, strongly tinted color, or pure black.
     */
    private static int darkPage(int swatch, int lightPage) {
        final Cam cam = Cam.fromInt(swatch);
        final float lstar = CamUtils.lstarFromInt(swatch);
        // A light page whiter than L* 97 would mirror into black; the floor wins.
        final float maxLstar = Math.max(100f - CamUtils.lstarFromInt(lightPage),
                DARK_PAGE_MIN_LSTAR);
        final float maxChroma = Cam.fromInt(lightPage).getChroma();
        final float minChroma = Math.min(DARK_PAGE_MIN_CHROMA, maxChroma);
        if (lstar >= DARK_PAGE_MIN_LSTAR && lstar <= maxLstar
                && cam.getChroma() >= minChroma && cam.getChroma() <= maxChroma) {
            return swatch;
        }
        final float hue = cam.getChroma() >= NEUTRAL_CHROMA
                ? cam.getHue() : Cam.fromInt(lightPage).getHue();
        return Cam.getInt(hue, Math.max(minChroma, Math.min(cam.getChroma(), maxChroma)),
                Math.max(DARK_PAGE_MIN_LSTAR, Math.min(lstar, maxLstar)));
    }

    /**
     * The panel: the sheet's swatch in its hue, within {@link #LIGHT_PANEL_MIN_LSTAR} to
     * {@link #LIGHT_PANEL_MAX_LSTAR} in light theme, {@link #DARK_PANEL_MIN_LSTAR} to
     * {@link #DARK_PANEL_MAX_LSTAR} in dark theme, and no more than {@link #PANEL_MAX_CHROMA}.
     * A swatch inside those bounds is kept.
     */
    private static int panel(int swatch, boolean night) {
        final Cam cam = Cam.fromInt(swatch);
        final float lstar = CamUtils.lstarFromInt(swatch);
        final float minLstar = night ? DARK_PANEL_MIN_LSTAR : LIGHT_PANEL_MIN_LSTAR;
        final float maxLstar = night ? DARK_PANEL_MAX_LSTAR : LIGHT_PANEL_MAX_LSTAR;
        if (lstar >= minLstar && lstar <= maxLstar && cam.getChroma() <= PANEL_MAX_CHROMA) {
            return swatch;
        }
        return Cam.getInt(cam.getHue(), Math.min(cam.getChroma(), PANEL_MAX_CHROMA),
                Math.max(minLstar, Math.min(lstar, maxLstar)));
    }

    /**
     * Final 8-bit colors, solved against the surfaces that actually host them. A pinned sheet's
     * inset is its own, and at standard contrast its inks and accents are as drawn.
     */
    private static int[] complete(int[] authored, int page, int panel, boolean night,
            int level, boolean chromaticAccents, boolean pinned) {
        final int[] c = java.util.Arrays.copyOf(authored, 26);
        final double label = LABEL_CONTRAST[level];
        final double state = CONTROL_CONTRAST[level];
        c[PAGE] = page;
        c[PANEL] = panel;
        // Keep authored inset hue, but remove mid-tone beds that swallow controls and text.
        c[INSET] = pinned ? authored[INSET] : inset(authored[INSET], night);
        // Track hue must not compete with the progress/control hue.
        c[TRACK] = night ? 0xFF303030 : 0xFFCCCCCC;
        final int[] beds = {page, panel, c[INSET], c[TRACK]};
        c[TEXT] = neutral(beds, label, night ? 250 : 18);
        c[SUB] = neutral(beds, label, night ? 215 : 55);
        c[BOUNDARY] = neutral(beds, state, night ? 160 : 90);
        c[LINE] = neutral(new int[]{page, panel}, 1.5 + level * 0.25, night ? 90 : 170);
        c[ACTIVE] = fit(authored[ACTIVE], new int[]{panel}, SELECTED_CONTRAST, label, c[TEXT]);
        c[CONTROL] = fitAccent(authored[CONTROL], beds, state, label, chromaticAccents);
        c[ON_CONTROL] = ink(c[CONTROL]);
        c[CONTROL_ON_PAGE] = fitAccent(authored[CONTROL_ON_PAGE], new int[]{page, panel},
                state, label, chromaticAccents);
        c[ON_CONTROL_ON_PAGE] = ink(c[CONTROL_ON_PAGE]);
        c[COMPANION] = fitAccent(authored[COMPANION], beds, state, label, chromaticAccents);
        c[ON_COMPANION] = ink(c[COMPANION]);
        c[STATUS] = fit(authored[STATUS], new int[]{page, panel}, 1.3,
                label, 0);
        c[ON_STATUS] = ink(c[STATUS]);
        c[ON_ACTIVE] = c[TEXT];
        c[ON_TRACK] = neutral(new int[]{c[TRACK]}, label, night ? 250 : 18);
        c[DISABLED_SURFACE] = night ? 0xFF353535 : 0xFFD0D0D0;
        c[DISABLED_TRACK] = night ? 0xFF282828 : 0xFFD5D5D5;
        c[DISABLED] = neutral(beds, label, night ? 170 : 110);
        c[ON_DISABLED_SURFACE] = neutral(new int[]{c[DISABLED_SURFACE]}, label,
                night ? 170 : 110);
        c[ON_DISABLED_TRACK] = neutral(new int[]{c[DISABLED_TRACK], page, panel},
                Math.max(label, state), night ? 170 : 110);
        if (pinned && level == 0) {
            for (int index : PINNED_INKS) c[index] = authored[index];
            c[ON_ACTIVE] = c[TEXT];
            c[ACTIVE] = fit(authored[ACTIVE], new int[]{panel}, SELECTED_CONTRAST, label, c[TEXT]);
            c[ON_CONTROL] = ink(c[CONTROL]);
            c[ON_CONTROL_ON_PAGE] = ink(c[CONTROL_ON_PAGE]);
            c[ON_COMPANION] = ink(c[COMPANION]);
            c[ON_STATUS] = ink(c[STATUS]);
        }
        return c;
    }

    /**
     * Checked switch handle. Same hue as the control it sits on: the nearest lighter accent
     * by day, the nearest darker accent at night, that still separates from the track. A
     * colorless control stays a gray step, not a new hue. Labels use {@link #ink}.
     */
    private static int accentThumb(int control, boolean night, int level) {
        final Cam cam = Cam.fromInt(control);
        final float hue = cam.getHue();
        final float chroma = cam.getChroma();
        final float start = CamUtils.lstarFromInt(control);
        final boolean colored = chroma >= 8f;
        final float keep = colored ? Math.max(8f, chroma * 0.45f) : 0f;
        final double floor = CONTROL_CONTRAST[level];
        int minimum = 0;
        for (float delta = 8f; delta <= 86f; delta += 1f) {
            final float target = night ? start - delta : start + delta;
            if (target < 8f || target > 94f) {
                break;
            }
            final int color = Cam.getInt(hue, chroma, target);
            final int rgb = color & 0xFFFFFF;
            if (rgb == 0 || rgb == 0xFFFFFF) {
                continue;
            }
            if (colored && Cam.fromInt(color).getChroma() < keep) {
                continue;
            }
            final double ratio = ColorUtils.calculateContrast(color, control);
            if (minimum == 0 && ratio >= CONTROL_CONTRAST[0]) {
                minimum = color;
            }
            if (ratio >= floor) {
                return color;
            }
        }
        if (minimum != 0) {
            return minimum;
        }
        final float fallback = night ? Math.max(12f, start - 32f) : Math.min(88f, start + 32f);
        return Cam.getInt(hue, chroma, fallback);
    }

    /** Opaque neutral ink, never a sampled palette hue. */
    private static int ink(int background) {
        return ColorUtils.calculateContrast(0xFFFFFFFF, background)
                >= ColorUtils.calculateContrast(0xFF000000, background)
                ? 0xFFFFFFFF : 0xFF000000;
    }

    private static boolean clears(int color, int[] backgrounds, double floor) {
        for (int background : backgrounds) {
            if (ColorUtils.calculateContrast(color, background) < floor) return false;
        }
        return true;
    }

    private static int neutral(int[] backgrounds, double floor, int preferred) {
        int best = 0;
        int distance = 256;
        for (int v = 0; v <= 255; v++) {
            final int color = 0xFF000000 | v << 16 | v << 8 | v;
            if (Math.abs(v - preferred) < distance && clears(color, backgrounds, floor)) {
                best = color;
                distance = Math.abs(v - preferred);
            }
        }
        if (distance == 256) throw new IllegalArgumentException("No neutral foreground");
        return best;
    }

    /** Integer mixing is reproducible in the host audit, including channel rounding. */
    private static int mix(int seed, int endpoint, int amount) {
        int result = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            final int channel = (((seed >> shift) & 255) * (255 - amount)
                    + endpoint * amount + 127) / 255;
            result |= channel << shift;
        }
        return result;
    }

    /** bed()'s lightness, which keeps the well recessed, at no more than the inset's chroma. */
    private static int inset(int seed, boolean night) {
        final int bed = bed(seed, night);
        final Cam cam = Cam.fromInt(bed);
        if (cam.getChroma() <= INSET_MAX_CHROMA) {
            return bed;
        }
        return Cam.getInt(cam.getHue(), INSET_MAX_CHROMA, CamUtils.lstarFromInt(bed));
    }

    private static int bed(int seed, boolean night) {
        for (int amount = 0; amount <= 255; amount++) {
            final int color = mix(seed, night ? 0 : 255, amount);
            final double luminance = ColorUtils.calculateLuminance(color);
            if (night ? luminance <= 0.07 : luminance >= 0.45) return color;
        }
        throw new IllegalArgumentException("No inset surface");
    }

    /**
     * Keep the authored accent when it clears both floors. Otherwise move its perceptual
     * lightness, retaining hue and requesting its original chroma within the sRGB gamut.
     * Mixing white into a dark red makes pink; changing lightness this way keeps it red.
     * Neutral labels may switch between black and white. Surface and subdued-palette fitting
     * deliberately retain the older solver. Higher accessibility contrast still wins.
     */
    private static int fitAccent(int seed, int[] backgrounds, double floor, double label,
            boolean chromatic) {
        if (!chromatic) return fit(seed, backgrounds, floor, label, 0);
        if (clears(seed, backgrounds, floor)
                && ColorUtils.calculateContrast(ink(seed), seed) >= label) return seed;
        final Cam cam = Cam.fromInt(seed);
        final float start = CamUtils.lstarFromInt(seed);
        for (float delta = 0.5f; delta <= 100f; delta += 0.5f) {
            for (int direction : new int[]{-1, 1}) {
                final float lightness = start + direction * delta;
                if (lightness < 0f || lightness > 100f) continue;
                final int color = Cam.getInt(cam.getHue(), cam.getChroma(), lightness);
                if (clears(color, backgrounds, floor)
                        && ColorUtils.calculateContrast(ink(color), color) >= label) return color;
            }
        }
        // Only pathological contrast/bed combinations reach the neutral endpoint search.
        return fit(seed, backgrounds, floor, label, 0);
    }

    /**
     * Smallest mix toward a neutral endpoint that meets both the fill/bed and ink/fill floors.
     * A nonzero fixedInk keeps a selected row compatible with ordinary preference content.
     */
    private static int fit(int seed, int[] backgrounds, double floor, double label, int fixedInk) {
        for (int amount = 0; amount <= 255; amount++) {
            for (int endpoint : new int[]{0, 255}) {
                final int color = mix(seed, endpoint, amount);
                final int foreground = fixedInk != 0 ? fixedInk : ink(color);
                if (clears(color, backgrounds, floor)
                        && ColorUtils.calculateContrast(foreground, color) >= label) return color;
            }
        }
        throw new IllegalArgumentException("No fill/foreground pair");
    }

    /** Standard, medium, or high, from the system contrast in [-1, 1]. */
    private static int contrastLevel(float contrast) {
        if (contrast >= 0.75f) {
            return 2;
        }
        return contrast >= 0.25f ? 1 : 0;
    }

    /**
     * Opaque color for a system dynamic-color resource. {@code name} is the overlay token
     * without the {@code system_} prefix or the {@code _light}/{@code _dark} suffix.
     * Accent and neutral ramps follow the appearance. Role colors follow {@code night}.
     */
    public static int overlayColor(String name, boolean night, Tokens light, Tokens dark) {
        if (name.startsWith(THEME_ROLE_PREFIX)) {
            return themeRoleColor(name.substring(THEME_ROLE_PREFIX.length()),
                    night ? dark : light, night);
        }
        final int shade = paletteShade(name);
        if (shade >= 0) {
            final Tokens appearance = night ? dark : light;
            final int key;
            if (name.startsWith("neutral1")) {
                key = appearance.page;
            } else if (name.startsWith("neutral")) {
                key = appearance.track;
            } else if (name.startsWith("accent1")) {
                key = appearance.primary;
            } else if (name.startsWith("accent3")) {
                key = appearance.accent3;
            } else {
                key = appearance.companion;
            }
            final Cam cam = Cam.fromInt(key);
            return tone(cam.getHue(), cam.getChroma(), shade);
        }
        return roleColor(name, night ? dark : light, night);
    }

    private static int themeRoleColor(String role, Tokens tokens, boolean night) {
        switch (role) {
            case "page":
                return tokens.page;
            case "panel":
                return tokens.panel;
            case "active":
                return tokens.selectedPanel;
            case "on_active":
                return tokens.onActive;
            case "inset":
                return tokens.inset;
            case "track":
                return tokens.track;
            case "line":
                return tokens.divider;
            case "edge":
                return tokens.edge;
            case "boundary":
                return tokens.boundary;
            case "category_title":
            case "text":
            case "action_text":
                return tokens.text;
            case "sub":
                return tokens.secondary;
            case "disabled":
                return tokens.disabled;
            case "control":
                return tokens.controlOnPanel;
            case "control_on_page":
                return tokens.controlOnPage;
            case "control_on_highlighted_panel":
                return tokens.controlOnHighlightedPanel;
            case "on_control":
                return tokens.onStrong;
            case "on_control_on_page":
                return tokens.onControlOnPage;
            case "disabled_surface":
                return tokens.disabledSurface;
            case "on_disabled_surface":
                return tokens.onDisabledSurface;
            case "disabled_track":
                return tokens.disabledTrack;
            case "on_disabled_track":
                return tokens.onDisabledTrack;
            case "disabled_control":
                return tokens.disabledControl;
            case "switch_thumb":
                return tokens.switchThumb;
            case "companion":
                return tokens.companionOnTrack;
            case "on_companion":
                return tokens.onCompanion;
            case "status":
                return tokens.statusChip;
            case "on_status":
                return tokens.onStatusChip;
            case "chip":
                return tokens.primaryChip;
            case "on_chip":
                return tokens.onPrimaryChip;
            case "ripple":
                return night ? 0x33FFFFFF : 0x1F000000;
            case "error":
            case "on_error":
            case "error_container":
            case "on_error_container":
                return errorColor(role, tokens, night);
            default:
                throw new IllegalArgumentException("Unknown theme role " + role);
        }
    }

    private static int paletteShade(String name) {
        if (!(name.startsWith("accent") || name.startsWith("neutral"))) {
            return -1;
        }
        final int split = name.lastIndexOf('_');
        if (split < 0 || split >= name.length() - 1) {
            return -1;
        }
        try {
            return Integer.parseInt(name.substring(split + 1));
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    /** Shade N at tone 100 - N / 10: 0 is white, 500 is tone 50, 1000 is black. */
    private static int tone(float hue, float chroma, int shade) {
        return Cam.getInt(hue, chroma, Math.max(0f, Math.min(100f, 100f - shade / 10f)));
    }

    private static int roleColor(String name, Tokens tokens, boolean night) {
        if (name.contains("error")) {
            return errorColor(name, tokens, night);
        }
        switch (name) {
            case "primary":
            case "primary_dim":
            case "primary_fixed":
            case "primary_fixed_dim":
            case "control_activated":
            case "theme_app":
                return tokens.controlOnPanel;
            case "on_primary":
            case "on_primary_fixed":
            case "on_primary_fixed_variant":
            case "on_theme_app":
                return tokens.onStrong;
            case "on_secondary":
            case "on_tertiary":
            case "on_secondary_fixed":
            case "on_tertiary_fixed":
            case "on_secondary_fixed_variant":
            case "on_tertiary_fixed_variant":
                return tokens.onCompanion;
            case "primary_container":
                return tokens.selectedPanel;
            case "secondary_container":
                // M3 draws slider and progress tracks, tonal buttons and selected chips here.
                // They stay the track swatch; status belongs to tertiary_container.
                return tokens.track;
            case "tertiary_container":
                return tokens.statusOnPage;
            case "control_highlight":
                // The ripple. Translucent, as in Monet, so a foreground ripple keeps its content.
                return night ? 0x33FFFFFF : 0x1F000000;
            case "on_primary_container":
                return tokens.onActive;
            case "on_secondary_container":
                return tokens.onTrack;
            case "on_tertiary_container":
                return tokens.onStatusChip;
            case "on_surface":
            case "on_background":
            case "clock_hour":
            case "clock_minute":
            case "weather_temp":
            case "on_shade_active":
            case "on_shade_inactive":
                return tokens.text;
            case "inverse_primary":
                return inversePrimary(tokens, night);
            case "palette_key_color_primary":
            case "brand_a":
            case "brand_c":
                return tokens.primary;
            case "secondary":
            case "secondary_dim":
            case "secondary_fixed":
            case "secondary_fixed_dim":
            case "tertiary":
            case "tertiary_dim":
            case "tertiary_fixed":
            case "tertiary_fixed_dim":
            case "palette_key_color_secondary":
            case "palette_key_color_tertiary":
            case "clock_second":
            case "theme_app_ring":
            case "theme_notif":
            case "brand_b":
            case "brand_d":
                return tokens.companion;
            case "background":
                return tokens.page;
            case "surface":
            case "surface_dim":
            case "surface_container":
            case "surface_container_low":
            case "surface_container_lowest":
            case "surface_tint":
            case "overview_background":
            case "under_surface":
            case "shade_inactive":
            case "shade_disabled":
            case "surface_effect_0":
            case "surface_effect_1":
            case "surface_effect_2":
            case "surface_effect_3":
            case "surface_effect_0_fallback":
                return tokens.page;
            case "surface_bright":
            case "surface_container_high":
            case "widget_background":
            case "shade_active":
                return tokens.panel;
            case "surface_variant":
                return tokens.track;
            case "surface_container_highest":
                return tokens.inset;
            case "on_surface_variant":
            case "control_normal":
            case "on_shade_active_variant":
            case "on_shade_inactive_variant":
            case "palette_key_color_neutral":
                return tokens.secondary;
            case "outline":
                return tokens.boundary;
            case "outline_variant":
            case "palette_key_color_neutral_variant":
                return tokens.divider;
            case "inverse_surface":
                return tokens.text;
            case "inverse_on_surface":
            case "text_primary_inverse":
            case "text_primary_inverse_disable_only":
                return ink(tokens.text);
            case "text_hint_inverse":
            case "text_secondary_and_tertiary_inverse":
            case "text_secondary_and_tertiary_inverse_disabled":
                return night ? 0xFF303030 : 0xFFDEDEDE;
            case "scrim":
            case "shadow":
                return 0xFF000000;
            default:
                break;
        }
        if (name.startsWith("on_")) {
            return tokens.text;
        }
        if (name.contains("outline")) {
            return tokens.divider;
        }
        if (name.contains("surface") || name.contains("background")) {
            return tokens.page;
        }
        return tokens.controlOnPanel;
    }

    /** Neutral ink on the inverse surface. */
    private static int inversePrimary(Tokens tokens, boolean night) {
        return ink(tokens.text);
    }

    /**
     * The error red for this sheet: at the control's L*, kept within
     * {@link #ERROR_MIN_LIGHT_LSTAR}–{@link #ERROR_MAX_LIGHT_LSTAR} in light theme and
     * {@link #ERROR_MIN_DARK_LSTAR}–{@link #ERROR_MAX_DARK_LSTAR} in dark theme, where it still
     * reads as red and its ink reads on it, then away from the surfaces until it reads on the page
     * and the panel, as well as the inset field. A near-black or near-white control would otherwise
     * give maroon or pink.
     */
    private static int error(int red, int control, int page, int panel, int inset,
            boolean night, int level) {
        final float hue = red != 0 ? Cam.fromInt(red).getHue() : ERROR_HUE;
        final float chroma = red != 0 ? Cam.fromInt(red).getChroma() : ERROR_CHROMA;
        final float controlLstar = CamUtils.lstarFromInt(control);
        float lstar = night
                ? Math.max(ERROR_MIN_DARK_LSTAR, Math.min(controlLstar, ERROR_MAX_DARK_LSTAR))
                : Math.max(ERROR_MIN_LIGHT_LSTAR, Math.min(controlLstar, ERROR_MAX_LIGHT_LSTAR));
        for (; lstar >= 0f && lstar <= 100f; lstar += night ? 1f : -1f) {
            final int color = Cam.getInt(hue, chroma, lstar);
            if (ColorUtils.calculateContrast(color, page) >= LABEL_CONTRAST[level]
                    && ColorUtils.calculateContrast(color, panel) >= CONTROL_CONTRAST[level]
                    && ColorUtils.calculateContrast(color, inset) >= CONTROL_CONTRAST[level]
                    && ColorUtils.calculateContrast(night ? 0xFF000000 : 0xFFFFFFFF, color)
                            >= LABEL_CONTRAST[level]) {
                return color;
            }
        }
        return night ? INK_LIGHT : INK_DARK;
    }

    /** Containers are the error hue near the page's end of the scale; their label is the text. */
    private static int errorColor(String name, Tokens tokens, boolean night) {
        if (name.contains("on_error")) {
            return name.contains("container") ? tokens.text : tokens.onError;
        }
        if (name.contains("container")) {
            return Cam.getInt(ERROR_HUE, ERROR_CONTAINER_CHROMA, night ? 25f : 90f);
        }
        return tokens.error;
    }
}
