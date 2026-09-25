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

/**
 * Alpha color tokens. Gentle, Hybrid, Vivid, and Pale use this palette. Monet does not.
 *
 * <p>Gentle and Pale keep preferences neutral. Hybrid tints active preferences and keeps the
 * original surface order: panels sit darker than the page in dark theme. Vivid tints whole
 * preference groups. Pale keeps controls muted: a deep, low-chroma tone of the pair's hues in light
 * theme and a near-white tint in dark theme.
 *
 * <p>The default blue/green pair starts from the authored fixtures. Another pair keeps the
 * fixtures' CAM16 chroma and L* and takes its own hue. Either way the tone then moves until the
 * composited fill clears its label and the surface under it at the requested contrast.
 * Wallpaper is not a source.
 *
 * <p>The public {@code system_accent*} and {@code system_neutral*} shades stay ordinary tonal
 * palettes, shade N at tone 100 - N / 10, because apps pick shades by index. Alpha paints reach
 * components through the role colors.
 *
 * @hide
 */
public final class AlphaPalette {
    public static final String STYLE_GENTLE = "alpha_gentle";
    public static final String STYLE_HYBRID = "alpha_hybrid";
    public static final String STYLE_VIVID = "alpha_vivid";
    public static final String STYLE_PALE = "alpha_pale";
    public static final String STYLE_MONET = "monet";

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
            "alpha_track", "alpha_line", "alpha_boundary", "alpha_text", "alpha_sub",
            "alpha_disabled", "alpha_control", "alpha_control_on_page", "alpha_on_control",
            "alpha_companion", "alpha_on_companion", "alpha_status", "alpha_on_status",
            "alpha_chip", "alpha_on_chip", "alpha_ripple", "alpha_error", "alpha_on_error",
            "alpha_error_container", "alpha_on_error_container",
    };

    private static final int GENTLE = 0;
    private static final int HYBRID = 1;
    private static final int VIVID = 2;
    private static final int PALE = 3;

    // Page, panel, inset, and track, light then dark. Hybrid keeps Astra's original arrangement:
    // in dark theme the page is lighter than its panels, in light theme darker.
    private static final int[][] SURFACES = {
            {0xFFFFFFFF, 0xFFF0F0F0, 0xFFFFFFFF, 0xFFC8C8C8},
            {0xFF181818, 0xFF242424, 0xFF101010, 0xFF363636}};
    private static final int[][] HYBRID_SURFACES = {
            {0xFFF3F3F3, 0xFFFCFCFC, 0xFFFFFFFF, 0xFFD0D0D0},
            {0xFF242424, 0xFF181818, 0xFF101010, 0xFF303030}};

    // Pale control tones and chroma, light then dark. A near-black tone needs more chroma than a
    // near-white one to show its hue at all.
    private static final float[] PALE_LSTAR = {20f, 83f};
    private static final float[] PALE_CHROMA = {20f, 8f};

    private static final int WHITE = 0xFFFFFFFF;
    private static final int DARK_LABEL = 0xFF181818;

    // Light then dark, for Gentle, Hybrid, Vivid.
    private static final int[][] PRIMARY = {
            {0xFF2B4D70, 0xFF4E80AB},
            {0xFF17477F, 0xFF3982D4},
            {0xFF064493, 0xFF1180E3},
    };
    private static final int[][] COMPANION = {
            {0xFF305B4C, 0xFF5F9981},
            {0xFF175C43, 0xFF3F9C72},
            {0xFF006044, 0xFF1D9F6B},
    };

    // Primary paint opacity over the neutral panel, light then dark, by style: across the whole
    // group, then on an active row. Vivid's group wash covers its active rows too.
    private static final float[][] GROUP_WASH = {{0f, 0f}, {0f, 0f}, {0.06f, 0.08f}, {0f, 0f}};
    private static final float[][] ACTIVE_WASH = {{0f, 0f}, {0.12f, 0.14f}, {0.06f, 0.08f}, {0f, 0f}};

    // Standard, medium, and high contrast, light then dark.
    private static final int[][] TEXT = {
            {0xFF202020, 0xFFF5F5F5}, {0xFF1A1A1A, 0xFFF8F8F8}, {0xFF000000, 0xFFFFFFFF}};
    private static final int[][] SECONDARY_TEXT = {
            {0xFF595959, 0xFFC2C2C2}, {0xFF474747, 0xFFD1D1D1}, {0xFF303030, 0xFFE3E3E3}};
    private static final int[][] DISABLED = {
            {0xFF9E9E9E, 0xFF6E6E6E}, {0xFF8A8A8A, 0xFF808080}, {0xFF707070, 0xFF999999}};
    private static final int[][] DIVIDER = {
            {0xFFCCCCCC, 0xFF414141}, {0xFFADADAD, 0xFF575757}, {0xFF8A8A8A, 0xFF737373}};
    // Boundaries a control needs to be seen, such as an unchecked switch thumb on its track.
    private static final int[][] BOUNDARY = {
            {0xFF6B6B6B, 0xFF8E8E8E}, {0xFF595959, 0xFFA3A3A3}, {0xFF404040, 0xFFBDBDBD}};
    private static final double[] LABEL_CONTRAST = {4.5, 5.5, 7.0};
    // Chip text shades, first choice first: tone 80 in dark theme, 30 in light theme.
    private static final int[] CHIP_TEXT_DARK = {200, 100, 50, 0};
    private static final int[] CHIP_TEXT_LIGHT = {700, 800, 900, 1000};
    private static final double[] CONTROL_CONTRAST = {3.0, 3.5, 4.5};
    private static final float[] FILL_OPACITY = {0.88f, 1f, 1f};

    private AlphaPalette() {}

    public static final class Tokens {
        public final int page;
        public final int panel;
        /** Fields and other containers set into a panel. */
        public final int inset;
        public final int text;
        public final int secondary;
        public final int disabled;
        public final int divider;
        public final int boundary;
        public final int track;
        /** Label on the primary fill. */
        public final int onStrong;
        /** Label on the opaque companion paint. */
        public final int onCompanion;
        public final int primary;
        public final int companion;
        public final int controlOnPage;
        public final int controlOnPanel;
        public final int companionOnTrack;
        public final int statusOnPage;
        /** Fill of an ordinary preference row: the panel, which Vivid tints. */
        public final int rowPanel;
        /** Fill of an active or selected preference row. */
        public final int selectedPanel;
        /** Companion-hue chip or status fill on the panel, and its tinted text. */
        public final int statusChip;
        public final int onStatusChip;
        /** Primary-hue chip fill on the panel, and its tinted text. */
        public final int primaryChip;
        public final int onPrimaryChip;
        /** Placeholder until the semantic colors are signed off. Not taken from the pair. */
        public final int error;
        public final int onError;
        /** Contrast every label in this bundle clears. */
        public final double labelContrast;

        private Tokens(int page, int panel, int inset, int text, int secondary, int disabled,
                int divider, int boundary, int track, int onStrong, int onCompanion, int primary,
                int companion, int controlOnPage, int controlOnPanel, int companionOnTrack,
                int statusOnPage, int rowPanel, int selectedPanel, int statusChip,
                int onStatusChip, int primaryChip, int onPrimaryChip, int error, int onError,
                double labelContrast) {
            this.page = page;
            this.panel = panel;
            this.inset = inset;
            this.text = text;
            this.secondary = secondary;
            this.disabled = disabled;
            this.divider = divider;
            this.boundary = boundary;
            this.track = track;
            this.onStrong = onStrong;
            this.onCompanion = onCompanion;
            this.primary = primary;
            this.companion = companion;
            this.controlOnPage = controlOnPage;
            this.controlOnPanel = controlOnPanel;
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

    public static Tokens resolve(String style, int primary, int secondary, boolean night,
            float contrast) {
        final int index = styleIndex(style);
        final int mode = night ? 1 : 0;
        final int level = contrastLevel(contrast);
        final int[] surfaces = (index == HYBRID ? HYBRID_SURFACES : SURFACES)[mode];
        final int page = surfaces[0];
        final int neutralPanel = surfaces[1];
        final int track = surfaces[3];
        final float opacity = FILL_OPACITY[level];

        final int primaryStart;
        final int companionStart;
        if (index == PALE) {
            primaryStart = paleTone(isDefault(primary, DEFAULT_PRIMARY) ? DEFAULT_PRIMARY : primary,
                    mode);
            companionStart = paleTone(
                    isDefault(secondary, DEFAULT_SECONDARY) ? DEFAULT_SECONDARY : secondary, mode);
        } else {
            primaryStart = isDefault(primary, DEFAULT_PRIMARY) ? PRIMARY[index][mode]
                    : shiftHue(PRIMARY[index][mode], DEFAULT_PRIMARY, primary);
            companionStart = isDefault(secondary, DEFAULT_SECONDARY) ? COMPANION[index][mode]
                    : shiftHue(COMPANION[index][mode], DEFAULT_SECONDARY, secondary);
        }
        // Washes are too faint for the solved tone to matter, so they use the starting paint and
        // the control can be solved against them.
        final int panel = composite(primaryStart, neutralPanel, GROUP_WASH[index][mode]);
        final int activePanel = composite(primaryStart, neutralPanel, ACTIVE_WASH[index][mode]);

        final int[] control = solveControl(primaryStart, opacity,
                new int[] {page, panel, activePanel}, LABEL_CONTRAST[level],
                CONTROL_CONTRAST[level]);
        final int primaryPaint = control[0];
        // A deeper companion stands out on the light track, a lighter one on the dark track. The
        // same direction also clears its label: white in light theme, dark in dark theme.
        final int companionOnTrack = solveAgainst(companionStart, opacity, track,
                CONTROL_CONTRAST[level], !night);
        final int[] companion = solveLabeled(companionOnTrack, LABEL_CONTRAST[level], !night);
        final int companionPaint = companion[0];
        final int[] error = solveLabeled(night ? 0xFFDD5A63 : 0xFF972F35, LABEL_CONTRAST[level],
                !night);
        final float status = night ? 0.28f : 0.16f;
        // Chip text takes its tones from the light theme's paints, as the public shades do.
        final Tokens light = night ? resolve(style, primary, secondary, false, contrast) : null;
        final int[] statusChip = chip(companionPaint,
                light != null ? light.companion : companionPaint, panel, status, index == PALE,
                night, LABEL_CONTRAST[level]);
        final int[] primaryChip = chip(primaryPaint, light != null ? light.primary : primaryPaint,
                panel, status, index == PALE, night, LABEL_CONTRAST[level]);
        return new Tokens(
                page,
                panel,
                surfaces[2],
                TEXT[level][mode],
                SECONDARY_TEXT[level][mode],
                DISABLED[level][mode],
                DIVIDER[level][mode],
                BOUNDARY[level][mode],
                track,
                control[1],
                companion[1],
                primaryPaint,
                companionPaint,
                composite(primaryPaint, page, opacity),
                composite(primaryPaint, panel, opacity),
                composite(companionPaint, track, opacity),
                composite(companionPaint, page, status),
                panel,
                activePanel,
                statusChip[0],
                statusChip[1],
                primaryChip[0],
                primaryChip[1],
                error[0],
                error[1],
                LABEL_CONTRAST[level]);
    }

    private static int styleIndex(String style) {
        if (STYLE_GENTLE.equals(style)) {
            return GENTLE;
        }
        if (STYLE_VIVID.equals(style)) {
            return VIVID;
        }
        if (STYLE_PALE.equals(style)) {
            return PALE;
        }
        return HYBRID;
    }

    /** The pair member's hue at Pale's near-gray chroma and control tone. */
    private static int paleTone(int chosen, int mode) {
        return Cam.getInt(Cam.fromInt(chosen).getHue(), PALE_CHROMA[mode], PALE_LSTAR[mode]);
    }

    /** Standard, medium, or high, from the system contrast in [-1, 1]. */
    private static int contrastLevel(float contrast) {
        if (contrast >= 0.75f) {
            return 2;
        }
        return contrast >= 0.25f ? 1 : 0;
    }

    private static boolean isDefault(int chosen, int fallback) {
        return chosen == 0 || (chosen & 0x00FFFFFF) == (fallback & 0x00FFFFFF);
    }

    /**
     * Keeps the fixture's CAM16 chroma and L*. Moves its hue by the distance from the default
     * pair member to {@code chosen}, so each style keeps its own hue offset.
     */
    private static int shiftHue(int fixture, int anchor, int chosen) {
        final Cam fixtureCam = Cam.fromInt(fixture);
        final float hue = fixtureCam.getHue()
                + Cam.fromInt(chosen).getHue() - Cam.fromInt(anchor).getHue();
        return Cam.getInt((hue % 360f + 360f) % 360f, fixtureCam.getChroma(),
                CamUtils.lstarFromInt(fixture));
    }

    /**
     * Moves {@code start} along L*, keeping its hue and chroma, until a label clears the fill on
     * every surface and the fill clears those surfaces. The label the starting fill already favors
     * is tried first. Where no tone satisfies both, the other label is tried.
     *
     * @return the paint, then its label
     */
    private static int[] solveControl(int start, float opacity, int[] surfaces,
            double labelContrast, double controlContrast) {
        final int fill = composite(start, surfaces[0], opacity);
        final boolean darkFirst = ColorUtils.calculateContrast(DARK_LABEL, fill)
                > ColorUtils.calculateContrast(WHITE, fill);
        final int first = darkFirst ? DARK_LABEL : WHITE;
        final int second = darkFirst ? WHITE : DARK_LABEL;
        // A white label darkens the fill; a dark label lightens it.
        int paint = searchTone(start, opacity, surfaces, first, labelContrast, controlContrast,
                !darkFirst);
        if (paint != 0) {
            return new int[] {paint, first};
        }
        paint = searchTone(start, opacity, surfaces, second, labelContrast, controlContrast,
                darkFirst);
        if (paint != 0) {
            return new int[] {paint, second};
        }
        return new int[] {start, first};
    }

    /** @return 0 when no tone in that direction passes */
    private static int searchTone(int start, float opacity, int[] surfaces, int label,
            double labelContrast, double controlContrast, boolean darker) {
        final Cam cam = Cam.fromInt(start);
        float lstar = CamUtils.lstarFromInt(start);
        int paint = start;
        while (lstar >= 0f && lstar <= 100f) {
            if (passes(paint, opacity, surfaces, label, labelContrast, controlContrast)) {
                return paint;
            }
            lstar += darker ? -1f : 1f;
            paint = Cam.getInt(cam.getHue(), cam.getChroma(), lstar);
        }
        return 0;
    }

    private static boolean passes(int paint, float opacity, int[] surfaces, int label,
            double labelContrast, double controlContrast) {
        for (int surface : surfaces) {
            final int fill = composite(paint, surface, opacity);
            if (ColorUtils.calculateContrast(label, fill) < labelContrast
                    || ColorUtils.calculateContrast(fill, surface) < controlContrast) {
                return false;
            }
        }
        return true;
    }

    /** Moves {@code start} along L* until its fill clears {@code surface}. */
    private static int solveAgainst(int start, float opacity, int surface, double contrast,
            boolean darker) {
        final Cam cam = Cam.fromInt(start);
        float lstar = CamUtils.lstarFromInt(start);
        int paint = start;
        while (lstar >= 0f && lstar <= 100f) {
            if (ColorUtils.calculateContrast(composite(paint, surface, opacity), surface)
                    >= contrast) {
                return paint;
            }
            lstar += darker ? -1f : 1f;
            paint = Cam.getInt(cam.getHue(), cam.getChroma(), lstar);
        }
        return paint;
    }

    /**
     * Opaque fill with its own label. White is tried first, then a dark label. The tone moves
     * in the given direction until the better of the two clears {@code contrast}.
     *
     * @return the paint, then its label
     */
    private static int[] solveLabeled(int start, double contrast, boolean darker) {
        final Cam cam = Cam.fromInt(start);
        float lstar = CamUtils.lstarFromInt(start);
        int paint = start;
        while (true) {
            final double white = ColorUtils.calculateContrast(WHITE, paint);
            if (white >= contrast) {
                return new int[] {paint, WHITE};
            }
            final double dark = ColorUtils.calculateContrast(DARK_LABEL, paint);
            if (dark >= contrast || lstar <= 0f || lstar >= 100f) {
                return new int[] {paint, dark >= white ? DARK_LABEL : WHITE};
            }
            lstar += darker ? -1f : 1f;
            paint = Cam.getInt(cam.getHue(), cam.getChroma(), lstar);
        }
    }

    /**
     * A chip tinted in one hue: the paint's wash over {@code surface}, and text in the same hue,
     * lighter in dark theme and deeper in light theme, moving a tone further until it clears the
     * fill. Pale's paints are near white in dark theme and near black in light theme, so a wash
     * of them is only gray: its chips take the paint itself and the hue's other extreme.
     *
     * @param key the paint whose hue and chroma give the text tones
     * @return the fill, then its text
     */
    private static int[] chip(int paint, int key, int surface, float wash, boolean pale,
            boolean night, double contrast) {
        final Cam cam = Cam.fromInt(key);
        if (pale) {
            return new int[] {paint, tone(cam.getHue(), cam.getChroma(), night ? 900 : 50)};
        }
        final int fill = composite(paint, surface, wash);
        final int[] shades = night ? CHIP_TEXT_DARK : CHIP_TEXT_LIGHT;
        int text = 0;
        for (int shade : shades) {
            text = tone(cam.getHue(), cam.getChroma(), shade);
            if (ColorUtils.calculateContrast(text, fill) >= contrast) {
                break;
            }
        }
        return new int[] {fill, text};
    }

    private static int composite(int foreground, int background, float opacity) {
        if (opacity <= 0f) {
            return background;
        }
        final float inverse = 1f - opacity;
        final int r = channel(Color.red(foreground), Color.red(background), opacity, inverse);
        final int g = channel(Color.green(foreground), Color.green(background), opacity, inverse);
        final int b = channel(Color.blue(foreground), Color.blue(background), opacity, inverse);
        return Color.rgb(r, g, b);
    }

    private static int channel(int foreground, int background, float opacity, float inverse) {
        return Math.min(255, Math.round(foreground * opacity + background * inverse));
    }

    /**
     * Opaque color for a system dynamic-color resource. {@code name} is the overlay token
     * without the {@code system_} prefix or the {@code _light}/{@code _dark} suffix.
     * Palette shades are the same in both appearances. Role colors follow {@code night}.
     */
    public static int overlayColor(String name, boolean night, Tokens light, Tokens dark) {
        if (name.startsWith(THEME_ROLE_PREFIX)) {
            return themeRoleColor(name.substring(THEME_ROLE_PREFIX.length()),
                    night ? dark : light, night);
        }
        final int shade = paletteShade(name);
        if (shade >= 0) {
            if (name.startsWith("neutral")) {
                return tone(0f, 0f, shade);
            }
            final int key = name.startsWith("accent1_") ? light.primary : light.companion;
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
                // The active row is a light wash of the panel, so its text stays the panel's.
                return tokens.text;
            case "inset":
                return tokens.inset;
            case "track":
                return tokens.track;
            case "line":
                return tokens.divider;
            case "boundary":
                return tokens.boundary;
            case "text":
                return tokens.text;
            case "sub":
                return tokens.secondary;
            case "disabled":
                return tokens.disabled;
            case "control":
                return tokens.controlOnPanel;
            case "control_on_page":
                return tokens.controlOnPage;
            case "on_control":
                return tokens.onStrong;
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
                // They stay neutral; green status belongs to tertiary_container.
                return tokens.track;
            case "tertiary_container":
                return tokens.statusOnPage;
            case "control_highlight":
                // The ripple. Translucent, as in Monet, so a foreground ripple keeps its content.
                return night ? 0x33FFFFFF : 0x1F000000;
            case "on_primary_container":
            case "on_secondary_container":
            case "on_tertiary_container":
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
                return tokens.page;
            case "text_hint_inverse":
            case "text_secondary_and_tertiary_inverse":
            case "text_secondary_and_tertiary_inverse_disabled":
                return tokens.secondary;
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

    /**
     * Accent text on inverse_surface, which is dark in light theme and light in dark theme.
     * Starts at tone 80 or 40 of the primary hue and moves away from the surface until it clears.
     */
    private static int inversePrimary(Tokens tokens, boolean night) {
        final Cam cam = Cam.fromInt(tokens.primary);
        final int surface = tokens.text;
        for (int shade = night ? 600 : 200; shade >= 0 && shade <= 1000;
                shade += night ? 50 : -50) {
            final int color = tone(cam.getHue(), cam.getChroma(), shade);
            if (ColorUtils.calculateContrast(color, surface) >= tokens.labelContrast) {
                return color;
            }
        }
        return night ? 0xFF000000 : 0xFFFFFFFF;
    }

    /** Error stays off the pair. These fixtures are not the tuned semantic colors. */
    private static int errorColor(String name, Tokens tokens, boolean night) {
        if (name.contains("on_error")) {
            return name.contains("container") ? tokens.text : tokens.onError;
        }
        if (name.contains("container")) {
            return night ? 0xFF3C2426 : 0xFFF4DADD;
        }
        return tokens.error;
    }
}
