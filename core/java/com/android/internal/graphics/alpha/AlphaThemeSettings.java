/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.graphics.alpha;

import android.content.ContentResolver;
import android.graphics.Color;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

/**
 * The user's theme choice: an object style, an independent shape policy, and a color palette.
 * It is saved in {@link Settings.Secure#THEME_CUSTOMIZATION_OVERLAY_PACKAGES}
 * beside Monet's own keys, which it never changes, so it is backed up with them.
 *
 * <p>The style is an overlay package in the {@link #KEY_STYLE} theme category, or
 * {@link #STYLE_STOCK} for none. Shape defaults to native per-style geometry. The palette is
 * Monet, or one of the Alpha palettes with one of its accents and one of its backgrounds.
 * The last Alpha palette and its choices are kept while Monet is chosen.
 *
 * <p>A work profile follows its parent user, because the theme overlays are applied to the
 * parent's managed profiles.
 *
 * @hide
 */
public final class AlphaThemeSettings {
    private static final String TAG = "AlphaThemeSettings";

    /** Theme overlay category for styles. */
    public static final String KEY_STYLE = "android.theme.customization.alpha_style";
    public static final String KEY_SHAPE = "android.theme.customization.alpha_shape";
    public static final String KEY_PALETTE_SOURCE =
            "android.theme.customization.alpha_palette_source";
    public static final String KEY_PALETTE = "android.theme.customization.alpha_palette";
    public static final String KEY_COLOR_PRIMARY =
            "android.theme.customization.alpha_color_primary";
    /** The background, one of {@link AlphaPalette#BACKGROUNDS}: a page and its surfaces. */
    public static final String KEY_BACKGROUND = "android.theme.customization.alpha_background";
    /**
     * The container neutral before backgrounds were pairs, read once a record has no
     * {@link #KEY_BACKGROUND}: soft gray, deep gray, tinted.
     */
    private static final String KEY_NEUTRAL = "android.theme.customization.alpha_neutral";
    /** The background nearest each old neutral's look. */
    private static final int[] BACKGROUND_FOR_NEUTRAL = {
            AlphaPalette.BACKGROUND_BLACK_SOFT, AlphaPalette.BACKGROUND_DARK_SOFT,
            AlphaPalette.BACKGROUND_BLACK_TINTED};
    /**
     * The unified variation per style (0..2), synchronizing its paired switch, slider and QS
     * package under this prefix and the style's name.
     */
    public static final String KEY_VARIATION = "android.theme.customization.alpha_variation";
    /**
     * The switch a style draws. Each style keeps its own choice, under this prefix and the
     * style's name, so going back to a style brings its switch back.
     */
    public static final String KEY_SWITCH = "android.theme.customization.alpha_switch";
    /** The system slider per style: every slider outside the QS style's surfaces. */
    public static final String KEY_SLIDER = "android.theme.customization.alpha_slider";
    /**
     * The QS style per style. It picks the slider that QS, the brightness bars and the volume
     * dialog's side panel draw. A style without one follows its system slider.
     */
    public static final String KEY_QS_STYLE = "android.theme.customization.alpha_qs";
    /**
     * The shade's opacity per style, in percent from {@link #SHADE_MIN} to 100, under this prefix
     * and the style's name. Without one the style keeps its own shade: solid, or Android's
     * blurred one under Dashboard glass.
     */
    public static final String KEY_SHADE = "android.theme.customization.alpha_shade";
    /** The least shade opacity a user can choose, in percent. */
    public static final int SHADE_MIN = 50;
    /**
     * The least opacity of a shade that can't blur, in percent, by day and at night, whatever the
     * level chosen: sharp content behind clashes with its text, the more so on a dark shade.
     */
    public static final int SHADE_UNBLURRED_DAY = 80;
    public static final int SHADE_UNBLURRED_NIGHT = 85;
    /** {@link Selection#shade} when the style keeps its own shade. */
    public static final int SHADE_OWN = -1;
    private static final String KEY_VERSION = "android.theme.customization.alpha_theme_version";

    /** No style overlay: AOSP's objects. */
    public static final String STYLE_STOCK = "stock";
    /** Retired object style. Reads as Terrace. */
    private static final String RETIRED_STYLE_ALPHA = "com.alpha.theme.style.alpha";
    /** Retired Lane style. Reads as Terrace; its component choices are dropped. */
    private static final String RETIRED_STYLE_CHANNEL = "com.alpha.theme.style.channel";
    /** The Terrace style's overlay package. */
    public static final String STYLE_TERRACE = "com.alpha.theme.style.terrace";
    /** Opaque satin faces and recessed wells, independent of palette. */
    public static final String STYLE_ALLOY = "com.alpha.theme.style.alloy";
    public static final String STYLE_FILAMENT = "com.alpha.theme.style.filament";
    /** The settings dashboard study: solid cards with fine edges, and a dashboard homepage. */
    public static final String STYLE_DASHBOARD = "com.alpha.theme.style.dashboard";
    /**
     * The same homepage with translucent cards over a blurred page. It draws the solid
     * Dashboard faces when window blur is off or contrast is above medium.
     */
    public static final String STYLE_DASHBOARD_GLASS = "com.alpha.theme.style.dashboardglass";
    /** Smoked glass over an in-window backdrop, independent of palette. */
    public static final String STYLE_ATMOS = "com.alpha.theme.style.atmos";
    /** Internal opaque variant of Atmos; the fallback trigger is selected separately. */
    public static final String STYLE_ATMOS_SOLID = "com.alpha.theme.style.atmossolid";

    public static final String SOURCE_MONET = "monet";
    public static final String SOURCE_ALPHA = "alpha";

    private static final int VERSION = 1;

    // Monet keys that only exist once Monet colors have been chosen or recorded.
    private static final String MONET_COLOR_SOURCE = "android.theme.customization.color_source";
    private static final String MONET_SYSTEM_PALETTE =
            "android.theme.customization.system_palette";
    private static final String MONET_ACCENT_COLOR = "android.theme.customization.accent_color";
    private static final String MONET_DYNAMIC_COLOR = "android.theme.customization.dynamic_color";
    private static final String MONET_COLOR_INDEX = "android.theme.customization.color_index";
    private static final String MONET_THEME_STYLE = "android.theme.customization.theme_style";
    private static final String MONET_COLOR_BOTH = "android.theme.customization.color_both";
    private static final String MONET_TIMESTAMP = "_applied_timestamp";
    /** A Monet seed taken from the home screen wallpaper. */
    public static final String MONET_SOURCE_HOME = "home_wallpaper";
    /** A Monet seed from the preset colors. */
    public static final String MONET_SOURCE_PRESET = "preset";
    private static final String MONET_SOURCE_LOCK = "lock_wallpaper";

    private static final String DEFAULT_STYLE = STYLE_TERRACE;
    private static final String DEFAULT_PALETTE = AlphaPalette.STYLE_EMBER;

    private AlphaThemeSettings() {}

    /** A user's theme choice. */
    public static final class Selection {
        /** The style overlay package, or null for the Stock style. */
        public final String styleOverlay;
        /** Shared outer-corner policy, independent of style and palette. */
        public final String shapePolicy;
        /** False while Monet colors the system. */
        public final boolean alphaPalette;
        /** The Alpha palette, kept while Monet is chosen. One of the {@code AlphaPalette} ids. */
        public final String palette;
        /** The accent's key; its companion follows it. */
        public final int primary;
        /** The background, 0 to {@link AlphaPalette#BACKGROUNDS} - 1. */
        public final int background;
        /** Which of the style's switches is drawn. 0 is the style's own. */
        public final int switchChoice;
        /** Which of the style's sliders the system draws. 0 is the style's own. */
        public final int sliderChoice;
        /** Which of the style's sliders the QS style draws. 0 is the style's own. */
        public final int qsChoice;
        /** Which of the style's three complete variations is selected (0..2). */
        public final int variation;
        /**
         * The style's shade opacity in percent, {@link #SHADE_MIN} to 100, or {@link #SHADE_OWN}.
         */
        public final int shade;

        Selection(String styleOverlay, String shapePolicy, boolean alphaPalette, String palette,
                int primary, int background, int switchChoice, int sliderChoice, int qsChoice,
                int variation, int shade) {
            this.styleOverlay = styleOverlay;
            this.shapePolicy = shapePolicy;
            this.alphaPalette = alphaPalette;
            this.palette = palette;
            this.primary = primary;
            this.background = background;
            this.switchChoice = switchChoice;
            this.sliderChoice = sliderChoice;
            this.qsChoice = qsChoice;
            this.variation = variation;
            this.shade = shade;
        }

        /** The palette id, or {@link AlphaPalette#STYLE_MONET} while Monet is chosen. */
        public String activePalette() {
            return alphaPalette ? palette : AlphaPalette.STYLE_MONET;
        }
    }

    /**
     * Reads the choice without writing anything. A record that has not been set up yet reads as
     * {@link #ensureInitialized} would set it up.
     */
    public static Selection read(ContentResolver resolver, int userId) {
        final JSONObject json = readJson(resolver, userId);
        if (!json.has(KEY_VERSION)) {
            fill(json, resolver, userId);
        }
        return parse(json);
    }

    /**
     * Sets up the record once, and afterwards only reads it. Migration comes before the
     * fresh-install defaults, so an existing choice is never replaced by them:
     * <ol>
     * <li>a record with a version is used as stored;
     * <li>the first Alpha settings keys are migrated, then deleted;
     * <li>a record that already holds Monet choices keeps Monet;
     * <li>otherwise it is a fresh install: Terrace and the default palette.
     * </ol>
     */
    public static Selection ensureInitialized(ContentResolver resolver, int userId) {
        final JSONObject json = readJson(resolver, userId);
        if (json.has(KEY_VERSION)) {
            boolean changed = retireStyles(json);
            if (migrateVariations(json)) {
                changed = true;
            }
            if (changed) {
                writeJson(resolver, userId, json);
            }
            return parse(json);
        }
        final boolean migrated = fill(json, resolver, userId);
        if (writeJson(resolver, userId, json) && migrated) {
            deleteLegacyKeys(resolver, userId);
        }
        return parse(json);
    }

    /** Chooses a style overlay package, or {@link #STYLE_STOCK}. */
    public static boolean setStyle(ContentResolver resolver, int userId, String style) {
        return update(resolver, userId, json -> json.put(KEY_STYLE,
                TextUtils.isEmpty(style) ? STYLE_STOCK : knownStyle(style)));
    }

    /** Chooses one corner policy for every object style, including Stock with an override. */
    public static boolean setShape(ContentResolver resolver, int userId, String shape) {
        return update(resolver, userId,
                json -> json.put(KEY_SHAPE, AlphaShapePolicy.knownName(shape)));
    }

    /**
     * Maps a unified variation choice (0..2, in the style's QS/slider choice order) to its paired
     * switch choice in {@code switch_<style>_entries}.
     */
    public static int variationSwitchChoice(String style, int variation) {
        final int v = Math.max(0, Math.min(2, variation));
        if (style == null || STYLE_STOCK.equals(style)) return 0;
        switch (knownStyle(style)) {
            case STYLE_TERRACE:
            case STYLE_FILAMENT:
                return v == 0 ? 2 : (v == 1 ? 0 : 1);
            case STYLE_DASHBOARD:
            case STYLE_DASHBOARD_GLASS:
                return v == 0 ? 2 : (v == 1 ? 1 : 0);
            default:
                return v;
        }
    }

    /** Inverse of {@link #variationSwitchChoice} for migrating legacy switch-only records. */
    public static int variationForSwitchChoice(String style, int switchChoice) {
        final int sw = Math.max(0, Math.min(2, switchChoice));
        for (int v = 0; v < 3; v++) {
            if (variationSwitchChoice(style, v) == sw) return v;
        }
        return 0;
    }

    /**
     * Chooses the current style's unified variation (0..2), synchronizing its paired switch,
     * system slider and QS style slots in {@link Settings.Secure#THEME_CUSTOMIZATION_OVERLAY_PACKAGES}.
     */
    public static boolean setVariation(ContentResolver resolver, int userId, int choice) {
        final int v = Math.max(0, Math.min(2, choice));
        return update(resolver, userId, json -> {
            final String style = knownStyle(json.optString(KEY_STYLE, DEFAULT_STYLE));
            final String varKey = componentKey(KEY_VARIATION, style);
            if (varKey == null) return;
            json.put(varKey, v);
            json.put(componentKey(KEY_QS_STYLE, style), v);
            json.put(componentKey(KEY_SLIDER, style), v);
            json.put(componentKey(KEY_SWITCH, style), variationSwitchChoice(style, v));
        });
    }

    /**
     * Chooses {@link AlphaPalette#STYLE_MONET} or an Alpha palette. Choosing Monet keeps the
     * last Alpha palette for when the user comes back.
     *
     * <p>While an Alpha palette is on, SystemUI records new wallpapers but does not reseed Monet.
     * Coming back to Monet therefore drops a seed that came from the home wallpaper, as SystemUI
     * does when the wallpaper changes, so the current wallpaper seeds it. A preset colour, or one
     * taken from the lock screen wallpaper, is the user's own choice and stays.
     */
    public static boolean setPalette(ContentResolver resolver, int userId, String palette) {
        return update(resolver, userId, json -> {
            if (AlphaPalette.usesMonet(palette)) {
                final boolean returning = SOURCE_ALPHA.equals(json.optString(KEY_PALETTE_SOURCE));
                final String source = json.optString(MONET_COLOR_SOURCE);
                json.put(KEY_PALETTE_SOURCE, SOURCE_MONET);
                if (returning && !MONET_SOURCE_PRESET.equals(source)
                        && !MONET_SOURCE_LOCK.equals(source)) {
                    json.remove(MONET_DYNAMIC_COLOR);
                    json.remove(MONET_ACCENT_COLOR);
                    json.remove(MONET_SYSTEM_PALETTE);
                    json.remove(MONET_COLOR_INDEX);
                }
            } else {
                json.put(KEY_PALETTE_SOURCE, SOURCE_ALPHA);
                json.put(KEY_PALETTE, knownPalette(palette));
            }
        });
    }

    /** Chooses the accent by its key. Its companion follows. */
    public static boolean setAccent(ContentResolver resolver, int userId, int color) {
        return update(resolver, userId, json -> json.put(KEY_COLOR_PRIMARY, toHex(color)));
    }

    /** Chooses the background, 0 to {@link AlphaPalette#BACKGROUNDS} - 1. */
    public static boolean setBackground(ContentResolver resolver, int userId, int background) {
        return update(resolver, userId, json -> {
            json.put(KEY_BACKGROUND, AlphaPalette.knownBackground(background));
            json.remove(KEY_NEUTRAL);
        });
    }

    /** The Monet seed as recorded in the theme record, which SystemUI's theme controller reads. */
    public static final class MonetChoice {
        /** {@link #MONET_SOURCE_HOME}, {@link #MONET_SOURCE_PRESET}, another source or empty. */
        public final String source;
        /** The wallpaper color's position from 1, or the preset's position. */
        public final int index;
        /** The recorded seed, or null when the wallpaper's first color is used. */
        public final Integer seed;
        /** A {@code ThemeStyle} name, or empty for the default style. */
        public final String style;

        MonetChoice(String source, int index, Integer seed, String style) {
            this.source = source;
            this.index = index;
            this.seed = seed;
            this.style = style;
        }
    }

    /** Reads the Monet seed choice without writing anything. */
    public static MonetChoice readMonetChoice(ContentResolver resolver, int userId) {
        final JSONObject json = readJson(resolver, userId);
        final String seed = json.optString(MONET_SYSTEM_PALETTE);
        return new MonetChoice(json.optString(MONET_COLOR_SOURCE),
                parseInt(json.optString(MONET_COLOR_INDEX), 1),
                TextUtils.isEmpty(seed) ? null
                        : parseColor(seed.startsWith("#") ? seed : "#" + seed, 0),
                json.optString(MONET_THEME_STYLE));
    }

    /**
     * Chooses Monet and its seed, recorded as the stock picker recorded it: a home wallpaper
     * color by its position from 1, or a preset color. The wallpaper's first color records no
     * seed, so it follows the wallpaper.
     *
     * @param style a {@code ThemeStyle} name
     * @param bothWallpapers whether the lock screen shares the home screen's wallpaper colors
     */
    public static boolean setMonetColor(ContentResolver resolver, int userId, String source,
            int index, int seed, String style, boolean bothWallpapers) {
        return update(resolver, userId, json -> {
            final boolean preset = MONET_SOURCE_PRESET.equals(source);
            json.put(KEY_PALETTE_SOURCE, SOURCE_MONET);
            json.remove(MONET_ACCENT_COLOR);
            json.remove(MONET_SYSTEM_PALETTE);
            json.put(MONET_COLOR_SOURCE, source);
            json.put(MONET_COLOR_INDEX, String.valueOf(index));
            json.put(MONET_THEME_STYLE, style);
            final String hex = String.format(Locale.ROOT, "%06X", 0xFFFFFF & seed);
            if (preset) {
                json.put(MONET_ACCENT_COLOR, hex);
                json.remove(MONET_COLOR_BOTH);
            } else {
                json.put(MONET_COLOR_BOTH, bothWallpapers ? "1" : "0");
            }
            if (preset || index != 1) {
                json.put(MONET_SYSTEM_PALETTE, hex);
            }
            json.put(MONET_TIMESTAMP, System.currentTimeMillis());
        });
    }

    /**
     * Chooses the current style's shade opacity in percent, kept between {@link #SHADE_MIN} and
     * 100, or {@link #SHADE_OWN} for the style's own shade.
     */
    public static boolean setShade(ContentResolver resolver, int userId, int percent) {
        return update(resolver, userId, json -> {
            final String key = shadeKey(knownStyle(json.optString(KEY_STYLE, DEFAULT_STYLE)));
            if (percent == SHADE_OWN) {
                json.remove(key);
            } else {
                json.put(key, knownShade(percent));
            }
        });
    }

    private interface Edit {
        void apply(JSONObject json) throws JSONException;
    }

    /** Sets the record up first when needed, in the same write as the edit. */
    private static boolean update(ContentResolver resolver, int userId, Edit edit) {
        final JSONObject json = readJson(resolver, userId);
        final boolean migrated = !json.has(KEY_VERSION) && fill(json, resolver, userId);
        try {
            edit.apply(json);
        } catch (JSONException e) {
            Log.w(TAG, "Could not update the theme record", e);
            return false;
        }
        final boolean saved = writeJson(resolver, userId, json);
        if (saved && migrated) {
            deleteLegacyKeys(resolver, userId);
        }
        return saved;
    }

    private static void deleteLegacyKeys(ContentResolver resolver, int userId) {
        Settings.Secure.putStringForUser(resolver, Settings.Secure.ALPHA_COLOR_STYLE, null,
                userId);
        Settings.Secure.putStringForUser(resolver, Settings.Secure.ALPHA_COLOR_PRIMARY, null,
                userId);
        Settings.Secure.putStringForUser(resolver, Settings.Secure.ALPHA_COLOR_SECONDARY, null,
                userId);
    }

    /**
     * Adds this user's choice to a record without one.
     *
     * @return true when it came from the first Alpha settings keys
     */
    private static boolean fill(JSONObject json, ContentResolver resolver, int userId) {
        final String legacyStyle = Settings.Secure.getStringForUser(resolver,
                Settings.Secure.ALPHA_COLOR_STYLE, userId);
        final String legacyPrimary = Settings.Secure.getStringForUser(resolver,
                Settings.Secure.ALPHA_COLOR_PRIMARY, userId);
        final String legacyCompanion = Settings.Secure.getStringForUser(resolver,
                Settings.Secure.ALPHA_COLOR_SECONDARY, userId);
        final boolean migrated = legacyStyle != null || legacyPrimary != null
                || legacyCompanion != null;
        try {
            if (migrated) {
                // Those builds drew the retired Alpha objects. Terrace is that style's successor.
                json.put(KEY_STYLE, STYLE_TERRACE);
                final boolean monet = AlphaPalette.usesMonet(legacyStyle);
                json.put(KEY_PALETTE_SOURCE, monet ? SOURCE_MONET : SOURCE_ALPHA);
                json.put(KEY_PALETTE, monet ? DEFAULT_PALETTE : knownPalette(legacyStyle));
                json.put(KEY_COLOR_PRIMARY,
                        toHex(parseInt(legacyPrimary, AlphaPalette.DEFAULT_PRIMARY)));
            } else if (json.has(MONET_COLOR_SOURCE) || json.has(MONET_SYSTEM_PALETTE)) {
                json.put(KEY_STYLE, DEFAULT_STYLE);
                json.put(KEY_PALETTE_SOURCE, SOURCE_MONET);
                json.put(KEY_PALETTE, DEFAULT_PALETTE);
            } else {
                json.put(KEY_STYLE, DEFAULT_STYLE);
                json.put(KEY_PALETTE_SOURCE, SOURCE_ALPHA);
                json.put(KEY_PALETTE, DEFAULT_PALETTE);
            }
            if (!json.has(KEY_COLOR_PRIMARY)) {
                json.put(KEY_COLOR_PRIMARY, toHex(AlphaPalette.DEFAULT_PRIMARY));
            }
            json.put(KEY_VERSION, VERSION);
        } catch (JSONException e) {
            Log.w(TAG, "Could not set up the theme record", e);
        }
        return migrated;
    }

    private static Selection parse(JSONObject json) {
        final String style = knownStyle(json.optString(KEY_STYLE, DEFAULT_STYLE));
        final String styleOverlay = STYLE_STOCK.equals(style) ? null : style;
        final boolean alphaPalette = SOURCE_ALPHA.equals(json.optString(KEY_PALETTE_SOURCE));
        final String palette = knownPalette(json.optString(KEY_PALETTE, DEFAULT_PALETTE));
        int variation = 0;
        int switchChoice = 0;
        int sliderChoice = 0;
        int qsChoice = 0;
        if (styleOverlay != null) {
            final String varKey = componentKey(KEY_VARIATION, style);
            final String qsKey = componentKey(KEY_QS_STYLE, style);
            final String slKey = componentKey(KEY_SLIDER, style);
            final String swKey = componentKey(KEY_SWITCH, style);
            if (varKey != null && json.has(varKey)) {
                variation = Math.max(0, Math.min(2, json.optInt(varKey, 0)));
            } else if (qsKey != null && json.has(qsKey)) {
                variation = Math.max(0, Math.min(2, json.optInt(qsKey, 0)));
            } else if (slKey != null && json.has(slKey)) {
                variation = Math.max(0, Math.min(2, json.optInt(slKey, 0)));
            } else if (swKey != null && json.has(swKey)) {
                variation = variationForSwitchChoice(style, json.optInt(swKey, 0));
            }
            qsChoice = variation;
            sliderChoice = variation;
            switchChoice = variationSwitchChoice(style, variation);
        }
        final String shadeKey = shadeKey(style);
        return new Selection(styleOverlay,
                AlphaShapePolicy.knownName(json.optString(KEY_SHAPE, AlphaShapePolicy.NATIVE)),
                alphaPalette, palette,
                AlphaPalette.accentTone(palette, parseColor(json.optString(KEY_COLOR_PRIMARY),
                        AlphaPalette.DEFAULT_PRIMARY)),
                background(json), switchChoice, sliderChoice, qsChoice, variation,
                json.has(shadeKey) ? knownShade(json.optInt(shadeKey, 100)) : SHADE_OWN);
    }

    /** Stock has no component keys, but it has a shade. */
    private static String shadeKey(String style) {
        return KEY_SHADE + (STYLE_STOCK.equals(style)
                ? "." + STYLE_STOCK : style.substring(style.lastIndexOf('.')));
    }

    private static int knownShade(int percent) {
        return Math.max(SHADE_MIN, Math.min(100, percent));
    }

    /**
     * Moves a retired style's choice to Terrace and drops the retired Lane style's own component
     * keys.
     */
    private static boolean retireStyles(JSONObject json) {
        boolean changed = false;
        final String style = json.optString(KEY_STYLE);
        if (RETIRED_STYLE_ALPHA.equals(style) || RETIRED_STYLE_CHANNEL.equals(style)) {
            try {
                json.put(KEY_STYLE, STYLE_TERRACE);
                changed = true;
            } catch (JSONException e) {
                Log.w(TAG, "Could not retire the style " + style, e);
            }
        }
        for (String prefix : new String[] {
                KEY_VARIATION, KEY_QS_STYLE, KEY_SLIDER, KEY_SWITCH, KEY_SHADE}) {
            if (json.remove(componentKey(prefix, RETIRED_STYLE_CHANNEL)) != null) {
                changed = true;
            }
        }
        return changed;
    }

    /**
     * Migrates pre-variation component keys ({@code alpha_qs}, {@code alpha_slider},
     * {@code alpha_switch}) into {@code alpha_variation.<style>} once per style.
     */
    private static boolean migrateVariations(JSONObject json) {
        final String[] styles = {
            STYLE_TERRACE, STYLE_ALLOY, STYLE_ATMOS, STYLE_FILAMENT, STYLE_DASHBOARD,
            STYLE_DASHBOARD_GLASS
        };
        boolean changed = false;
        for (String style : styles) {
            final String varKey = componentKey(KEY_VARIATION, style);
            if (varKey == null || json.has(varKey)) continue;
            final String qsKey = componentKey(KEY_QS_STYLE, style);
            final String slKey = componentKey(KEY_SLIDER, style);
            final String swKey = componentKey(KEY_SWITCH, style);
            if ((qsKey == null || !json.has(qsKey))
                    && (slKey == null || !json.has(slKey))
                    && (swKey == null || !json.has(swKey))) {
                continue;
            }
            final int v;
            if (qsKey != null && json.has(qsKey)) {
                v = Math.max(0, Math.min(2, json.optInt(qsKey, 0)));
            } else if (slKey != null && json.has(slKey)) {
                v = Math.max(0, Math.min(2, json.optInt(slKey, 0)));
            } else {
                v = variationForSwitchChoice(style, json.optInt(swKey, 0));
            }
            try {
                json.put(varKey, v);
                json.put(qsKey, v);
                json.put(slKey, v);
                json.put(swKey, variationSwitchChoice(style, v));
                changed = true;
            } catch (JSONException e) {
                Log.w(TAG, "Could not migrate variation for " + style, e);
            }
        }
        return changed;
    }

    /** A component's key for {@code style}: the prefix and the style's name. Null for Stock. */
    private static String componentKey(String prefix, String style) {
        if (STYLE_STOCK.equals(style)) {
            return null;
        }
        return prefix + style.substring(style.lastIndexOf('.'));
    }

    /** Unknown or retired style ids never reach OverlayManager as arbitrary package names. */
    private static String knownStyle(String style) {
        if (RETIRED_STYLE_ALPHA.equals(style) || RETIRED_STYLE_CHANNEL.equals(style)) {
            return STYLE_TERRACE;
        }
        if (STYLE_STOCK.equals(style) || STYLE_TERRACE.equals(style)
                || STYLE_ALLOY.equals(style) || STYLE_FILAMENT.equals(style)
                || STYLE_DASHBOARD.equals(style) || STYLE_DASHBOARD_GLASS.equals(style)
                || STYLE_ATMOS.equals(style)
                || STYLE_ATMOS_SOLID.equals(style)) {
            return style;
        }
        if (!TextUtils.isEmpty(style)) {
            Log.w(TAG, "Unknown style " + style + ", using " + DEFAULT_STYLE);
        }
        return DEFAULT_STYLE;
    }

    /**
     * Retired ids map to their successor (see {@link AlphaPalette}), so an existing record keeps
     * a palette close to the one it had. An unknown id falls back to the fresh-install default.
     */
    private static String knownPalette(String palette) {
        final String known = AlphaPalette.known(palette);
        if (known != null) {
            return known;
        }
        if (!TextUtils.isEmpty(palette)) {
            Log.w(TAG, "Unknown palette " + palette + ", using " + DEFAULT_PALETTE);
        }
        return DEFAULT_PALETTE;
    }

    /** The stored background, or the one nearest an older record's neutral. */
    private static int background(JSONObject json) {
        if (json.has(KEY_BACKGROUND)) {
            return AlphaPalette.knownBackground(json.optInt(KEY_BACKGROUND, 0));
        }
        final int neutral = json.optInt(KEY_NEUTRAL, 0);
        return BACKGROUND_FOR_NEUTRAL[neutral >= 0 && neutral < BACKGROUND_FOR_NEUTRAL.length
                ? neutral : 0];
    }

    private static JSONObject readJson(ContentResolver resolver, int userId) {
        final String value = Settings.Secure.getStringForUser(resolver,
                Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES, userId);
        if (!TextUtils.isEmpty(value)) {
            try {
                return new JSONObject(value);
            } catch (JSONException e) {
                Log.w(TAG, "Unreadable theme record, starting over", e);
            }
        }
        return new JSONObject();
    }

    private static boolean writeJson(ContentResolver resolver, int userId, JSONObject json) {
        final boolean saved = Settings.Secure.putStringForUser(resolver,
                Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES, json.toString(), userId);
        if (!saved) {
            Log.w(TAG, "Could not save the theme record for user " + userId);
        }
        return saved;
    }

    private static String toHex(int color) {
        return String.format(Locale.ROOT, "#%06X", 0xFFFFFF & color);
    }

    private static int parseColor(String value, int fallback) {
        if (TextUtils.isEmpty(value)) {
            return fallback;
        }
        try {
            return Color.parseColor(value) | 0xFF000000;
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private static int parseInt(String value, int fallback) {
        if (TextUtils.isEmpty(value)) {
            return fallback;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
