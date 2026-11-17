/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.shade.ui;

import com.android.internal.graphics.ColorUtils;
import com.android.internal.graphics.drawable.AlphaQsFaces;

/**
 * The opaque shade's two parts. Quick Settings lies on the page itself; the notifications lie on
 * a tone of the page, in the page's hue, that keeps their cards apart: lighter than the cards at
 * night, so they sit in it, and darker by day, so they stand on it.
 */
public final class ShadeSurfaceColors {
    /** The least contrast between the two parts. */
    private static final double PARTS = 1.18;
    /** The least contrast between the notification cards and their part. */
    private static final double CARDS = 1.25;

    private ShadeSurfaceColors() {}

    public static int quickSettings(int page) {
        return opaque(page);
    }

    public static int notifications(int page, int panel, boolean night) {
        page = opaque(page);
        panel = opaque(panel);
        final double[] lab = new double[3];
        ColorUtils.colorToLAB(page, lab);
        double near = lab[0];
        double far = night ? 100 : 0;
        if (!clears(tone(lab, far), page, panel, night)) return tone(lab, far);
        for (int i = 0; i < 24; i++) {
            final double l = (near + far) / 2;
            if (clears(tone(lab, l), page, panel, night)) far = l;
            else near = l;
        }
        return tone(lab, far);
    }

    public static int thumbEdge(int boundary) {
        return AlphaQsFaces.thumbEdge(boundary);
    }

    private static int tone(double[] lab, double l) {
        return opaque(ColorUtils.LABToColor(l, lab[1], lab[2]));
    }

    private static boolean clears(int tone, int page, int cards, boolean night) {
        return beyond(tone, page, night, PARTS) && beyond(tone, cards, night, CARDS);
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
