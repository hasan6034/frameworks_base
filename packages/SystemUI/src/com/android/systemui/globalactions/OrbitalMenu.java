/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.globalactions;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.PointF;
import android.graphics.RectF;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.android.systemui.res.R;

import org.lineageos.internal.util.PowerMenuLayout;
import org.lineageos.internal.util.PowerMenuOrbit;

import java.util.ArrayList;
import java.util.List;

/**
 * An Orbital power menu ({@link PowerMenuOrbit}): a hub by the screen's end edge and the other
 * actions round it, each a view whose face is its sector. A label that needs more room grows the
 * whole menu, as far as the screen allows; without labels the menu is its compact size. Opening Restart's options moves the menu out and the
 * options in, and closing them the other way, each layout its own way: Orbital Socket revolves
 * them round the hub, Docked Keystone folds them into the top action and fans the others out of
 * it, Interlocking Cradle sends them out from under the hub and draws the others in.
 */
final class OrbitalMenu extends ViewGroup {
    private static final float MIN_INNER = 12f;
    private static final float MIN_DEPTH = 8f;

    /** One page: the menu or Restart's options, its actions first and the hub last. */
    private static final class Page {
        final boolean restart;
        final PowerMenuOrbit orbit;
        final float unit;
        final List<Cell> cells = new ArrayList<>();

        Page(boolean restart, PowerMenuOrbit orbit, float unit) {
            this.restart = restart;
            this.orbit = orbit;
            this.unit = unit;
        }

        Cell hub() {
            return cells.get(cells.size() - 1);
        }

        int tiles() {
            return cells.size() - 1;
        }
    }

    /** One action: its view and face, its shape at rest and as drawn, and its box. */
    private static final class Cell {
        final View view;
        final ActionFaceDrawable face;
        final PowerMenuOrbit.Shape base;
        final PowerMenuOrbit.Shape shape = new PowerMenuOrbit.Shape();
        /** Where its icon and label centre at rest. */
        final float ax, ay;
        /** How far past the middle of its depth they sit, and how many degrees round. */
        final float lift, turn;
        int l, t, r, b;
        int left, top;

        Cell(View view, PowerMenuOrbit.Shape base, float ax, float ay) {
            this.view = view;
            this.face = (ActionFaceDrawable) view.getTag(R.id.alpha_power_face);
            this.base = base;
            this.ax = ax;
            this.ay = ay;
            shape.set(base);
            lift = base.circle ? 0f
                    : (float) Math.hypot(ax - base.px, ay - base.py) - (base.ri + base.ro) / 2f;
            float turned = (float) Math.toDegrees(Math.atan2(ay - base.py, ax - base.px))
                    - (base.a0 + base.a1) / 2f;
            turn = base.circle ? 0f : turned - 360f * Math.round(turned / 360f);
            RectF box = new RectF();
            base.bounds(box);
            l = (int) Math.floor(box.left);
            t = (int) Math.floor(box.top);
            r = (int) Math.ceil(box.right);
            b = (int) Math.ceil(box.bottom);
        }
    }

    private final boolean mMirror;
    private final boolean mLabels;
    private final float mGap;
    private int mLayout;
    private Page mPage;
    private Page mLeaving;
    private ValueAnimator mMotion;
    private boolean mForward;
    private int mWidth;
    private int mHeight;

    /** An Orbital menu whose actions show their {@code labels}, or their icons alone. */
    OrbitalMenu(Context context, boolean labels) {
        super(context);
        mMirror = context.getResources().getConfiguration().getLayoutDirection()
                == LAYOUT_DIRECTION_RTL;
        mLabels = labels;
        mGap = context.getResources().getDimension(R.dimen.alpha_power_menu_gap);
        setClipChildren(false);
        setClipToPadding(false);
    }

    /**
     * Shows {@code hub} with {@code tiles} round it in Orbital {@code layout}: the menu, or with
     * {@code restart} Restart's options. Changing between the two moves them; anything else
     * replaces the page at once.
     */
    void show(int layout, boolean restart, View hub, List<View> tiles) {
        Page page = page(layout, restart, hub, tiles);
        if (mMotion != null) mMotion.end();
        boolean move = mPage != null && mPage.restart != restart && layout == mLayout
                && isLaidOut();
        mLayout = layout;
        if (!move) {
            removeAllViews();
            mPage = page;
            for (Cell cell : page.cells) addView(cell.view);
            return;
        }
        mLeaving = mPage;
        mPage = page;
        mForward = restart;
        boolean focused = hasFocus();
        int at = mLeaving.tiles();
        for (int i = 0; i < page.tiles(); i++) addView(page.cells.get(i).view, at + i);
        addView(page.hub().view);
        for (Cell cell : mLeaving.cells) {
            cell.view.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            cell.view.setFocusable(false);
            // Its ripple stays in its box and does not fade with its face: it goes at once.
            cell.view.setPressed(false);
            cell.view.jumpDrawablesToCurrentState();
        }
        page.hub().face.setAlpha(0);
        pose(0f);
        mMotion = ValueAnimator.ofFloat(0f, 1f);
        mMotion.setDuration(duration(layout));
        mMotion.setInterpolator(new LinearInterpolator());
        mMotion.addUpdateListener(a -> pose((float) a.getAnimatedValue()));
        mMotion.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                settle();
            }
        });
        mMotion.start();
        if (focused) page.hub().view.requestFocus();
    }

    /** Ends a move: the page that left goes and the one that came rests. */
    private void settle() {
        mMotion = null;
        if (mLeaving != null) {
            for (Cell cell : mLeaving.cells) removeView(cell.view);
            mLeaving = null;
        }
        for (Cell cell : mPage.cells) {
            cell.shape.set(cell.base);
            cell.face.setAlpha(255);
            cell.face.setFaceScale(1f, 0f, 0f);
            content(cell, 0f, 0f, 1f, 1f);
            cell.face.invalidateSelf();
        }
        requestLayout();
    }

    private static long duration(int layout) {
        return switch (layout) {
            case PowerMenuLayout.DOCKED_KEYSTONE -> 520;
            case PowerMenuLayout.INTERLOCKING_CRADLE -> 480;
            default -> 500;
        };
    }

    /**
     * The page: each label where its sector has the most room for it, on two lines where one
     * is not enough, and the whole grown until every word fits, up to what the screen holds.
     * Without labels, each icon where its sector centres it, the whole no larger than they need.
     */
    private Page page(int layout, boolean restart, View hub, List<View> tiles) {
        Context context = getContext();
        Resources res = context.getResources();
        float density = res.getDisplayMetrics().density;
        float inset = res.getDimension(R.dimen.alpha_power_menu_orbit_inset);
        float icon = res.getDimension(mLabels ? R.dimen.alpha_power_menu_orbit_icon_size
                : R.dimen.alpha_power_menu_compact_icon_size);
        float spacing = res.getDimension(R.dimen.alpha_power_menu_orbit_spacing);
        float size = res.getDimension(R.dimen.alpha_power_menu_orbit_label_size);
        List<View> views = new ArrayList<>(tiles);
        views.add(hub);
        int n = tiles.size();
        float[] widest = new float[n + 1];
        float[] full = new float[n + 1];
        float line = 0;
        for (int i = 0; mLabels && i <= n; i++) {
            TextView label = views.get(i).findViewById(com.android.internal.R.id.message);
            if (label == null) continue;
            label.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
            String text = label.getText().toString();
            full[i] = label.getPaint().measureText(text);
            for (String word : text.split("\\s+")) {
                widest[i] = Math.max(widest[i], label.getPaint().measureText(word));
            }
            line = Math.max(line, label.getLineHeight());
        }
        Configuration config = res.getConfiguration();
        float margin = res.getDimension(R.dimen.alpha_power_menu_margin);
        RectF bounds = new RectF();
        PowerMenuOrbit.arrange(layout, n, restart, density, mGap).bounds(bounds);
        float most = Math.min(
                (config.screenHeightDp * density - 2 * margin)
                        / (2 * Math.max(-bounds.top, bounds.bottom)),
                (config.screenWidthDp * density - margin) / -bounds.left);
        float scale = Math.min(mLabels ? 1f : PowerMenuOrbit.compactScale(layout, n, restart,
                icon / density, inset / density, mGap / density), most);
        PowerMenuOrbit orbit = PowerMenuOrbit.arrange(layout, n, restart, scale * density, mGap);
        float[][] spots = new float[n + 1][];
        int[] lines = new int[n + 1];
        for (int i = 0; !mLabels && i <= n; i++) {
            spots[i] = i == n ? orbit.hubAnchor : new float[] {
                    orbit.anchors[2 * i], orbit.anchors[2 * i + 1]};
        }
        for (int pass = 0; mLabels && pass < 3; pass++) {
            orbit = PowerMenuOrbit.arrange(layout, n, restart, scale * density, mGap);
            float need = 0;
            for (int i = 0; i <= n; i++) {
                boolean fixed = i == n;
                PowerMenuOrbit.Shape shape = fixed ? orbit.hub : orbit.tiles[i];
                float x = fixed ? orbit.hubAnchor[0] : orbit.anchors[2 * i];
                float y = fixed ? orbit.hubAnchor[1] : orbit.anchors[2 * i + 1];
                lines[i] = 1;
                spots[i] = PowerMenuOrbit.place(shape, x, y, fixed, icon, spacing, line, 1,
                        inset, Math.max(widest[i], full[i]) * 1.1f, density);
                if (full[i] > spots[i][2]) {
                    lines[i] = 2;
                    float[] two = PowerMenuOrbit.place(shape, x, y, fixed, icon, spacing, line,
                            2, inset, Math.max(widest[i], full[i] / 2) * 1.1f, density);
                    if (two[2] > 0) spots[i] = two;
                }
                need = Math.max(need,
                        Math.max(widest[i], full[i] / lines[i]) / Math.max(1f, spots[i][2]));
            }
            if (need <= 1f || scale >= most) break;
            scale = Math.min(most, scale * need * 1.02f);
        }
        Page page = new Page(restart, orbit, scale * density);
        for (int i = 0; i <= n; i++) {
            View view = views.get(i);
            TextView label = view.findViewById(com.android.internal.R.id.message);
            if (label != null && mLabels) {
                int w = Math.max(1, (int) Math.floor(spots[i][2]));
                if (widest[i] > w) {
                    label.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                            Math.max(size * w / widest[i], size * 0.75f));
                }
                label.setMaxLines(lines[i]);
                label.setLayoutParams(new LinearLayout.LayoutParams(w,
                        LayoutParams.WRAP_CONTENT));
            }
            Cell cell = new Cell(view, i < n ? orbit.tiles[i] : orbit.hub, spots[i][0],
                    spots[i][1]);
            // Padded so the content, centred, centres on the anchor.
            float x = mMirror ? cell.r - cell.ax : cell.ax - cell.l;
            float y = cell.ay - cell.t;
            int vw = cell.r - cell.l;
            int vh = cell.b - cell.t;
            int sx = Math.round(2 * x - vw);
            int sy = Math.round(2 * y - vh);
            view.setPadding(Math.max(0, sx), Math.max(0, sy), Math.max(0, -sx), Math.max(0, -sy));
            page.cells.add(cell);
        }
        return page;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = 0;
        int half = 0;
        for (int p = 0; p < 2; p++) {
            Page page = p == 0 ? mPage : mLeaving;
            if (page == null) continue;
            for (Cell cell : page.cells) {
                width = Math.max(width, -cell.l);
                half = Math.max(half, Math.max(-cell.t, cell.b));
                cell.view.measure(MeasureSpec.makeMeasureSpec(cell.r - cell.l, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(cell.b - cell.t, MeasureSpec.EXACTLY));
            }
        }
        mWidth = width;
        mHeight = 2 * half;
        setMeasuredDimension(mWidth, mHeight);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (int p = 0; p < 2; p++) {
            Page page = p == 0 ? mPage : mLeaving;
            if (page == null) continue;
            for (Cell cell : page.cells) {
                cell.left = mMirror ? -cell.r : mWidth + cell.l;
                cell.top = mHeight / 2 + cell.t;
                cell.view.layout(cell.left, cell.top, cell.left + cell.r - cell.l,
                        cell.top + cell.b - cell.t);
                cell.face.setOrbit(cell.shape, mMirror,
                        mMirror ? -cell.left : mWidth - cell.left, mHeight / 2f - cell.top);
            }
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        return mMotion == null && super.dispatchTouchEvent(event);
    }

    @Override
    protected boolean isTransformedTouchPointInView(float x, float y, View child,
            PointF outLocalPoint) {
        if (!super.isTransformedTouchPointInView(x, y, child, outLocalPoint)) return false;
        if (mPage == null) return false;
        for (Cell cell : mPage.cells) {
            if (cell.view != child) continue;
            float ox = x + getScrollX();
            return cell.shape.contains(mMirror ? -ox : ox - mWidth,
                    y + getScrollY() - mHeight / 2f, mGap / 2);
        }
        return false;
    }

    // The moves, as fractions u of their time: the page leaving goes first, the one coming
    // follows, each action a little after its neighbour.

    private void pose(float u) {
        switch (mLayout) {
            case PowerMenuLayout.DOCKED_KEYSTONE -> fan(u);
            case PowerMenuLayout.INTERLOCKING_CRADLE -> iris(u);
            default -> revolve(u);
        }
    }

    /** Orbital Socket: the menu revolves out past the top, the other page in from below. */
    private void revolve(float u) {
        float sign = mForward ? 1 : -1;
        int n = mLeaving.tiles();
        for (int i = 0; i < n; i++) {
            int index = mForward ? i : n - 1 - i;
            float start = index * 0.035f;
            float k = inCubic(sub(u, start, 0.34f + start));
            tile(mLeaving, mLeaving.cells.get(i), sign * 72 * k, 0, Float.NaN, Float.NaN,
                    Float.NaN, Float.NaN, 1 - 0.08f * k,
                    1 - inCubic(sub(u, start + 0.04f, 0.32f + start)));
        }
        n = mPage.tiles();
        for (int i = 0; i < n; i++) {
            int index = mForward ? i : n - 1 - i;
            float start = 0.32f + index * 0.048f;
            float raw = sub(u, start, Math.min(1, 0.84f + index * 0.04f));
            float k = outBack(raw, 1.06f);
            tile(mPage, mPage.cells.get(i), -sign * 64 * (1 - k), 0, Float.NaN, Float.NaN,
                    Float.NaN, Float.NaN, mix(0.92f, 1, Math.min(1, raw * 1.2f)),
                    outCubic(sub(u, start, start + 0.2f)));
        }
        float out = inCubic(sub(u, 0, 0.4f));
        float in = outBack(sub(u, 0.42f, 0.94f), 1.12f);
        hub(u, 1 - 0.075f * (float) Math.sin(Math.PI * inOutCubic(u)),
                0, -sign * 20 * out, 1 - 0.16f * out, 1 - out,
                0, sign * 20 * (1 - in), mix(0.84f, 1, Math.min(1, sub(u, 0.42f, 0.86f))),
                outCubic(sub(u, 0.42f, 0.72f)));
    }

    /**
     * Docked Keystone: the actions fold into the top one and leave with it; the other page's
     * deal down out of its top one.
     */
    private void fan(float u) {
        float sign = mForward ? 1 : -1;
        int n = mLeaving.tiles();
        PowerMenuOrbit.Shape top = mLeaving.cells.get(0).base;
        float shrink = 6 * mLeaving.unit;
        for (int i = 0; i < n; i++) {
            Cell cell = mLeaving.cells.get(i);
            if (i == 0) {
                float fade = 1 - inCubic(sub(u, 0.26f, 0.44f));
                tile(mLeaving, cell, 0, 0, Float.NaN, Float.NaN, Float.NaN, Float.NaN,
                        mix(1, 0.96f, 1 - fade), fade);
                continue;
            }
            float start = (n - 1 - i) * 0.04f;
            float k = inCubic(sub(u, start, 0.38f + start));
            tile(mLeaving, cell, 0, 0, mix(cell.base.a0, top.a0, k), mix(cell.base.a1, top.a1, k),
                    cell.base.ri, mix(cell.base.ro, top.ro - shrink, k), 1,
                    1 - inCubic(sub(u, start + 0.1f, 0.38f + start)));
        }
        n = mPage.tiles();
        top = mPage.cells.get(0).base;
        shrink = 6 * mPage.unit;
        for (int i = 0; i < n; i++) {
            Cell cell = mPage.cells.get(i);
            if (i == 0) {
                float fade = outCubic(sub(u, 0.36f, 0.56f));
                tile(mPage, cell, 0, 0, Float.NaN, Float.NaN, Float.NaN, Float.NaN,
                        mix(0.95f, 1, fade), fade);
                continue;
            }
            float start = 0.34f + (i - 1) * 0.06f;
            float raw = sub(u, start, Math.min(1, 0.82f + (i - 1) * 0.045f));
            float k = outBack(raw, 0.92f);
            tile(mPage, cell, 0, 0, mix(top.a0, cell.base.a0, k), mix(top.a1, cell.base.a1, k),
                    cell.base.ri, mix(top.ro - shrink, cell.base.ro, Math.min(1, raw * 1.2f)), 1,
                    outCubic(sub(u, start, start + 0.18f)));
        }
        float out = inCubic(sub(u, 0.04f, 0.4f));
        float in = outCubic(sub(u, 0.42f, 0.88f));
        hub(u, 1 - 0.065f * (float) Math.sin(Math.PI * inOutCubic(u)),
                -sign * 16 * out, 0, 1 - 0.12f * out, 1 - out,
                sign * 16 * (1 - in), 0, mix(0.88f, 1, in), in);
    }

    /**
     * Interlocking Cradle: opening, the menu flies out and the options grow from under the hub;
     * closing, the options draw in under it and the menu comes back from outside.
     */
    private void iris(float u) {
        int n = mLeaving.tiles();
        for (int i = 0; i < n; i++) {
            float start = i * 0.035f;
            float k = inCubic(sub(u, start, 0.36f + start));
            tile(mLeaving, mLeaving.cells.get(i), 0, (mForward ? 38 : -42) * k * mLeaving.unit,
                    Float.NaN, Float.NaN, Float.NaN, Float.NaN,
                    mForward ? 1 + 0.05f * k : 1 - 0.22f * k,
                    1 - inCubic(sub(u, start + 0.06f, 0.35f + start)));
        }
        n = mPage.tiles();
        float middle = (n - 1) / 2f;
        for (int i = 0; i < n; i++) {
            float distance = Math.abs(i - middle);
            float start = 0.3f + distance * 0.055f;
            float raw = sub(u, start, Math.min(1, 0.86f + distance * 0.05f));
            float k = outBack(raw, 1.06f);
            tile(mPage, mPage.cells.get(i), 0, (mForward ? -42 : 38) * (1 - k) * mPage.unit,
                    Float.NaN, Float.NaN, Float.NaN, Float.NaN,
                    mix(mForward ? 0.76f : 1.05f, 1, Math.min(1, raw * 1.2f)),
                    outCubic(sub(u, start, start + 0.22f)));
        }
        float out = inCubic(sub(u, 0.04f, 0.4f));
        float in = outBack(sub(u, 0.42f, 0.9f), 1.1f);
        hub(u, 1 + (mForward ? 0.06f : -0.07f) * (float) Math.sin(Math.PI * inOutCubic(u)),
                0, 0, mForward ? 1 + 0.24f * out : 1 - 0.24f * out, 1 - out,
                0, 0, mix(mForward ? 0.74f : 1.24f, 1, in), outCubic(sub(u, 0.42f, 0.7f)));
    }

    /**
     * Poses an action: turned {@code turn} degrees round its centre, {@code reach} further out,
     * its angles and depth replaced where not NaN, scaled round its icon and label and faded.
     */
    private void tile(Page page, Cell cell, float turn, float reach, float a0, float a1,
            float ri, float ro, float scale, float alpha) {
        PowerMenuOrbit.Shape s = cell.shape;
        PowerMenuOrbit.Shape base = cell.base;
        s.set(base);
        s.a0 = (Float.isNaN(a0) ? base.a0 : a0) + turn;
        s.a1 = (Float.isNaN(a1) ? base.a1 : a1) + turn;
        s.ri = Math.max(MIN_INNER * page.unit, (Float.isNaN(ri) ? base.ri : ri) + reach);
        s.ro = Math.max(s.ri + MIN_DEPTH * page.unit, (Float.isNaN(ro) ? base.ro : ro) + reach);
        double mid = Math.toRadians((s.a0 + s.a1) / 2 + cell.turn);
        float radius = (s.ri + s.ro) / 2 + cell.lift;
        float x = s.px + radius * (float) Math.cos(mid);
        float y = s.py + radius * (float) Math.sin(mid);
        float dx = x - cell.ax;
        float dy = y - cell.ay;
        // Faded part by part: a view fading as a whole is drawn in a layer of its own bounds,
        // which the face leaves as it moves.
        alpha = Math.max(0, Math.min(1, alpha));
        content(cell, mMirror ? -dx : dx, dy, scale, alpha);
        cell.face.setFaceScale(scale, anchorX(cell) + (mMirror ? -dx : dx),
                anchorY(cell) + dy);
        cell.face.setAlpha(Math.round(255 * alpha));
    }

    /**
     * Poses the hubs: the face of the one leaving changes into the other's, scaled by
     * {@code scale}; its icon and label move by (x, y) dp, scale and fade, then the other's.
     */
    private void hub(float u, float scale, float outX, float outY, float outScale,
            float outAlpha, float inX, float inY, float inScale, float inAlpha) {
        Cell leaving = mLeaving.hub();
        Cell coming = mPage.hub();
        float t = inOutCubic(u);
        leaving.shape.lerp(leaving.base, coming.base, t);
        float ax = mix(leaving.ax, coming.ax, t) - leaving.ax;
        float ay = mix(leaving.ay, coming.ay, t) - leaving.ay;
        leaving.face.setFaceScale(scale, anchorX(leaving) + (mMirror ? -ax : ax),
                anchorY(leaving) + ay);
        leaving.face.invalidateSelf();
        content(leaving, (mMirror ? -outX : outX) * mLeaving.unit, outY * mLeaving.unit,
                outScale, outAlpha);
        content(coming, (mMirror ? -inX : inX) * mPage.unit, inY * mPage.unit, inScale,
                inAlpha);
    }

    /** Moves, scales round its anchor and fades an action's icon and label. */
    private void content(Cell cell, float dx, float dy, float scale, float alpha) {
        if (!(cell.view instanceof ViewGroup group)) return;
        float x = anchorX(cell);
        float y = anchorY(cell);
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            child.setTranslationX(dx);
            child.setTranslationY(dy);
            child.setPivotX(x - child.getLeft());
            child.setPivotY(y - child.getTop());
            child.setScaleX(scale);
            child.setScaleY(scale);
            child.setAlpha(Math.max(0, Math.min(1, alpha)));
        }
    }

    /** Where an action's icon and label centre at rest, in its view. */
    private float anchorX(Cell cell) {
        return mMirror ? cell.r - cell.ax : cell.ax - cell.l;
    }

    private float anchorY(Cell cell) {
        return cell.ay - cell.t;
    }

    private static float sub(float u, float from, float to) {
        return Math.max(0, Math.min(1, (u - from) / (to - from)));
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float inCubic(float t) {
        return t * t * t;
    }

    private static float outCubic(float t) {
        float f = 1 - t;
        return 1 - f * f * f;
    }

    private static float inOutCubic(float t) {
        if (t < 0.5f) return 4 * t * t * t;
        float f = -2 * t + 2;
        return 1 - f * f * f / 2;
    }

    /** Eases out past the end by {@code overshoot} and back. */
    private static float outBack(float t, float overshoot) {
        float f = t - 1;
        return 1 + (overshoot + 1) * f * f * f + overshoot * f * f;
    }
}
