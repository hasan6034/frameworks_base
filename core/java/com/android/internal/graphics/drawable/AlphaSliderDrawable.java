/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.internal.graphics.drawable;

import android.content.res.Resources;
import android.content.res.Resources.Theme;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;

import com.android.internal.R;
import com.android.internal.graphics.alpha.AlphaPalette;
import com.android.internal.graphics.alpha.AlphaThemeSettings;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;

/**
 * Resource-inflated Settings parts and the same designs for QS. Level is progress, 0..10000. @hide
 */
public final class AlphaSliderDrawable extends Drawable {
    // The share of the value's range over which the lit part reaches a track's end.
    private static final float LIT_RAMP = .06f;

    private AlphaSliderDesigns mFace;
    private int mDesign;
    private boolean mThumb, mQs, mVertical, mEnabled = true;
    private float mDensity = 1f, mTrackRadius, mThumbRadius, mHandleInset, mHandleWidth;
    private float mOwnTrackRadius = -1f;
    private boolean mThumbless;
    private int mAlpha = 255;

    public AlphaSliderDrawable() {}

    public static int design(String style, int choice) {
        if (choice < 1 || choice > 2) return 0;
        int family =
                AlphaThemeSettings.STYLE_TERRACE.equals(style)
                        ? 1
                        : AlphaThemeSettings.STYLE_ALLOY.equals(style)
                                ? 2
                                : AlphaThemeSettings.STYLE_ATMOS.equals(style)
                                                || AlphaThemeSettings.STYLE_ATMOS_SOLID.equals(
                                                        style)
                                        ? 3
                                        : AlphaThemeSettings.STYLE_CHANNEL.equals(style)
                                                ? 4
                                                : AlphaThemeSettings.STYLE_FILAMENT.equals(style)
                                                        ? 5
                                                        : AlphaThemeSettings.STYLE_DASHBOARD.equals(
                                                                        style)
                                                                ? 6
                                                                : AlphaThemeSettings
                                                                                .STYLE_DASHBOARD_GLASS
                                                                                .equals(style)
                                                                        ? 7
                                                                        : 0;
        return family == 0 ? 0 : family * 10 + choice;
    }

    public static int count(String style) {
        return design(style, 1) == 0 ? 1 : 3;
    }

    public static AlphaSliderDrawable create(
            Resources r, Theme theme, int design, boolean qs, boolean thumb) {
        AlphaSliderDrawable drawable = new AlphaSliderDrawable();
        drawable.init(r, theme, design, qs, thumb);
        return drawable;
    }

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Theme theme)
            throws XmlPullParserException, IOException {
        super.inflate(r, parser, attrs, theme);
        int id = r.getIdentifier("alpha_style_slider", "integer", "android");
        init(
                r,
                theme,
                id == 0 ? 0 : r.getInteger(id),
                false,
                "thumb"
                        .equals(
                                attrs.getAttributeValue(
                                        "http://schemas.android.com/apk/res/android", "tag")));
        // The XML belongs to its consumer, whose overlay owns the glass coat.
        if (mFace != null) {
            // Resource IDs in the XML are stable even after static-library resource merging.
            android.content.res.TypedArray a =
                    obtainAttributes(r, theme, attrs, new int[] {android.R.attr.drawable});
            int owner = a.getResourceId(0, 0);
            a.recycle();
            mFace.coat = AlphaSwitchDrawable.trackOpacity(r, theme, owner, mDesign);
        }
    }

    private void init(Resources r, Theme theme, int design, boolean qs, boolean thumb) {
        mDesign = design;
        mQs = qs;
        mThumb = thumb;
        mDensity = r.getDisplayMetrics().density;
        mTrackRadius = r.getDimension(R.dimen.alpha_shape_button) / mDensity;
        mThumbRadius = r.getDimension(R.dimen.alpha_shape_control) / mDensity;
        if (design == 0) return;
        mFace = new AlphaSliderDesigns();
        boolean glass = design / 10 == 3 || design / 10 == 7;
        mFace.mark =
                r.getColor(glass ? R.color.alpha_role_glass_mark : R.color.alpha_role_mark, theme);
        mFace.control = r.getColor(R.color.alpha_role_control, theme);
        mFace.onControl = r.getColor(R.color.alpha_role_on_control, theme);
        mFace.panel = r.getColor(R.color.alpha_role_panel, theme);
        mFace.page = r.getColor(R.color.alpha_role_page, theme);
        mFace.inset = r.getColor(R.color.alpha_role_inset, theme);
        mFace.active = r.getColor(R.color.alpha_role_active, theme);
        mFace.onActive = r.getColor(R.color.alpha_role_on_active, theme);
        mFace.track = r.getColor(R.color.alpha_role_track, theme);
        mFace.boundary = r.getColor(R.color.alpha_role_boundary, theme);
        mFace.sub = r.getColor(R.color.alpha_role_sub, theme);
        mFace.disabledTrack = r.getColor(R.color.alpha_role_disabled_track, theme);
        mFace.disabledControl = r.getColor(R.color.alpha_role_disabled_control, theme);
    }

    /**
     * Draws the accent's parts in the palette's companion instead, for the one slider picked
     * among several.
     */
    public void useCompanion(Resources r, Theme theme) {
        if (mFace == null) return;
        int companion = r.getColor(R.color.alpha_role_companion, theme);
        mFace.active = AlphaPalette.selectedTint(mFace.panel, companion, mFace.onActive,
                mFace.active);
        mFace.mark = companion;
        mFace.control = companion;
        mFace.onControl = r.getColor(R.color.alpha_role_on_companion, theme);
        invalidateSelf();
    }

    public float getGapDp() {
        return AlphaSliderDesigns.gap(mDesign);
    }

    public void setCoat(float coat) {
        if (mFace != null) mFace.coat = coat;
    }

    public void setThumbIcon(boolean thumbIcon) {
        if (mFace != null) mFace.thumbIcon = thumbIcon;
    }

    public void setVertical(boolean vertical) {
        mVertical = vertical;
    }

    public void setHandleInset(float pixels) {
        mHandleInset = pixels / mDensity;
    }

    public void setHandleWidth(float pixels) {
        mHandleWidth = pixels / mDensity;
    }

    /** A track for a slider with no thumb: no room is made for one, and its lit part is closed. */
    public void setThumbless(boolean thumbless) {
        mThumbless = thumbless;
    }

    /** The track's corner in pixels, or a negative value for the shape's button corner. */
    public void setTrackRadius(float pixels) {
        mOwnTrackRadius = pixels < 0f ? -1f : pixels / mDensity;
    }

    @Override
    public int getIntrinsicWidth() {
        return Math.round((mThumb ? AlphaSliderDesigns.thumbWidth(mDesign, mQs) : 132f) * mDensity);
    }

    @Override
    public int getIntrinsicHeight() {
        return Math.round(
                (mThumb
                                ? AlphaSliderDesigns.thumbHeight(mDesign, mQs)
                                : mQs ? 40f : AlphaSliderDesigns.trackHeight(mDesign))
                        * mDensity);
    }

    @Override
    public boolean isStateful() {
        return true;
    }

    @Override
    protected boolean onStateChange(int[] states) {
        boolean enabled = false;
        for (int state : states) if (state == android.R.attr.state_enabled) enabled = true;
        if (enabled == mEnabled) return false;
        mEnabled = enabled;
        invalidateSelf();
        return true;
    }

    @Override
    protected boolean onLevelChange(int level) {
        invalidateSelf();
        return true;
    }

    @Override
    public boolean onLayoutDirectionChanged(int direction) {
        invalidateSelf();
        return true;
    }

    @Override
    public void setAlpha(int alpha) {
        mAlpha = alpha;
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
        if (mFace != null) mFace.setColorFilter(filter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    @Override
    public void draw(Canvas canvas) {
        if (mFace == null || getBounds().isEmpty()) return;
        int save = canvas.save();
        canvas.translate(getBounds().left, getBounds().top);
        canvas.scale(mDensity, mDensity);
        float width = getBounds().width() / mDensity, height = getBounds().height() / mDensity;
        if (mVertical) {
            canvas.translate(0f, height);
            canvas.rotate(-90f);
            float swap = width;
            width = height;
            height = swap;
        }
        if (mAlpha != 255) canvas.saveLayerAlpha(-32f, -32f, width + 32f, height + 32f, mAlpha);
        mFace.vertical = mVertical;
        if (mThumb) mFace.thumb(canvas, mDesign, mQs, width, height, mThumbRadius, mEnabled);
        else {
            if (!mVertical && getLayoutDirection() == View.LAYOUT_DIRECTION_RTL) {
                canvas.translate(width, 0f);
                canvas.scale(-1f, 1f);
            }
            float inset = Math.min(mHandleInset, width / 2f);
            float fraction = getLevel() / 10000f;
            float center = Math.max(inset, Math.min(width - inset, width * fraction));
            // A handle kept inside the track stops short of both ends. The lit part runs out to
            // them over the last few percent, so the track is empty at 0 and full at 1.
            float lit =
                    center
                            - inset * Math.max(0f, 1f - fraction / LIT_RAMP)
                            + inset * Math.max(0f, (fraction - (1f - LIT_RAMP)) / LIT_RAMP);
            float handle = mThumbless ? 0f
                    : mHandleWidth > 0f ? mHandleWidth
                    : AlphaSliderDesigns.thumbWidth(mDesign, mQs);
            mFace.thumbless = mThumbless;
            mFace.track(
                    canvas,
                    mDesign,
                    mQs,
                    width,
                    height,
                    center,
                    lit,
                    fraction,
                    handle,
                    mOwnTrackRadius >= 0f ? mOwnTrackRadius : mTrackRadius,
                    mEnabled);
        }
        canvas.restoreToCount(save);
    }
}
