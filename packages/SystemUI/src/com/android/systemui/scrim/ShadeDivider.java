/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.scrim;

import android.graphics.Path;

/**
 * The shade divider: the notifications' top edge under Quick Settings, edge to edge. From the
 * plateau at {@code top} it rises by {@code lip} toward the start edge and falls by it toward the
 * end edge, each bend over {@code reach} of the width. A lip of 0 is a straight edge.
 *
 * <p>The scrims, Quick Settings' cut-out and the notification list's clip all draw it from the same
 * numbers, so the shade's two parts meet along one curve and never gap or overlap.
 */
public final class ShadeDivider {
    // A bend leaves the screen edge nearly upright and lands level on the plateau: the edge
    // handle sits close to the edge, most of the way to the plateau; the inner one on it.
    private static final float EDGE_HANDLE_X = 0.06f;
    private static final float EDGE_HANDLE_Y = 0.68f;
    private static final float INNER_HANDLE_X = 0.42f;
    private static final float MAX_REACH = 0.45f;

    private ShadeDivider() {}

    /** The horizontal span of each bend for a shade {@code width} wide. */
    public static float bendWidth(float width, float reach) {
        return Math.max(0f, Math.min(MAX_REACH, reach)) * width;
    }

    /**
     * Adds the region under the divider: the curved top edge from {@code left} to {@code right},
     * the sides down to {@code bottom}, and bottom corners of {@code bottomRadius}.
     */
    public static void addRegion(Path path, float left, float top, float right, float bottom,
            float lip, float reach, boolean rtl, float bottomRadius) {
        if (right <= left || bottom <= top) {
            return;
        }
        final float startLip = lip <= 0f ? 0f : rtl ? lip : -lip;
        final float lowest = top + Math.max(0f, lip);
        final float radius = Math.max(0f, Math.min(bottomRadius,
                Math.min((right - left) / 2f, (bottom - lowest) / 2f)));
        path.moveTo(left, top + startLip);
        addTopEdge(path, left, top, right, lip, reach, rtl);
        path.lineTo(right, bottom - radius);
        path.cubicTo(right, bottom - radius, right, bottom, right - radius, bottom);
        path.lineTo(left + radius, bottom);
        path.cubicTo(left + radius, bottom, left, bottom, left, bottom - radius);
        path.close();
    }

    /** Continues {@code path}, which stands at the start edge, along the divider to the end edge. */
    private static void addTopEdge(Path path, float left, float top, float right, float lip,
            float reach, boolean rtl) {
        if (lip <= 0f) {
            path.lineTo(right, top);
            return;
        }
        final float leftLip = rtl ? lip : -lip;
        final float rightLip = -leftLip;
        final float bend = bendWidth(right - left, reach);
        path.cubicTo(left + EDGE_HANDLE_X * bend, top + leftLip * (1f - EDGE_HANDLE_Y),
                left + INNER_HANDLE_X * bend, top,
                left + bend, top);
        path.lineTo(right - bend, top);
        path.cubicTo(right - INNER_HANDLE_X * bend, top,
                right - EDGE_HANDLE_X * bend, top + rightLip * (1f - EDGE_HANDLE_Y),
                right, top + rightLip);
    }

    /**
     * How far the divider lies below the plateau at {@code x}: negative where it rises above it.
     */
    public static float offsetAt(float x, float left, float right, float lip, float reach,
            boolean rtl) {
        if (lip <= 0f) {
            return 0f;
        }
        final float bend = bendWidth(right - left, reach);
        final float leftLip = rtl ? lip : -lip;
        if (x <= left) {
            return leftLip;
        }
        if (x >= right) {
            return -leftLip;
        }
        if (x < left + bend) {
            return cubicY(x, left, leftLip, left + EDGE_HANDLE_X * bend,
                    leftLip * (1f - EDGE_HANDLE_Y), left + INNER_HANDLE_X * bend, 0f,
                    left + bend, 0f);
        }
        if (x > right - bend) {
            final float rightLip = -leftLip;
            return cubicY(x, right - bend, 0f, right - INNER_HANDLE_X * bend, 0f,
                    right - EDGE_HANDLE_X * bend, rightLip * (1f - EDGE_HANDLE_Y), right,
                    rightLip);
        }
        return 0f;
    }

    // The bends' x grows monotonically with t, so bisection finds the t for x.
    private static float cubicY(float x, float x0, float y0, float x1, float y1, float x2,
            float y2, float x3, float y3) {
        float lo = 0f;
        float hi = 1f;
        for (int i = 0; i < 24; i++) {
            final float t = (lo + hi) / 2f;
            if (cubic(t, x0, x1, x2, x3) < x) {
                lo = t;
            } else {
                hi = t;
            }
        }
        return cubic((lo + hi) / 2f, y0, y1, y2, y3);
    }

    private static float cubic(float t, float p0, float p1, float p2, float p3) {
        final float u = 1f - t;
        return u * u * u * p0 + 3f * u * u * t * p1 + 3f * u * t * t * p2 + t * t * t * p3;
    }
}
