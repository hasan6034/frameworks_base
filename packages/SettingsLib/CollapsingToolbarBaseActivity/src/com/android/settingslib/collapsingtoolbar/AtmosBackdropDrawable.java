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
import android.view.Window;

import com.android.settingslib.widget.theme.R;

/** The fixed, in-window light behind Atmos's translucent settings objects. */
public final class AtmosBackdropDrawable extends Drawable {
    private final int mPage;
    private final int mAccent;
    private final int mCompanion;
    private final boolean mSolid;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private RadialGradient mAccentGlow;
    private RadialGradient mCompanionGlow;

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
     * The fill of a bar that content scrolls under: the page, nearly opaque, so a row passing
     * under a title never competes with it. There is no blur to separate them. Atmos Solid fills
     * the bar completely.
     */
    public static int barColor(Context context) {
        return context.getColor(R.color.alpha_atmos_bar);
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

    @Override
    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        if (mSolid || bounds.isEmpty()) return;
        final float radius = Math.max(bounds.width(), bounds.height()) * 0.50f;
        mAccentGlow = glow(bounds.left + bounds.width() * 0.94f,
                bounds.top + bounds.height() * 0.08f, radius, mAccent, 0.27f);
        mCompanionGlow = glow(bounds.left + bounds.width() * 0.04f,
                bounds.top + bounds.height() * 0.68f, radius, mCompanion, 0.25f);
    }

    private static RadialGradient glow(float x, float y, float radius, int color, float strength) {
        final int center = Color.argb(Math.round(255 * strength), Color.red(color),
                Color.green(color), Color.blue(color));
        return new RadialGradient(x, y, radius, center, Color.TRANSPARENT,
                Shader.TileMode.CLAMP);
    }

    @Override
    public void draw(Canvas canvas) {
        canvas.drawColor(mPage);
        if (mSolid || mAccentGlow == null || mCompanionGlow == null) return;
        final Rect bounds = getBounds();
        final float radius = Math.max(bounds.width(), bounds.height()) * 0.50f;
        mPaint.setShader(mAccentGlow);
        canvas.drawCircle(bounds.left + bounds.width() * 0.94f,
                bounds.top + bounds.height() * 0.08f, radius, mPaint);
        mPaint.setShader(mCompanionGlow);
        canvas.drawCircle(bounds.left + bounds.width() * 0.04f,
                bounds.top + bounds.height() * 0.68f, radius, mPaint);
        mPaint.setShader(null);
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
}
