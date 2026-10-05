/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.widget;

import android.content.res.Resources;
import android.graphics.drawable.GradientDrawable;
import android.view.View;

import com.android.settingslib.widget.theme.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonGroup;
import com.google.android.material.shape.AbsoluteCornerSize;

/**
 * Stock with Native keeps Material's pill and its press morph. A shape preset writes a smaller
 * corner, and this applies it while Material still draws the face. A style's drawable has
 * replaced that face, and {@code setCornerRadius} leaves the replacement alone.
 */
public final class SettingsButtonCorner {
    private SettingsButtonCorner() {}

    public static void apply(MaterialButton button) {
        if (button == null) {
            return;
        }
        Resources resources = button.getResources();
        if (resources == null) {
            return;
        }
        int radius = resources.getDimensionPixelSize(R.dimen.settingslib_preference_button_radius);
        int pill = resources.getDimensionPixelSize(R.dimen.settingslib_expressive_radius_full);
        if (radius < pill) {
            button.setCornerRadius(radius);
        }
    }

    /**
     * A connected group's buttons meet at Material's inner corners, and a checked one rounds them
     * into a pill. Below the 360dp pill, every inner corner takes the button corner instead.
     * The group shapes only the buttons visible when this runs, and not again until it changes,
     * so call it once their visibility is set.
     */
    public static void applyGroup(MaterialButtonGroup group) {
        if (group == null) {
            return;
        }
        Resources resources = group.getResources();
        if (resources == null) {
            return;
        }
        int radius = resources.getDimensionPixelSize(R.dimen.settingslib_preference_button_radius);
        int pill = resources.getDimensionPixelSize(R.dimen.settingslib_expressive_radius_full);
        if (radius < pill) {
            group.setInnerCornerSize(new AbsoluteCornerSize(radius));
        }
    }

    /**
     * The number button's own face is 32dp. Below the 360dp pill, a shape preset replaces that
     * with the button corner. A style drawable that is not this shape is left alone.
     */
    public static void applyNumber(View view) {
        if (view == null) {
            return;
        }
        Resources resources = view.getResources();
        if (resources == null || !(view.getBackground() instanceof GradientDrawable)) {
            return;
        }
        int radius = resources.getDimensionPixelSize(R.dimen.settingslib_preference_button_radius);
        int pill = resources.getDimensionPixelSize(R.dimen.settingslib_expressive_radius_full);
        if (radius < pill) {
            ((GradientDrawable) view.getBackground().mutate()).setCornerRadius(radius);
        }
    }
}
