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
    public static final int HONEYCOMB = 4;
    public static final int DEFAULT = SPLIT;

    private static final float SQRT3 = (float) Math.sqrt(3);
    // A larger corner would round a hexagon's sides away and leave a circle.
    private static final float MAX_HEX_CORNER = 0.4f;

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
        return value >= VERTICAL && value <= HONEYCOMB ? value : DEFAULT;
    }

    /**
     * Where Honeycomb puts {@code count} actions, 1 to 6: x and y of each hexagon's centre in
     * action order, from the middle of the cluster's bounds. The hexagons are flat-topped,
     * {@code radius} from centre to vertex and {@code gap} apart. Two sit side by side; three
     * are top left, centre and top right; four are two over two; five are a centre with one at
     * each corner; six add one above the centre, for restart lists that also offer Download.
     * Level neighbours meet point to point. The first action takes the centre where there is
     * one, otherwise the top left; the rest fill top left, top right, bottom left, bottom right
     * and top. x grows toward the end. {@code corner} is the shape's corner, rounded as
     * {@link #hexCorner}; a rounded point falls short of its vertex, so level neighbours close up
     * by that much and keep the same gap as the sides.
     */
    public static float[] honeycomb(int count, float radius, float gap, float corner) {
        float apothem = radius * SQRT3 / 2;
        float pitch = 2 * apothem + gap;
        float dx = pitch * SQRT3 / 2;
        float dy = pitch / 2;
        float join = radius + gap / 2 - hexCorner(radius, corner) * (2 / SQRT3 - 1);
        float[] cells = switch (count) {
            case 1 -> new float[] {0, 0};
            case 2 -> new float[] {-join, 0, join, 0};
            case 3 -> new float[] {0, 0, -dx, -dy, dx, -dy};
            case 4 -> new float[] {-join, -dy, join, -dy, -join, dy, join, dy};
            case 5 -> new float[] {0, 0, -dx, -dy, dx, -dy, -dx, dy, dx, dy};
            case 6 -> new float[] {0, 0, -dx, -dy, dx, -dy, -dx, dy, dx, dy, 0, -pitch};
            default -> throw new IllegalArgumentException("Honeycomb holds 1 to 6: " + count);
        };
        float top = Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;
        for (int i = 1; i < cells.length; i += 2) {
            top = Math.min(top, cells[i] - apothem);
            bottom = Math.max(bottom, cells[i] + apothem);
        }
        for (int i = 1; i < cells.length; i += 2) cells[i] -= (top + bottom) / 2;
        return cells;
    }

    /** The largest radius at which every Honeycomb cluster, {@code gap} apart, fits in width. */
    public static float honeycombMaxRadius(float width, float gap) {
        // Three, five and six are the widest: a cell a slanted pitch either side of the centre.
        return (width - SQRT3 * gap) / 5;
    }

    /**
     * Where Honeycomb's back button goes under {@code cells}, a cluster from {@link #honeycomb}
     * with the same {@code radius}, {@code gap} and {@code corner}: the y of its centre, x being
     * 0. The button is a hexagon {@code backRadius} from centre to vertex, as close below the
     * cluster as the gap allows; under a centre cell that is straight below it, and under a
     * point-to-point join it rises into the notch.
     */
    public static float honeycombBack(float[] cells, float radius, float gap, float corner,
            float backRadius) {
        float low = -Float.MAX_VALUE;
        for (int i = 1; i < cells.length; i += 2) low = Math.max(low, cells[i]);
        // Level with the lowest centres the button overlaps them; a gap below their flat sides
        // it clears every cell. The clearance only grows on the way down.
        float high = low + (radius + backRadius) * SQRT3 / 2 + gap;
        for (int step = 0; step < 32; step++) {
            float y = (low + high) / 2;
            if (clearance(cells, radius, corner, backRadius, y) >= gap) high = y;
            else low = y;
        }
        return high;
    }

    private static float clearance(float[] cells, float radius, float corner, float backRadius,
            float y) {
        float clearance = Float.MAX_VALUE;
        for (int i = 0; i < cells.length; i += 2) {
            clearance = Math.min(clearance,
                    hexGap(cells[i], y - cells[i + 1], radius, backRadius, corner));
        }
        return clearance;
    }

    /**
     * The space between two flat-topped hexagons rounded as {@link #hexCorner}, their centres
     * {@code dx} and {@code dy} apart; 0 or less where they overlap.
     */
    private static float hexGap(float dx, float dy, float r1, float r2, float corner) {
        // Each is a sharp core grown by its rounding, and two such cores are as far apart as one
        // centre is from a core as large as both around the other.
        float c1 = hexCorner(r1, corner);
        float c2 = hexCorner(r2, corner);
        return toHex(dx, dy, r1 - 2 * c1 / SQRT3 + r2 - 2 * c2 / SQRT3) - c1 - c2;
    }

    /** The distance from (x, y) to a flat-topped hexagon r from centre to vertex at the origin. */
    private static float toHex(float x, float y, float r) {
        x = Math.abs(x);
        y = Math.abs(y);
        float apothem = r * SQRT3 / 2;
        if (y <= apothem && SQRT3 * x + y <= SQRT3 * r) return 0;
        return Math.min(toSegment(x, y, r, 0, r / 2, apothem),
                toSegment(x, y, r / 2, apothem, 0, apothem));
    }

    private static float toSegment(float x, float y, float x1, float y1, float x2, float y2) {
        float ex = x2 - x1;
        float ey = y2 - y1;
        float t = Math.max(0, Math.min(1, ((x - x1) * ex + (y - y1) * ey) / (ex * ex + ey * ey)));
        return (float) Math.hypot(x - x1 - t * ex, y - y1 - t * ey);
    }

    /**
     * The rounding Honeycomb draws at the vertices of a hexagon {@code radius} from centre to
     * vertex, for the shape's {@code corner}.
     */
    public static float hexCorner(float radius, float corner) {
        return Math.min(corner, radius * MAX_HEX_CORNER);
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
