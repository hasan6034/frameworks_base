/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.widget;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.VectorDrawable;
import android.util.AttributeSet;
import android.view.Gravity;

import com.android.settingslib.widget.theme.R;
import com.google.android.material.materialswitch.MaterialSwitch;

/**
 * Stock with Native keeps Material's pill track, its round thumb and the press morph. A shape
 * preset writes a button radius below that 360dp pill, and on a 32dp track that radius is the
 * switch corner: 4dp at Tight, 8dp on a rounded square, and a pill again where the radius is at
 * least half the track. The thumb corner is that radius less the 4dp gap, so the two curves share
 * a center. A style has already replaced the track, and this leaves that face alone.
 */
public class SettingsMaterialSwitch extends MaterialSwitch {
    /** Material's switch is a 52×32dp track and a 32dp thumb, with a 4dp gap around the handle. */
    private static final float TRACK_WIDTH_DP = 52f;
    private static final float TRACK_HEIGHT_DP = 32f;
    private static final float THUMB_DP = 32f;
    private static final float HANDLE_GAP_DP = 4f;
    private boolean mDesignSwitch;

    public SettingsMaterialSwitch(android.content.Context context) {
        super(context);
        applyShape();
    }

    public SettingsMaterialSwitch(android.content.Context context, AttributeSet attrs) {
        super(context, attrs);
        applyShape();
    }

    public SettingsMaterialSwitch(android.content.Context context, AttributeSet attrs,
            int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        applyShape();
    }

    private void applyShape() {
        Resources resources = getResources();
        if (resources == null) {
            return;
        }
        int designId = resources.getIdentifier("alpha_style_switch", "integer", "android");
        mDesignSwitch = designId != 0 && resources.getInteger(designId) != 0;
        if (mDesignSwitch) return;
        int radius = resources.getDimensionPixelSize(R.dimen.settingslib_preference_button_radius);
        int pill = resources.getDimensionPixelSize(R.dimen.settingslib_expressive_radius_full);
        if (radius >= pill || !(peel(getTrackDrawable()) instanceof VectorDrawable)) {
            return;
        }
        float density = resources.getDisplayMetrics().density;
        int trackW = Math.round(TRACK_WIDTH_DP * density);
        int trackH = Math.round(TRACK_HEIGHT_DP * density);
        int thumb = Math.round(THUMB_DP * density);
        int gap = Math.round(HANDLE_GAP_DP * density);
        int handle = thumb - 2 * gap;
        ColorStateList trackTint = getTrackTintList();
        ColorStateList decorationTint = getTrackDecorationTintList();
        ColorStateList thumbTint = getThumbTintList();
        setTrackDrawable(face(trackW, trackH, radius, Color.WHITE));
        GradientDrawable edge = face(trackW, trackH, radius, Color.TRANSPARENT);
        edge.setStroke(Math.max(1, Math.round(density)), Color.WHITE);
        setTrackDecorationDrawable(edge);
        setThumbDrawable(thumb(thumb, handle, Math.max(0, radius - gap)));
        if (trackTint != null) {
            setTrackTintList(trackTint);
        }
        if (decorationTint != null) {
            setTrackDecorationTintList(decorationTint);
        }
        if (thumbTint != null) {
            setThumbTintList(thumbTint);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mDesignSwitch) {
            // The gap must follow SwitchCompat's actual position during taps and drags.
            int level = 1 + Math.round(getThumbPosition() * 9999f);
            position(getTrackDrawable(), level);
            position(getThumbDrawable(), level);
        }
        super.onDraw(canvas);
    }

    private void position(Drawable drawable, int level) {
        if (drawable == null) return;
        drawable.setLayoutDirection(getLayoutDirection());
        drawable.setLevel(level);
    }

    private static Drawable peel(Drawable drawable) {
        while (drawable instanceof DrawableWrapper) {
            Drawable inner = ((DrawableWrapper) drawable).getDrawable();
            if (inner == null || inner == drawable) {
                break;
            }
            drawable = inner;
        }
        return drawable;
    }

    private static GradientDrawable face(int width, int height, int radius, int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        drawable.setSize(width, height);
        return drawable;
    }

    /** A handle centered in Material's thumb box. An inset would be optical bounds, and the
     * switch would shrink the track onto the handle. */
    private static Drawable thumb(int box, int handle, int radius) {
        GradientDrawable clear = face(box, box, 0, Color.TRANSPARENT);
        LayerDrawable layer = new LayerDrawable(new Drawable[] {clear, face(handle, handle, radius,
                Color.WHITE)});
        layer.setLayerSize(1, handle, handle);
        layer.setLayerGravity(1, Gravity.CENTER);
        return layer;
    }
}
