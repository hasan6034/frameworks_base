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
 * Monet, or one of the Alpha palettes with one of its accents and one of its container neutrals.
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
    /** The container neutral, an index into the palette's {@link AlphaPalette#NEUTRALS}. */
    public static final String KEY_NEUTRAL = "android.theme.customization.alpha_neutral";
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
    private static final String KEY_VERSION = "android.theme.customization.alpha_theme_version";

    /** No style overlay: AOSP's objects. */
    public static final String STYLE_STOCK = "stock";
    /** Retired object style. Reads as Terrace. */
    private static final String RETIRED_STYLE_ALPHA = "com.alpha.theme.style.alpha";
    /** The Terrace style's overlay package. */
    public static final String STYLE_TERRACE = "com.alpha.theme.style.terrace";
    /** Opaque satin faces and recessed wells, independent of palette. */
    public static final String STYLE_ALLOY = "com.alpha.theme.style.alloy";
    /** Flat joined faces with a continuous leading lane. */
    public static final String STYLE_CHANNEL = "com.alpha.theme.style.channel";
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
    private static final String MONET_SOURCE_PRESET = "preset";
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
        /** The container neutral, 0 to {@link AlphaPalette#NEUTRALS} - 1. */
        public final int neutral;
        /** Which of the style's switches is drawn. 0 is the style's own. */
        public final int switchChoice;
        /** Which of the style's sliders the system draws. 0 is the style's own. */
        public final int sliderChoice;
        /** Which of the style's sliders the QS style draws. 0 is the style's own. */
        public final int qsChoice;

        Selection(String styleOverlay, String shapePolicy, boolean alphaPalette, String palette,
                int primary, int neutral, int switchChoice, int sliderChoice, int qsChoice) {
            this.styleOverlay = styleOverlay;
            this.shapePolicy = shapePolicy;
            this.alphaPalette = alphaPalette;
            this.palette = palette;
            this.primary = primary;
            this.neutral = neutral;
            this.switchChoice = switchChoice;
            this.sliderChoice = sliderChoice;
            this.qsChoice = qsChoice;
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
            if (RETIRED_STYLE_ALPHA.equals(json.optString(KEY_STYLE))) {
                try {
                    json.put(KEY_STYLE, STYLE_TERRACE);
                    writeJson(resolver, userId, json);
                } catch (JSONException e) {
                    Log.w(TAG, "Could not retire the Alpha style", e);
                }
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
     * Chooses which of the current style's switches is drawn, 0 for the style's own. Stock has
     * only AOSP's switch, so nothing is stored for it.
     */
    public static boolean setSwitch(ContentResolver resolver, int userId, int choice) {
        return update(resolver, userId, json -> {
            final String key = componentKey(KEY_SWITCH,
                    knownStyle(json.optString(KEY_STYLE, DEFAULT_STYLE)));
            if (key != null) {
                json.put(key, Math.max(0, choice));
            }
        });
    }

    /**
     * Chooses the current style's system slider. A style whose QS style was never chosen keeps
     * the slider QS drew until now, so the two choices part without QS changing.
     */
    public static boolean setSlider(ContentResolver resolver, int userId, int choice) {
        return update(resolver, userId, json -> {
            final String style = knownStyle(json.optString(KEY_STYLE, DEFAULT_STYLE));
            final String key = componentKey(KEY_SLIDER, style);
            if (key == null) return;
            final String qs = componentKey(KEY_QS_STYLE, style);
            if (!json.has(qs)) json.put(qs, Math.max(0, json.optInt(key, 0)));
            json.put(key, Math.max(0, choice));
        });
    }

    /** Chooses the current style's QS style. Stock has only AOSP's, so nothing is stored. */
    public static boolean setQsStyle(ContentResolver resolver, int userId, int choice) {
        return update(resolver, userId, json -> {
            final String key = componentKey(KEY_QS_STYLE,
                    knownStyle(json.optString(KEY_STYLE, DEFAULT_STYLE)));
            if (key != null) json.put(key, Math.max(0, choice));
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

    /** Chooses the container neutral, 0 to {@link AlphaPalette#NEUTRALS} - 1. */
    public static boolean setNeutral(ContentResolver resolver, int userId, int neutral) {
        return update(resolver, userId, json -> json.put(KEY_NEUTRAL, knownNeutral(neutral)));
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
        final int slider = componentChoice(json, KEY_SLIDER, style, 0);
        return new Selection(styleOverlay,
                AlphaShapePolicy.knownName(json.optString(KEY_SHAPE, AlphaShapePolicy.NATIVE)),
                alphaPalette, palette,
                AlphaPalette.accentTone(palette, parseColor(json.optString(KEY_COLOR_PRIMARY),
                        AlphaPalette.DEFAULT_PRIMARY)),
                knownNeutral(json.optInt(KEY_NEUTRAL, 0)),
                componentChoice(json, KEY_SWITCH, style, 0), slider,
                componentChoice(json, KEY_QS_STYLE, style, slider));
    }

    /** The stored choice for {@code style}, or {@code fallback} when none is stored. */
    private static int componentChoice(JSONObject json, String prefix, String style,
            int fallback) {
        final String key = componentKey(prefix, style);
        return key == null ? 0 : Math.max(0, json.optInt(key, fallback));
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
        if (RETIRED_STYLE_ALPHA.equals(style)) {
            return STYLE_TERRACE;
        }
        if (STYLE_STOCK.equals(style) || STYLE_TERRACE.equals(style)
                || STYLE_ALLOY.equals(style) || STYLE_CHANNEL.equals(style) || STYLE_FILAMENT.equals(style)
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

    /** A neutral outside the palette's choices reads as its first. */
    private static int knownNeutral(int neutral) {
        return neutral >= 0 && neutral < AlphaPalette.NEUTRALS ? neutral : 0;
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
