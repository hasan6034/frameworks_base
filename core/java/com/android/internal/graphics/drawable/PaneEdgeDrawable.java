/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.internal.graphics.drawable;

import android.content.res.Resources;
import android.content.res.Resources.Theme;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.Gravity;

import com.android.internal.graphics.ColorUtils;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;

/**
 * The stroked edge of one member of a joined pane. {@code android:gravity} names the edges it
 * strokes. A member leaves its joined edges open and runs its sides to its bounds there, so a
 * column of members reads as one pane instead of stacked tiles. When {@code android:startColor} is
 * supplied on a member that closes its top edge, the perimeter carries a unified vertical gradient
 * border from that top light composited over {@code android:color}, fading smoothly into
 * {@code android:color} by {@code android:centerY} of the height. @hide
 */
public class PaneEdgeDrawable extends Drawable {
    // obtainAttributes requires ascending resource IDs.
    private static final int[] ATTRS = {android.R.attr.gravity, android.R.attr.width,
            android.R.attr.startColor, android.R.attr.centerY, android.R.attr.color,
            android.R.attr.topLeftRadius, android.R.attr.topRightRadius,
            android.R.attr.bottomLeftRadius, android.R.attr.bottomRightRadius};
    private static final ThreadLocal<Boolean> sSuppress = new ThreadLocal<>();
    private EdgeState mState = new EdgeState();
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mPath = new Path();
    private final RectF mArc = new RectF();
    private int mAlpha = 255;

    public PaneEdgeDrawable() {
        mPaint.setStyle(Paint.Style.STROKE);
    }

    private PaneEdgeDrawable(EdgeState state) {
        this();
        mState = state;
        updatePaint();
    }

    /**
     * Draws {@code drawable} while suppressing any {@link PaneEdgeDrawable} layers inside it, so
     * a variation surface that keeps the style's translucent coat paints its own perimeter rim
     * without stacking Choice 0's edge underneath.
     */
    static void drawWithoutEdges(Drawable drawable, Canvas canvas) {
        if (drawable == null) return;
        final Boolean previous = sSuppress.get();
        sSuppress.set(Boolean.TRUE);
        try {
            drawable.draw(canvas);
        } finally {
            if (previous == null) sSuppress.remove();
            else sSuppress.set(previous);
        }
    }

    @Override
    public void inflate(Resources res, XmlPullParser parser, AttributeSet attrs, Theme theme)
            throws XmlPullParserException, IOException {
        super.inflate(res, parser, attrs, theme);
        final TypedArray a = obtainAttributes(res, theme, attrs, ATTRS);
        mState = new EdgeState();
        mState.edges = a.getInt(0, Gravity.FILL);
        mState.width = a.getDimension(1, 0f);
        mState.startColor = a.getColor(2, 0);
        mState.centerY = a.getFloat(3, 0.5f);
        mState.color = a.getColor(4, 0);
        mState.topLeft = a.getDimension(5, 0f);
        mState.topRight = a.getDimension(6, 0f);
        mState.bottomLeft = a.getDimension(7, 0f);
        mState.bottomRight = a.getDimension(8, 0f);
        mState.configs = a.getChangingConfigurations();
        a.recycle();
        updatePaint();
    }

    private void updatePaint() {
        mPaint.setStrokeWidth(mState.width);
        final Rect bounds = getBounds();
        if (mState.startColor != 0 && has(Gravity.TOP) && !bounds.isEmpty()) {
            final int topColor = ColorUtils.compositeColors(mState.startColor, mState.color);
            final float stop = Math.max(0.05f, Math.min(1f, mState.centerY));
            mPaint.setColor(Color.BLACK);
            mPaint.setAlpha(mAlpha);
            mPaint.setShader(new LinearGradient(
                    0f, bounds.top, 0f, Math.max(bounds.top + 1, bounds.bottom),
                    new int[] {topColor, mState.color, mState.color},
                    new float[] {0f, stop, 1f},
                    Shader.TileMode.CLAMP));
        } else {
            mPaint.setShader(null);
            mPaint.setColor(mState.color);
            mPaint.setAlpha(Color.alpha(mState.color) * mAlpha / 255);
        }
    }

    private boolean has(int edge) {
        return (mState.edges & edge) == edge;
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        mPath.reset();
        final float half = mState.width / 2;
        final float l = bounds.left + half;
        final float t = bounds.top + half;
        final float r = bounds.right - half;
        final float b = bounds.bottom - half;
        final float limit = Math.min(bounds.width(), bounds.height()) / 2f;
        final float tl = radius(mState.topLeft, limit, half);
        final float tr = radius(mState.topRight, limit, half);
        final float bl = radius(mState.bottomLeft, limit, half);
        final float br = radius(mState.bottomRight, limit, half);
        final boolean top = has(Gravity.TOP);
        final boolean bottom = has(Gravity.BOTTOM);
        final boolean left = has(Gravity.LEFT);
        final boolean right = has(Gravity.RIGHT);
        // An open edge's sides run to the bounds, where the next member's sides continue.
        final float sideTop = top ? t : bounds.top;
        final float sideBottom = bottom ? b : bounds.bottom;

        if (top) {
            if (left) {
                mPath.moveTo(l, t + tl);
                arc(l, t, tl, 180f);
            } else {
                mPath.moveTo(l + tl, t);
            }
            mPath.lineTo(r - tr, t);
            if (right) {
                arc(r - 2 * tr, t, tr, 270f);
            }
        }
        if (right) {
            if (!top) {
                mPath.moveTo(r, sideTop);
            }
            mPath.lineTo(r, bottom ? b - br : sideBottom);
            if (bottom) {
                arc(r - 2 * br, b - 2 * br, br, 0f);
            }
        }
        if (bottom) {
            if (!right) {
                mPath.moveTo(r - br, b);
            }
            mPath.lineTo(l + bl, b);
            if (left) {
                arc(l, b - 2 * bl, bl, 90f);
            }
        }
        if (left) {
            if (!bottom) {
                mPath.moveTo(l, sideBottom);
            }
            mPath.lineTo(l, top ? t + tl : sideTop);
            if (top && bottom && right) {
                mPath.close();
            }
        }
        updatePaint();
    }

    private static float radius(float radius, float limit, float half) {
        return Math.max(0f, Math.min(radius, limit) - half);
    }

    /** A clockwise quarter arc of {@code radius} whose square starts at (x, y). */
    private void arc(float x, float y, float radius, float start) {
        if (radius <= 0f) {
            return;
        }
        mArc.set(x, y, x + 2 * radius, y + 2 * radius);
        mPath.arcTo(mArc, start, 90f, false);
    }

    @Override
    public void draw(Canvas canvas) {
        if (sSuppress.get() == Boolean.TRUE) return;
        canvas.drawPath(mPath, mPaint);
    }

    @Override
    public void setAlpha(int alpha) {
        mAlpha = alpha;
        updatePaint();
        invalidateSelf();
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
        return super.getChangingConfigurations() | mState.configs;
    }

    private static final class EdgeState extends ConstantState {
        int edges = Gravity.FILL;
        int startColor;
        float centerY = 0.5f;
        int color;
        int configs;
        float width;
        float topLeft;
        float topRight;
        float bottomLeft;
        float bottomRight;

        @Override
        public Drawable newDrawable() {
            return new PaneEdgeDrawable(this);
        }

        @Override
        public int getChangingConfigurations() {
            return configs;
        }
    }
}
