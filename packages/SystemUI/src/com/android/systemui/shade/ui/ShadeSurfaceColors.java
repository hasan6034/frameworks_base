/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.shade.ui;

import android.graphics.Color;

import com.android.internal.graphics.ColorUtils;
import com.android.internal.graphics.drawable.AlphaQsFaces;

/** Opaque shade beds fitted around the palette's existing card and control faces. */
public final class ShadeSurfaceColors {
    private ShadeSurfaceColors() {}

    public static int notifications(int page, int panel, int inset, boolean night) {
        return plates(page, panel, inset, night)[1];
    }

    public static int quickSettings(int page, int panel, int inset, boolean night) {
        return plates(page, panel, inset, night)[0];
    }

    private static int[] plates(int page, int panel, int inset, boolean night) {
        page = opaque(page);
        panel = opaque(panel);
        int qs;
        int notifications;
        if (!night) {
            notifications = ColorUtils.calculateContrast(page, panel) >= 1.25
                    ? page : separate(page, panel, Color.BLACK, 1.25);
            qs = separate(page, panel, Color.BLACK, 1.40);
            qs = separate(qs, opaque(inset), Color.BLACK, 1.40);
            qs = separate(qs, notifications, Color.BLACK, 1.18);
        } else if (ColorUtils.calculateContrast(panel, Color.BLACK) >= 1.65) {
            notifications = separate(page, panel, Color.BLACK, 1.25);
            // Leave room for two distinct beds even on a near-black page.
            notifications = separate(notifications, Color.BLACK, Color.WHITE, 1.20);
            qs = separate(page, notifications, Color.BLACK, 1.18);
        } else {
            // Near-black cards cannot sit above two darker plates. Recess them instead;
            // their authored foregrounds and shared accent remain paired with the same face.
            qs = separate(page, panel, Color.WHITE, 1.40);
            notifications = separate(page, qs, Color.WHITE, 1.18);
        }
        return new int[]{qs, notifications};
    }

    public static int thumbEdge(int boundary) {
        return AlphaQsFaces.thumbEdge(boundary);
    }

    private static int opaque(int color) {
        return ColorUtils.setAlphaComponent(color, 255);
    }

    private static boolean clears(int color, int bed, int toward, double minimum) {
        boolean lighter = ColorUtils.calculateLuminance(color)
                > ColorUtils.calculateLuminance(bed);
        return lighter == (toward == Color.WHITE)
                && ColorUtils.calculateContrast(color, bed) >= minimum;
    }

    private static int separate(int face, int bed, int toward, double minimum) {
        face = opaque(face);
        bed = opaque(bed);
        if (clears(face, bed, toward, minimum)) return face;
        int low = 0;
        int high = 255;
        while (low < high) {
            int step = (low + high) / 2;
            int candidate = ColorUtils.blendARGB(face, toward, step / 255f);
            if (clears(candidate, bed, toward, minimum)) high = step;
            else low = step + 1;
        }
        return ColorUtils.blendARGB(face, toward, high / 255f);
    }
}
