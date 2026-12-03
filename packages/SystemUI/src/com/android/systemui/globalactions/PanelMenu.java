/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.globalactions;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.android.internal.graphics.ColorUtils;
import com.android.systemui.res.R;
import com.android.systemui.scrim.ScrimDrawable;

import org.lineageos.internal.util.PowerMenuPanel;

import java.util.ArrayList;
import java.util.List;

/**
 * The Vertical and Horizontal power menus: a capsule of the main actions, with their labels or
 * their icons alone. Tapping Restart opens the capsule to reveal a thinner inner bar in a
 * contrasting tone holding Restart's sub-options (parting the Vertical capsule into upper and
 * lower caps around the inner bar, or sliding the thinner inner bar out from the Horizontal
 * capsule's underside), and closes the capsule back over it on a second tap.
 */
final class PanelMenu extends ViewGroup {
    private static final long OPEN_MS = 330;
    private static final Interpolator EASE = new PathInterpolator(0.2f, 0f, 0f, 1f);
    // Contrast shift (CIELAB L*) between the outer capsule caps and the thinner inner bar.
    private static final double CORE_SHIFT_DAY = -11.5;
    private static final double CORE_SHIFT_NIGHT_DARKER = -9.5;
    private static final double CORE_SHIFT_NIGHT_LIGHTER = 8.5;
    private static final double NIGHT_FLOOR_L = 16.5;
    // Overhang shadow cast by the outer capsule sleeves onto the emerging inner bar.
    private static final int SLEEVE_STEPS = 3;
    private static final float SLEEVE_STEP_DP = 1.4f;
    private static final int SLEEVE_SHADOW_DAY = 0x1A;
    private static final int SLEEVE_SHADOW_NIGHT = 0x34;
    private static final int DIVIDER_ALPHA_DAY = 0x34;
    private static final int DIVIDER_ALPHA_NIGHT = 0x40;
    private static final float DIVIDER_INSET_V = 10f;
    private static final float DIVIDER_INSET_H = 8f;
    // Where the Vertical capsule parts, each half is cut straight: no corners and no border on
    // the cut edge, which bevels instead, lit from above: the half over the opening darkens down
    // to its edge, the half under it lightens up to it. Where the bar slides out from under the
    // panel, the panel stays whole, border and all; only its lip darkens over the bar. The bevel
    // is this deep (dp), a cut half's face reaches this much (dp) past its rounding beyond the
    // cut, and the bevel shows while the opening grows to this (dp).
    private static final float BEVEL = 4f;
    private static final float CUT_REACH = 2f;
    private static final float CUT_SPAN = 12f;
    private static final int BEVEL_SHADE_DAY = 0x2E;
    private static final int BEVEL_SHADE_NIGHT = 0x5C;
    private static final int BEVEL_LIGHT_DAY = 0x99;
    private static final int BEVEL_LIGHT_NIGHT = 0x30;
    // Room round a labelled action's text.
    private static final float LABEL_END = 16f;
    private static final float LABEL_SIDE = 8f;
    private static final float LABEL_BOTTOM = 10f;
    private static final float SUB_TOP_H = 7f;
    private static final float SUB_GAP_H = 3f;
    private static final float SUB_BOTTOM_H = 8f;
    /** The least a horizontal panel's labels shrink to, in sp, so that its row fits. */
    private static final float LEAST_LABEL = 10f;

    private final boolean mVertical;
    private final boolean mLabels;
    private final float mDensity;
    private final float mActionCorner;
    private final float mPanelRadiusPx;
    private final float mIcon;
    private final float mSubIcon;
    private final List<View> mActions = new ArrayList<>();
    private final List<View> mOptions = new ArrayList<>();
    private final ScrimDrawable.DeckFinish mFinish;
    private final int mCoreTone;
    private final int mSleeveShadow;
    private final int mDividerColor;
    private final int mBevelShade;
    private final int mBevelLight;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mBevelPaint = new Paint();
    private final Paint mBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mDividerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFinishPaint = new Paint();
    private final Path mCoreDp = new Path();
    private final Path mCore = new Path();
    private final Path mCapAPath = new Path();
    private final Path mCapBPath = new Path();
    private final Path mCapsPath = new Path();
    private final Path mScratch = new Path();
    private final Path mCut = new Path();
    private final Path mBorder = new Path();
    private final RectF mCoreBounds = new RectF();
    private final RectF mTmpRect = new RectF();
    private final RectF mFaceRect = new RectF();
    private final RectF mCapARect = new RectF();
    private final RectF mCapBRect = new RectF();
    private final Matrix mMatrix = new Matrix();

    private Drawable mShellA;
    private Drawable mShellB;
    private int mShellResId;
    private PowerMenuPanel mPanel;
    private int mRestart = -1;
    private float mOpen;
    private float mWidth = PowerMenuPanel.CELL;
    private float mHeight = PowerMenuPanel.CELL;
    private float mSubHeight = PowerMenuPanel.SUB_CELL;
    private int mPanelAlpha = 255;
    private ValueAnimator mOpenAnimator;

    /** A {@code vertical} or horizontal capsule panel, its actions with {@code labels} or not. */
    PanelMenu(Context context, boolean vertical, boolean labels) {
        super(context);
        mVertical = vertical;
        mLabels = labels;
        Resources res = context.getResources();
        mDensity = res.getDisplayMetrics().density;
        mActionCorner = Math.min(PowerMenuPanel.CELL / 2f,
                res.getDimension(com.android.internal.R.dimen.alpha_shape_action) / mDensity);
        mPanelRadiusPx = res.getDimension(com.android.internal.R.dimen.alpha_shape_panel);
        mIcon = res.getDimension(R.dimen.alpha_power_menu_icon_size);
        mSubIcon = res.getDimension(R.dimen.alpha_power_menu_sub_icon_size);
        mFinish = ScrimDrawable.DeckFinish.forStyle(context);
        boolean night = (res.getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        double[] lab = new double[3];
        ColorUtils.colorToLAB(context.getColor(com.android.internal.R.color.alpha_role_panel), lab);
        double shift = night
                ? (lab[0] < NIGHT_FLOOR_L ? CORE_SHIFT_NIGHT_LIGHTER : CORE_SHIFT_NIGHT_DARKER)
                : CORE_SHIFT_DAY;
        mCoreTone = ColorUtils.LABToColor(Math.max(0, Math.min(100, lab[0] + shift)),
                lab[1], lab[2]);
        mSleeveShadow = night ? SLEEVE_SHADOW_NIGHT : SLEEVE_SHADOW_DAY;
        int line = context.getColor(com.android.internal.R.color.alpha_role_line);
        mDividerColor = ColorUtils.setAlphaComponent(line,
                night ? DIVIDER_ALPHA_NIGHT : DIVIDER_ALPHA_DAY);
        mDividerPaint.setStrokeWidth(mDensity);
        mBevelShade = Color.argb(night ? BEVEL_SHADE_NIGHT : BEVEL_SHADE_DAY, 0, 0, 0);
        mBevelLight = Color.argb(night ? BEVEL_LIGHT_NIGHT : BEVEL_LIGHT_DAY, 255, 255, 255);
        // A whole panel's border lies within a dp of its outline; its bevel leaves it alone.
        mBorderPaint.setStyle(Paint.Style.STROKE);
        mBorderPaint.setStrokeWidth(2 * mDensity);
        setWillNotDraw(false);
        setClipChildren(true);
    }

    /** Sets the outer capsule shell drawable resource and alpha. */
    void setPanelSurface(int resId, int alpha) {
        mPanelAlpha = alpha;
        if (resId != 0 && resId != mShellResId) {
            mShellResId = resId;
            Drawable a = getContext().getDrawable(resId);
            Drawable b = getContext().getDrawable(resId);
            mShellA = a != null ? a.mutate() : null;
            mShellB = b != null ? b.mutate() : null;
        }
        invalidate();
    }

    /**
     * Shows {@code actions} with Restart at {@code restart}, or -1 where it has no options, and its
     * {@code options}, {@code open} or not. The views replace the ones shown; the capsule opens or
     * closes from where it is.
     */
    void show(List<View> actions, int restart, List<View> options, boolean open) {
        View focused = findFocus();
        boolean restartFocused = focused != null && mRestart >= 0
                && mRestart < mActions.size() && isAncestor(mActions.get(mRestart), focused);
        boolean hadFocus = focused != null;
        removeAllViews();
        mActions.clear();
        mActions.addAll(actions);
        mOptions.clear();
        mOptions.addAll(options);
        mRestart = options.isEmpty() ? -1 : restart;
        for (View action : mActions) add(action);
        for (View option : mOptions) add(option);
        measureLabels();
        // Focus runs down the actions, through Restart's options while they are open.
        View last = null;
        for (int i = 0; i < mActions.size(); i++) {
            last = chain(last, mActions.get(i));
            if (i == mRestart && open) {
                for (View option : mOptions) last = chain(last, option);
            }
        }
        for (View option : mOptions) {
            option.setFocusable(open);
            option.setImportantForAccessibility(open ? IMPORTANT_FOR_ACCESSIBILITY_AUTO
                    : IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        float target = open && mRestart >= 0 ? 1f : 0f;
        if (mOpenAnimator != null) mOpenAnimator.cancel();
        if (isLaidOut() && target != mOpen) {
            mOpenAnimator = ValueAnimator.ofFloat(mOpen, target);
            mOpenAnimator.setDuration(Math.round(OPEN_MS * Math.abs(target - mOpen)));
            mOpenAnimator.setInterpolator(EASE);
            mOpenAnimator.addUpdateListener(a -> {
                mOpen = (float) a.getAnimatedValue();
                update();
            });
            mOpenAnimator.start();
        } else {
            mOpen = target;
        }
        update();
        if (restartFocused) {
            mActions.get(mRestart).requestFocus();
        } else if (hadFocus && !mActions.isEmpty()) {
            mActions.get(0).requestFocus();
        }
    }

    private void add(View view) {
        if (view.getId() == NO_ID) view.setId(generateViewId());
        addView(view);
    }

    private static boolean isAncestor(View ancestor, View view) {
        for (View v = view; v != null; v = v.getParent() instanceof View p ? p : null) {
            if (v == ancestor) return true;
        }
        return false;
    }

    private static View chain(View last, View next) {
        if (last != null) last.setNextFocusForwardId(next.getId());
        return next;
    }

    private void measureLabels() {
        mSubHeight = PowerMenuPanel.SUB_CELL;
        if (!mLabels) return;
        List<TextView> mainLabels = new ArrayList<>();
        List<TextView> subLabels = new ArrayList<>();
        float widestMain = 0;
        float widestMainWord = 0;
        float mainLine = 0;
        float widestSub = 0;
        float widestSubWord = 0;
        float subLine = 0;

        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            TextView label = child.findViewById(com.android.internal.R.id.message);
            if (label == null) continue;
            boolean sub = mOptions.contains(child);
            String text = label.getText().toString();
            float tw = label.getPaint().measureText(text);
            if (sub) {
                widestSub = Math.max(widestSub, tw);
                for (String word : text.split("\\s+")) {
                    widestSubWord = Math.max(widestSubWord, label.getPaint().measureText(word));
                }
                subLine = Math.max(subLine, label.getLineHeight());
                subLabels.add(label);
            } else {
                widestMain = Math.max(widestMain, tw);
                for (String word : text.split("\\s+")) {
                    widestMainWord = Math.max(widestMainWord, label.getPaint().measureText(word));
                }
                mainLine = Math.max(mainLine, label.getLineHeight());
                mainLabels.add(label);
            }
        }
        widestMain /= mDensity;
        widestMainWord /= mDensity;
        mainLine /= mDensity;
        widestSub /= mDensity;
        widestSubWord /= mDensity;
        subLine /= mDensity;

        Configuration config = getResources().getConfiguration();
        float margin = getResources().getDimension(R.dimen.alpha_power_menu_margin) / mDensity;
        float room = config.screenWidthDp - 2 * margin - 2 * PowerMenuPanel.PADDING;
        float icon = mIcon / mDensity;
        float subIcon = mSubIcon / mDensity;
        float start = (PowerMenuPanel.CELL - icon) / 2f;

        if (mVertical) {
            float widest = Math.max(widestMain, widestSub);
            mWidth = Math.min(PowerMenuPanel.CELL + widest + LABEL_END, room);
            mHeight = PowerMenuPanel.CELL;
            mSubHeight = PowerMenuPanel.SUB_CELL;
            int labelW = Math.round((mWidth - PowerMenuPanel.CELL) * mDensity);
            for (TextView label : mainLabels) {
                label.setSingleLine(true);
                label.setLayoutParams(new LinearLayout.LayoutParams(
                        labelW, LayoutParams.WRAP_CONTENT));
            }
            for (TextView label : subLabels) {
                label.setSingleLine(true);
                label.setLayoutParams(new LinearLayout.LayoutParams(
                        labelW, LayoutParams.WRAP_CONTENT));
            }
            return;
        }

        int count = Math.max(1, mActions.size());
        float fixed = (count - 1) * PowerMenuPanel.GAP;
        float share = (room - fixed) / count;
        float size = getResources().getDimension(R.dimen.alpha_power_menu_label_size);
        float least = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, LEAST_LABEL,
                getResources().getDisplayMetrics());
        float shrink = Math.min(1f, Math.max(least / size,
                (share - 2 * LABEL_SIDE) / Math.max(1f, widestMainWord)));
        if (shrink < 1f) {
            for (TextView label : mainLabels) {
                label.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * shrink);
            }
            widestMain *= shrink;
            widestMainWord *= shrink;
            mainLine *= shrink;
        }
        mWidth = Math.max(Math.max(PowerMenuPanel.CELL, widestMainWord + 2 * LABEL_SIDE),
                Math.min(widestMain + 2 * LABEL_SIDE, share));
        int mainLines = widestMain + 2 * LABEL_SIDE > mWidth ? 2 : 1;
        mHeight = start + icon + PowerMenuPanel.GAP + mainLines * mainLine + LABEL_BOTTOM;
        for (TextView label : mainLabels) {
            label.setMaxLines(mainLines);
            label.setLayoutParams(new LinearLayout.LayoutParams(
                    Math.round((mWidth - 2 * LABEL_SIDE) * mDensity), LayoutParams.WRAP_CONTENT));
        }

        if (!subLabels.isEmpty()) {
            int nSub = subLabels.size();
            float outerW = count * mWidth + (count - 1) * PowerMenuPanel.GAP
                    + 2 * PowerMenuPanel.PADDING;
            float subSlotW = Math.max(PowerMenuPanel.SUB_CELL,
                    (outerW - 2 * PowerMenuPanel.ROW_CORE_INSET
                            - 2 * PowerMenuPanel.CORE_PADDING) / nSub);
            float subSide = 4f;
            float subSize = getResources().getDimension(R.dimen.alpha_power_menu_sub_label_size);
            float subShrink = Math.min(1f, Math.max(least / subSize,
                    (subSlotW - 2 * subSide) / Math.max(1f, widestSubWord)));
            if (subShrink < 1f) {
                for (TextView label : subLabels) {
                    label.setTextSize(TypedValue.COMPLEX_UNIT_PX, subSize * subShrink);
                }
                widestSub *= subShrink;
                subLine *= subShrink;
            }
            int subLines = widestSub + 2 * subSide > subSlotW ? 2 : 1;
            mSubHeight = Math.max(PowerMenuPanel.SUB_CELL,
                    SUB_TOP_H + subIcon + SUB_GAP_H + subLines * subLine + SUB_BOTTOM_H);
            for (TextView label : subLabels) {
                label.setMaxLines(subLines);
                label.setLayoutParams(new LinearLayout.LayoutParams(
                        Math.round((subSlotW - 2 * subSide) * mDensity),
                        LayoutParams.WRAP_CONTENT));
            }
        }
    }

    private void update() {
        mPanel = PowerMenuPanel.arrange(mVertical, mActions.size(), mRestart, mOptions.size(),
                mOpen, mWidth, mHeight, mSubHeight, mActionCorner);
        mCoreDp.reset();
        mPanel.addCore(mCoreDp);
        boolean coreShown = !mPanel.exposedCore.isEmpty();
        for (int j = 0; j < mOptions.size(); j++) {
            View option = mOptions.get(j);
            option.setAlpha(1f);
            option.setVisibility(coreShown ? VISIBLE : INVISIBLE);
        }
        requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (mPanel == null) update();
        measure(mActions, mPanel.actions);
        measure(mOptions, mPanel.options);
        setMeasuredDimension(Math.round(mPanel.panel.width() * mDensity),
                Math.round(mPanel.panel.height() * mDensity));
    }

    private void measure(List<View> views, RectF[] frames) {
        for (int i = 0; i < views.size() && i < frames.length; i++) {
            views.get(i).measure(exactly(frames[i].width()), exactly(frames[i].height()));
        }
    }

    private int exactly(float dp) {
        return MeasureSpec.makeMeasureSpec(Math.round(dp * mDensity), MeasureSpec.EXACTLY);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        place(mActions, mPanel.actions);
        place(mOptions, mPanel.options);
    }

    private void place(List<View> views, RectF[] frames) {
        for (int i = 0; i < views.size() && i < frames.length; i++) place(views.get(i), frames[i]);
    }

    private void place(View view, RectF frame) {
        int left = Math.round(frame.left * mDensity);
        int width = view.getMeasuredWidth();
        if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) left = getWidth() - left - width;
        int top = Math.round(frame.top * mDensity);
        view.layout(left, top, left + width, top + view.getMeasuredHeight());
    }

    /**
     * Puts the part of the capsule at {@code dpRect} into {@code outRect} and its outline into
     * {@code outPath}, in px, and sizes its face: rounded as the panel, but cut straight across
     * its {@code top} and {@code bottom} edges as far as each is cut, 0 to 1. A cut edge's face
     * reaches past it, so that neither its corners nor its border show there.
     */
    private void buildCapPath(RectF dpRect, RectF outRect, Path outPath, Drawable shell,
            float top, float bottom) {
        outPath.reset();
        outRect.setEmpty();
        if (dpRect.isEmpty()) return;
        outRect.set(dpRect.left * mDensity, dpRect.top * mDensity,
                dpRect.right * mDensity, dpRect.bottom * mDensity);
        float reach = Math.min(mPanelRadiusPx, Math.min(outRect.width(), outRect.height()) / 2f)
                + CUT_REACH * mDensity;
        mFaceRect.set(outRect.left, outRect.top - reach * top, outRect.right,
                outRect.bottom + reach * bottom);
        float r = Math.min(mPanelRadiusPx, Math.min(mFaceRect.width(), mFaceRect.height()) / 2f);
        outPath.addRoundRect(mFaceRect, r, r, Path.Direction.CW);
        mCut.reset();
        mCut.addRect(outRect, Path.Direction.CW);
        outPath.op(mCut, Path.Op.INTERSECT);
        if (shell != null) {
            shell.setBounds(Math.round(mFaceRect.left), Math.round(mFaceRect.top),
                    Math.round(mFaceRect.right), Math.round(mFaceRect.bottom));
        }
    }

    /** Draws a part of the capsule's face, clipped where it is cut. */
    private static void drawCap(Canvas canvas, Drawable shell, RectF rect) {
        if (shell == null || rect.isEmpty()) return;
        int save = canvas.save();
        canvas.clipRect(rect);
        shell.draw(canvas);
        canvas.restoreToCount(save);
    }

    /**
     * Bevels the edge at {@code edge} (px) of the part outlined by {@code cap}, from {@code left}
     * to {@code right} (px), clear of {@code border} where it has one: the part {@code over} the
     * opening shades down to it, the part under it lights up to it.
     */
    private void bevel(Canvas canvas, Path cap, Path border, float edge, float left,
            float right, boolean over, float shown) {
        if (shown <= 0f) return;
        float depth = BEVEL * mDensity;
        float inner = over ? edge - depth : edge + depth;
        int color = over ? mBevelShade : mBevelLight;
        color = ColorUtils.setAlphaComponent(color, Math.round(Color.alpha(color) * shown));
        mBevelPaint.setShader(new LinearGradient(0f, inner, 0f, edge,
                ColorUtils.setAlphaComponent(color, 0), color, Shader.TileMode.CLAMP));
        int save = canvas.save();
        canvas.clipPath(cap);
        if (border != null) canvas.clipOutPath(border);
        canvas.drawRect(left, Math.min(inner, edge), right, Math.max(inner, edge), mBevelPaint);
        canvas.restoreToCount(save);
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (mPanel == null) {
            super.dispatchDraw(canvas);
            return;
        }
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        mMatrix.setScale(mDensity, mDensity);
        if (rtl) mMatrix.postScale(-1f, 1f, getWidth() / 2f, 0f);

        // Parted, the halves abut as one capsule at first, so they are cut straight at once.
        boolean parted = !mPanel.capB.isEmpty();
        float opening = mPanel.exposedCore.isEmpty() ? 0f
                : Math.min(1f, mPanel.exposedCore.height() / CUT_SPAN);
        buildCapPath(mPanel.capA, mCapARect, mCapAPath, mShellA, 0f, parted ? 1f : 0f);
        buildCapPath(mPanel.capB, mCapBRect, mCapBPath, mShellB, parted ? 1f : 0f, 0f);
        mMatrix.mapRect(mCoreBounds, mPanel.core);
        mCapsPath.reset();
        mCapsPath.addPath(mCapAPath);
        if (!mPanel.capB.isEmpty()) mCapsPath.addPath(mCapBPath);

        if (!mPanel.core.isEmpty() && !mPanel.exposedCore.isEmpty()) {
            mCoreDp.transform(mMatrix, mCore);
            int save = canvas.save();
            // Clip out the outer capsule shells so the inner bar tucks into their curved ends
            // without overdrawing under translucent styles.
            canvas.clipOutPath(mCapsPath);
            mPaint.setColor(ColorUtils.setAlphaComponent(mCoreTone, mPanelAlpha));
            canvas.drawPath(mCore, mPaint);
            drawCoreDividersAndShadows(canvas, rtl);
            mFinish.drawAlong(canvas, mCore, mCoreBounds, rtl, mPanelAlpha, mFinishPaint, mScratch);
            canvas.restoreToCount(save);
        }

        drawCap(canvas, mShellA, mCapARect);
        drawCap(canvas, mShellB, mCapBRect);
        if (parted) {
            bevel(canvas, mCapAPath, null, mCapARect.bottom, 0f, getWidth(), true, opening);
            bevel(canvas, mCapBPath, null, mCapBRect.top, 0f, getWidth(), false, opening);
        } else if (opening > 0f) {
            // Over the bar sliding out from under the panel.
            mBorderPaint.getFillPath(mCapAPath, mBorder);
            bevel(canvas, mCapAPath, mBorder, mCapARect.bottom, mCoreBounds.left,
                    mCoreBounds.right, true, opening);
        }

        super.dispatchDraw(canvas);
    }

    private void drawCoreDividersAndShadows(Canvas canvas, boolean rtl) {
        int save = canvas.save();
        canvas.clipPath(mCore);

        // Subtle hairlines between Restart's sub-options inside the thinner inner bar.
        mDividerPaint.setColor(mDividerColor);
        for (int j = 1; j < mPanel.options.length; j++) {
            RectF opt = mPanel.options[j];
            if (mVertical) {
                float y = opt.top * mDensity;
                float x1 = (mPanel.core.left + DIVIDER_INSET_V) * mDensity;
                float x2 = (mPanel.core.right - DIVIDER_INSET_V) * mDensity;
                canvas.drawLine(x1, y, x2, y, mDividerPaint);
            } else {
                float x = opt.left * mDensity;
                if (rtl) x = getWidth() - x;
                float y1 = (opt.top + DIVIDER_INSET_H) * mDensity;
                float y2 = (opt.bottom - DIVIDER_INSET_H) * mDensity;
                canvas.drawLine(x, y1, x, y2, mDividerPaint);
            }
        }

        // Overhang shadows cast by the parted capsule caps onto the emerging inner bar.
        mPaint.setColor(Color.argb(mSleeveShadow, 0, 0, 0));
        for (int step = 1; step <= SLEEVE_STEPS; step++) {
            float dy = step * SLEEVE_STEP_DP * mDensity;
            int s1 = canvas.save();
            canvas.translate(0f, dy);
            canvas.drawPath(mCapAPath, mPaint);
            canvas.restoreToCount(s1);
            if (!mPanel.capB.isEmpty()) {
                int s2 = canvas.save();
                canvas.translate(0f, -dy);
                canvas.drawPath(mCapBPath, mPaint);
                canvas.restoreToCount(s2);
            }
        }
        canvas.restoreToCount(save);
    }

    @Override
    protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
        if (!mOptions.contains(child)) return super.drawChild(canvas, child, drawingTime);
        if (mPanel == null || mPanel.exposedCore.isEmpty()) return false;
        int save = canvas.save();
        canvas.clipPath(mCore);
        canvas.clipOutPath(mCapsPath);
        boolean more = super.drawChild(canvas, child, drawingTime);
        canvas.restoreToCount(save);
        return more;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (mOpenAnimator != null) mOpenAnimator.cancel();
    }
}
