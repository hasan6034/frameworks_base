/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.internal.util;

/**
 * Shared contract for the volume panel layout preference,
 * {@code Settings.Secure.ALPHA_VOLUME_PANEL_LAYOUT}.
 * @hide
 */
public final class VolumePanelLayout {
    /** AOSP's side panel. */
    public static final int STANDARD = 0;
    /** The side panel with its slider leaning in, beside a block naming the stream. */
    public static final int OBLIQUE = 1;
    // 2 was Spine & wheel, removed: a stored 2 reads as the default.
    /** A 60dp spine with a vertical translucent slider beside a thinner 1x1 stream annex. */
    public static final int ANNEX = 3;
    /** A pod at thumb height, the keys' slider beside the stream's level; opens into a bento. */
    public static final int POCKET_BENTO = 4;
    /** A bar along the top that keeps both screen edges clear; unfolds into a row per stream. */
    public static final int TOP_CANOPY = 5;
    /** Rails at the edge for the keys' stream and Ring (or Media); fans out into every stream. */
    public static final int DUO_RAIL = 6;
    public static final int DEFAULT = POCKET_BENTO;

    private VolumePanelLayout() { }

    public static int normalize(int value) {
        return switch (value) {
            case STANDARD, OBLIQUE, ANNEX, POCKET_BENTO, TOP_CANOPY, DUO_RAIL -> value;
            default -> DEFAULT;
        };
    }
}
