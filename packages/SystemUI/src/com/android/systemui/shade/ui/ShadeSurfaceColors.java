/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.shade.ui;

import android.graphics.Color;

import com.android.internal.graphics.ColorUtils;
import com.android.internal.graphics.alpha.AlphaThemeSettings;
import com.android.internal.graphics.drawable.AlphaQsFaces;

/**
 * The shade's two parts. Quick Settings lies on the page itself; the notifications lie on a
 * non-overlapping sheet of its own behind a lighter tone of the page at night and a darker one by
 * day, carrying the pair's tint when the surface is tinted, separated from Quick Settings above
 * and from the notification cards sitting on it. Under the Control Deck the shade is the page, as
 * Settings is, and Quick Settings lie on the deck's own tone. At the user's opacity each part
 * stays as opaque as its text needs.
 */
public final class ShadeSurfaceColors {
    /** The least contrast between the two parts. */
    private static final double PARTS = 1.18;
    /** Minimum contrast between a notification card and the notification region behind it. */
    private static final double CARDS = 1.07;
    /** The lightness gap, in L*, from the page to the panel that leaves room for the deck. */
    private static final double DECK_ROOM = 10.0;
    /** The deck's step from the page, in L*, where the panel is too close for it to sit between. */
    private static final double DECK_STEP = 5.0;
    /** The least contrast for text lying on a see-through shade, over anything behind it. */
    private static final double TEXT = 4.5;
    /** The least for secondary text there: large text's and glyphs' contrast. */
    private static final double SECONDARY = 3.0;
    /** Dashboard glass's own opacity, at which the shade blurs as much as the style's own. */
    public static final float OWN_BLUR_LEVEL = 0.72f;
    /** The least opacity of a shade that can't blur, by day and at night. */
    public static final float UNBLURRED_DAY = AlphaThemeSettings.SHADE_UNBLURRED_DAY / 100f;
    public static final float UNBLURRED_NIGHT = AlphaThemeSettings.SHADE_UNBLURRED_NIGHT / 100f;

    private ShadeSurfaceColors() {}

    /**
     * The opacity the shade takes at the user's {@code level}: the level itself when the shade
     * blurs, at least {@link #UNBLURRED_DAY} or {@link #UNBLURRED_NIGHT} when blur is off or
     * unsupported.
     */
    public static float level(float level, boolean blurs, boolean night) {
        return blurs ? level : Math.max(level, night ? UNBLURRED_NIGHT : UNBLURRED_DAY);
    }

    /**
     * The shade's blur at the user's {@code level}, as a share of the style's own radius: none when
     * solid, growing evenly as the level goes down, and the style's own at
     * {@link #OWN_BLUR_LEVEL}.
     */
    public static float blur(float level) {
        return Math.max(0f, (1f - level) / (1f - OWN_BLUR_LEVEL));
    }

    public static int quickSettings(int page) {
        return opaque(page);
    }

    /**
     * The Control Deck's tone on the page, where the panel's tiles and cards lie: halfway from the
     * page to the panel when the two are far enough apart, otherwise a step from the page away from
     * the panel, up to white or black. It carries the pair's tint when the panel is tinted.
     */
    public static int controlDeck(int page, int panel) {
        final double[] pLab = new double[3];
        final double[] cLab = new double[3];
        ColorUtils.colorToLAB(opaque(page), pLab);
        ColorUtils.colorToLAB(opaque(panel), cLab);
        final boolean usePanelHue = Math.hypot(cLab[1], cLab[2]) > Math.hypot(pLab[1], pLab[2]);
        final double a = usePanelHue ? cLab[1] : pLab[1];
        final double b = usePanelHue ? cLab[2] : pLab[2];
        final double gap = cLab[0] - pLab[0];
        final double l = Math.abs(gap) >= DECK_ROOM
                ? pLab[0] + gap / 2
                : Math.max(0.0, Math.min(100.0, pLab[0] - (gap >= 0 ? DECK_STEP : -DECK_STEP)));
        return opaque(ColorUtils.LABToColor(l, a, b));
    }

    /**
     * The surface behind the notification list: a lighter tone of the page at night and a darker
     * one by day, carrying the pair's tint when the surface is tinted, separated from the Quick
     * Settings region above it and from the notification cards sitting on it.
     */
    public static int notifications(int page, int panel, boolean night) {
        final int bg = opaque(page);
        final int cards = opaque(panel);
        final double[] pLab = new double[3];
        final double[] cLab = new double[3];
        ColorUtils.colorToLAB(bg, pLab);
        ColorUtils.colorToLAB(cards, cLab);
        final boolean usePanelHue = Math.hypot(cLab[1], cLab[2]) > Math.hypot(pLab[1], pLab[2]);
        final double l = pLab[0];
        final double a = usePanelHue ? cLab[1] : pLab[1];
        final double b = usePanelHue ? cLab[2] : pLab[2];
        final double step = night ? 0.5 : -0.5;
        int tone = bg;
        for (int i = 1; i <= 200; i++) {
            final double tl = l + i * step;
            if (tl < 0.0 || tl > 100.0) break;
            tone = opaque(ColorUtils.LABToColor(tl, a, b));
            if (clears(tone, bg, cards, night)) return tone;
        }
        return tone;
    }

    /**
     * Both shade scrims at the user's {@code level} (0.5 to 1). Quick Settings stops where the
     * notifications begin so neither overlaps the other; each keeps the style's colour, starts from
     * the level under every style, and becomes as opaque as its text needs to read over a white or
     * a black screen behind it.
     */
    public static int[] scrims(int behind, int notifications, float level, int text,
            int secondary) {
        text = opaque(text);
        secondary = opaque(secondary);
        final int qsAlpha = readable(level, behind, text, secondary, Color.TRANSPARENT);
        final int notificationsAlpha =
                readable(level, notifications, text, secondary, Color.TRANSPARENT);
        return new int[] {
                ColorUtils.setAlphaComponent(behind, qsAlpha),
                ColorUtils.setAlphaComponent(notifications, notificationsAlpha)};
    }

    /**
     * The style's own scrims, cut apart: the notifications take the opacity both layers gave them
     * together, so the style's own shade keeps its strength there.
     */
    public static int[] own(int behind, int notifications) {
        final int clear = (255 - Color.alpha(behind)) * (255 - Color.alpha(notifications));
        return new int[] {behind,
                ColorUtils.setAlphaComponent(notifications, 255 - Math.round(clear / 255f))};
    }

    public static int thumbEdge(int boundary) {
        return AlphaQsFaces.thumbEdge(boundary);
    }

    /**
     * The least alpha, by whole percents from {@code from} up, at which the inks read on
     * {@code color} over {@code under} over the screen.
     */
    private static int readable(float from, int color, int text, int secondary, int under) {
        for (int percent = Math.round(from * 100); percent < 100; percent++) {
            final int alpha = Math.round(percent * 2.55f);
            if (reads(ColorUtils.setAlphaComponent(color, alpha), text, secondary, under)) {
                return alpha;
            }
        }
        return 255;
    }

    private static boolean reads(int color, int text, int secondary, int under) {
        for (int screen : new int[] {Color.WHITE, Color.BLACK}) {
            final int bed = over(color, over(under, screen));
            if (ColorUtils.calculateContrast(text, bed) < TEXT
                    || ColorUtils.calculateContrast(secondary, bed) < SECONDARY) {
                return false;
            }
        }
        return true;
    }

    /** {@code color} at its alpha over the opaque {@code back}, blended as the display does. */
    private static int over(int color, int back) {
        final float alpha = Color.alpha(color) / 255f;
        return Color.rgb(
                Math.round(Color.red(color) * alpha + Color.red(back) * (1 - alpha)),
                Math.round(Color.green(color) * alpha + Color.green(back) * (1 - alpha)),
                Math.round(Color.blue(color) * alpha + Color.blue(back) * (1 - alpha)));
    }

    private static boolean clears(int tone, int page, int cards, boolean night) {
        return beyond(tone, page, night, PARTS)
                && ColorUtils.calculateContrast(tone, cards) >= CARDS;
    }

    /** Whether {@code tone} is lighter than {@code other} at night, darker by day, by enough. */
    private static boolean beyond(int tone, int other, boolean night, double minimum) {
        final boolean lighter = ColorUtils.calculateLuminance(tone)
                > ColorUtils.calculateLuminance(other);
        return lighter == night && ColorUtils.calculateContrast(tone, other) >= minimum;
    }

    private static int opaque(int color) {
        return ColorUtils.setAlphaComponent(color, 255);
    }
}
