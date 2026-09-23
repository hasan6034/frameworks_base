/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.widget;

import android.content.Context;

/**
 * Text and icon colors for a preference row when an Alpha style is active. Row fills come
 * from the row drawables and the system color resources.
 * The platform installs the source from the framework palette. This library does not
 * link {@code com.android.internal}.
 */
public final class AlphaPreferenceColors {
    /** Supplies colors for the current style, or null while Monet is painting. */
    public interface Source {
        Colors current(Context context);
    }

    public static final class Colors {
        public final int text;
        public final int secondary;
        public final int disabled;

        public Colors(int text, int secondary, int disabled) {
            this.text = text;
            this.secondary = secondary;
            this.disabled = disabled;
        }
    }

    private static volatile Source sSource;

    private AlphaPreferenceColors() {}

    public static void setSource(Source source) {
        sSource = source;
    }

    public static Colors resolve(Context context) {
        final Source source = sSource;
        return source == null ? null : source.current(context);
    }
}
