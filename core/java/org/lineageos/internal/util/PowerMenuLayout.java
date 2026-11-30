/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.internal.util;

/**
 * Shared contract for the power menu layout preference,
 * {@code Settings.Secure.ALPHA_POWER_MENU_LAYOUT}.
 * @hide
 */
public final class PowerMenuLayout {
    public static final int VERTICAL = 1;
    public static final int HORIZONTAL = 2;
    public static final int SPLIT = 3;
    public static final int DEFAULT = SPLIT;

    private PowerMenuLayout() { }

    /** The layouts' sizes in dp, from SystemUI's {@code alpha_power_menu_*} dimens. */
    public static final class Metrics {
        final float margin;
        final float padding;
        final float maxWidth;
        final float gap;
        final float utility;

        public Metrics(float margin, float padding, float maxWidth, float gap, float utility) {
            this.margin = margin;
            this.padding = padding;
            this.maxWidth = maxWidth;
            this.gap = gap;
            this.utility = utility;
        }

        /** The width inside the panel on a screen {@code widthDp} wide. */
        public float inner(int widthDp) {
            return Math.min(widthDp - 2 * margin, maxWidth) - 2 * padding;
        }
    }

    public static int normalize(int value) {
        return value >= VERTICAL && value <= SPLIT ? value : DEFAULT;
    }

    public static int utilityColumns(int widthDp, float fontScale, Metrics m) {
        return clamp(fit(m.inner(widthDp), m.utility * Math.max(1f, fontScale), m.gap), 1, 3);
    }

    /** How many items {@code size} long fit in {@code space}, {@code gap} apart. */
    private static int fit(float space, float size, float gap) {
        return (int) ((space + gap) / (size + gap));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
