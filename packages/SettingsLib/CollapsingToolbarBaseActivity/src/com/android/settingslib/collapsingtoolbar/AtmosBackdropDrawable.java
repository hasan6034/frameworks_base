/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.settingslib.collapsingtoolbar;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.Window;

import com.android.settingslib.widget.theme.R;

/** The fixed, in-window light behind Atmos's translucent settings objects. */
public final class AtmosBackdropDrawable extends Drawable {
    private final int mPage;
    private final int mAccent;
    private final int mCompanion;
    private final boolean mSolid;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private AtmosBackdropDrawable(int page, int accent, int companion, boolean solid) {
        mPage = page;
        mAccent = accent;
        mCompanion = companion;
        mSolid = solid;
    }

    /** Whether the Atmos style's overlay is applied to this app. */
    public static boolean isAtmos(Context context) {
        return context.getResources().getBoolean(R.bool.alpha_style_atmos);
    }

    /**
     * The collapsed bar. It paints the decor page, clipped to {@code host}, so the open toolbar
     * can stay clear and the collapsed one still matches the wash behind it.
     */
    public static Drawable scrim(Activity activity, View host) {
        return new Scrim(activity, host);
    }

    /** Replaces the window fill. Callers still clear any view that paints over the decor. */
    public static void attach(Activity activity) {
        final int page = role(activity, "page");
        final Window window = activity.getWindow();
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(page);
        window.getDecorView().setBackground(new AtmosBackdropDrawable(page,
                role(activity, "control"), role(activity, "companion"),
                activity.getResources().getBoolean(R.bool.alpha_style_atmos_solid)));
    }

    // The palette's roles are the platform's own colors, outside the SDK this library builds
    // against, so they are found by name.
    @SuppressLint("DiscouragedApi")
    private static int role(Context context, String name) {
        final int id = context.getResources().getIdentifier("alpha_role_" + name, "color",
                "android");
        return id != 0 ? context.getColor(id) : Color.TRANSPARENT;
    }

    private static RadialGradient glow(float x, float y, float radius, int color, float strength) {
        final int center = Color.argb(Math.round(255 * strength), Color.red(color),
                Color.green(color), Color.blue(color));
        return new RadialGradient(x, y, radius, center, Color.TRANSPARENT,
                Shader.TileMode.CLAMP);
    }

    /** Page, then the accent glow, then the companion glow. The size is the full page. */
    private static void paint(Canvas canvas, float left, float top, float width, float height,
            int page, int accent, int companion, boolean solid, Paint paint) {
        canvas.drawColor(page);
        if (solid || width <= 0f || height <= 0f) return;
        final float radius = Math.max(width, height) * 0.50f;
        paint.setShader(glow(left + width * 0.94f, top + height * 0.08f, radius, accent, 0.27f));
        canvas.drawCircle(left + width * 0.94f, top + height * 0.08f, radius, paint);
        paint.setShader(glow(left + width * 0.04f, top + height * 0.68f, radius, companion, 0.25f));
        canvas.drawCircle(left + width * 0.04f, top + height * 0.68f, radius, paint);
        paint.setShader(null);
    }

    @Override
    public void draw(Canvas canvas) {
        final Rect bounds = getBounds();
        paint(canvas, bounds.left, bounds.top, bounds.width(), bounds.height(),
                mPage, mAccent, mCompanion, mSolid, mPaint);
    }

    @Override
    public void setAlpha(int alpha) {
        // The page remains opaque so translucent objects always have a controlled backdrop.
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.OPAQUE;
    }

    /** A slice of the decor page. Alpha fades the collapsed bar in. The decor page stays opaque. */
    private static final class Scrim extends Drawable {
        private final Activity mActivity;
        private final View mHost;
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] mHostAt = new int[2];
        private final int[] mPageAt = new int[2];
        private int mAlpha = 255;

        private Scrim(Activity activity, View host) {
            mActivity = activity;
            mHost = host;
        }

        @Override
        public void draw(Canvas canvas) {
            if (mAlpha == 0) return;
            final View page = mActivity.getWindow().getDecorView();
            if (page.getWidth() <= 0 || page.getHeight() <= 0) return;
            mHost.getLocationInWindow(mHostAt);
            page.getLocationInWindow(mPageAt);
            final int shiftX = mHostAt[0] - mPageAt[0];
            final int shiftY = mHostAt[1] - mPageAt[1];
            final int saved = mAlpha < 255
                    ? canvas.saveLayerAlpha((float) getBounds().left, getBounds().top,
                            getBounds().right, getBounds().bottom, mAlpha)
                    : canvas.save();
            canvas.clipRect(getBounds());
            canvas.translate(-shiftX, -shiftY);
            paint(canvas, 0f, 0f, page.getWidth(), page.getHeight(),
                    role(mActivity, "page"), role(mActivity, "control"),
                    role(mActivity, "companion"),
                    mActivity.getResources().getBoolean(R.bool.alpha_style_atmos_solid), mPaint);
            canvas.restoreToCount(saved);
        }

        @Override
        public void setAlpha(int alpha) {
            if (mAlpha == alpha) return;
            mAlpha = alpha;
            invalidateSelf();
        }

        @Override
        public int getAlpha() {
            return mAlpha;
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
        }

        @Override
        public int getOpacity() {
            return mAlpha < 255 ? PixelFormat.TRANSLUCENT : PixelFormat.OPAQUE;
        }
    }
}
