/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.graphics.drawable;

import android.graphics.Path;
import android.graphics.RectF;

import org.lineageos.internal.util.PowerMenuLayout;

/**
 * The flat-topped hexagon a box holds, for faces drawn as hexagons (Honeycomb's power menu): as
 * wide as the box allows, centred in it, its vertices rounded as
 * {@link PowerMenuLayout#hexCorner}.
 * @hide
 */
public final class AlphaHexagon {
    private static final float SQRT3 = (float) Math.sqrt(3);

    private AlphaHexagon() { }

    /** Sets {@code path} to the hexagon in the box from (l, t) to (r, b), rounded to corner. */
    public static void inscribe(Path path, float l, float t, float r, float b, float corner) {
        path.reset();
        final float radius = Math.min((r - l) / 2f, (b - t) / SQRT3);
        if (radius <= 0f) return;
        final float cx = (l + r) / 2f;
        final float cy = (t + b) / 2f;
        final float round = PowerMenuLayout.hexCorner(radius, Math.max(0f, corner));
        if (round <= 0f) {
            for (int i = 0; i < 6; i++) {
                final double angle = Math.PI / 3 * i;
                final float x = cx + radius * (float) Math.cos(angle);
                final float y = cy + radius * (float) Math.sin(angle);
                if (i == 0) path.moveTo(x, y);
                else path.lineTo(x, y);
            }
        } else {
            // Each corner is a circle touching both sides, its centre on the line to the middle.
            final float inward = radius - 2f * round / SQRT3;
            final RectF oval = new RectF();
            for (int i = 0; i < 6; i++) {
                final double angle = Math.PI / 3 * i;
                final float x = cx + inward * (float) Math.cos(angle);
                final float y = cy + inward * (float) Math.sin(angle);
                oval.set(x - round, y - round, x + round, y + round);
                path.arcTo(oval, 60f * i - 30f, 60f, i == 0);
            }
        }
        path.close();
    }
}
