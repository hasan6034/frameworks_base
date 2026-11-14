/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.internal.graphics.drawable;

import android.content.res.Resources;
import android.content.res.Resources.Theme;
import android.graphics.Canvas;

import com.android.internal.R;

/**
 * A QS package: the faces of the tiles, buttons, media card and sound control that go with a QS
 * slider design, in the palette's roles. Sizes are pixels. @hide
 */
public final class AlphaQsFaces {
    public static final int TILE = AlphaQsDesigns.TILE;
    public static final int BUTTON = AlphaQsDesigns.BUTTON;
    public static final int MEDIA = AlphaQsDesigns.MEDIA;
    /** The sound control's bar. */
    public static final int BAR = AlphaQsDesigns.BAR;
    /** The selected sound mode. */
    public static final int KNOB = AlphaQsDesigns.KNOB;
    /** What a tile's icon sits on. */
    public static final int KEY = AlphaQsDesigns.KEY;
    /** The media card's edge, over its artwork. */
    public static final int RIM = AlphaQsDesigns.RIM;
    /** A tile with labels; a split package gives the icon and label separate faces. */
    public static final int WIDE_TILE = AlphaQsDesigns.WIDE_TILE;

    private final AlphaQsDesigns mFaces = new AlphaQsDesigns();
    private final int mDesign;
    private final float mDensity;

    private AlphaQsFaces(Resources r, Theme theme, int design) {
        mDesign = design;
        mDensity = r.getDisplayMetrics().density;
        mFaces.mark = r.getColor(R.color.alpha_role_mark, theme);
        mFaces.control = r.getColor(R.color.alpha_role_control, theme);
        mFaces.onControl = r.getColor(R.color.alpha_role_on_control, theme);
        mFaces.panel = r.getColor(R.color.alpha_role_panel, theme);
        mFaces.page = r.getColor(R.color.alpha_role_page, theme);
        mFaces.inset = r.getColor(R.color.alpha_role_inset, theme);
        mFaces.active = r.getColor(R.color.alpha_role_active, theme);
        mFaces.onActive = r.getColor(R.color.alpha_role_on_active, theme);
        mFaces.track = r.getColor(R.color.alpha_role_track, theme);
        mFaces.boundary = r.getColor(R.color.alpha_role_boundary, theme);
        mFaces.text = r.getColor(R.color.alpha_role_text, theme);
        mFaces.disabled = r.getColor(R.color.alpha_role_disabled, theme);
        mFaces.disabledTrack = r.getColor(R.color.alpha_role_disabled_track, theme);
        mFaces.onDisabledTrack = r.getColor(R.color.alpha_role_on_disabled_track, theme);
        mFaces.disabledControl = r.getColor(R.color.alpha_role_disabled_control, theme);
        mFaces.glassMark = r.getColor(R.color.alpha_role_glass_mark, theme);
        mFaces.onGlassMark = r.getColor(R.color.alpha_role_on_glass_mark, theme);
        mFaces.onMark = r.getColor(R.color.alpha_role_on_mark, theme);
    }

    /** The faces of QS design {@code design}, or null where the style's own are kept. */
    public static AlphaQsFaces create(Resources r, Theme theme, int design) {
        return AlphaQsDesigns.has(design) ? new AlphaQsFaces(r, theme, design) : null;
    }

    /** The selected QS package, also available to surfaces outside the Compose QS root. */
    public static AlphaQsFaces create(Resources r, Theme theme) {
        return create(r, theme, r.getInteger(R.integer.alpha_style_qs));
    }

    /** Whether a tile's icon sits on a {@link #KEY}. */
    public boolean hasIconKey() {
        return AlphaQsDesigns.iconKey(mDesign);
    }

    public boolean hasSplitTile() {
        return AlphaQsDesigns.splitTile(mDesign);
    }

    public boolean isGlass() {
        return AlphaQsDesigns.glass(mDesign);
    }

    /** The consumer owns the live coat and blur/high-contrast fallback. */
    public void setGlass(float coat, boolean solid, float reflection, float glint) {
        mFaces.coat = coat;
        mFaces.solid = solid;
        mFaces.reflection = reflection;
        mFaces.glint = glint;
    }

    /** These packages replace the old style's decoration on the volume panel's buttons. */
    public boolean hasViewMaterial() {
        return mDesign == 22 || mDesign == 31 || mDesign == 32 || mDesign == 41 || mDesign == 42
                || mDesign == 61 || mDesign == 62;
    }

    /** A flat package: the volume panel's body takes no decoration either. */
    public boolean isFlat() {
        return mDesign == 41 || mDesign == 42;
    }

    public void drawSurface(Canvas c, int part, float width, float height, float radius,
            boolean on, int color) {
        int save = c.save();
        c.scale(mDensity, mDensity);
        mFaces.drawSurface(c, mDesign, part, width / mDensity, height / mDensity,
                radius / mDensity, on, color);
        c.restoreToCount(save);
    }

    public void draw(
            Canvas c,
            int part,
            float width,
            float height,
            float radius,
            boolean on,
            boolean enabled) {
        draw(c, part, width, height, radius, on, enabled, 60f * mDensity);
    }

    public void draw(Canvas c, int part, float width, float height, float radius, boolean on,
            boolean enabled, float splitAt) {
        int save = c.save();
        c.scale(mDensity, mDensity);
        mFaces.draw(
                c,
                mDesign,
                part,
                width / mDensity,
                height / mDensity,
                radius / mDensity,
                on,
                enabled,
                splitAt / mDensity);
        c.restoreToCount(save);
    }

    /** The color of a face, for a fill drawn under it or a transition that starts from it. */
    public int face(int part, boolean on, boolean enabled) {
        return mFaces.face(mDesign, part, on, enabled);
    }

    /** The color of icons and text on a face. */
    public int ink(int part, boolean on, boolean enabled) {
        return mFaces.ink(mDesign, part, on, enabled);
    }
}
