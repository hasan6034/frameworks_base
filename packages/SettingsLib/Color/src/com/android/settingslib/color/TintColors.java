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
        return new int[] {fit(start, ink, floor,
                ink == Color.WHITE ? Color.BLACK : Color.WHITE), ink};
    }

    private static int wash(int seed, float amount, int surface, double floor) {
        if (Color.alpha(surface) != 255 || Float.isNaN(amount) || amount < 0 || amount > 1
                || Double.isNaN(floor) || floor < 1 || floor > 21) {
            throw new IllegalArgumentException("Expected an opaque surface, wash 0..1, floor 1..21");
        }
        return ColorUtils.blendARGB(surface, seed, amount) | Color.BLACK;
    }

    private static int fit(int start, int ink, double floor, int fallback) {
        if (ColorUtils.calculateContrast(ink, start) >= floor) return start;
        final float[] cam = new float[3];
        ColorUtils.colorToM3HCT(start, cam);
        final double away = ColorUtils.calculateLuminance(ink)
                > ColorUtils.calculateLuminance(start) ? -0.5 : 0.5;
        for (double lightness = cam[2] + away; lightness >= 0 && lightness <= 100;
                lightness += away) {
            final int color = ColorUtils.M3HCTToColor(cam[0], cam[1], (float) lightness);
            if (ColorUtils.calculateContrast(ink, color) >= floor) return color;
        }
        return fallback;
    }
}
