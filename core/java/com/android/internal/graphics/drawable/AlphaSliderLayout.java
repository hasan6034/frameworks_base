/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.internal.graphics.drawable;

/** Geometry shared by QS control icons and their drawn tracks. Dimensions are dp. @hide */
public final class AlphaSliderLayout {
    private AlphaSliderLayout() {}

    /** Whether the design places its own icon, in place of the track's two end icons. */
    public static boolean customIcons(int design) {
        return design == 61 || design == 62 || design == 71;
    }

    /** Whether the icon rides in the thumb: a dial or a lens. */
    public static boolean thumbIcon(int design) {
        return design == 62 || design == 71;
    }

    /** Whether the track draws the thumb too, as one of its bars. */
    public static boolean barThumb(int design) {
        return design == 61;
    }

    // The accepted vertical icon is 20dp on a 64dp track; horizontal uses the same proportion.
    public static float iconSize(float thickness) {
        return thickness * 20f / 64f;
    }

    /** A dial nearly fills its track; a lens leaves the glass around it. */
    public static float thumbSize(int design, float thickness) {
        return design == 62 ? thickness * .84f : Math.max(28f, thickness * .6f);
    }

    /** The bar meter for a track and a value. */
    public static Bars bars(float length, float thickness, float radius, float fraction) {
        return new Bars(length, thickness, radius, fraction);
    }

    /**
     * The bar meter: bars along the track, of which the one at the value is the thumb. The pitch
     * follows the thickness, so a thicker slider never has thinner bars. The thumb's bar is
     * wider than the others where it must be, to hold the icon at its full size inside its frame.
     */
    public static final class Bars {
        /** The bars' own corner, and the corner where an end bar faces its neighbour. */
        public static final float CORNER = 2f;
        // The thumb's frame, and the air between it and the icon.
        private static final float FRAME = 1.8f;
        private static final float AIR = 1.5f;

        public final int count;
        /** The bar that is the thumb. */
        public final int index;
        /** The frame around the bars. */
        public final float inset;
        public final float gap;
        /** Every bar but the thumb's, along the track. */
        public final float width;
        /** The thumb's bar, along the track. */
        public final float thumb;
        /** The outer corner of the two end bars. */
        public final float well;
        /** The icon in the thumb's bar. */
        public final float icon;
        // How far an end bar's curve cuts into the icon's frame.
        private final float mCurve;

        private Bars(float length, float thickness, float radius, float fraction) {
            inset = thickness * .1f;
            gap = Math.max(1f, thickness * .05f);
            well = Math.max(CORNER, Math.min(radius, thickness / 2f) - inset);
            float usable = Math.max(0f, length - 2f * inset);
            count = Math.max(3, Math.round((usable + gap) / Math.max(7f, thickness * .42f)));
            index = Math.round(Math.max(0f, Math.min(1f, fraction)) * (count - 1));
            float half = thickness / 2f - inset;
            float full = iconSize(thickness);
            // Across the track the icon's frame reaches this far from its middle; where that is
            // past an end bar's straight side, the bar's curve cuts into the frame.
            float y = Math.min(half, full / 2f + FRAME + AIR) - (half - well);
            mCurve = y > 0f ? well - (float) Math.sqrt(Math.max(0f, well * well - y * y)) : 0f;
            float bars = usable - (count - 1) * gap;
            // The thumb keeps the same size at every value, the ends' curve included, so the
            // bars never shift as it moves; the others keep room for their own corners.
            float holds = full + 2f * (FRAME + AIR) + mCurve;
            thumb = Math.max(0f, Math.min(Math.max(bars / count, holds),
                    bars - (count - 1) * 2f * CORNER));
            width = Math.max(0f, (bars - thumb) / (count - 1));
            icon = Math.max(0f, Math.min(full, thumb - mCurve - 2f * (FRAME + AIR)));
        }

        /** Where a bar starts, from the track's start. */
        public float left(int bar) {
            return inset + bar * (width + gap) + (bar > index ? thumb - width : 0f);
        }

        /** A bar's length along the track. */
        public float width(int bar) {
            return bar == index ? thumb : width;
        }

        /** The icon's centre, from the track's start: the thumb's, clear of an end bar's curve. */
        public float centre() {
            float centre = left(index) + thumb / 2f;
            if (index == 0) return centre + mCurve / 2f;
            if (index == count - 1) return centre - mCurve / 2f;
            return centre;
        }
    }
}
