/*
 * Copyright (C) 2021 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.scrim;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.NonNull;
import android.annotation.Nullable;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Xfermode;
import android.graphics.drawable.Drawable;
import android.view.animation.DecelerateInterpolator;

import com.android.internal.annotations.VisibleForTesting;
import com.android.internal.graphics.ColorUtils;
import com.android.internal.graphics.drawable.AlphaVariationSurfaces;
import com.android.systemui.res.R;
import com.android.systemui.statusbar.notification.stack.StackStateAnimator;

import java.util.Objects;

/**
 * Drawable used on SysUI scrims.
 */
public class ScrimDrawable extends Drawable {
    private static final String TAG = "ScrimDrawable";

    /** {@link #setDeck}: no deck, the deck alone, or everything in the bounds but the deck. */
    public static final int DECK_NONE = 0;
    public static final int DECK_ONLY = 1;
    public static final int DECK_HOLE = 2;

    private boolean mShouldUseLargeScreenSize;
    private final Paint mPaint;
    private final Path mPath = new Path();
    private final RectF mBoundsRectF = new RectF();
    private final float[] mCornerRadii = new float[8];

    private int mAlpha = 255;
    private int mMainColor;
    private ValueAnimator mColorAnimation;
    private int mMainColorTo;
    private float mCornerRadius;
    private ConcaveInfo mConcaveInfo;
    private int mBottomEdgePosition;
    private float mBottomEdgeRadius = -1;
    private boolean mCornerRadiusEnabled;
    private final RectF mCutoutBounds = new RectF();
    private final RectF mHoleBoundsRectF = new RectF();
    private boolean mHasCutout;
    private float mCutoutFill;
    private float mCutoutScale = 1f;
    private float mCutoutPivotX;
    private float mCutoutPivotY;
    private final Path mHolePath = new Path();
    private int mDeckMode = DECK_NONE;
    private boolean mDeckTopAttached;
    private final RectF mDeckBounds = new RectF();
    private float mDeckRadius;
    private float mDeckAmount = 1f;
    private float mDeckSurround;
    private final Path mDeckPath = new Path();
    private final Path mDeckHolePath = new Path();
    private final Path mDeckLedgePath = new Path();
    private final Path mDeckOutlinePath = new Path();
    private final RectF mDeckRect = new RectF();
    private final Paint mDeckPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    @Nullable private DeckFinish mDeckFinish;
    @Nullable private LinearGradient mDeckOutlineShader;
    private float mDeckShaderTop;
    private float mDeckShaderBottom;
    @Nullable private DashPathEffect mDeckDash;
    @Nullable private DeckFinish mSheetEdge;
    private float mOpacity = 1f;
    @Nullable private LinearGradient mSheetEdgeShader;
    private float mSheetShaderTop;
    private float mSheetShaderBottom;

    /**
     * What a style draws around the deck: an outline along its edge, shaded top to bottom; a ledge
     * or shadow, the deck's shape offset below it.
     */
    public static final class DeckFinish {
        final int mOutlineTop;
        final int mOutlineMiddle;
        final int mOutlineBottom;
        final float mOutlineWidth;
        final float mDashOn;
        final float mDashOff;
        final int mLedgeColor;
        final float mLedgeOffset;
        final boolean mAccent;

        public DeckFinish(int outlineTop, int outlineMiddle, int outlineBottom, float outlineWidth,
                float dashOn, float dashOff, int ledgeColor, float ledgeOffset) {
            this(outlineTop, outlineMiddle, outlineBottom, outlineWidth, dashOn, dashOff,
                    ledgeColor, ledgeOffset, false);
        }

        private DeckFinish(int outlineTop, int outlineMiddle, int outlineBottom,
                float outlineWidth, float dashOn, float dashOff, int ledgeColor, float ledgeOffset,
                boolean accent) {
            mOutlineTop = outlineTop;
            mOutlineMiddle = outlineMiddle;
            mOutlineBottom = outlineBottom;
            mOutlineWidth = outlineWidth;
            mDashOn = dashOn;
            mDashOff = dashOff;
            mLedgeColor = ledgeColor;
            mLedgeOffset = ledgeOffset;
            mAccent = accent;
        }

        /**
         * The shade's finish: {@link #forStyle}, but where the variation edges its notifications in
         * the accent, the outline is their edge, solid, as wide and as lit as theirs.
         */
        public static DeckFinish forShade(Context context) {
            final DeckFinish style = forStyle(context);
            final AlphaVariationSurfaces surfaces =
                    AlphaVariationSurfaces.create(context.getResources(), context.getTheme());
            final int edge = surfaces != null ? surfaces.notificationAccentEdge() : 0;
            if (edge == 0) return style;
            final int light = surfaces.notificationAccentEdgeLight();
            final int top = light != 0 ? ColorUtils.compositeColors(light, edge) : edge;
            return new DeckFinish(top, edge, edge, surfaces.notificationAccentEdgeWidth(), 0f, 0f,
                    style.mLedgeColor, style.mLedgeOffset, true);
        }

        /** Whether the outline is the notifications' accent edge ({@link #forShade}). */
        public boolean isAccent() {
            return mAccent;
        }

        /**
         * The style's finish around the deck. Every deck has an outline in the palette's boundary,
         * subtle or strong with the style: Filament's dashed, Alloy's and glass's lit at the top; a
         * Terrace ledge or, where nothing is glass, a shadow below it.
         */
        public static DeckFinish forStyle(Context context) {
            final Resources res = context.getResources();
            final float dp = res.getDisplayMetrics().density;
            final boolean night = (res.getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            final boolean filament = res.getBoolean(R.bool.alpha_style_filament);
            final boolean alloy = res.getBoolean(R.bool.alpha_slider_bevel);
            final boolean glass = res.getBoolean(R.bool.alpha_style_atmos)
                    || res.getBoolean(R.bool.alpha_dashboard_glass);
            final int boundary = context.getColor(com.android.internal.R.color.alpha_role_boundary);
            final int top;
            final int middle;
            final int bottom;
            if (alloy) {
                top = Color.argb(night ? 0.34f : 0.75f, 1f, 1f, 1f);
                middle = ColorUtils.setAlphaComponent(boundary, Math.round(0.45f * 255));
                bottom = Color.argb(night ? 0.46f : 0.18f, 0f, 0f, 0f);
            } else if (glass) {
                top = Color.argb(night ? 0.38f : 0.85f, 1f, 1f, 1f);
                bottom = ColorUtils.setAlphaComponent(boundary,
                        Math.round((night ? 0.28f : 0.35f) * 255));
                middle = ColorUtils.blendARGB(top, bottom, 0.5f);
            } else {
                top = ColorUtils.setAlphaComponent(boundary,
                        Math.round((filament ? 0.72f : 0.36f) * 255));
                middle = top;
                bottom = top;
            }
            final float width = (filament || alloy ? 1.4f : 1.1f) * dp;
            final int ledge;
            final float ledgeOffset;
            if (res.getBoolean(R.bool.alpha_style_terrace)) {
                ledge = ColorUtils.setAlphaComponent(boundary,
                        Math.round((night ? 0.5f : 0.36f) * 255));
                ledgeOffset = 3f * dp;
            } else if (glass) {
                ledge = Color.TRANSPARENT;
                ledgeOffset = 0f;
            } else {
                ledge = Color.argb(night ? 0.28f : 0.07f, 0f, 0f, 0f);
                ledgeOffset = 4f * dp;
            }
            return new DeckFinish(top, middle, bottom, width,
                    filament ? 6f * dp : 0f, filament ? 4f * dp : 0f, ledge, ledgeOffset);
        }

        /**
         * Draws this finish around {@code path}, a deck of any shape within {@code bounds}, at
         * {@code alpha}: the ledge below it and the outline inside it. {@code paint} and
         * {@code scratch} are the caller's to reuse.
         */
        public void drawAlong(Canvas canvas, Path path, RectF bounds, int alpha, Paint paint,
                Path scratch) {
            paint.reset();
            paint.setAntiAlias(true);
            if (Color.alpha(mLedgeColor) > 0 && mLedgeOffset > 0f) {
                scratch.set(path);
                scratch.offset(0f, mLedgeOffset);
                paint.setColor(scaled(mLedgeColor, alpha));
                canvas.save();
                canvas.clipOutPath(path);
                canvas.drawPath(scratch, paint);
                canvas.restore();
            }
            canvas.save();
            canvas.clipPath(path);
            if (mOutlineWidth > 0f) {
                // Twice as wide and clipped to the deck, so it lies inside the edge.
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2 * mOutlineWidth);
                paint.setShader(new LinearGradient(0f, bounds.top, 0f, bounds.bottom,
                        new int[] {mOutlineTop, mOutlineMiddle, mOutlineBottom}, null,
                        Shader.TileMode.CLAMP));
                paint.setAlpha(alpha);
                if (mDashOn > 0f && mDashOff > 0f) {
                    paint.setPathEffect(new DashPathEffect(new float[] {mDashOn, mDashOff}, 0f));
                }
                canvas.drawPath(path, paint);
            }
            canvas.restore();
        }

        private static int scaled(int color, int alpha) {
            return ColorUtils.setAlphaComponent(color, Color.alpha(color) * alpha / 255);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof DeckFinish f && mOutlineTop == f.mOutlineTop
                    && mOutlineMiddle == f.mOutlineMiddle && mOutlineBottom == f.mOutlineBottom
                    && mOutlineWidth == f.mOutlineWidth && mDashOn == f.mDashOn
                    && mDashOff == f.mDashOff && mLedgeColor == f.mLedgeColor
                    && mLedgeOffset == f.mLedgeOffset && mAccent == f.mAccent;
        }

        @Override
        public int hashCode() {
            return Objects.hash(mOutlineTop, mOutlineMiddle, mOutlineBottom, mOutlineWidth,
                    mDashOn, mDashOff, mLedgeColor, mLedgeOffset, mAccent);
        }
    }

    public ScrimDrawable() {
        mPaint = new Paint();
        mPaint.setStyle(Paint.Style.FILL);
        mShouldUseLargeScreenSize = false;
    }

    /**
     * Sets the background color.
     * @param mainColor the color.
     * @param animated if transition should be interpolated.
     */
    public void setColor(int mainColor, boolean animated) {
        if (mainColor == mMainColorTo) {
            return;
        }

        if (mColorAnimation != null && mColorAnimation.isRunning()) {
            mColorAnimation.cancel();
        }

        mMainColorTo = mainColor;

        if (animated) {
            final int mainFrom = mMainColor;

            ValueAnimator anim = ValueAnimator.ofFloat(0, 1);
            anim.setDuration(StackStateAnimator.ANIMATION_DURATION_STANDARD);
            anim.addUpdateListener(animation -> {
                float ratio = (float) animation.getAnimatedValue();
                mMainColor = ColorUtils.blendARGB(mainFrom, mainColor, ratio);
                invalidateSelf();
            });
            anim.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation, boolean isReverse) {
                    if (mColorAnimation == animation) {
                        mColorAnimation = null;
                    }
                }
            });
            anim.setInterpolator(new DecelerateInterpolator());
            anim.start();
            mColorAnimation = anim;
        } else {
            mMainColor = mainColor;
            invalidateSelf();
        }
    }

    @Override
    public void setAlpha(int alpha) {
        if (alpha != mAlpha) {
            mAlpha = alpha;
            invalidateSelf();
        }
    }

    @Override
    public int getAlpha() {
        return mAlpha;
    }

    @Override
    public void setXfermode(@Nullable Xfermode mode) {
        mPaint.setXfermode(mode);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        mPaint.setColorFilter(colorFilter);
    }

    @Override
    public ColorFilter getColorFilter() {
        return mPaint.getColorFilter();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    public void setShouldUseLargeScreenSize(boolean v) {
        mShouldUseLargeScreenSize = v;
    }

    /**
     * Corner radius used by either concave or convex corners.
     */
    public void setRoundedCorners(float radius) {
        if (radius == mCornerRadius) {
            return;
        }
        mCornerRadius = radius;
        if (mConcaveInfo != null) {
            mConcaveInfo.setCornerRadius(radius);
            updatePath();
        }
        invalidateSelf();
    }

    /**
     * If we should draw a rounded rect instead of a rect.
     */
    public void setRoundedCornersEnabled(boolean enabled) {
        if (mCornerRadiusEnabled == enabled) {
            return;
        }
        mCornerRadiusEnabled = enabled;
        invalidateSelf();
    }

    /**
     * If we should draw a concave rounded rect instead of a rect.
     */
    public void setBottomEdgeConcave(boolean enabled) {
        if (enabled && mConcaveInfo != null) {
            return;
        }
        if (!enabled) {
            mConcaveInfo = null;
        } else {
            mConcaveInfo = new ConcaveInfo();
            mConcaveInfo.setCornerRadius(mCornerRadius);
        }
        invalidateSelf();
    }

    /**
     * Location of concave edge.
     * @see #setBottomEdgeConcave(boolean)
     */
    public void setBottomEdgePosition(int y) {
        if (mBottomEdgePosition == y) {
            return;
        }
        mBottomEdgePosition = y;
        if (mConcaveInfo == null) {
            return;
        }
        updatePath();
        invalidateSelf();
    }

    public void setBottomEdgeRadius(float radius) {
        if (mBottomEdgeRadius != radius) {
            mBottomEdgeRadius = radius;
            invalidateSelf();
        }
    }

    /**
     * Subtract the given rounded rectangle (using {@link #mCornerRadius} and
     * {@link #mBottomEdgeRadius}) when drawing this scrim, so an adjacent lower scrim does not
     * stack its alpha on top of this one.
     */
    public void setCutoutBounds(float left, float top, float right, float bottom) {
        boolean hasCutout = right > left && bottom > top;
        if (mHasCutout == hasCutout && (!hasCutout
                || (mCutoutBounds.left == left && mCutoutBounds.top == top
                && mCutoutBounds.right == right && mCutoutBounds.bottom == bottom))) {
            return;
        }
        mHasCutout = hasCutout;
        if (hasCutout) {
            mCutoutBounds.set(left, top, right, bottom);
        } else {
            mCutoutBounds.setEmpty();
        }
        invalidateSelf();
    }

    /**
     * The share of this scrim's alpha still drawn inside the cutout when the scrim over the
     * cutout is fainter than this one, preventing the background from leaking through and
     * snapping back to full scrim opacity when the cutout turns off.
     */
    public void setCutoutFill(float fill) {
        if (mCutoutFill == fill) {
            return;
        }
        mCutoutFill = fill;
        if (mHasCutout) {
            invalidateSelf();
        }
    }

    /** Scales the cutout around a pivot so it shrinks with the notifications sheet during back. */
    public void setCutoutScale(float scale, float pivotX, float pivotY) {
        if (mCutoutScale == scale && mCutoutPivotX == pivotX && mCutoutPivotY == pivotY) {
            return;
        }
        mCutoutScale = scale;
        mCutoutPivotX = pivotX;
        mCutoutPivotY = pivotY;
        if (mHasCutout) {
            invalidateSelf();
        }
    }

    /**
     * The shade's Control Deck, Quick Settings' rounded panel: {@link #DECK_ONLY} draws the panel
     * alone and {@link #DECK_HOLE} everything in the bounds but the panel, so two scrims meet
     * along its edge without stacking their alpha. Corners and cutouts don't apply meanwhile.
     * At an {@code amount} below 1 the deck fades into the scrim around it, and is gone at 0.
     * When {@code topAttached} is true, the panel anchors flush to the top and side edges with
     * rounded bottom corners only (Compact's top canopy).
     */
    public void setDeck(int mode, float left, float top, float right, float bottom, float radius,
            float amount, boolean topAttached) {
        if (mode == DECK_NONE) {
            if (mDeckMode != DECK_NONE) {
                mDeckMode = DECK_NONE;
                mDeckTopAttached = false;
                invalidateSelf();
            }
            return;
        }
        if (mDeckMode == mode && mDeckTopAttached == topAttached && mDeckRadius == radius
                && mDeckAmount == amount && mDeckBounds.left == left && mDeckBounds.top == top
                && mDeckBounds.right == right && mDeckBounds.bottom == bottom) {
            return;
        }
        mDeckMode = mode;
        mDeckTopAttached = topAttached;
        mDeckBounds.set(left, top, right, bottom);
        mDeckRadius = radius;
        mDeckAmount = amount;
        invalidateSelf();
    }

    public void setDeck(int mode, float left, float top, float right, float bottom, float radius,
            float amount) {
        setDeck(mode, left, top, right, bottom, radius, amount, false);
    }

    /**
     * The share of its alpha a {@link #DECK_ONLY} scrim also draws around the deck, where the
     * scrim beside it is fainter than this one: the lock screen's dim as the shade is pulled
     * over it. The deck keeps at least as much.
     */
    public void setDeckSurround(float surround) {
        if (mDeckSurround == surround) {
            return;
        }
        mDeckSurround = surround;
        if (mDeckMode == DECK_ONLY) {
            invalidateSelf();
        }
    }

    /** The finish a {@link #DECK_HOLE} scrim draws around the deck, or null for none. */
    public void setDeckFinish(@Nullable DeckFinish finish) {
        if (Objects.equals(mDeckFinish, finish)) {
            return;
        }
        mDeckFinish = finish;
        mDeckOutlineShader = null;
        mDeckDash = finish != null && finish.mDashOn > 0f && finish.mDashOff > 0f
                ? new DashPathEffect(new float[] {finish.mDashOn, finish.mDashOff}, 0f) : null;
        invalidateSelf();
    }

    /**
     * An accent {@link DeckFinish} drawn as the divider along this sheet's top edge and its
     * corners, or null for none.
     */
    public void setSheetEdge(@Nullable DeckFinish edge) {
        if (Objects.equals(mSheetEdge, edge)) {
            return;
        }
        mSheetEdge = edge;
        mSheetEdgeShader = null;
        invalidateSelf();
    }

    /**
     * The part of this scrim's alpha that is the user's shade opacity. The notifications' accent
     * edge is opaque on their cards, so the accent edges drawn here leave it out.
     */
    public void setOpacity(float opacity) {
        final float o = opacity > 0f ? Math.min(1f, opacity) : 1f;
        if (mOpacity == o) {
            return;
        }
        mOpacity = o;
        if (mSheetEdge != null || mDeckFinish != null && mDeckFinish.mAccent) {
            invalidateSelf();
        }
    }

    /** This scrim's alpha without the user's opacity, for an accent edge. */
    private int edgeAlpha() {
        return Math.min(255, Math.round(mAlpha / mOpacity));
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        mPaint.setColor(mMainColor);
        mPaint.setAlpha(mAlpha);
        if (mDeckMode != DECK_NONE) {
            drawDeck(canvas);
        } else if (mConcaveInfo != null) {
            drawConcave(canvas);
        } else if (mCornerRadiusEnabled && mCornerRadius > 0) {
            float topEdgeRadius = mCornerRadius;
            float bottomEdgeRadius = mBottomEdgeRadius == -1.0 ? mCornerRadius : mBottomEdgeRadius;

            mBoundsRectF.set(getBounds());

            // When the back gesture causes the notification scrim to be scaled down,
            // this offset "reveals" the rounded bottom edge as it "pulls away".
            // We must *not* make this adjustment on largescreen shades (where the corner is sharp).
            if (!mShouldUseLargeScreenSize && mBottomEdgeRadius != -1) {
                mBoundsRectF.bottom -= bottomEdgeRadius;
            }

            // We need a box with rounded corners but its lower corners are not rounded on large
            // screen devices in "portrait" orientation.
            // Thus, we cannot draw a symmetric rounded rectangle via canvas.drawRoundRect()
            // and must build a box with different corner radii at the top and at the bottom.
            // Additionally, when the scrim is pushed to the very bottom of the screen, do not draw
            // anything (drawing a rounded box with these specifications is not possible).
            // TODO(b/271030611) perhaps this could be accomplished via Path.addRoundRect instead?
            if (mBoundsRectF.bottom - mBoundsRectF.top > bottomEdgeRadius) {
                mPath.reset();
                addRoundedRectPath(mPath, mBoundsRectF, topEdgeRadius, bottomEdgeRadius);
                canvas.drawPath(mPath, mPaint);
                if (mSheetEdge != null) {
                    drawSheetEdge(canvas, mSheetEdge, topEdgeRadius);
                }
            }
        } else if (mHasCutout) {
            Rect bounds = getBounds();
            if (mCutoutFill < 1f && mCutoutBounds.top < bounds.bottom
                    && mCutoutBounds.bottom > bounds.top
                    && mCutoutBounds.right > bounds.left && mCutoutBounds.left < bounds.right) {
                float topEdgeRadius = mCornerRadius > 0 ? mCornerRadius : 0f;
                float bottomEdgeRadius = mCornerRadius > 0
                        ? (mBottomEdgeRadius == -1.0 ? mCornerRadius : mBottomEdgeRadius) : 0f;
                mHoleBoundsRectF.set(mCutoutBounds);
                if (mCornerRadius > 0 && !mShouldUseLargeScreenSize && mBottomEdgeRadius != -1) {
                    mHoleBoundsRectF.bottom -= bottomEdgeRadius;
                }
                if (mHoleBoundsRectF.bottom - mHoleBoundsRectF.top > bottomEdgeRadius) {
                    if (mCutoutScale != 1f) {
                        mHoleBoundsRectF.left = mCutoutPivotX
                                + (mHoleBoundsRectF.left - mCutoutPivotX) * mCutoutScale;
                        mHoleBoundsRectF.top = mCutoutPivotY
                                + (mHoleBoundsRectF.top - mCutoutPivotY) * mCutoutScale;
                        mHoleBoundsRectF.right = mCutoutPivotX
                                + (mHoleBoundsRectF.right - mCutoutPivotX) * mCutoutScale;
                        mHoleBoundsRectF.bottom = mCutoutPivotY
                                + (mHoleBoundsRectF.bottom - mCutoutPivotY) * mCutoutScale;
                        topEdgeRadius *= mCutoutScale;
                        bottomEdgeRadius *= mCutoutScale;
                    }
                    mHolePath.reset();
                    addRoundedRectPath(mHolePath, mHoleBoundsRectF, topEdgeRadius,
                            bottomEdgeRadius);
                    // Filled as one path with a hole, the screen's side columns are only partly
                    // covered; a rect drawn inside a clip covers them, as drawConcave does.
                    canvas.save();
                    canvas.clipOutPath(mHolePath);
                    canvas.drawRect(bounds, mPaint);
                    canvas.restore();
                    if (mCutoutFill > 0f) {
                        canvas.save();
                        canvas.clipPath(mHolePath);
                        mPaint.setAlpha(Math.round(mAlpha * mCutoutFill));
                        canvas.drawRect(bounds, mPaint);
                        mPaint.setAlpha(mAlpha);
                        canvas.restore();
                    }
                } else {
                    canvas.drawRect(bounds, mPaint);
                }
            } else {
                canvas.drawRect(bounds, mPaint);
            }
        } else {
            canvas.drawRect(getBounds().left, getBounds().top, getBounds().right,
                    getBounds().bottom, mPaint);
            if (mSheetEdge != null) {
                mBoundsRectF.set(getBounds());
                drawSheetEdge(canvas, mSheetEdge, 0f);
            }
        }
    }

    /**
     * {@code edge}'s outline inside {@link #mBoundsRectF}'s top edge and its {@code radius}
     * corners, down to where the sides run straight, at this scrim's alpha.
     */
    private void drawSheetEdge(Canvas canvas, DeckFinish edge, float radius) {
        final float half = edge.mOutlineWidth / 2f;
        final float t = mBoundsRectF.top + half;
        final float cr = Math.max(0f, radius - half);
        mDeckPaint.setStyle(Paint.Style.STROKE);
        mDeckPaint.setStrokeWidth(edge.mOutlineWidth);
        mDeckPaint.setPathEffect(null);
        final int alpha = edgeAlpha();
        if (edge.mOutlineTop == edge.mOutlineMiddle && edge.mOutlineMiddle == edge.mOutlineBottom) {
            mDeckPaint.setShader(null);
            mDeckPaint.setColor(ColorUtils.setAlphaComponent(edge.mOutlineTop,
                    Math.round(Color.alpha(edge.mOutlineTop) * alpha / 255f)));
        } else {
            // Lit as a notification's edge: from its light at the top to the edge halfway down.
            if (mSheetEdgeShader == null || mSheetShaderTop != mBoundsRectF.top
                    || mSheetShaderBottom != mBoundsRectF.bottom) {
                mSheetShaderTop = mBoundsRectF.top;
                mSheetShaderBottom = mBoundsRectF.bottom;
                mSheetEdgeShader = new LinearGradient(0f, mSheetShaderTop, 0f,
                        mSheetShaderBottom,
                        new int[] {edge.mOutlineTop, edge.mOutlineMiddle, edge.mOutlineBottom},
                        null, Shader.TileMode.CLAMP);
            }
            mDeckPaint.setColor(Color.WHITE);
            mDeckPaint.setAlpha(alpha);
            mDeckPaint.setShader(mSheetEdgeShader);
        }
        if (cr <= 0f) {
            canvas.drawLine(mBoundsRectF.left, t, mBoundsRectF.right, t, mDeckPaint);
        } else {
            canvas.save();
            canvas.clipRect(mBoundsRectF.left, mBoundsRectF.top, mBoundsRectF.right, t + cr);
            mDeckRect.set(mBoundsRectF.left + half, t, mBoundsRectF.right - half,
                    t + 2f * cr + edge.mOutlineWidth);
            canvas.drawRoundRect(mDeckRect, cr, cr, mDeckPaint);
            canvas.restore();
        }
        mDeckPaint.setShader(null);
    }

    private void drawDeck(Canvas canvas) {
        final boolean hasDeck = mDeckBounds.width() > 0f && mDeckBounds.height() > 0f
                && mDeckAmount > 0f;
        final float maxRadius = mDeckTopAttached
                ? Math.min(mDeckBounds.width() / 2f, mDeckBounds.height())
                : Math.min(mDeckBounds.width(), mDeckBounds.height()) / 2f;
        final float radius = Math.min(mDeckRadius, maxRadius);
        final float topRadius = mDeckTopAttached ? 0f : radius;
        if (hasDeck) {
            mDeckPath.reset();
            addRoundedRectPath(mDeckPath, mDeckBounds, topRadius, radius);
        }
        if (mDeckMode == DECK_ONLY) {
            if (mDeckSurround > 0f) {
                canvas.save();
                if (hasDeck) {
                    canvas.clipOutPath(mDeckPath);
                }
                mPaint.setAlpha(Math.round(mAlpha * mDeckSurround));
                canvas.drawRect(getBounds(), mPaint);
                canvas.restore();
            }
            if (hasDeck) {
                mPaint.setAntiAlias(true);
                mPaint.setAlpha(Math.round(mAlpha * Math.max(mDeckAmount, mDeckSurround)));
                canvas.drawPath(mDeckPath, mPaint);
                mPaint.setAntiAlias(false);
            }
            mPaint.setAlpha(mAlpha);
            return;
        }
        if (!hasDeck) {
            canvas.drawRect(getBounds(), mPaint);
            return;
        }
        // The hole stops a pixel inside the deck's exposed edges, under its anti-aliasing.
        mDeckRect.set(mDeckBounds);
        if (mDeckTopAttached) {
            mDeckRect.bottom -= 1f;
        } else {
            mDeckRect.inset(1f, 1f);
        }
        mDeckHolePath.reset();
        if (!mDeckRect.isEmpty()) {
            final float holeMaxRadius = mDeckTopAttached
                    ? Math.min(mDeckRect.width() / 2f, mDeckRect.height())
                    : Math.min(mDeckRect.width(), mDeckRect.height()) / 2f;
            final float holeRadius = Math.min(Math.max(0f, radius - 1f), holeMaxRadius);
            addRoundedRectPath(mDeckHolePath, mDeckRect, mDeckTopAttached ? 0f : holeRadius,
                    holeRadius);
        }
        canvas.save();
        canvas.clipOutPath(mDeckHolePath);
        canvas.drawRect(getBounds(), mPaint);
        canvas.restore();
        if (mDeckAmount < 1f) {
            // The fading deck's place fills in with this scrim.
            canvas.save();
            canvas.clipPath(mDeckHolePath);
            mPaint.setAlpha(Math.round(mAlpha * (1f - mDeckAmount)));
            canvas.drawRect(getBounds(), mPaint);
            mPaint.setAlpha(mAlpha);
            canvas.restore();
        }
        if (mDeckFinish != null) {
            drawDeckFinish(canvas, mDeckFinish, radius);
        }
    }

    private void drawDeckFinish(Canvas canvas, DeckFinish finish, float radius) {
        mDeckPaint.setShader(null);
        mDeckPaint.setPathEffect(null);
        mDeckPaint.setStyle(Paint.Style.FILL);
        if (Color.alpha(finish.mLedgeColor) > 0 && finish.mLedgeOffset > 0f) {
            mDeckRect.set(mDeckBounds);
            mDeckRect.offset(0f, finish.mLedgeOffset);
            mDeckLedgePath.reset();
            addRoundedRectPath(mDeckLedgePath, mDeckRect, mDeckTopAttached ? 0f : radius, radius);
            mDeckPaint.setColor(withAlpha(finish.mLedgeColor));
            canvas.save();
            canvas.clipOutPath(mDeckPath);
            canvas.drawPath(mDeckLedgePath, mDeckPaint);
            canvas.restore();
        }
        if (finish.mOutlineWidth > 0f) {
            mDeckPaint.setStyle(Paint.Style.STROKE);
            mDeckPaint.setStrokeWidth(finish.mOutlineWidth);
            final boolean uniformColor = finish.mOutlineTop == finish.mOutlineMiddle
                    && finish.mOutlineMiddle == finish.mOutlineBottom;
            final int alpha = finish.mAccent ? edgeAlpha() : mAlpha;
            if (uniformColor) {
                mDeckPaint.setShader(null);
                mDeckPaint.setColor(ColorUtils.setAlphaComponent(finish.mOutlineTop,
                        Math.round(Color.alpha(finish.mOutlineTop) * alpha * mDeckAmount / 255f)));
            } else {
                mDeckPaint.setColor(Color.WHITE);
                mDeckPaint.setAlpha(Math.round(alpha * mDeckAmount));
                if (mDeckOutlineShader == null || mDeckShaderTop != mDeckBounds.top
                        || mDeckShaderBottom != mDeckBounds.bottom) {
                    mDeckShaderTop = mDeckBounds.top;
                    mDeckShaderBottom = mDeckBounds.bottom;
                    mDeckOutlineShader = new LinearGradient(0f, mDeckShaderTop, 0f,
                            mDeckShaderBottom,
                            new int[] {finish.mOutlineTop, finish.mOutlineMiddle,
                                    finish.mOutlineBottom},
                            null, Shader.TileMode.CLAMP);
                }
                mDeckPaint.setShader(mDeckOutlineShader);
            }
            mDeckPaint.setPathEffect(mDeckDash);
            // The outline lies inside the deck's exposed edges.
            final float half = finish.mOutlineWidth / 2f;
            if (mDeckTopAttached) {
                final float b = mDeckBounds.bottom - half;
                final float cr = Math.max(0f, radius - half);
                if (cr <= 0f) {
                    canvas.drawLine(mDeckBounds.left, b, mDeckBounds.right, b, mDeckPaint);
                } else if (mDeckDash == null) {
                    // A closed uniform round-rect clipped to the bottom band stays on Skia's GPU
                    // stroke path instead of rasterizing a per-frame CPU mask for the open curve.
                    canvas.save();
                    canvas.clipRect(mDeckBounds.left, b - cr, mDeckBounds.right,
                            mDeckBounds.bottom);
                    mDeckRect.set(mDeckBounds.left + half, b - 2f * cr - finish.mOutlineWidth,
                            mDeckBounds.right - half, b);
                    canvas.drawRoundRect(mDeckRect, cr, cr, mDeckPaint);
                    canvas.restore();
                } else {
                    buildBottomCurvePath(mDeckOutlinePath, mDeckBounds, half, radius);
                    canvas.drawPath(mDeckOutlinePath, mDeckPaint);
                }
            } else {
                mDeckRect.set(mDeckBounds);
                mDeckRect.inset(half, half);
                if (!mDeckRect.isEmpty()) {
                    final float outlineRadius = Math.max(0f, radius - half);
                    if (mDeckDash == null) {
                        canvas.drawRoundRect(mDeckRect, outlineRadius, outlineRadius, mDeckPaint);
                    } else {
                        mDeckOutlinePath.reset();
                        mDeckOutlinePath.addRoundRect(mDeckRect, outlineRadius, outlineRadius,
                                Path.Direction.CW);
                        canvas.drawPath(mDeckOutlinePath, mDeckPaint);
                    }
                }
            }
            mDeckPaint.setShader(null);
            mDeckPaint.setPathEffect(null);
        }
    }

    private static void buildBottomCurvePath(Path path, RectF bounds, float inset, float radius) {
        path.reset();
        final float b = bounds.bottom - inset;
        final float cr = Math.max(0f, radius - inset);
        if (cr > 0f) {
            final float l = bounds.left + inset;
            final float r = bounds.right - inset;
            path.moveTo(l, b - cr);
            path.arcTo(l, b - 2f * cr, l + 2f * cr, b, 180f, -90f, false);
            path.lineTo(r - cr, b);
            path.arcTo(r - 2f * cr, b - 2f * cr, r, b, 90f, -90f, false);
        } else {
            path.moveTo(bounds.left, b);
            path.lineTo(bounds.right, b);
        }
    }

    /** {@code color} at its own alpha times the scrim's and the deck's amount. */
    private int withAlpha(int color) {
        return ColorUtils.setAlphaComponent(color,
                Math.round(Color.alpha(color) * mAlpha * mDeckAmount / 255f));
    }

    /** Adds {@code rect} with circular corners, {@code topEdgeRadius} above and the other below. */
    private void addRoundedRectPath(
            Path path, RectF rect, float topEdgeRadius, float bottomEdgeRadius) {
        final float top = Math.max(0f, topEdgeRadius);
        final float bottom = Math.max(0f, bottomEdgeRadius);
        if (top <= 0f && bottom <= 0f) {
            path.addRect(rect, Path.Direction.CW);
            return;
        }
        // addRoundRect lets Skia classify the path as an RRect and stay on GPU analytic clips/fills
        // instead of rasterizing and uploading a full-screen CPU alpha mask every frame.
        mCornerRadii[0] = mCornerRadii[1] = mCornerRadii[2] = mCornerRadii[3] = top;
        mCornerRadii[4] = mCornerRadii[5] = mCornerRadii[6] = mCornerRadii[7] = bottom;
        path.addRoundRect(rect, mCornerRadii, Path.Direction.CW);
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        updatePath();
    }

    private void drawConcave(Canvas canvas) {
        canvas.clipOutPath(mConcaveInfo.mPath);
        canvas.drawRect(getBounds().left, getBounds().top, getBounds().right,
                mBottomEdgePosition + mConcaveInfo.mPathOverlap, mPaint);
    }

    private void updatePath() {
        if (mConcaveInfo == null) {
            return;
        }
        mConcaveInfo.mPath.reset();
        float top = mBottomEdgePosition;
        float bottom = mBottomEdgePosition + mConcaveInfo.mPathOverlap;
        mConcaveInfo.mPath.addRoundRect(getBounds().left, top, getBounds().right, bottom,
                mConcaveInfo.mCornerRadii, Path.Direction.CW);
    }

    @VisibleForTesting
    public int getMainColor() {
        return mMainColor;
    }

    private static class ConcaveInfo {
        private float mPathOverlap;
        private final float[] mCornerRadii;
        private final Path mPath = new Path();

        ConcaveInfo() {
            mCornerRadii = new float[] {0, 0, 0, 0, 0, 0, 0, 0};
        }

        public void setCornerRadius(float radius) {
            mPathOverlap = radius;
            mCornerRadii[0] = radius;
            mCornerRadii[1] = radius;
            mCornerRadii[2] = radius;
            mCornerRadii[3] = radius;
        }
    }
}
