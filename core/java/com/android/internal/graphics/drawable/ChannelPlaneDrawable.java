/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.internal.graphics.drawable;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.Resources.Theme;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;

import com.android.internal.graphics.ColorUtils;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;

/**
 * A flat container: an opaque face, clipped to the outer corner, with a narrow
 * control wash on the start edge. The wash is 12% control over the face, the
 * amount {@code ChannelPreferenceRows} starts from. This band is too narrow for
 * a glyph, so there is no contrast walk. A stroke, when set, is the functional
 * edge and runs the whole perimeter. The width is {@code android:thickness}:
 * {@code android:strokeWidth} is a vector float, and aapt rejects a dp value.
 * The drawable cache inflates XML with a null theme, so a {@code ?attr} color
 * is stored and resolved in {@link #applyTheme}. @hide
 */
public class ChannelPlaneDrawable extends Drawable {
    /** Same first wash as the native group lane. */
    private static final float LANE_AMOUNT = 0.12f;
    // obtainAttributes requires ascending resource ids. thickness (0x01010260)
    // sits between radius and paddingStart.
    private static final int[] ATTRS = {
            android.R.attr.paddingLeft, android.R.attr.paddingTop, android.R.attr.paddingRight,
            android.R.attr.paddingBottom, android.R.attr.tint, android.R.attr.width,
            android.R.attr.color, android.R.attr.radius, android.R.attr.thickness,
            android.R.attr.paddingStart, android.R.attr.paddingEnd, android.R.attr.strokeColor,
    };

    private PlaneState mState = new PlaneState();
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mPath = new Path();
    private final RectF mRect = new RectF();
    private int mAlpha = 255;
    private boolean mMutated;

    public ChannelPlaneDrawable() {}

    private ChannelPlaneDrawable(PlaneState state) {
        mState = state;
    }

    @Override
    public void inflate(Resources res, XmlPullParser parser, AttributeSet attrs, Theme theme)
            throws XmlPullParserException, IOException {
        super.inflate(res, parser, attrs, theme);
        final TypedArray a = obtainAttributes(res, theme, attrs, ATTRS);
        mState = new PlaneState();
        readState(a);
        a.recycle();
    }

    /**
     * Pulls unresolved theme attributes out before the getters. {@code getColorStateList}
     * throws when the value is still a {@code ?attr} and the theme is null, which is how
     * every XML drawable is first inflated. Index 6 is {@code android:color}.
     */
    private void readState(TypedArray a) {
        final PlaneState state = mState;
        state.configs |= a.getChangingConfigurations();
        state.themeAttrs = a.extractThemeAttrs();
        if (a.hasValue(0)) state.padLeft = a.getDimensionPixelSize(0, state.padLeft);
        if (a.hasValue(1)) state.padTop = a.getDimensionPixelSize(1, state.padTop);
        if (a.hasValue(2)) state.padRight = a.getDimensionPixelSize(2, state.padRight);
        if (a.hasValue(3)) state.padBottom = a.getDimensionPixelSize(3, state.padBottom);
        if (a.hasValue(4)) state.lane = a.getColorStateList(4);
        if (a.hasValue(5)) state.band = a.getDimension(5, state.band);
        if (a.hasValue(6)) state.face = a.getColorStateList(6);
        if (a.hasValue(7)) state.radius = a.getDimension(7, state.radius);
        if (a.hasValue(8)) state.strokeWidth = a.getDimension(8, state.strokeWidth);
        if (a.hasValue(9)) state.padStart = a.getDimensionPixelSize(9, state.padStart);
        if (a.hasValue(10)) state.padEnd = a.getDimensionPixelSize(10, state.padEnd);
        if (a.hasValue(11)) state.stroke = a.getColorStateList(11);
    }

    @Override
    public void applyTheme(Theme theme) {
        super.applyTheme(theme);
        if (mState.themeAttrs != null) {
            final TypedArray a = theme.resolveAttributes(mState.themeAttrs, ATTRS);
            readState(a);
            a.recycle();
        }
        mState.face = themed(mState.face, theme);
        mState.lane = themed(mState.lane, theme);
        mState.stroke = themed(mState.stroke, theme);
        invalidateSelf();
    }

    private static ColorStateList themed(ColorStateList list, Theme theme) {
        return list != null && list.canApplyTheme() ? list.obtainForTheme(theme) : list;
    }

    @Override
    public boolean canApplyTheme() {
        return mState.canApplyTheme() || super.canApplyTheme();
    }

    @Override
    public Drawable mutate() {
        if (!mMutated && super.mutate() == this) {
            mState = new PlaneState(mState);
            mMutated = true;
        }
        return this;
    }

    @Override
    public void clearMutated() {
        super.clearMutated();
        mMutated = false;
    }

    @Override
    public void draw(Canvas canvas) {
        final Rect bounds = getBounds();
        if (bounds.isEmpty() || mState.face == null) {
            return;
        }
        final int[] state = getState();
        final int face = color(mState.face, state, Color.TRANSPARENT);
        mRect.set(bounds);
        final float radius = Math.max(0f, Math.min(mState.radius,
                Math.min(mRect.width(), mRect.height()) / 2f));
        mPath.rewind();
        mPath.addRoundRect(mRect, radius, radius, Path.Direction.CW);
        final int save = canvas.save();
        canvas.clipPath(mPath);
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setShader(null);
        paint(face);
        canvas.drawRect(mRect, mPaint);
        if (mState.band > 0f && mState.lane != null) {
            final int lane = ColorUtils.blendARGB(face, color(mState.lane, state, face),
                    LANE_AMOUNT);
            paint(lane);
            final float band = Math.min(mState.band, mRect.width());
            final boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            canvas.drawRect(rtl ? mRect.right - band : mRect.left, mRect.top,
                    rtl ? mRect.right : mRect.left + band, mRect.bottom, mPaint);
        }
        canvas.restoreToCount(save);
        if (mState.strokeWidth > 0f && mState.stroke != null) {
            final int stroke = color(mState.stroke, state, Color.TRANSPARENT);
            if (Color.alpha(stroke) != 0) {
                mPaint.setStyle(Paint.Style.STROKE);
                mPaint.setStrokeWidth(mState.strokeWidth);
                paint(stroke);
                final float inset = mState.strokeWidth / 2f;
                mRect.inset(inset, inset);
                final float inner = Math.max(0f, radius - inset);
                canvas.drawRoundRect(mRect, inner, inner, mPaint);
            }
        }
    }

    private void paint(int color) {
        mPaint.setColor(color);
        if (mAlpha != 255) {
            mPaint.setAlpha(Color.alpha(color) * mAlpha / 255);
        }
    }

    private static int color(ColorStateList list, int[] state, int fallback) {
        return list.getColorForState(state, fallback);
    }

    @Override
    public boolean getPadding(Rect padding) {
        final boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        final int start = mState.padStart >= 0 ? mState.padStart : mState.padLeft;
        final int end = mState.padEnd >= 0 ? mState.padEnd : mState.padRight;
        padding.set(rtl ? end : start, mState.padTop, rtl ? start : end, mState.padBottom);
        return padding.left != 0 || padding.top != 0 || padding.right != 0 || padding.bottom != 0;
    }

    @Override
    public boolean isStateful() {
        return stateful(mState.face) || stateful(mState.lane) || stateful(mState.stroke);
    }

    private static boolean stateful(ColorStateList list) {
        return list != null && list.isStateful();
    }

    @Override
    protected boolean onStateChange(int[] state) {
        return isStateful();
    }

    @Override
    public void setAlpha(int alpha) {
        if (mAlpha != alpha) {
            mAlpha = alpha;
            invalidateSelf();
        }
    }

    @Override
    public int getAlpha() {
        return mAlpha;
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
        mPaint.setColorFilter(filter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    @Override
    public ConstantState getConstantState() {
        return mState;
    }

    @Override
    public int getChangingConfigurations() {
        return super.getChangingConfigurations() | mState.getChangingConfigurations();
    }

    private static final class PlaneState extends ConstantState {
        ColorStateList face;
        ColorStateList lane;
        ColorStateList stroke;
        float band;
        float radius;
        float strokeWidth;
        int padLeft;
        int padTop;
        int padRight;
        int padBottom;
        int padStart = -1;
        int padEnd = -1;
        int configs;
        int[] themeAttrs;

        PlaneState() {}

        PlaneState(PlaneState orig) {
            face = orig.face;
            lane = orig.lane;
            stroke = orig.stroke;
            band = orig.band;
            radius = orig.radius;
            strokeWidth = orig.strokeWidth;
            padLeft = orig.padLeft;
            padTop = orig.padTop;
            padRight = orig.padRight;
            padBottom = orig.padBottom;
            padStart = orig.padStart;
            padEnd = orig.padEnd;
            configs = orig.configs;
            themeAttrs = orig.themeAttrs;
        }

        @Override
        public Drawable newDrawable() {
            return new ChannelPlaneDrawable(this);
        }

        @Override
        public boolean canApplyTheme() {
            return themeAttrs != null || themable(face) || themable(lane) || themable(stroke)
                    || super.canApplyTheme();
        }

        private static boolean themable(ColorStateList list) {
            return list != null && list.canApplyTheme();
        }

        @Override
        public int getChangingConfigurations() {
            return configs | configurations(face) | configurations(lane) | configurations(stroke);
        }

        private static int configurations(ColorStateList list) {
            return list == null ? 0 : list.getChangingConfigurations();
        }
    }
}
