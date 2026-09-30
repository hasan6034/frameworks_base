/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.internal.graphics.drawable;

import android.content.res.Resources;
import android.content.res.Resources.Theme;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;

/** A cached gradient rim with an empty center, for native painted tracks. @hide */
public class BevelStrokeDrawable extends Drawable {
    // obtainAttributes requires ascending resource IDs; width precedes both colors.
    private static final int[] ATTRS = {android.R.attr.width, android.R.attr.startColor,
            android.R.attr.endColor, android.R.attr.radius};
    private RimState mState = new RimState();
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mRect = new RectF();

    public BevelStrokeDrawable() { mPaint.setStyle(Paint.Style.STROKE); }

    private BevelStrokeDrawable(RimState state) { this(); mState = state; }

    @Override
    public void inflate(Resources res, XmlPullParser parser, AttributeSet attrs, Theme theme)
            throws XmlPullParserException, IOException {
        super.inflate(res, parser, attrs, theme);
        final TypedArray a = obtainAttributes(res, theme, attrs, ATTRS);
        mState = new RimState();
        mState.width = a.getDimension(0, 0f);
        mState.top = a.getColor(1, 0);
        mState.bottom = a.getColor(2, 0);
        mState.radius = a.getDimension(3, 0f);
        mState.configs = a.getChangingConfigurations();
        a.recycle();
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        mRect.set(bounds);
        mRect.inset(mState.width / 2, mState.width / 2);
        mPaint.setStrokeWidth(mState.width);
        mPaint.setShader(new LinearGradient(0, bounds.top, 0, Math.max(bounds.top + 1, bounds.bottom),
                mState.top, mState.bottom, Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas canvas) {
        final float radius = Math.max(0, Math.min(mState.radius,
                Math.min(getBounds().width(), getBounds().height()) / 2f) - mState.width / 2);
        canvas.drawRoundRect(mRect, radius, radius, mPaint);
    }
    @Override public void setAlpha(int alpha) { mPaint.setAlpha(alpha); invalidateSelf(); }
    @Override public int getAlpha() { return mPaint.getAlpha(); }
    @Override public void setColorFilter(ColorFilter filter) { mPaint.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    @Override public ConstantState getConstantState() { return mState; }
    @Override public int getChangingConfigurations() {
        return super.getChangingConfigurations() | mState.configs;
    }

    private static final class RimState extends ConstantState {
        int top, bottom, configs;
        float width, radius;
        @Override public Drawable newDrawable() { return new BevelStrokeDrawable(this); }
        @Override public int getChangingConfigurations() { return configs; }
    }
}
