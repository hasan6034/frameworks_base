/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.collapsingtoolbar;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.UiModeManager;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.View;
import android.view.Window;

import com.android.settingslib.widget.theme.R;

/**
 * The glass page wash. Permission manager, emergency alerts and Cloud media use this through
 * the shared toolbar. Settings' homepage uses the same paint.
 */
public final class GlassPageDrawable extends Drawable {
    // radial-gradient(88% 38% at 76% -4%, companion, transparent 68%), on top.
    private static final float COMPANION_RX = 0.88f;
    private static final float COMPANION_RY = 0.38f;
    private static final float COMPANION_X = 0.76f;
    private static final float COMPANION_Y = -0.04f;
    private static final float COMPANION_FADE = 0.68f;
    private static final float COMPANION_DARK = 0.23f;
    private static final float COMPANION_LIGHT = 0.30f;
    // radial-gradient(80% 32% at -8% 24%, accent, transparent 72%).
    private static final float ACCENT_RX = 0.80f;
    private static final float ACCENT_RY = 0.32f;
    private static final float ACCENT_X = -0.08f;
    private static final float ACCENT_Y = 0.24f;
    private static final float ACCENT_FADE = 0.72f;
    private static final float ACCENT_DARK = 0.19f;
    private static final float ACCENT_LIGHT = 0.24f;
    // radial-gradient(92% 38% at 96% 62%, success, transparent 70%), at the back.
    private static final float SUCCESS_RX = 0.92f;
    private static final float SUCCESS_RY = 0.38f;
    private static final float SUCCESS_X = 0.96f;
    private static final float SUCCESS_Y = 0.62f;
    private static final float SUCCESS_FADE = 0.70f;
    private static final float SUCCESS_DARK = 0.14f;
    private static final float SUCCESS_LIGHT = 0.20f;

    private final Activity mActivity;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private GlassPageDrawable(Activity activity) {
        mActivity = activity;
    }

    /** Whether this app's glass overlay is the one applied. */
    public static boolean isGlass(Context context) {
        return context.getResources().getBoolean(R.bool.settingslib_dashboard_glass);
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
        final Window window = activity.getWindow();
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(role(activity, "page"));
        window.getDecorView().setBackground(new GlassPageDrawable(activity));
    }

    /** Page, then success, accent, companion. {@code width} and {@code height} are the page. */
    public static void paint(Canvas canvas, float width, float height, boolean blobs,
            boolean night, int page, int companion, int accent, int success, Paint blob) {
        canvas.drawColor(page);
        if (!blobs) return;
        radial(canvas, blob, width, height, SUCCESS_X, SUCCESS_Y, SUCCESS_RX, SUCCESS_RY,
                night ? SUCCESS_DARK : SUCCESS_LIGHT, SUCCESS_FADE, success);
        radial(canvas, blob, width, height, ACCENT_X, ACCENT_Y, ACCENT_RX, ACCENT_RY,
                night ? ACCENT_DARK : ACCENT_LIGHT, ACCENT_FADE, accent);
        radial(canvas, blob, width, height, COMPANION_X, COMPANION_Y, COMPANION_RX, COMPANION_RY,
                night ? COMPANION_DARK : COMPANION_LIGHT, COMPANION_FADE, companion);
    }

    @SuppressLint("DiscouragedApi")
    private static int role(Context context, String name) {
        final int id = context.getResources().getIdentifier("alpha_role_" + name, "color",
                "android");
        return id != 0 ? context.getColor(id) : Color.TRANSPARENT;
    }

    /** Glass draws no blur, so only contrast above medium turns the wash flat. */
    private static boolean blobs(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true;
        final UiModeManager uiMode = context.getSystemService(UiModeManager.class);
        return uiMode == null || uiMode.getContrast() <= 0.5f;
    }

    private static boolean night(Context context) {
        return (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    private static void drawPage(Canvas canvas, Context context, float width, float height,
            Paint paint) {
        paint(canvas, width, height, blobs(context), night(context),
                role(context, "page"), role(context, "companion"), role(context, "control"),
                role(context, "status"), paint);
    }

    private static void radial(Canvas canvas, Paint blob, float width, float height, float x,
            float y, float rx, float ry, float share, float fade, int color) {
        final float radiusX = width * rx;
        final float radiusY = height * ry;
        if (radiusX <= 0f || radiusY <= 0f) return;
        final int ink = (Math.round(share * 255f) << 24) | (color & 0x00ffffff);
        final int saved = canvas.save();
        canvas.translate(width * x, height * y);
        canvas.scale(1f, radiusY / radiusX);
        blob.setShader(new RadialGradient(0f, 0f, radiusX,
                new int[] {ink, ink & 0x00ffffff}, new float[] {0f, fade},
                Shader.TileMode.CLAMP));
        canvas.drawCircle(0f, 0f, radiusX, blob);
        canvas.restoreToCount(saved);
        blob.setShader(null);
    }

    @Override
    public void draw(Canvas canvas) {
        final int saved = canvas.save();
        canvas.clipRect(getBounds());
        canvas.translate(getBounds().left, getBounds().top);
        drawPage(canvas, mActivity, getBounds().width(), getBounds().height(), mPaint);
        canvas.restoreToCount(saved);
    }

    @Override
    public void setAlpha(int alpha) {
        // The page remains opaque so translucent cards always have the wash behind them.
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {}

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
            drawPage(canvas, mActivity, page.getWidth(), page.getHeight(), mPaint);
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
        public void setColorFilter(ColorFilter colorFilter) {}

        @Override
        public int getOpacity() {
            return mAlpha < 255 ? PixelFormat.TRANSLUCENT : PixelFormat.OPAQUE;
        }
    }
}
