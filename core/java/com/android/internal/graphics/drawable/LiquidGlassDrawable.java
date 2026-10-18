/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.internal.graphics.drawable;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.Resources.Theme;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RecordingCanvas;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewTreeObserver;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;

/**
 * Liquid glass under a pop-up: the activity its window floats over, recorded, blurred and bent
 * at the rim like a slab of glass, under a coat ({@code android:color}, or the tint). Text drawn
 * above it stays opaque. Where nothing can be recorded (a window with no activity of this app
 * behind it, or a software canvas) the opaque {@code android:fillColor} shows instead. The
 * corners are {@code android:radius}. @hide
 */
public class LiquidGlassDrawable extends Drawable implements ViewTreeObserver.OnPreDrawListener,
        View.OnAttachStateChangeListener {
    private static final String TAG = "LiquidGlassDrawable";
    // obtainAttributes requires ascending resource IDs.
    private static final int[] ATTRS = {android.R.attr.color, android.R.attr.radius,
            android.R.attr.fillColor};
    private static final float BLUR_DP = 24f;
    private static final float BEND_DP = 10f;

    /** A convex rim: near the edge each pixel samples further in, as a rounded slab of glass. */
    private static final String LENS = ""
            + "uniform shader content;\n"
            + "uniform float2 size;\n"
            + "uniform float inset;\n"
            + "uniform float radius;\n"
            + "uniform float band;\n"
            + "uniform float bend;\n"
            + "float slab(float2 p, float2 h) {\n"
            + "    float2 q = abs(p) - h + radius;\n"
            + "    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius;\n"
            + "}\n"
            + "half4 main(float2 xy) {\n"
            + "    float2 h = size * 0.5;\n"
            + "    float2 p = xy - inset - h;\n"
            + "    float d = slab(p, h);\n"
            + "    float t = clamp(1.0 + d / band, 0.0, 1.0);\n"
            + "    float2 e = float2(0.5, 0.0);\n"
            + "    float2 n = float2(slab(p + e.xy, h) - slab(p - e.xy, h),\n"
            + "            slab(p + e.yx, h) - slab(p - e.yx, h));\n"
            + "    float l = length(n);\n"
            + "    n = l > 0.0 ? n / l : float2(0.0);\n"
            + "    float shift = bend * (1.0 - sqrt(max(1.0 - t * t, 0.0)));\n"
            + "    return content.eval(xy - n * shift);\n"
            + "}\n";

    private GlassState mState;
    private final RenderNode mBackdrop = new RenderNode(TAG);
    private final Paint mCoat = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mPath = new Path();
    private final RectF mRect = new RectF();
    private final int[] mHostAt = new int[2];
    private final int[] mSourceAt = new int[2];
    @Nullable private View mHost;
    @Nullable private ColorStateList mTint;
    private int mEffectWidth;
    private int mEffectHeight;
    private int mAlpha = 255;

    public LiquidGlassDrawable() {
        this(new GlassState());
    }

    private LiquidGlassDrawable(GlassState state) {
        mState = state;
        updatePaints();
    }

    @Override
    public void inflate(Resources res, XmlPullParser parser, AttributeSet attrs, Theme theme)
            throws XmlPullParserException, IOException {
        super.inflate(res, parser, attrs, theme);
        final TypedArray a = obtainAttributes(res, theme, attrs, ATTRS);
        mState = new GlassState();
        mState.coat = a.getColor(0, Color.TRANSPARENT);
        mState.radius = a.getDimension(1, 0f);
        mState.fill = a.getColor(2, Color.TRANSPARENT);
        mState.configs = a.getChangingConfigurations();
        a.recycle();
        updatePaints();
    }

    private void updatePaints() {
        final int coat = mTint != null
                ? mTint.getColorForState(getState(), mTint.getDefaultColor()) : mState.coat;
        mCoat.setColor(coat);
        mCoat.setAlpha(Color.alpha(coat) * mAlpha / 255);
        mFill.setColor(mState.fill);
        mFill.setAlpha(Color.alpha(mState.fill) * mAlpha / 255);
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        attach();
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        attach();
        mRect.set(getBounds());
        if (mRect.isEmpty()) return;
        final float radius = Math.min(mState.radius,
                Math.min(mRect.width(), mRect.height()) / 2f);
        mPath.reset();
        mPath.addRoundRect(mRect, radius, radius, Path.Direction.CW);
        final int saved = canvas.save();
        canvas.clipPath(mPath);
        if (mFill.getAlpha() != 0) canvas.drawRect(mRect, mFill);
        // Always referenced, so a recording made after this frame shows without a redraw.
        if (canvas.isHardwareAccelerated()) canvas.drawRenderNode(mBackdrop);
        canvas.drawRect(mRect, mCoat);
        canvas.restoreToCount(saved);
    }

    /** Follows the view this drawable is drawn by, through any parent drawables. */
    private void attach() {
        final View host = host();
        if (host == mHost) return;
        detach();
        mHost = host;
        if (host == null) return;
        host.addOnAttachStateChangeListener(this);
        if (host.isAttachedToWindow()) onViewAttachedToWindow(host);
    }

    private void detach() {
        if (mHost == null) return;
        mHost.removeOnAttachStateChangeListener(this);
        mHost.getViewTreeObserver().removeOnPreDrawListener(this);
        mHost = null;
        mBackdrop.discardDisplayList();
    }

    @Nullable
    private View host() {
        Callback callback = getCallback();
        while (callback instanceof Drawable) {
            callback = ((Drawable) callback).getCallback();
        }
        return callback instanceof View ? (View) callback : null;
    }

    @Override
    public void onViewAttachedToWindow(@NonNull View view) {
        view.getViewTreeObserver().addOnPreDrawListener(this);
        view.postInvalidateOnAnimation();
    }

    @Override
    public void onViewDetachedFromWindow(@NonNull View view) {
        view.getViewTreeObserver().removeOnPreDrawListener(this);
        mBackdrop.discardDisplayList();
    }

    @Override
    public boolean onPreDraw() {
        if (mHost == null || host() != mHost) {
            detach();
            return true;
        }
        final Rect bounds = getBounds();
        final View source = source(mHost);
        if (bounds.isEmpty() || source == null) {
            mBackdrop.discardDisplayList();
            return true;
        }
        final float blur = dp(BLUR_DP);
        final int margin = Math.round(blur);
        final int width = bounds.width();
        final int height = bounds.height();
        if (width != mEffectWidth || height != mEffectHeight) {
            mEffectWidth = width;
            mEffectHeight = height;
            final RenderEffect frost = RenderEffect.createBlurEffect(blur, blur,
                    Shader.TileMode.CLAMP);
            final RenderEffect lens = lens(width, height, margin);
            mBackdrop.setRenderEffect(lens == null ? frost
                    : RenderEffect.createChainEffect(lens, frost));
        }
        // The backdrop covers the face and a blur radius around it, so the blur near the edge
        // reads content that is really there.
        mBackdrop.setPosition(bounds.left - margin, bounds.top - margin,
                bounds.right + margin, bounds.bottom + margin);
        mHost.getLocationOnScreen(mHostAt);
        source.getLocationOnScreen(mSourceAt);
        final RecordingCanvas canvas = mBackdrop.beginRecording();
        try {
            canvas.translate(mSourceAt[0] - mHostAt[0] - bounds.left + margin,
                    mSourceAt[1] - mHostAt[1] - bounds.top + margin);
            source.draw(canvas);
        } finally {
            mBackdrop.endRecording();
        }
        return true;
    }

    /** The decor of the activity under the host's window, or null if there's none to record. */
    @Nullable
    private static View source(@NonNull View host) {
        Context context = host.getContext();
        while (context instanceof ContextWrapper && !(context instanceof Activity)) {
            context = ((ContextWrapper) context).getBaseContext();
        }
        if (!(context instanceof Activity)) return null;
        final View decor = ((Activity) context).getWindow().peekDecorView();
        if (decor == null || !decor.isAttachedToWindow()
                || decor.getRootView() == host.getRootView()) {
            return null;
        }
        return decor;
    }

    /** The rim's bend, or null where the device's shader compiler rejects it: blur alone. */
    @Nullable
    private RenderEffect lens(int width, int height, int margin) {
        try {
            final float radius = Math.min(mState.radius, Math.min(width, height) / 2f);
            final RuntimeShader lens = new RuntimeShader(LENS);
            lens.setFloatUniform("size", width, height);
            lens.setFloatUniform("inset", margin);
            lens.setFloatUniform("radius", radius);
            lens.setFloatUniform("band", Math.max(1f, radius * 0.6f));
            lens.setFloatUniform("bend", dp(BEND_DP));
            return RenderEffect.createRuntimeShaderEffect(lens, "content");
        } catch (IllegalArgumentException e) {
            Log.w(TAG, "Lens shader rejected; the glass blurs without it", e);
            return null;
        }
    }

    private float dp(float value) {
        final View host = mHost;
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, (host != null
                ? host.getResources() : Resources.getSystem()).getDisplayMetrics());
    }

    /** The window's shadow follows the face, at the fallback's opacity. */
    @Override
    public void getOutline(@NonNull Outline outline) {
        final Rect bounds = getBounds();
        outline.setRoundRect(bounds, Math.min(mState.radius,
                Math.min(bounds.width(), bounds.height()) / 2f));
        outline.setAlpha(mFill.getAlpha() / 255f);
    }

    @Override
    public void setTintList(@Nullable ColorStateList tint) {
        mTint = tint;
        updatePaints();
        invalidateSelf();
    }

    @Override
    public boolean isStateful() {
        return mTint != null && mTint.isStateful();
    }

    @Override
    protected boolean onStateChange(@NonNull int[] state) {
        if (!isStateful()) return false;
        updatePaints();
        return true;
    }

    @Override
    public void setAlpha(int alpha) {
        mAlpha = alpha;
        updatePaints();
        invalidateSelf();
    }

    @Override
    public int getAlpha() {
        return mAlpha;
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {}

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    @Override
    public int getChangingConfigurations() {
        return super.getChangingConfigurations() | mState.configs;
    }

    @Override
    public ConstantState getConstantState() {
        return mState;
    }

    private static final class GlassState extends ConstantState {
        int coat;
        int fill;
        float radius;
        int configs;

        @Override
        public Drawable newDrawable() {
            return new LiquidGlassDrawable(this);
        }

        @Override
        public int getChangingConfigurations() {
            return configs;
        }
    }
}
