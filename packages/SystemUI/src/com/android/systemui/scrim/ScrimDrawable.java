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
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Xfermode;
import android.graphics.drawable.Drawable;
import android.view.animation.DecelerateInterpolator;

import com.android.internal.annotations.VisibleForTesting;
import com.android.internal.graphics.ColorUtils;
import com.android.systemui.statusbar.notification.stack.StackStateAnimator;

/**
 * Drawable used on SysUI scrims.
 */
public class ScrimDrawable extends Drawable {
    private static final String TAG = "ScrimDrawable";

    private boolean mShouldUseLargeScreenSize;
    private final Paint mPaint;
    private final Path mPath = new Path();
    private final RectF mBoundsRectF = new RectF();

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
    private final Path mHolePath = new Path();
    private final Matrix mHoleMatrix = new Matrix();
    private float mCutoutScale = 1f;
    private float mCutoutPivotX;
    private float mCutoutPivotY;
    private boolean mDivider;
    private float mDividerLip;
    private float mDividerReach;
    private boolean mDividerRtl;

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

    /**
     * Draws the notifications' top edge, or the cut-out or concave edge that meets it, as the
     * shade divider instead of rounded corners. See {@link ShadeDivider}.
     */
    public void setDivider(boolean enabled, float lip, float reach, boolean rtl) {
        if (mDivider == enabled && (!enabled || (mDividerLip == lip && mDividerReach == reach
                && mDividerRtl == rtl))) {
            return;
        }
        mDivider = enabled;
        mDividerLip = lip;
        mDividerReach = reach;
        mDividerRtl = rtl;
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
     * Scales the cutout about a pivot, as the predictive back gesture scales the scrim it is cut
     * for, so the two keep meeting at their edges.
     */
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

    @Override
    public void draw(@NonNull Canvas canvas) {
        mPaint.setColor(mMainColor);
        mPaint.setAlpha(mAlpha);
        if (mConcaveInfo != null) {
            drawConcave(canvas);
        } else if (mCornerRadiusEnabled && (mCornerRadius > 0 || mDivider)) {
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
                if (mDivider) {
                    ShadeDivider.addRegion(mPath, mBoundsRectF.left, mBoundsRectF.top,
                            mBoundsRectF.right, mBoundsRectF.bottom, mDividerLip, mDividerReach,
                            mDividerRtl, bottomEdgeRadius);
                } else {
                    addRoundedRectPath(mPath, mBoundsRectF, topEdgeRadius, bottomEdgeRadius);
                }
                canvas.drawPath(mPath, mPaint);
            }
        } else if (mHasCutout) {
            Rect bounds = getBounds();
            // The divider's lip rises above the cutout's top.
            final float holeTop = mCutoutBounds.top - (mDivider ? Math.max(0f, mDividerLip) : 0f);
            if (holeTop < bounds.bottom && mCutoutBounds.bottom > bounds.top
                    && mCutoutBounds.right > bounds.left && mCutoutBounds.left < bounds.right) {
                float topEdgeRadius = mCornerRadius;
                float bottomEdgeRadius =
                        mBottomEdgeRadius == -1.0 ? mCornerRadius : mBottomEdgeRadius;
                mHoleBoundsRectF.set(mCutoutBounds);
                if (!mShouldUseLargeScreenSize && mBottomEdgeRadius != -1) {
                    mHoleBoundsRectF.bottom -= bottomEdgeRadius;
                }
                if (mHoleBoundsRectF.bottom - mHoleBoundsRectF.top > bottomEdgeRadius) {
                    mHolePath.reset();
                    if (mDivider) {
                        ShadeDivider.addRegion(mHolePath, mHoleBoundsRectF.left,
                                mHoleBoundsRectF.top, mHoleBoundsRectF.right,
                                mHoleBoundsRectF.bottom, mDividerLip, mDividerReach, mDividerRtl,
                                bottomEdgeRadius);
                    } else {
                        addRoundedRectPath(mHolePath, mHoleBoundsRectF, topEdgeRadius,
                                bottomEdgeRadius);
                    }
                    if (mCutoutScale != 1f) {
                        mHoleMatrix.setScale(mCutoutScale, mCutoutScale, mCutoutPivotX,
                                mCutoutPivotY);
                        mHolePath.transform(mHoleMatrix);
                    }
                    // Filled as one path with a hole, the screen's side columns are only partly
                    // covered; a rect drawn inside a clip covers them, as drawConcave does.
                    canvas.save();
                    canvas.clipOutPath(mHolePath);
                    canvas.drawRect(bounds, mPaint);
                    canvas.restore();
                } else {
                    canvas.drawRect(bounds, mPaint);
                }
            } else {
                canvas.drawRect(bounds, mPaint);
            }
        } else {
            canvas.drawRect(getBounds().left, getBounds().top, getBounds().right,
                    getBounds().bottom, mPaint);
        }
    }

    private static void addRoundedRectPath(
            Path path, RectF rect, float topEdgeRadius, float bottomEdgeRadius) {
        if (topEdgeRadius <= 0f && bottomEdgeRadius <= 0f) {
            path.addRect(rect, Path.Direction.CW);
            return;
        }
        path.moveTo(rect.right, rect.top + topEdgeRadius);
        path.cubicTo(rect.right, rect.top + topEdgeRadius,
                rect.right, rect.top,
                rect.right - topEdgeRadius, rect.top);
        path.lineTo(rect.left + topEdgeRadius, rect.top);
        path.cubicTo(rect.left + topEdgeRadius, rect.top,
                rect.left, rect.top,
                rect.left, rect.top + topEdgeRadius);
        path.lineTo(rect.left, rect.bottom - bottomEdgeRadius);
        path.cubicTo(rect.left, rect.bottom - bottomEdgeRadius,
                rect.left, rect.bottom,
                rect.left + bottomEdgeRadius, rect.bottom);
        path.lineTo(rect.right - bottomEdgeRadius, rect.bottom);
        path.cubicTo(rect.right - bottomEdgeRadius, rect.bottom,
                rect.right, rect.bottom,
                rect.right, rect.bottom - bottomEdgeRadius);
        path.close();
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        updatePath();
    }

    private void drawConcave(Canvas canvas) {
        canvas.clipOutPath(mConcaveInfo.mPath);
        canvas.drawRect(getBounds().left, getBounds().top, getBounds().right,
                mBottomEdgePosition + concaveDepth(), mPaint);
    }

    // How far below the bottom edge this scrim reaches to meet the notifications' top edge.
    private float concaveDepth() {
        return mDivider ? Math.max(mConcaveInfo.mPathOverlap, mDividerLip) + 1f
                : mConcaveInfo.mPathOverlap;
    }

    private void updatePath() {
        if (mConcaveInfo == null) {
            return;
        }
        mConcaveInfo.mPath.reset();
        float top = mBottomEdgePosition;
        float bottom = mBottomEdgePosition + concaveDepth();
        if (mDivider) {
            ShadeDivider.addRegion(mConcaveInfo.mPath, getBounds().left, top, getBounds().right,
                    bottom + 1f, mDividerLip, mDividerReach, mDividerRtl, 0f);
        } else {
            mConcaveInfo.mPath.addRoundRect(getBounds().left, top, getBounds().right, bottom,
                    mConcaveInfo.mCornerRadii, Path.Direction.CW);
        }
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
