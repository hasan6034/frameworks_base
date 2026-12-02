/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.graphics.drawable;

import android.graphics.Path;

/**
 * A face's shape where it is not its box's rounded rectangle, such as the power menu's hexagons
 * and arc sectors. The QS faces draw every fill, stroke, rim and clip as this shape.
 * @hide
 */
public interface AlphaOutline {
    /** Honeycomb's flat-topped hexagon, as {@link AlphaHexagon} draws it. */
    AlphaOutline HEXAGON = AlphaHexagon::inscribe;

    /**
     * Sets {@code path} to the shape the box from (l, t) to (r, b) holds, its corners rounded to
     * {@code corner}. A box inset from the face's own by the same amount all round holds the
     * shape inset by as much, so strokes and rims run parallel to its edges.
     */
    void inscribe(Path path, float l, float t, float r, float b, float corner);
}
