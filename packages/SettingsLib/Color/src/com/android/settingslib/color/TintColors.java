/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.settingslib.color;

import android.graphics.Color;

import androidx.core.graphics.ColorUtils;

/** Opaque accent washes fitted against the neutral ink drawn on them. */
public final class TintColors {
    private TintColors() {}

    /** Returns the tint and the better black/white label, meeting the requested WCAG floor. */
    public static int[] withNeutralInk(int seed, float wash, int surface, double floor) {
        final int start = wash(seed, wash, surface, floor);
        final int ink = ColorUtils.calculateContrast(Color.WHITE, start)
                >= ColorUtils.calculateContrast(Color.BLACK, start) ? Color.WHITE : Color.BLACK;
        return new int[] {fit(start, ink, floor, true,
                ink == Color.WHITE ? Color.BLACK : Color.WHITE), ink};
    }

    /**
     * Keeps an existing opaque ink. The floor is capped at its contrast on the original surface;
     * a wash cannot repair an ink/surface pair which already misses the requested floor.
     */
    public static int withInk(int seed, float wash, int surface, int ink, double floor) {
        final int start = wash(seed, wash, surface, floor);
        if (Color.alpha(ink) != 255) throw new IllegalArgumentException("Ink must be opaque");
        final double minimum = Math.min(floor, ColorUtils.calculateContrast(ink, surface));
        return fit(start, ink, minimum, false, surface);
    }

    private static int wash(int seed, float amount, int surface, double floor) {
        if (Color.alpha(surface) != 255 || Float.isNaN(amount) || amount < 0 || amount > 1
                || Double.isNaN(floor) || floor < 1 || floor > 21) {
            throw new IllegalArgumentException("Expected an opaque surface, wash 0..1, floor 1..21");
        }
        return ColorUtils.blendARGB(surface, seed, amount) | Color.BLACK;
    }

    private static int fit(int start, int ink, double floor, boolean hct, int fallback) {
        if (ColorUtils.calculateContrast(ink, start) >= floor) return start;
        // Preserve the shipped chip (HCT) and lane (LAB) color paths while sharing the policy.
        final float[] cam = new float[3];
        final double[] lab = new double[3];
        if (hct) ColorUtils.colorToM3HCT(start, cam);
        else ColorUtils.colorToLAB(start, lab);
        final double away = ColorUtils.calculateLuminance(ink)
                > ColorUtils.calculateLuminance(start) ? -0.5 : 0.5;
        for (double lightness = (hct ? cam[2] : lab[0]) + away;
                lightness >= 0 && lightness <= 100; lightness += away) {
            final int color = hct
                    ? ColorUtils.M3HCTToColor(cam[0], cam[1], (float) lightness)
                    : ColorUtils.LABToColor(lightness, lab[1], lab[2]);
            if (ColorUtils.calculateContrast(ink, color) >= floor) return color;
        }
        return fallback;
    }
}
