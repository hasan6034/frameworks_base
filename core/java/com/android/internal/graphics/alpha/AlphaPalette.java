/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.graphics.alpha;

import android.app.UiModeManager;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.text.TextUtils;

import com.android.internal.graphics.ColorUtils;
import com.android.internal.graphics.cam.Cam;
import com.android.internal.graphics.cam.CamUtils;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Alpha color tokens. Dahlia, Ember, Storm, Silhouette, Evergreen, Snowflake, Dandelion,
 * Kaleidoscope, Dashboard, Dune, Horizon, Nordic, Ocean, Olive, Titanium and Bourbon use this
 * palette. Monet does not.
 *
 * <p>Each palette is curated: a page for each appearance, three container neutrals (a lighter
 * and a darker gray, then a tint) and three accents, each with the companion chosen for it. The
 * user picks a palette, one of its accents and one of its {@link #BACKGROUNDS}: a page and the
 * surfaces on it, paired so that no page meets surfaces of its own shade. The companion follows
 * the accent. The page and the surfaces hold at every contrast level. Completion pairs
 * neutral foregrounds with those surfaces and fits the accents to them at the system contrast
 * level. One accent serves filled controls and marks on the selected material. Its minimum
 * visibility has a fixed minimum; higher contrast darkens white-foreground fills where possible
 * and strengthens neutral text and boundaries. A field sits a step
 * into its neutral, a selected row is the accent tinted into it, and success is one green for
 * every palette. Normal prefers white foregrounds wherever they read; stronger contrast darkens their shared
 * accent where its state-bearing surfaces allow it. Text, thumbs and icons use the same ink. Fitting requests the authored hue and chroma
 * while moving lightness within the available gamut.
 *
 * <p>Dashboard's first neutral and first accent are a design study's colors. On that
 * neutral the palette is pinned: at standard contrast its inks, edge and accents hold as drawn.
 * Higher contrast, and Dashboard's other neutrals, complete the inks and accents against the
 * surfaces, as for any palette.
 *
 * <p>Retired ids resolve as their successors: Tomato, Vivid and Sunset as Ember; Cobalt and
 * Summer as Ocean; Verdant as Evergreen; Gentle, Pale and Misty as Storm; Hybrid as Silhouette;
 * Blossom as Dahlia; Dusk as Snowflake.
 *
 * <p>The public {@code system_accent*} and {@code system_neutral*} shades stay ordinary tonal
 * palettes, shade N at tone 100 - N / 10, because apps pick shades by index. The ramp key is
 * the appearance's control, companion, page and track: accent1 the control, accent2 and accent3
 * the companion, neutral1 the page, neutral2 the track. Alpha paints reach components through
 * the role colors.
 *
 * @hide
 */
public final class AlphaPalette {
    public static final String STYLE_DAHLIA = "alpha_dahlia";
    public static final String STYLE_EMBER = "alpha_ember";
    public static final String STYLE_STORM = "alpha_storm";
    public static final String STYLE_SILHOUETTE = "alpha_silhouette";
    public static final String STYLE_EVERGREEN = "alpha_evergreen";
    public static final String STYLE_SNOWFLAKE = "alpha_snowflake";
    public static final String STYLE_DANDELION = "alpha_dandelion";
    public static final String STYLE_KALEIDOSCOPE = "alpha_kaleidoscope";
    public static final String STYLE_DASHBOARD = "alpha_dashboard";
    public static final String STYLE_DUNE = "alpha_dune";
    public static final String STYLE_HORIZON = "alpha_horizon";
    public static final String STYLE_NORDIC = "alpha_nordic";
    public static final String STYLE_OCEAN = "alpha_ocean";
    public static final String STYLE_OLIVE = "alpha_olive";
    public static final String STYLE_TITANIUM = "alpha_titanium";
    public static final String STYLE_BOURBON = "alpha_bourbon";
    public static final String STYLE_MONET = "monet";

    /** Every Alpha palette, in the order Display offers them. */
    public static final String[] PALETTES = {
            STYLE_DAHLIA, STYLE_EMBER, STYLE_STORM, STYLE_SILHOUETTE, STYLE_EVERGREEN,
            STYLE_SNOWFLAKE, STYLE_DANDELION, STYLE_KALEIDOSCOPE, STYLE_DASHBOARD,
            STYLE_DUNE, STYLE_HORIZON, STYLE_NORDIC, STYLE_OCEAN, STYLE_OLIVE,
            STYLE_TITANIUM, STYLE_BOURBON};

    /** Retired. Reads as {@link #STYLE_OCEAN}. */
    public static final String STYLE_COBALT = "alpha_cobalt";
    /** Retired. Reads as {@link #STYLE_EVERGREEN}. */
    public static final String STYLE_VERDANT = "alpha_verdant";
    /** Retired. Reads as {@link #STYLE_EMBER}. */
    public static final String STYLE_TOMATO = "alpha_tomato";
    /** Retired. Reads as {@link #STYLE_OCEAN}. */
    public static final String STYLE_SUMMER = "alpha_summer";
    /** Retired. Reads as {@link #STYLE_EMBER}. */
    public static final String STYLE_SUNSET = "alpha_sunset";
    /** Retired. Reads as {@link #STYLE_DAHLIA}. */
    public static final String STYLE_BLOSSOM = "alpha_blossom";
    /** Retired. Reads as {@link #STYLE_STORM}. */
    public static final String STYLE_MISTY = "alpha_misty";
    /** Retired. Reads as {@link #STYLE_SNOWFLAKE}. */
    public static final String STYLE_DUSK = "alpha_dusk";
    /** Retired. Reads as {@link #STYLE_STORM}. */
    public static final String STYLE_GENTLE = "alpha_gentle";
    /** Retired. Reads as {@link #STYLE_SILHOUETTE}. */
    public static final String STYLE_HYBRID = "alpha_hybrid";
    /** Retired. Reads as {@link #STYLE_EMBER}. */
    public static final String STYLE_VIVID = "alpha_vivid";
    /** Retired. Reads as {@link #STYLE_STORM}. */
    public static final String STYLE_PALE = "alpha_pale";

    /**
     * Accent keys retired by a palette revision, each with the key now in its slot. The palettes
     * that replaced Cobalt and Verdant take theirs.
     */
    private static final int[][] RETIRED_ACCENTS = {
            // Dahlia
            {0xBD1A20, 0xB8181E}, {0x9E0C28, 0x7A0F18},
            // Ember
            {0xC83F4F, 0x9E3D1C},
            // Silhouette
            {0x275FAB, 0x225294}, {0x006A71, 0x00636A}, {0x4954C1, 0x3B46AD},
            // Cobalt, now Ocean
            {0x1859D9, 0x006B78}, {0x0075BA, 0x007566}, {0x7040D8, 0x14528A},
            // Evergreen, and Verdant, now Evergreen
            {0x2E6240, 0x1F613B}, {0x00814B, 0x246B0B}, {0x007D70, 0x1F613B},
            {0x687B00, 0x477100},
            // Snowflake
            {0xC2AFE3, 0xF0B4C8},
            // Dandelion
            {0x626262, 0x635C54},
            // Dashboard
            {0x654FA1, 0x8A5800}, {0x006F72, 0x006E5A},
    };

    /** The accent every palette shared before palettes had their own. */
    public static final int DEFAULT_PRIMARY = 0xFF17477F;
    /** Container neutrals per palette: a lighter gray, a darker gray, a tint. */
    public static final int NEUTRALS = 3;

    /**
     * The backgrounds, one choice: a page and the surfaces on it (cards, rows, dialogs). Black
     * is {@code #000000} at night and the palette's own page by day. The pairs, in order: black
     * with soft gray or tinted surfaces, dark gray with soft gray or tinted, soft gray with dark
     * gray, tinted with tinted.
     */
    public static final int BACKGROUNDS = 6;
    public static final int BACKGROUND_BLACK_SOFT = 0;
    public static final int BACKGROUND_BLACK_TINTED = 1;
    public static final int BACKGROUND_DARK_SOFT = 2;
    public static final int BACKGROUND_DARK_TINTED = 3;
    public static final int BACKGROUND_SOFT_DARK = 4;
    public static final int BACKGROUND_TINTED = 5;

    private static final int PAGE_BLACK = 0;
    private static final int PAGE_DEEP = 1;
    private static final int PAGE_SOFT = 2;
    private static final int PAGE_TINTED = 3;
    /** Each background's page and container neutral (0 soft gray, 1 deep gray, 2 tinted). */
    private static final int[][] BACKGROUND_PAIRS = {
            {PAGE_BLACK, 0}, {PAGE_BLACK, 2}, {PAGE_DEEP, 0}, {PAGE_DEEP, 2}, {PAGE_SOFT, 1},
            {PAGE_TINTED, 2}};
    /** How much of its tinted neutral washes the palette's page into the tinted page. */
    private static final float[] TINTED_PAGE = {.38f, .32f};
    /** A page's least L* step to its surfaces: today's thinnest, Dashboard's white day cards. */
    private static final double SURFACE_STEP = 2.8;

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
            "alpha_on_control_on_page",
            "alpha_disabled_surface",
            "alpha_on_disabled_surface",
            "alpha_disabled_track",
            "alpha_on_disabled_track",
            "alpha_disabled_control",

            "alpha_companion", "alpha_on_companion", "alpha_status", "alpha_on_status",
            "alpha_chip", "alpha_on_chip", "alpha_ripple", "alpha_error", "alpha_on_error",
            "alpha_error_container", "alpha_on_error_container",

            "alpha_accent", "alpha_mark", "alpha_on_mark", "alpha_glass_mark",
            "alpha_on_glass_mark",
    };

    private static final int INK_DARK = 0xFF1B1B1B;
    private static final int INK_LIGHT = 0xFFFFFFFF;
    /**
     * Error is red in every palette: Material's error hue, in the palette's weight. It starts at the control's L*, within these bounds, and moves away from the
     * surfaces until it reads.
     */
    private static final float ERROR_HUE = 26f;
    private static final float ERROR_CHROMA = 60f;
    private static final float ERROR_MIN_LIGHT_LSTAR = 30f;
    private static final float ERROR_MAX_LIGHT_LSTAR = 45f;
    private static final float ERROR_MIN_DARK_LSTAR = 60f;
    private static final float ERROR_MAX_DARK_LSTAR = 75f;
    private static final float ERROR_CONTAINER_CHROMA = 16f;

    // Positions in a completed palette.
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
    private static final int DISABLED = 16;
    private static final int ON_ACTIVE = 17;
    private static final int ON_CONTROL_ON_PAGE = 18;
    private static final int ON_TRACK = 19;
    private static final int DISABLED_SURFACE = 20;
    private static final int ON_DISABLED_SURFACE = 21;
    private static final int DISABLED_TRACK = 22;
    private static final int ON_DISABLED_TRACK = 23;
    private static final double[] LABEL_CONTRAST = {4.5, 5.5, 7.0};
    /**
     * Minimum for a dark foreground on the curated accent, in APCA Lc; a white one has its own
     * floor below. Higher contrast prefers the targets below where darkening the shared accent
     * preserves state visibility. Neutral content text has its own contrast ladder above.
     */
    private static final double FILL_LABEL_LC = 54.0;
    private static final double[] PREFERRED_FILL_LABEL_LC = {54.0, 67.5, 75.0};
    /**
     * White's floor on a fill, in APCA Lc. Lc measures lightness alone. A gray parts from white by
     * nothing else, so white needs {@link #GRAY_WHITE_LABEL_LC} on it at any hue. A saturated
     * fill also parts from white by its color, and how much depends on the color: red, orange,
     * blue and violet carry white with less, yellow, green and cyan need more. Between gray and
     * saturated the floor runs from the one to the other.
     */
    private static final double GRAY_WHITE_LABEL_LC = 60.0;
    private static final float GRAY_CHROMA = 15f;
    private static final float SATURATED_CHROMA = 40f;
    /**
     * White's floor on a saturated fill by its CAM16 hue: hue and floor pairs around the circle,
     * read with straight lines between them. The last pair is the first one round again.
     */
    private static final float[][] WHITE_LABEL_LC_BY_HUE = {
            {30f, 40f},     // red
            {60f, 40f},     // orange
            {75f, 62f},     // amber
            {105f, 62f},    // yellow and gold
            {125f, 55f},    // green
            {220f, 55f},    // cyan
            {240f, 40f},    // blue
            {390f, 40f},    // violet and pink, back to red
    };
    /** The dark label: near black, with a little of the fill's hue. */
    private static final float DARK_LABEL_LSTAR = 10f;
    private static final float DARK_LABEL_CHROMA = 12f;
    /** Contrast the dark label's tint may cost against black, in Lc. */
    private static final double DARK_LABEL_TINT_LC = 2.5;
    /** A shared accent must remain identifiable on its actual state-bearing surfaces. */
    private static final double ACCENT_CONTRAST = 3.0;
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
    /** A field's step into its neutral, away from the page. The Dashboard study's. */
    private static final float INSET_STEP = 5f;
    /** Below this chroma a neutral has no hue for its field to keep; the page's is used. */
    private static final float NEUTRAL_CHROMA = 1.5f;
    /** How much of the accent tints a selected row before it is fitted against the panel. */
    private static final float SELECTED_TINT = 0.15f;
    /** Atmos's tonal button: the authored accent over the backdrop, at its overlay's coat. */
    private static final double ATMOS_TONAL = 0.14;
    /** The label floor of the highest contrast level that draws a glass glow. */
    private static final double GLOW_LABEL = LABEL_CONTRAST[LABEL_CONTRAST.length - 2];
    /** Glass pages already fitted, by palette, accent, background, appearance and glass. */
    private static final Map<String, Integer> GLASS_PAGES = Collections.synchronizedMap(
            new LinkedHashMap<String, Integer>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Integer> eldest) {
                    return size() > 64;
                }
            });

    /** Success, the Dashboard study's green, in every palette: day, then night. */
    private static final int[] SUCCESS = {0xFF176947, 0xFF75DDB9};

    /**
     * One palette, every pair day then night: the page; three container neutrals, lighter,
     * darker and tinted, a neutral optionally followed by its own field; and three accents, each
     * a primary followed by its companion.
     */
    private static final class Palette {
        final int[] page;
        final int[][] neutrals;
        final int[][] accents;

        Palette(int[] page, int[][] neutrals, int[][] accents) {
            this.page = page;
            this.neutrals = neutrals;
            this.accents = accents;
        }
    }

    // Crimson with olive gold, dark red (oxblood) with bronze, antique gold with dark red,
    // on warm gray with a khaki tint.
    private static final Palette DAHLIA = new Palette(
            new int[] {0xFFFFF8F4, 0xFF120F0C},
            new int[][] {
                    {0xFFF5EEE9, 0xFF332F29}, {0xFFE9E1DA, 0xFF25211C}, {0xFFEDE3CC, 0xFF3C341C}},
            new int[][] {
                    {0xFFB8181E, 0xFFDE2428, 0xFF5C5120, 0xFFB8A238},
                    {0xFF7A0F18, 0xFFC01820, 0xFF7D4816, 0xFFC47B2B},
                    {0xFF755D00, 0xFFC4A400, 0xFF7A0F18, 0xFFC01820}});
    // Vermilion with amber, terracotta rust with olive leaf, molten amber with copper,
    // on warm stone with a clay tint.
    private static final Palette EMBER = new Palette(
            new int[] {0xFFFAF8F6, 0xFF130E0C},
            new int[][] {
                    {0xFFF0EEEB, 0xFF332E2A}, {0xFFE3DEDA, 0xFF241F1C}, {0xFFEDDDCF, 0xFF463126}},
            new int[][] {
                    {0xFFCB3B19, 0xFFFA6035, 0xFFA26900, 0xFFDC9F25},
                    {0xFF9E3D1C, 0xFFE26A3B, 0xFF546118, 0xFFA6B844},
                    {0xFFAE6500, 0xFFF5AC26, 0xFFB44825, 0xFFEA7950}});
    // Subdued: slate with driftwood bronze, steel with sand, ochre with slate,
    // on pure grays and a slate tint.
    private static final Palette STORM = new Palette(
            new int[] {0xFFFBF9F9, 0xFF0F1011},
            new int[][] {
                    {0xFFEFEFEF, 0xFF2F2F2F}, {0xFFE2E2E2, 0xFF222222}, {0xFFE0E4EA, 0xFF2C363E}},
            new int[][] {
                    {0xFF3F5665, 0xFF72879B, 0xFF7A5C3C, 0xFFC49B72},
                    {0xFF376E9B, 0xFF528AB7, 0xFF736953, 0xFFAC9C7C},
                    {0xFF7A5F18, 0xFFA89054, 0xFF3F5665, 0xFF72879B}});
    // Midnight blue with warm brass, abyssal teal with ice steel, twilight indigo with teal,
    // on cool gray, near black at night.
    private static final Palette SILHOUETTE = new Palette(
            new int[] {0xFFFAF9FB, 0xFF0C1013},
            new int[][] {
                    {0xFFEEEFF2, 0xFF2A3034}, {0xFFE0E3E6, 0xFF1D2226}, {0xFFDEE4F1, 0xFF283648}},
            new int[][] {
                    {0xFF225294, 0xFF4484D6, 0xFF7D6020, 0xFFC9A44C},
                    {0xFF00636A, 0xFF1FAAB3, 0xFF3E5E7E, 0xFF7CA3C7},
                    {0xFF3B46AD, 0xFF727CF0, 0xFF00636A, 0xFF1FAAB3}});
    // Alpine pine with sky blue, deep spruce with cedar gold, lichen moss with navy,
    // on pine gray with a pine tint.
    private static final Palette EVERGREEN = new Palette(
            new int[] {0xFFF9F9F8, 0xFF0C1110},
            new int[][] {
                    {0xFFEFEFEE, 0xFF2A3130}, {0xFFE1E3E2, 0xFF1C2322}, {0xFFD9E7E2, 0xFF1F3A33}},
            new int[][] {
                    {0xFF246B0B, 0xFF68C224, 0xFF245CAA, 0xFF4890F0},
                    {0xFF1F613B, 0xFF3DB06D, 0xFF875614, 0xFFD6993A},
                    {0xFF477100, 0xFF9CCD27, 0xFF344C9C, 0xFF7693F0}});
    // Pastel: ice with lavender, light sakura pink with ice blue, sage with slate blue,
    // on gray with an ice tint, and a softer night page.
    private static final Palette SNOWFLAKE = new Palette(
            new int[] {0xFFF8F9FA, 0xFF202329},
            new int[][] {
                    {0xFFF0F0F0, 0xFF393C41}, {0xFFE0E0E0, 0xFF2C2F34}, {0xFFE3E8EF, 0xFF323C49}},
            new int[][] {
                    {0xFFAAC5E8, 0xFFA6C7EE, 0xFF9D8DBB, 0xFFB8A6D7},
                    {0xFFF0B4C8, 0xFFF4B8CC, 0xFF879EBB, 0xFFA6C7EE},
                    {0xFFB3CCB9, 0xFFB7D5BF, 0xFF879EBB, 0xFFA3B9D5}});
    // Monochrome+: obsidian with chalk silver, graphite with dandelion gold, warm titanium with
    // bronze pewter, on paper and charcoal; the tint is a warm gray.
    private static final Palette DANDELION = new Palette(
            new int[] {0xFFFAFAFA, 0xFF0A0A0A},
            new int[][] {
                    {0xFFF0F0F0, 0xFF303030}, {0xFFDEDEDE, 0xFF202020}, {0xFFE7E3E0, 0xFF302D2A}},
            new int[][] {
                    {0xFF262626, 0xFFE2E2E2, 0xFF666666, 0xFFA8A8A8},
                    {0xFF464646, 0xFFC5C5C5, 0xFF8A6800, 0xFFE2B422},
                    {0xFF635C54, 0xFFC9C0B5, 0xFF806A52, 0xFFB59E84}});
    // Electric blue with crimson, crimson with violet, violet with cyber cyan,
    // on violet gray with a lavender tint.
    private static final Palette KALEIDOSCOPE = new Palette(
            new int[] {0xFFFCF8FB, 0xFF100F14},
            new int[][] {
                    {0xFFF2EEF1, 0xFF302E36}, {0xFFE5E1E6, 0xFF222128}, {0xFFE6E1F4, 0xFF34324B}},
            new int[][] {
                    {0xFF0055D8, 0xFF238DFF, 0xFFA50000, 0xFFDC2222},
                    {0xFFA50000, 0xFFDC2222, 0xFF693CCD, 0xFF9664FF},
                    {0xFF693CCD, 0xFF9664FF, 0xFF00748A, 0xFF1ED2E8}});
    // The dashboard study (design/settings-dashboard-materials-2026-10-11): its page, its cards
    // with their fields, and its accent and companion come first. Study blue with violet, chrono
    // amber with blue, avionics emerald with blue; the darker gray and the blue tint complete the
    // neutrals.
    private static final Palette DASHBOARD = new Palette(
            new int[] {0xFFF5F7FB, 0xFF0D1318},
            new int[][] {
                    {0xFFFFFFFF, 0xFF18212A, 0xFFEDF2F8, 0xFF202C36},
                    {0xFFDFE3E8, 0xFF151B20}, {0xFFDDE4F3, 0xFF212D3C}},
            new int[][] {
                    {0xFF245CAA, 0xFF70A4FA, 0xFF654FA1, 0xFFA990FF},
                    {0xFF8A5800, 0xFFE8A830, 0xFF245CAA, 0xFF70A4FA},
                    {0xFF006E5A, 0xFF26C4A4, 0xFF245CAA, 0xFF70A4FA}});
    // Dune: caravan bronze with oasis teal, spiced clay with desert gold, oasis teal with bronze,
    // on warm sand and espresso.
    private static final Palette DUNE = new Palette(
            new int[] {0xFFFAF7F2, 0xFF110E0B},
            new int[][] {
                    {0xFFF0EAE1, 0xFF2E2720}, {0xFFE3DACD, 0xFF201B16}, {0xFFEFE2CE, 0xFF382C1E}},
            new int[][] {
                    {0xFF824F1B, 0xFFD9984E, 0xFF0E6B68, 0xFF36B8B2},
                    {0xFF963816, 0xFFDE683C, 0xFF7D6014, 0xFFCCA644},
                    {0xFF0E6B68, 0xFF36B8B2, 0xFF824F1B, 0xFFD9984E}});
    // Horizon: solar amber with twilight blue, twilight blue with solar amber, burnished copper
    // with sea teal, on dusk slate with a warm horizon tint.
    private static final Palette HORIZON = new Palette(
            new int[] {0xFFF8F7F2, 0xFF0D1014},
            new int[][] {
                    {0xFFEEECE4, 0xFF282E34}, {0xFFE0DDD3, 0xFF1B2026}, {0xFFE8E3CE, 0xFF333628}},
            new int[][] {
                    {0xFF8A5600, 0xFFEBA618, 0xFF1652A8, 0xFF448FF2},
                    {0xFF1652A8, 0xFF448FF2, 0xFF8A5600, 0xFFEBA618},
                    {0xFF8C3F14, 0xFFD97836, 0xFF0D6B63, 0xFF35B2A4}});
    // Nordic: fjord teal-blue with hearth amber, borealis green with glacier blue, cabin amber
    // with fjord teal, on Scandinavian slate with a fjord tint.
    private static final Palette NORDIC = new Palette(
            new int[] {0xFFF6F8FA, 0xFF0B1014},
            new int[][] {
                    {0xFFEBEEF2, 0xFF262E36}, {0xFFDCE1E7, 0xFF192026}, {0xFFDAE6EC, 0xFF1F323C}},
            new int[][] {
                    {0xFF0E6478, 0xFF38B2CC, 0xFF8C5A14, 0xFFE09E3E},
                    {0xFF146E52, 0xFF36C494, 0xFF24589E, 0xFF5C98E8},
                    {0xFF8C5A14, 0xFFE09E3E, 0xFF0E6478, 0xFF38B2CC}});
    // Ocean: pacific turquoise with coral amber, lagoon jade with marine blue, pelagic blue with
    // turquoise, on marine gray with a lagoon tint.
    private static final Palette OCEAN = new Palette(
            new int[] {0xFFF6FAFA, 0xFF0A1113},
            new int[][] {
                    {0xFFECF2F2, 0xFF253134}, {0xFFDCE6E6, 0xFF182225}, {0xFFD6ECEF, 0xFF1C363C}},
            new int[][] {
                    {0xFF006B78, 0xFF18B8CC, 0xFF8F5E10, 0xFFDBA032},
                    {0xFF007566, 0xFF20C4AE, 0xFF1E56A0, 0xFF5294E8},
                    {0xFF14528A, 0xFF388EE0, 0xFF006B78, 0xFF18B8CC}});
    // Olive: field olive with cartridge brass, khaki brass with olive, burnished oxide with olive,
    // on field stone and olive charcoal.
    private static final Palette OLIVE = new Palette(
            new int[] {0xFFF8F8F4, 0xFF0F110C},
            new int[][] {
                    {0xFFEFEFE9, 0xFF2B2E24}, {0xFFE2E3DA, 0xFF1E2119}, {0xFFE3E6D3, 0xFF333822}},
            new int[][] {
                    {0xFF4A5D23, 0xFF8AA846, 0xFF8A6818, 0xFFD4A838},
                    {0xFF7C6218, 0xFFC9A236, 0xFF4A5D23, 0xFF8AA846},
                    {0xFF8C3B1A, 0xFFD66838, 0xFF4A5D23, 0xFF8AA846}});
    // Titanium: gunmetal steel with brembo red, anodized gold with steel, brembo dark red with
    // titanium silver, on carbon graphite with a blue-steel tint.
    private static final Palette TITANIUM = new Palette(
            new int[] {0xFFF7F8FA, 0xFF0B0D10},
            new int[][] {
                    {0xFFECEEF2, 0xFF272B31}, {0xFFDDE1E7, 0xFF1A1D22}, {0xFFDEE5EE, 0xFF232C37}},
            new int[][] {
                    {0xFF3A5068, 0xFF7898B8, 0xFFA81820, 0xFFD8242C},
                    {0xFF856814, 0xFFD8B030, 0xFF3A5068, 0xFF7898B8},
                    {0xFF8A121A, 0xFFC41E26, 0xFF525C68, 0xFF98A6B5}});
    // Bourbon: cognac leather with champagne gold, champagne gold with espresso roast, deep
    // mahogany with gold, on parchment and dark roast.
    private static final Palette BOURBON = new Palette(
            new int[] {0xFFFAF7F4, 0xFF110D0B},
            new int[][] {
                    {0xFFF0EAE4, 0xFF2E2622}, {0xFFE4DBD2, 0xFF211A17}, {0xFFEFE0D0, 0xFF3A2B20}},
            new int[][] {
                    {0xFF7D441B, 0xFFCC7A3B, 0xFF7D6318, 0xFFCFB046},
                    {0xFF785E12, 0xFFD4B238, 0xFF5C3A24, 0xFFA87654},
                    {0xFF781E18, 0xFFB8382C, 0xFF785E12, 0xFFD4B238}});
    /**
     * The study's inks, day then night: text, sub, the row divider and the card perimeter.
     * Decorative divider and edge have no contrast floor.
     */
    private static final int[][] DASHBOARD_INKS = {
            {0xFF17212A, 0xFF52606D, 0xFFD2DBE2, 0xFF9DAAB5},
            {0xFFF0F4F7, 0xFFBEC7D0, 0xFF2A343C, 0xFF3A4650}};
    private static final int INK_TEXT = 0;
    private static final int INK_SUB = 1;
    private static final int INK_LINE = 2;
    private static final int INK_EDGE = 3;

    private AlphaPalette() {}

    public static final class Tokens {
        public final int page;
        public final int panel;
        /** Fields and other containers set into a panel. */
        public final int inset;
        public final int text;
        public final int secondary;
        /** Disabled labels and glyphs. A gray, not a palette color. */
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
        /** Label on the companion fill. */
        public final int onCompanion;
        public final int primary;
        public final int companion;
        /**
         * The accent and its companion as the palette authors them for this mode, the same at
         * every contrast level: the seed of a tint. {@link #primary} and {@link #companion} are
         * shared across the selected material's controls.
         */
        public final int authoredPrimary;
        public final int authoredCompanion;
        /**
         * The same accent as {@link #controlOnPanel}, used by radios, checks, sliders and
         * focus edges. Its glyph uses {@link #onMark}, the same foreground as a button's text.
         */
        public final int mark;
        /** A glyph drawn inside the mark, such as a checkbox's check: black or white. */
        public final int onMark;
        /** Compatibility role for glass consumers; the material shares one accent. */
        public final int glassMark;
        public final int onGlassMark;
        public final int controlOnPage;
        public final int controlOnPanel;
        /** The mark on a raised material's brighter satin face. */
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
        /** Red, derived from the palette's control and surfaces. */
        public final int error;
        public final int onError;
        /** Key color of the accent3 ramp. Not a widget fill. */
        public final int accent3;
        /** WCAG 2 floor of neutral text on a surface, at the system contrast level. */
        public final double labelContrast;

        private Tokens(int page, int panel, int inset, int text, int secondary, int disabled,
                int divider, int boundary, int track, int onStrong,
                int onCompanion, int primary,
                int companion, int controlOnPage, int controlOnPanel,
                int controlOnHighlightedPanel, int companionOnTrack,
                int statusOnPage, int rowPanel, int selectedPanel, int statusChip,
                int onStatusChip, int primaryChip, int onPrimaryChip, int error, int onError,
                int accent3, double labelContrast, int onActive, int onControlOnPage,
                int onTrack, int disabledSurface, int onDisabledSurface, int disabledTrack,
                int onDisabledTrack, int disabledControl, int edge, int authoredPrimary,
                int authoredCompanion, int mark, int onMark, int glassMark,
                int onGlassMark) {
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
            this.onCompanion = onCompanion;
            this.primary = primary;
            this.companion = companion;
            this.authoredPrimary = authoredPrimary;
            this.authoredCompanion = authoredCompanion;
            this.mark = mark;
            this.onMark = onMark;
            this.glassMark = glassMark;
            this.onGlassMark = onGlassMark;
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
        return resolve(selection.palette, selection.primary, selection.background, night,
                contrast, selection.styleOverlay);
    }

    /**
     * The palette's three accent keys, the default first; empty for Monet. A key is the
     * accent's day color: resolve it to display its swatch.
     */
    public static int[] accentTones(String style) {
        if (usesMonet(style)) {
            return new int[0];
        }
        final int[][] accents = palette(style).accents;
        final int[] keys = new int[accents.length];
        for (int i = 0; i < accents.length; i++) {
            keys[i] = accents[i][0];
        }
        return keys;
    }

    /** Key of the palette's default accent. */
    public static int defaultPrimaryTone(String style) {
        return usesMonet(style) ? 0 : palette(style).accents[0][0];
    }

    /**
     * {@code color} as an accent key of {@code style}. A key the palette had before a revision
     * reads as the accent now in its slot, so a stored choice keeps its place.
     */
    public static int accentTone(String style, int color) {
        return usesMonet(style) ? color : successor(palette(style), color);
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

    /** The palette's container neutrals in one appearance, as drawn; empty for Monet. */
    public static int[] neutralTones(String style, boolean night) {
        if (usesMonet(style)) {
            return new int[0];
        }
        final int[][] neutrals = palette(style).neutrals;
        final int[] tones = new int[neutrals.length];
        for (int i = 0; i < neutrals.length; i++) {
            tones[i] = neutrals[i][night ? 1 : 0];
        }
        return tones;
    }

    /** Whether {@code background}'s surfaces are the palette's tint rather than a gray. */
    public static boolean tintedSurfaces(int background) {
        return BACKGROUND_PAIRS[knownBackground(background)][1] == 2;
    }

    /** {@code background}, or the first background when it is not one. */
    public static int knownBackground(int background) {
        return background >= 0 && background < BACKGROUNDS ? background : BACKGROUND_BLACK_SOFT;
    }

    /**
     * Completes the palette at the requested contrast for one accent and one of the
     * {@link #BACKGROUNDS}. A key the palette does not offer selects its default accent, and an
     * unknown background the first.
     */
    public static Tokens resolve(String style, int primary, int background, boolean night,
            float contrast) {
        return resolve(style, primary, background, night, contrast, null);
    }

    /** Resolves one shared accent against the selected material, including its solid fallback. */
    public static Tokens resolve(String style, int primary, int background, boolean night,
            float contrast, String material) {
        final boolean glass = AlphaThemeSettings.STYLE_ATMOS.equals(material)
                || AlphaThemeSettings.STYLE_ATMOS_SOLID.equals(material)
                || AlphaThemeSettings.STYLE_DASHBOARD_GLASS.equals(material);
        final String canonical = canonical(style);
        final Palette palette = palette(canonical);
        final int mode = night ? 1 : 0;
        final int[] accent = accent(palette, primary);
        final int[] pair = BACKGROUND_PAIRS[knownBackground(background)];
        final int[] neutral = palette.neutrals[pair[1]];
        final boolean dashboardGlass = AlphaThemeSettings.STYLE_DASHBOARD_GLASS.equals(material);
        final int level = contrastLevel(contrast);
        int page = page(palette, pair[0], mode);
        if (glass) {
            page = glassPage(canonical + '/' + accent[0] + '/' + knownBackground(background) + '/'
                    + night + '/' + dashboardGlass, palette, neutral, accent, page, night,
                    dashboardGlass);
        }
        final boolean pinned = pinned(palette, neutral, page, mode);
        final int[] container = pinned ? neutral : surfaces(neutral, mode, page);
        final int[] authored = authored(container, page, accent, mode, pinned);
        final int[] sheet = complete(authored, night, level, pinned, glass, dashboardGlass,
                AlphaThemeSettings.STYLE_ALLOY.equals(material));
        final int panel = container[mode];
        final int onControl = sheet[ON_CONTROL];
        final int error = error(sheet[CONTROL], page, panel, sheet[INSET], night, level);
        final int mark = sheet[CONTROL];
        final int glassMark = mark;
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
                sheet[ON_COMPANION],
                sheet[CONTROL],
                sheet[COMPANION],
                sheet[CONTROL_ON_PAGE],
                sheet[CONTROL],
                mark,
                sheet[COMPANION],
                sheet[STATUS],
                panel,
                sheet[ACTIVE],
                sheet[STATUS],
                sheet[ON_STATUS],
                sheet[CONTROL],
                onControl,
                error,
                ink(error),
                sheet[COMPANION],
                LABEL_CONTRAST[level], sheet[ON_ACTIVE], sheet[ON_CONTROL_ON_PAGE],
                sheet[ON_TRACK], sheet[DISABLED_SURFACE], sheet[ON_DISABLED_SURFACE],
                sheet[DISABLED_TRACK], sheet[ON_DISABLED_TRACK],
                neutral(new int[]{sheet[DISABLED_TRACK]}, 1.5 + level * 0.1,
                        night ? 88 : 158),
                pinned ? DASHBOARD_INKS[mode][INK_EDGE]
                        : neutral(new int[]{page, panel}, EDGE_CONTRAST + level * 0.25,
                                night ? 100 : 160),
                accent[mode], accent[2 + mode], mark, onControl, glassMark,
                onControl);
    }

    /** The accent whose key is {@code primary} or its successor, or the palette's default. */
    private static int[] accent(Palette palette, int primary) {
        final int key = successor(palette, primary) & 0xFFFFFF;
        for (int[] accent : palette.accents) {
            if (primary != 0 && key == (accent[0] & 0xFFFFFF)) {
                return accent;
            }
        }
        return palette.accents[0];
    }

    /** {@code color}, or the key now in its slot when it is a retired key of {@code palette}. */
    private static int successor(Palette palette, int color) {
        final int rgb = color & 0xFFFFFF;
        for (int[] retired : RETIRED_ACCENTS) {
            if (retired[0] != rgb) continue;
            for (int[] accent : palette.accents) {
                if ((accent[0] & 0xFFFFFF) == retired[1]) return accent[0];
            }
        }
        return color;
    }

    /** The palette {@code style} reads as: itself, a retired id's successor, or null. */
    public static String known(String style) {
        final String canonical = canonical(style);
        for (String palette : PALETTES) {
            if (palette.equals(canonical)) {
                return palette;
            }
        }
        return null;
    }

    /** Retired ids resolve as their successors. Anything else is returned unchanged. */
    private static String canonical(String style) {
        if (STYLE_TOMATO.equals(style) || STYLE_VIVID.equals(style)
                || STYLE_SUNSET.equals(style)) {
            return STYLE_EMBER;
        }
        if (STYLE_SUMMER.equals(style) || STYLE_COBALT.equals(style)) {
            return STYLE_OCEAN;
        }
        if (STYLE_VERDANT.equals(style)) {
            return STYLE_EVERGREEN;
        }
        if (STYLE_GENTLE.equals(style) || STYLE_PALE.equals(style)
                || STYLE_MISTY.equals(style)) {
            return STYLE_STORM;
        }
        if (STYLE_HYBRID.equals(style)) {
            return STYLE_SILHOUETTE;
        }
        if (STYLE_BLOSSOM.equals(style)) {
            return STYLE_DAHLIA;
        }
        if (STYLE_DUSK.equals(style)) {
            return STYLE_SNOWFLAKE;
        }
        return style;
    }

    /** An unknown palette reads as Ember, the fresh-install default. */
    private static Palette palette(String style) {
        switch (canonical(style)) {
            case STYLE_DAHLIA:
                return DAHLIA;
            case STYLE_STORM:
                return STORM;
            case STYLE_SILHOUETTE:
                return SILHOUETTE;
            case STYLE_EVERGREEN:
                return EVERGREEN;
            case STYLE_SNOWFLAKE:
                return SNOWFLAKE;
            case STYLE_DANDELION:
                return DANDELION;
            case STYLE_KALEIDOSCOPE:
                return KALEIDOSCOPE;
            case STYLE_DASHBOARD:
                return DASHBOARD;
            case STYLE_DUNE:
                return DUNE;
            case STYLE_HORIZON:
                return HORIZON;
            case STYLE_NORDIC:
                return NORDIC;
            case STYLE_OCEAN:
                return OCEAN;
            case STYLE_OLIVE:
                return OLIVE;
            case STYLE_TITANIUM:
                return TITANIUM;
            case STYLE_BOURBON:
                return BOURBON;
            default:
                return EMBER;
        }
    }

    /**
     * A field or well: a step into its neutral away from the page, lighter on surfaces lighter
     * than the page and darker on darker ones, in the neutral's hue, or the page's where the
     * neutral is gray. Toward the page, a field on the page would vanish into it. A surface at
     * white or black has no room beyond it, so its field steps back, between it and the page.
     */
    private static int inset(int panel, int page, boolean lighter) {
        final Cam own = Cam.fromInt(panel);
        final Cam hue = own.getChroma() >= NEUTRAL_CHROMA ? own : Cam.fromInt(page);
        final float lstar = CamUtils.lstarFromInt(panel);
        final boolean away = (lighter ? 100f - lstar : lstar) >= SURFACE_STEP;
        final float field = lstar + (lighter == away ? INSET_STEP : -INSET_STEP);
        return Cam.getInt(hue.getHue(), hue.getChroma(), Math.max(0f, Math.min(100f, field)));
    }

    /** A background's page: black at night, a container neutral, or the tinted page. */
    private static int page(Palette palette, int kind, int mode) {
        switch (kind) {
            case PAGE_BLACK:
                return mode == 1 ? Color.BLACK : palette.page[mode];
            case PAGE_DEEP:
                return palette.neutrals[1][mode];
            case PAGE_SOFT:
                return palette.neutrals[0][mode];
            default:
                return ColorUtils.blendARGB(palette.page[mode], palette.neutrals[2][mode],
                        TINTED_PAGE[mode]);
        }
    }

    /**
     * {@code neutral}, or a copy whose surface in {@code mode} steps away from {@code page} in
     * L*, keeping its a* and b*, until it sits {@link #SURFACE_STEP} from it.
     */
    private static int[] surfaces(int[] neutral, int mode, int page) {
        final double lp = CamUtils.lstarFromInt(page);
        final int surface = neutral[mode];
        final double gap = CamUtils.lstarFromInt(surface) - lp;
        if (Math.abs(gap) >= SURFACE_STEP) {
            return neutral;
        }
        final double[] lab = new double[3];
        ColorUtils.colorToLAB(surface, lab);
        final double step = gap >= 0 ? 0.05 : -0.05;
        int moved = surface;
        for (double l = lp + Math.signum(step) * SURFACE_STEP;
                Math.abs(CamUtils.lstarFromInt(moved) - lp) < SURFACE_STEP && l >= 0 && l <= 100;
                l += step) {
            moved = ColorUtils.LABToColor(l, lab[1], lab[2]);
        }
        final int[] fitted = {neutral[0], neutral[1]};
        fitted[mode] = moved;
        return fitted;
    }

    /**
     * Final 8-bit colors, solved against the surfaces that actually host them. Page, panel and
     * inset are final already. At standard contrast a pinned palette's inks and accents are as
     * drawn.
     */
    private static int[] complete(int[] authored, boolean night, int level, boolean pinned,
            boolean glass, boolean dashboardGlass, boolean satin) {
        final int[] c = Arrays.copyOf(authored, authored.length);
        final double label = LABEL_CONTRAST[level];
        final double fillLabel = FILL_LABEL_LC;
        final double state = CONTROL_CONTRAST[level];
        final int page = c[PAGE];
        final int panel = c[PANEL];
        // Track hue must not compete with the progress/control hue.
        c[TRACK] = night ? 0xFF303030 : 0xFFCCCCCC;
        final int[] beds = {page, panel, c[INSET], c[TRACK]};
        c[TEXT] = neutral(beds, label, night ? 250 : 18);
        c[SUB] = neutral(beds, label, night ? 215 : 55);
        c[BOUNDARY] = neutral(beds, state, night ? 160 : 90);
        c[LINE] = neutral(new int[]{page, panel}, 1.5 + level * 0.25, night ? 90 : 170);
        c[ACTIVE] = fit(authored[ACTIVE], new int[]{panel}, SELECTED_CONTRAST, label, c[TEXT]);
        // Selected radio rows already use onActive, not the accent. Alloy's raised face
        // does carry accent marks, so include its actual highlight only for that material.
        final int[] accentBeds = satin ? append(beds, mix(panel, night ? 255 : 0, 20)) : beds;
        c[CONTROL] = fitAccent(authored[CONTROL], accentBeds, ACCENT_CONTRAST, fillLabel);
        c[COMPANION] = fitAccent(authored[COMPANION], accentBeds, ACCENT_CONTRAST, fillLabel);
        c[STATUS] = fitAccent(authored[STATUS], new int[]{page, panel}, 1.3, fillLabel);
        c[ON_ACTIVE] = c[TEXT];
        c[ON_TRACK] = neutral(new int[]{c[TRACK]}, label, night ? 250 : 18);
        c[DISABLED_SURFACE] = night ? 0xFF353535 : 0xFFD0D0D0;
        c[DISABLED_TRACK] = night ? 0xFF282828 : 0xFFD5D5D5;
        c[DISABLED] = neutral(beds, label, night ? 170 : 110);
        c[ON_DISABLED_SURFACE] = neutral(new int[]{c[DISABLED_SURFACE]}, label,
                night ? 170 : 110);
        c[ON_DISABLED_TRACK] = neutral(new int[]{c[DISABLED_TRACK], page, panel},
                Math.max(label, state), night ? 170 : 110);
        if (glass) completeGlassAccents(c, authored, night, dashboardGlass);
        final int[] sharedBeds = glass
                ? glassBeds(page, panel, c[INSET], c[TRACK], c[CONTROL], c[COMPANION],
                        c[STATUS], authored[CONTROL], night, dashboardGlass)
                : accentBeds;
        c[CONTROL] = strengthenAccent(c[CONTROL], sharedBeds, level);
        c[COMPANION] = strengthenAccent(c[COMPANION], sharedBeds, level);
        c[CONTROL_ON_PAGE] = c[CONTROL];
        c[ON_CONTROL] = ink(c[CONTROL]);
        c[ON_CONTROL_ON_PAGE] = c[ON_CONTROL];
        c[ON_COMPANION] = ink(c[COMPANION]);
        c[ON_STATUS] = ink(c[STATUS]);
        if (pinned && level == 0) {
            final int[] inks = DASHBOARD_INKS[night ? 1 : 0];
            c[TEXT] = inks[INK_TEXT];
            c[SUB] = inks[INK_SUB];
            c[LINE] = inks[INK_LINE];
            if (!glass) {
                for (int index : new int[] {CONTROL, CONTROL_ON_PAGE, COMPANION, STATUS}) {
                    c[index] = authored[index];
                }
            }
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
     * Whether text and secondary text clear {@code label} on the glass faces over the backdrop's
     * glow, and under Atmos, text on the glow itself, bare or under the tonal button's wash of
     * the authored accent.
     */
    private static boolean inksClearGlass(int[] c, int authoredControl, double label,
            boolean night, boolean dashboardGlass) {
        final int[] faces = glassBeds(c[PAGE], c[PANEL], c[INSET], c[TRACK], c[CONTROL],
                c[COMPANION], c[STATUS], authoredControl, night, dashboardGlass);
        for (int ink : new int[] {c[TEXT], c[SUB]}) {
            for (int face : new int[] {faces[5], faces[6]}) {
                if (ColorUtils.calculateContrast(ink, face) < label) return false;
            }
        }
        if (dashboardGlass) return true;
        for (int a = 0; a <= 10; a++) {
            for (int k = 0; k <= 10; k++) {
                if (a != 0 && k != 0 && a + k > 8) continue;
                final int glow = over(c[COMPANION], k * 0.025,
                        over(c[CONTROL], a * 0.027, c[PAGE]));
                for (int face : new int[] {glow, over(authoredControl, ATMOS_TONAL, glow)}) {
                    if (ColorUtils.calculateContrast(c[TEXT], face) < label) return false;
                }
            }
        }
        return true;
    }

    /** The study's inks were drawn for its own cards on its own page; elsewhere they complete. */
    private static boolean pinned(Palette palette, int[] neutral, int page, int mode) {
        return neutral == DASHBOARD.neutrals[0] && page == palette.page[mode];
    }

    /**
     * Glass text sits on panes over the backdrop's glow. On a light page a light accent's glow
     * leaves the label no room, so the page steps away from the text, in its own hue, by the
     * least that lets text and secondary text clear the floor of the highest contrast level
     * that draws a glow (the highest is solid). It is found at that level, so the page holds at
     * every level, as any page does, and is kept under {@code key}.
     */
    private static int glassPage(String key, Palette palette, int[] neutral, int[] accent,
            int page, boolean night, boolean dashboardGlass) {
        final Integer known = GLASS_PAGES.get(key);
        if (known != null) {
            return known;
        }
        int fitted = page;
        final int[] sheet = glassSheet(palette, neutral, accent, page, night, dashboardGlass);
        if (!inksClearGlass(sheet, accent[night ? 1 : 0], GLOW_LABEL, night, dashboardGlass)) {
            final boolean darker = ColorUtils.calculateLuminance(sheet[TEXT])
                    > ColorUtils.calculateLuminance(page);
            final float lstar = CamUtils.lstarFromInt(page);
            float low = 0f;
            float high = darker ? lstar : 100f - lstar;
            fitted = lighten(page, darker ? -high : high);
            while (high - low > 0.5f) {
                final float mid = (low + high) / 2f;
                final int candidate = lighten(page, darker ? -mid : mid);
                if (inksClearGlass(glassSheet(palette, neutral, accent, candidate, night,
                        dashboardGlass), accent[night ? 1 : 0], GLOW_LABEL, night, dashboardGlass)) {
                    high = mid;
                    fitted = candidate;
                } else {
                    low = mid;
                }
            }
        }
        GLASS_PAGES.put(key, fitted);
        return fitted;
    }

    /**
     * The roles over {@code page} at the highest level that draws a glow. Text is completed
     * before any glass step, and the accents' fit to the glow barely moves the glow, so the
     * plain completion stands in for glass's, at a fraction of its cost.
     */
    private static int[] glassSheet(Palette palette, int[] neutral, int[] accent, int page,
            boolean night, boolean dashboardGlass) {
        final int mode = night ? 1 : 0;
        final boolean pinned = pinned(palette, neutral, page, mode);
        final int[] container = pinned ? neutral : surfaces(neutral, mode, page);
        return complete(authored(container, page, accent, mode, pinned), night,
                LABEL_CONTRAST.length - 2, pinned, false, false, false);
    }

    /** The authored roles for one page and its surfaces, before completion. */
    private static int[] authored(int[] container, int page, int[] accent, int mode,
            boolean pinned) {
        final int panel = container[mode];
        final int[] authored = new int[ON_DISABLED_TRACK + 1];
        authored[PAGE] = page;
        authored[PANEL] = panel;
        // A drawn field belongs to the study's own page; on another it steps away from that page.
        authored[INSET] = pinned && container.length > 2 ? container[2 + mode]
                : inset(panel, page, CamUtils.lstarFromInt(panel) > CamUtils.lstarFromInt(page));
        authored[ACTIVE] = ColorUtils.blendARGB(panel, accent[mode], SELECTED_TINT);
        authored[CONTROL] = accent[mode];
        authored[CONTROL_ON_PAGE] = accent[mode];
        authored[COMPANION] = accent[2 + mode];
        authored[STATUS] = SUCCESS[mode];
        return authored;
    }

    /** {@code color} moved {@code lstar} in L*, in its own hue and chroma. */
    private static int lighten(int color, float lstar) {
        final Cam cam = Cam.fromInt(color);
        return Cam.getInt(cam.getHue(), cam.getChroma(),
                Math.max(0f, Math.min(100f, CamUtils.lstarFromInt(color) + lstar)));
    }

    /** The shared accent also colors the backdrop's glows, so fit their final composite. */
    private static void completeGlassAccents(int[] c, int[] authored, boolean night,
            boolean dashboardGlass) {
        int darkest = 0xFFFFFFFF;
        int lightest = 0xFF000000;
        for (int pass = 0; pass < 32; pass++) {
            final int[] surfaces = glassBeds(c[PAGE], c[PANEL], c[INSET], c[TRACK],
                    c[CONTROL], c[COMPANION], c[STATUS], authored[CONTROL], night,
                    dashboardGlass);
            // Retain extrema from earlier passes, avoiding oscillation at an 8-bit boundary.
            for (int surface : surfaces) {
                if (ColorUtils.calculateLuminance(surface)
                        < ColorUtils.calculateLuminance(darkest)) darkest = surface;
                if (ColorUtils.calculateLuminance(surface)
                        > ColorUtils.calculateLuminance(lightest)) lightest = surface;
            }
            final int[] endpoints = {darkest, lightest};
            // The sampling margin covers positions between the page's sampled points.
            final int control = fitAccent(authored[CONTROL], endpoints,
                    ACCENT_CONTRAST + 0.05, FILL_LABEL_LC);
            final int companion = fitAccent(authored[COMPANION], endpoints,
                    ACCENT_CONTRAST + 0.05, FILL_LABEL_LC);
            if (control == c[CONTROL] && companion == c[COMPANION]) return;
            c[CONTROL] = control;
            c[COMPANION] = companion;
        }
        throw new IllegalArgumentException("Glass accent did not converge");
    }

    /**
     * The label on a fill: white wherever it reads at its floor for the fill's color, otherwise
     * the fill's dark label.
     */
    private static int ink(int fill) {
        return whiteLabel(fill) ? 0xFFFFFFFF : darkLabel(fill);
    }

    /** White or black on an inverse surface: text there stays neutral, as on any surface. */
    private static int neutralInk(int surface) {
        return whiteLabel(surface) ? 0xFFFFFFFF : 0xFF000000;
    }

    private static boolean whiteLabel(int fill) {
        return apca(0xFFFFFFFF, fill) >= whiteLabelFloor(fill);
    }

    /** The Lc white needs on {@code fill}, by its chroma and its hue. */
    public static double whiteLabelFloor(int fill) {
        final Cam cam = Cam.fromInt(fill);
        final double saturation = Math.max(0.0, Math.min(1.0,
                (cam.getChroma() - GRAY_CHROMA) / (SATURATED_CHROMA - GRAY_CHROMA)));
        return GRAY_WHITE_LABEL_LC
                + (whiteLabelFloorByHue(cam.getHue()) - GRAY_WHITE_LABEL_LC) * saturation;
    }

    private static double whiteLabelFloorByHue(float hue) {
        final float[][] table = WHITE_LABEL_LC_BY_HUE;
        final float h = hue < table[0][0] ? hue + 360f : hue;
        for (int i = 1; i < table.length; i++) {
            if (h <= table[i][0]) {
                final float[] from = table[i - 1];
                final float[] to = table[i];
                return from[1] + (to[1] - from[1]) * (h - from[0]) / (to[0] - from[0]);
            }
        }
        return table[table.length - 1][1];
    }

    /**
     * Near black with a little of the fill's hue, costing at most {@link #DARK_LABEL_TINT_LC}
     * against black and never under the label floor; darker where it must be, black at the end.
     * A gray fill takes black.
     */
    private static int darkLabel(int fill) {
        final int red = (fill >> 16) & 255;
        final int green = (fill >> 8) & 255;
        if (red == green && green == (fill & 255)) return 0xFF000000;
        final Cam cam = Cam.fromInt(fill);
        final float chroma = Math.min(cam.getChroma(), DARK_LABEL_CHROMA);
        final double floor = Math.max(FILL_LABEL_LC,
                apca(0xFF000000, fill) - DARK_LABEL_TINT_LC);
        for (float lstar = DARK_LABEL_LSTAR; lstar > 0f; lstar -= 0.5f) {
            final int tint = Cam.getInt(cam.getHue(), chroma, lstar);
            if (apca(tint, fill) >= floor) return tint;
        }
        return 0xFF000000;
    }

    /**
     * Whether {@code color} is a label this resolver gives a fill: white, black or a dark label.
     * Neutral text is never one: its channels are equal.
     */
    public static boolean isLabelInk(int color) {
        if ((color >>> 24) != 0xFF) return false;
        final int rgb = color & 0xFFFFFF;
        if (rgb == 0xFFFFFF || rgb == 0) return true;
        final int red = (rgb >> 16) & 255;
        final int green = (rgb >> 8) & 255;
        return !(red == green && green == (rgb & 255))
                && CamUtils.lstarFromInt(color) <= DARK_LABEL_LSTAR + 0.5f;
    }

    /**
     * Whether {@code fill}'s label reads on it. At the standard tier a white label has its own
     * floor, which it met to be chosen; a higher tier asks the same of either ink. A dark label
     * is measured as black: its tint gives way to the floor.
     */
    private static boolean labelReads(int fill, double tier) {
        if (whiteLabel(fill)) return tier <= FILL_LABEL_LC || apca(0xFFFFFFFF, fill) >= tier;
        return apca(0xFF000000, fill) >= tier;
    }

    private static int[] append(int[] colors, int color) {
        final int[] result = Arrays.copyOf(colors, colors.length + 1);
        result[colors.length] = color;
        return result;
    }

    /**
     * In sRGB, pure red (#FF0000) has relative luminance Y = 0.2126, below what a 3:1 achromatic
     * ratio against dark inset/glass beds demands (Y >= 0.24–0.27). Stepping L* above the red
     * gamut knee clips R at 255 and raises G and B, turning crimson and dark red into pink.
     */
    public static boolean isRed(int color) {
        final int r = (color >> 16) & 255;
        final int g = (color >> 8) & 255;
        final int b = color & 255;
        return r >= 110 && r > g * 2 && r > b * 2 && g <= 60 && b <= 60;
    }

    /** Bed contrast floor for an accent: deep sRGB reds keep their red gamut without pink bleach. */
    public static double accentFloor(int color, double floor) {
        return isRed(color) ? Math.min(floor, 1.55) : floor;
    }

    /**
     * A white foreground gains contrast by darkening its shared fill. Stop before the accent
     * loses visibility on a state-bearing surface; never bleach it to force a black foreground.
     * Light fills that need dark ink keep that pair, including intentional pastels.
     */
    private static int strengthenAccent(int base, int[] backgrounds, int level) {
        if (level == 0 || ink(base) != 0xFFFFFFFF) return base;
        final double target = PREFERRED_FILL_LABEL_LC[level];
        double bestContrast = apca(0xFFFFFFFF, base);
        if (bestContrast >= target) return base;
        final double bedFloor = accentFloor(base, ACCENT_CONTRAST);
        final Cam cam = Cam.fromInt(base);
        final float start = CamUtils.lstarFromInt(base);
        int best = base;
        for (float delta = 0.25f; delta <= start; delta += 0.25f) {
            final int candidate = Cam.getInt(cam.getHue(), cam.getChroma(), start - delta);
            // Do not jump through a low-contrast band to the other side of the background.
            if (!clears(candidate, backgrounds, bedFloor)) break;
            final double value = apca(0xFFFFFFFF, candidate);
            if (value > bestContrast) {
                best = candidate;
                bestContrast = value;
            }
            if (bestContrast >= target) break;
        }
        return best;
    }

    /** Reachable faces of the selected material, including its opaque High fallback. */
    private static int[] glassBeds(int page, int panel, int inset, int track, int control,
            int companion, int status, int authored, boolean night, boolean dashboardGlass) {
        final int[] bounds = {0xFFFFFFFF, 0xFF000000};
        if (!dashboardGlass) {
            for (int a = 0; a <= 10; a++) {
                for (int c = 0; c <= 10; c++) {
                    if (a != 0 && c != 0 && a + c > 8) continue;
                    int backdrop = over(companion, c * 0.025,
                            over(control, a * 0.027, page));
                    includeGlassFace(bounds, panel, inset, authored, 0.40, backdrop);
                }
            }
        } else {
            // GlassPageDrawable's normalized page covers portrait, landscape and tablet.
            for (int y = 0; y <= 80; y++) {
                for (int x = 0; x <= 60; x++) {
                    double fx = (double) x / 60;
                    double fy = (double) y / 80;
                    int backdrop = page;
                    backdrop = glassGlow(backdrop, status, fx, fy,
                            0.96, 0.62, 0.92, 0.38, 0.70, night ? 0.30 : 0.20);
                    backdrop = glassGlow(backdrop, control, fx, fy,
                            -0.08, 0.24, 0.80, 0.32, 0.72, night ? 0.44 : 0.24);
                    backdrop = glassGlow(backdrop, companion, fx, fy,
                            0.76, -0.04, 0.88, 0.38, 0.68, night ? 0.56 : 0.30);
                    includeGlassFace(bounds, panel, inset, authored, night ? 0.58 : 0.50,
                            backdrop);
                }
            }
        }
        return new int[]{page, panel, inset, track, over(authored, 0.12, panel),
                bounds[0], bounds[1]};
    }

    private static int glassGlow(int background, int foreground, double x, double y,
            double centerX, double centerY, double radiusX, double radiusY,
            double fade, double peak) {
        double d = Math.hypot((x - centerX) / radiusX,
                (y - centerY) / radiusY);
        return d >= fade ? background : over(foreground, peak * (1 - d / fade), background);
    }

    private static void includeGlassFace(int[] bounds, int panel, int inset, int authored,
            double coat, int backdrop) {
        int pane = over(panel, coat, backdrop);
        for (int face : new int[]{pane, over(inset, coat, backdrop), over(authored, 0.12, pane)}) {
            if (ColorUtils.calculateLuminance(face) < ColorUtils.calculateLuminance(bounds[0])) {
                bounds[0] = face;
            }
            if (ColorUtils.calculateLuminance(face) > ColorUtils.calculateLuminance(bounds[1])) {
                bounds[1] = face;
            }
        }
    }

    private static int over(int foreground, double alpha, int background) {
        int color = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int front = (foreground >>> shift) & 255;
            int back = (background >>> shift) & 255;
            color |= Math.round((float) (front * alpha + back * (1 - alpha))) << shift;
        }
        return color;
    }

    /**
     * APCA lightness contrast of opaque text on an opaque background (APCA-W3 0.0.98G-4g), as a
     * magnitude: up to about 106 for dark text on white and 108 for white text on black.
     */
    private static double apca(int text, int background) {
        final double foreground = screenLuminance(text);
        final double ground = screenLuminance(background);
        if (Math.abs(ground - foreground) < 0.0005) return 0;
        if (ground > foreground) {
            final double sapc = (Math.pow(ground, 0.56) - Math.pow(foreground, 0.57)) * 1.14;
            return sapc < 0.1 ? 0 : (sapc - 0.027) * 100;
        }
        final double sapc = (Math.pow(foreground, 0.62) - Math.pow(ground, 0.65)) * 1.14;
        return sapc < 0.1 ? 0 : (sapc - 0.027) * 100;
    }

    /** The filled-label measure also used by the framework's satin material. */
    public static double fillLabelContrast(int text, int background) {
        return apca(text, background);
    }

    /**
     * {@code accent} tinted into {@code panel} as a selected row tints the palette's accent, with
     * {@code ink} on it as legible as on {@code reference}, the accent's own selected tint.
     */
    public static int selectedTint(int panel, int accent, int ink, int reference) {
        panel = ColorUtils.setAlphaComponent(panel, 255);
        ink = ColorUtils.setAlphaComponent(ink, 255);
        reference = ColorUtils.setAlphaComponent(reference, 255);
        final int seed = ColorUtils.blendARGB(panel, ColorUtils.setAlphaComponent(accent, 255),
                SELECTED_TINT);
        try {
            return fit(seed, new int[]{panel}, SELECTED_CONTRAST,
                    ColorUtils.calculateContrast(ink, reference), ink);
        } catch (IllegalArgumentException e) {
            return reference;
        }
    }

    /** APCA's screen luminance: a plain 2.4 exponent, soft-clamped near black. */
    private static double screenLuminance(int color) {
        final double y = 0.2126729 * Math.pow(((color >> 16) & 255) / 255.0, 2.4)
                + 0.7151522 * Math.pow(((color >> 8) & 255) / 255.0, 2.4)
                + 0.0721750 * Math.pow((color & 255) / 255.0, 2.4);
        return y > 0.022 ? y : y + Math.pow(0.022 - y, 1.414);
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

    /**
     * Keep the authored fill when it clears its beds and its black or white label reads on it
     * ({@code label} in Lc). Otherwise move its perceptual lightness, retaining hue and requesting
     * its original chroma within the sRGB gamut: mixing white into a dark red makes pink, and
     * mixing toward gray washes it out. Fit only when the shared readability floor needs it.
     */
    private static int fitAccent(int seed, int[] backgrounds, double floor, double label) {
        final boolean red = isRed(seed);
        final double bedFloor = accentFloor(seed, floor);
        if (clears(seed, backgrounds, bedFloor) && labelReads(seed, label)) return seed;
        final Cam cam = Cam.fromInt(seed);
        final float start = CamUtils.lstarFromInt(seed);
        for (float delta = 0.5f; delta <= 100f; delta += 0.5f) {
            for (int direction : new int[]{-1, 1}) {
                final float lightness = start + direction * delta;
                if (lightness < 0f || lightness > 100f) continue;
                final int color = Cam.getInt(cam.getHue(), cam.getChroma(), lightness);
                if (red && !isRed(color)) continue;
                if (clears(color, backgrounds, bedFloor) && labelReads(color, label)) {
                    return color;
                }
            }
        }
        throw new IllegalArgumentException("No fill/label pair");
    }

    /**
     * Smallest mix toward a neutral endpoint that meets both the fill/bed floor and the
     * ink/fill floor, for a selected row that must stay compatible with its preference text.
     */
    private static int fit(int seed, int[] backgrounds, double floor, double label, int ink) {
        for (int amount = 0; amount <= 255; amount++) {
            for (int endpoint : new int[]{0, 255}) {
                final int color = mix(seed, endpoint, amount);
                if (clears(color, backgrounds, floor)
                        && ColorUtils.calculateContrast(ink, color) >= label) return color;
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
     * Color for a system dynamic-color resource, opaque except SystemUI's colors over its blur.
     * {@code name} is the overlay token without the {@code system_} prefix or the
     * {@code _light}/{@code _dark} suffix. Accent and neutral ramps follow the appearance. Role
     * colors follow {@code night}.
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
            case "accent":
                return tokens.authoredPrimary;
            case "mark":
                return tokens.mark;
            case "on_mark":
                return tokens.onMark;
            case "glass_mark":
                return tokens.glassMark;
            case "on_glass_mark":
                return tokens.onGlassMark;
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
                return tokens.page;
            // SystemUI's colors over its blur keep Monet's tones and opacities, taken from the
            // selected container neutral: a gray neutral leaves the blur gray, the tint tints it.
            case "surface_effect_0":
                return night ? translucent(tokens.panel, 0.5) : readableVeil(tokens, 0.5);
            case "surface_effect_1":
                return translucent(tokens.panel, 0.54);
            case "surface_effect_2":
                return translucent(wash(tokens.panel, night ? 90f : 100f), night ? 0.15 : 0.32);
            case "surface_effect_3":
                return translucent(wash(tokens.panel, night ? 90f : 40f), night ? 0.10 : 0.15);
            case "surface_effect_0_fallback":
                return tokens.panel;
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
                return neutralInk(tokens.text);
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

    private static int translucent(int color, double opacity) {
        return ColorUtils.setAlphaComponent(color, (int) Math.round(opacity * 255));
    }

    /**
     * The panel at {@code opacity}, or as much more as keeps text at its floor over a black
     * backdrop. SystemUI dims what is behind its dialogs in light theme too, so the blur under
     * a light panel can be nearly black.
     */
    private static int readableVeil(Tokens tokens, double opacity) {
        for (int alpha = (int) Math.round(opacity * 255); alpha < 255; alpha++) {
            if (ColorUtils.calculateContrast(tokens.text,
                    over(tokens.panel, alpha / 255.0, 0xFF000000)) >= tokens.labelContrast) {
                return ColorUtils.setAlphaComponent(tokens.panel, alpha);
            }
        }
        return tokens.panel;
    }

    /** {@code neutral}'s hue and chroma at {@code lstar}. */
    private static int wash(int neutral, float lstar) {
        final Cam cam = Cam.fromInt(neutral);
        return Cam.getInt(cam.getHue(), cam.getChroma(), lstar);
    }

    /** Neutral ink on the inverse surface. */
    private static int inversePrimary(Tokens tokens, boolean night) {
        return neutralInk(tokens.text);
    }

    /**
     * The error red for this palette: at the control's L*, kept within
     * {@link #ERROR_MIN_LIGHT_LSTAR}–{@link #ERROR_MAX_LIGHT_LSTAR} in light theme and
     * {@link #ERROR_MIN_DARK_LSTAR}–{@link #ERROR_MAX_DARK_LSTAR} in dark theme, where it still
     * reads as red and its ink reads on it, then away from the surfaces until it reads on the page
     * and the panel, as well as the inset field. A near-black or near-white control would otherwise
     * give maroon or pink.
     */
    private static int error(int control, int page, int panel, int inset, boolean night,
            int level) {
        final float controlLstar = CamUtils.lstarFromInt(control);
        float lstar = night
                ? Math.max(ERROR_MIN_DARK_LSTAR, Math.min(controlLstar, ERROR_MAX_DARK_LSTAR))
                : Math.max(ERROR_MIN_LIGHT_LSTAR, Math.min(controlLstar, ERROR_MAX_LIGHT_LSTAR));
        for (; lstar >= 0f && lstar <= 100f; lstar += night ? 1f : -1f) {
            final int color = Cam.getInt(ERROR_HUE, ERROR_CHROMA, lstar);
            if (ColorUtils.calculateContrast(color, page) >= LABEL_CONTRAST[level]
                    && ColorUtils.calculateContrast(color, panel) >= CONTROL_CONTRAST[level]
                    && ColorUtils.calculateContrast(color, inset) >= CONTROL_CONTRAST[level]
                    && labelReads(color, PREFERRED_FILL_LABEL_LC[level])) {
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
