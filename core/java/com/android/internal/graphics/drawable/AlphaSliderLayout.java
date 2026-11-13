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
     * The bar meter: equal bars along the track, of which the one at the value is the thumb. The
     * pitch follows the thickness, so a thicker slider never has thinner bars.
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
        /** One bar, along the track. */
        public final float width;
        /** The outer corner of the two end bars. */
        public final float well;
        /** The largest icon the thumb's bar holds inside its frame. */
        public final float icon;

        private Bars(float length, float thickness, float radius, float fraction) {
            inset = thickness * .1f;
            gap = Math.max(1f, thickness * .05f);
            well = Math.max(CORNER, Math.min(radius, thickness / 2f) - inset);
            float usable = Math.max(0f, length - 2f * inset);
            count = Math.max(3, Math.round((usable + gap) / Math.max(7f, thickness * .42f)));
            width = Math.max(0f, (usable - (count - 1) * gap) / count);
            index = Math.round(Math.max(0f, Math.min(1f, fraction)) * (count - 1));
            float half = thickness / 2f - inset;
            float room = Math.min(width / 2f, half);
            if (index == 0 || index == count - 1) {
                // An end bar's curve narrows the room: the distance to the well's rounded outline.
                float x = Math.abs(centre() - length / 2f) - (usable / 2f - well);
                float y = well - half;
                float outside = (float) Math.hypot(Math.max(x, 0f), Math.max(y, 0f));
                room = Math.min(room, well - outside - Math.min(Math.max(x, y), 0f));
            }
            icon = Math.max(0f, Math.min(iconSize(thickness), 2f * (room - FRAME - AIR)));
        }

        /** Where a bar starts, from the track's start. */
        public float left(int bar) {
            return inset + bar * (width + gap);
        }

        /** The centre of the thumb's bar, from the track's start. */
        public float centre() {
            return left(index) + width / 2f;
        }
    }
}
