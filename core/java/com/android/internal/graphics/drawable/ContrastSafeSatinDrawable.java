/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.internal.graphics.drawable;

import android.content.res.Resources;
import android.content.res.Resources.Theme;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;

import com.android.internal.graphics.ColorUtils;
import com.android.internal.graphics.alpha.AlphaPalette;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;

/**
 * An opaque satin face whose endpoints keep the supplied foreground readable.
 * XML uses android:color for the face, android:textColor for its weakest foreground and
 * android:alpha for the maximum wash strength. Each state is a separate selector item.
 * Inflation resolves the material once; the cached GradientDrawable state holds the colors.
 * No settings read, palette generation or per-frame contrast solving happens here.
 * @hide
 */
public class ContrastSafeSatinDrawable extends GradientDrawable {
    // obtainAttributes requires ascending resource IDs; textColor precedes color.
    private static final int[] ATTRS = {
            android.R.attr.textColor, android.R.attr.color, android.R.attr.alpha};

    public ContrastSafeSatinDrawable() {}

    @Override
    public void inflate(Resources res, XmlPullParser parser, AttributeSet attrs, Theme theme)
            throws XmlPullParserException, IOException {
        final TypedArray a = obtainAttributes(res, theme, attrs, ATTRS);
        final int foreground = a.getColor(0, Color.WHITE);
        final int face = a.getColor(1, Color.BLACK);
        final float strength = Math.max(0f, Math.min(1f, a.getFloat(2, 0f)));
        final int configs = a.getChangingConfigurations();
        a.recycle();
        super.inflate(res, parser, attrs, theme);
        setChangingConfigurations(getChangingConfigurations() | configs);
        setOrientation(Orientation.TR_BL);
        setColors(new int[] {endpoint(face, foreground, Color.WHITE, strength),
                endpoint(face, foreground, Color.BLACK, strength)});
    }

    static int endpoint(int face, int foreground, int light, float strength) {
        final boolean fillLabel = AlphaPalette.isLabelInk(foreground);
        final double floor = fillLabel
                ? labelFloor(AlphaPalette.fillLabelContrast(foreground, face))
                : contrastFloor(ColorUtils.calculateContrast(foreground, face));
        final boolean red = light == Color.WHITE && AlphaPalette.isRed(face);
        for (int alpha = Math.round(255 * strength); alpha > 0; alpha--) {
            final int candidate = ColorUtils.blendARGB(face, light, alpha / 255f);
            if (red && !AlphaPalette.isRed(candidate)) continue;
            final double contrast = fillLabel
                    ? AlphaPalette.fillLabelContrast(foreground, candidate)
                    : ColorUtils.calculateContrast(foreground, candidate);
            if (contrast >= floor) return candidate;
        }
        return face;
    }

    private static final double[] LABEL_TIERS = {75.0, 67.5, 54.0};
    private static final double[] CONTRAST_TIERS = {7.0, 5.5, 4.5, 3.5, 3.0};

    private static double labelFloor(double actual) {
        for (double tier : LABEL_TIERS) {
            if (actual >= tier) return tier;
        }
        return actual;
    }

    /** Keep the palette's standard, medium or high contrast tier, not its exact excess. */
    private static double contrastFloor(double actual) {
        for (double tier : CONTRAST_TIERS) {
            // Palette integer rounding can land just below a requested tier.
            if (actual >= tier - 0.1) return Math.min(actual, tier);
        }
        return actual;
    }
}
