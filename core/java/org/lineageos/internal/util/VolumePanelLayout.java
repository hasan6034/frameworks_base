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
    /** A spine at the edge, with a wheel turning out from behind it as the slider. */
    public static final int WHEEL = 2;
    /** A 60dp spine with a vertical translucent slider beside a thinner 1x1 stream annex. */
    public static final int ANNEX = 3;
    public static final int DEFAULT = STANDARD;

    private VolumePanelLayout() { }

    public static int normalize(int value) {
        return value >= STANDARD && value <= ANNEX ? value : DEFAULT;
    }
}
