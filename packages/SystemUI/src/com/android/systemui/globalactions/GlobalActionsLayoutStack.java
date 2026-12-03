/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.globalactions;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.PointF;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.animation.Interpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.android.systemui.HardwareBgDrawable;
import com.android.systemui.res.R;

import org.lineageos.internal.util.PowerMenuLayout;
import org.lineageos.internal.util.PowerMenuPanel;

import java.util.ArrayList;
import java.util.List;

/** The power menu's arrangements of the global actions, independent of the style overlay. */
public class GlobalActionsLayoutStack extends GlobalActionsLayout {
    private static final float SQRT3 = (float) Math.sqrt(3);

    private int mLayout;
    private View mPanel;
    // Honeycomb: the menu on screen, and during a sweep the one leaving.
    private FrameLayout mStage;
    private boolean mStageRestart;
    private OrbitalMenu mOrbit;
    private PanelMenu mMenu;
    private int mPanelAlpha = 255;

    public GlobalActionsLayoutStack(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOnClickListener(v -> { });
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        mLayout = Integer.parseInt((String) getTag());
        mPanel = findViewById(R.id.alpha_power_panel);
        // PanelMenu draws its own parted capsule shells; Honeycomb and Orbital float on the dim.
        if (mPanel != null) mPanel.setBackground(null);
        // Only an Orbital menu's actions take touches; between them, a tap closes the menu.
        if (PowerMenuLayout.isOrbital(mLayout)) setClickable(false);
    }

    /** Honeycomb's hexagons and the Orbital menus sit on the dim, with no panel behind them. */
    private boolean floating() {
        return mLayout == PowerMenuLayout.HONEYCOMB || PowerMenuLayout.isOrbital(mLayout);
    }

    /** The Vertical panel and the Orbital menus stand on the end edge and slide in from it. */
    private boolean onEdge() {
        return mLayout == PowerMenuLayout.VERTICAL || PowerMenuLayout.isOrbital(mLayout);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        View parent = (View) getParent();
        parent.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets safe = insets.getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        parent.requestApplyInsets();
    }

    @Override
    protected HardwareBgDrawable getBackgroundDrawable(int color) {
        return null;
    }

    @Override
    protected void updateBackground(int color) {
        if (mPanel == null || floating()) return;
        // Swap the complete face: tinting a layered drawable also recolors its edges and satin.
        mPanelAlpha = Color.alpha(color);
        if (mMenu != null) {
            mMenu.setPanelSurface(mPanelAlpha < 255
                    ? R.drawable.global_actions_stack_panel
                    : R.drawable.global_actions_stack_panel_opaque, mPanelAlpha);
        }
    }

    @Override
    protected boolean shouldReverseListItems() {
        return false;
    }

    @Override
    public float getAnimationOffsetX() {
        return onEdge() ? px(getContext(), R.dimen.alpha_power_menu_slide) : 0;
    }

    @Override
    public float getAnimationOffsetY() {
        return onEdge() ? 0 : px(getContext(), R.dimen.alpha_power_menu_slide);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // The panels and the honeycomb are as wide as their actions need, up to the cap; an
        // Orbital menu sizes itself to the screen.
        int width = MeasureSpec.getSize(widthMeasureSpec);
        if (!PowerMenuLayout.isOrbital(mLayout)) {
            width = Math.min(width, px(getContext(), floating()
                    ? R.dimen.alpha_power_menu_stack_max_width
                    : R.dimen.alpha_power_menu_max_width));
        }
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST),
                heightMeasureSpec);
    }

    @Override
    public void onUpdateList() {
        LinearLayout list = (LinearLayout) getListView();
        GlobalActionsDialogLite.MyAdapter adapter = (GlobalActionsDialogLite.MyAdapter) mAdapter;
        if (mLayout == PowerMenuLayout.HONEYCOMB) {
            updateHoneycomb(list, adapter);
            return;
        }
        if (PowerMenuLayout.isOrbital(mLayout)) {
            // One frame serves the three.
            mLayout = adapter.getLayoutStyle();
            updateOrbital(list, adapter);
            return;
        }
        updatePanel(list, adapter);
    }

    /** The Vertical or Horizontal panel: the menu, with Restart's options under Restart. */
    private void updatePanel(LinearLayout list, GlobalActionsDialogLite.MyAdapter adapter) {
        if (mMenu == null || mMenu.getParent() != list) {
            list.removeAllViews();
            list.setClipChildren(false);
            list.setClipToPadding(false);
            if (mPanel instanceof ViewGroup vg) {
                vg.setClipChildren(false);
                vg.setClipToPadding(false);
            }
            mMenu = new PanelMenu(getContext(), mLayout == PowerMenuLayout.VERTICAL,
                    adapter.showsLabels());
            mMenu.setPanelSurface(mPanelAlpha < 255
                    ? R.drawable.global_actions_stack_panel
                    : R.drawable.global_actions_stack_panel_opaque, mPanelAlpha);
            list.addView(mMenu, new LinearLayout.LayoutParams(
                    LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        }
        List<View> actions = new ArrayList<>();
        for (int i = 0; i < adapter.count(false); i++) {
            actions.add(adapter.getView(false, i, null, mMenu));
        }
        int restart = adapter.restartIndex();
        List<View> options = new ArrayList<>();
        for (int i = 0; restart >= 0 && i < adapter.count(true); i++) {
            options.add(adapter.getView(true, i, null, mMenu));
        }
        mMenu.show(actions, restart, options, adapter.isShowingRestartOptions());
    }

    /**
     * An Orbital menu: Power off in the hub and the other actions round it, the first at the
     * top; in Restart's options, Back in the hub.
     */
    private void updateOrbital(LinearLayout list, GlobalActionsDialogLite.MyAdapter adapter) {
        Context context = getContext();
        boolean restart = adapter.isShowingRestartOptions();
        View hub = restart ? orbitalBack(context, adapter, mLayout) : null;
        List<View> tiles = new ArrayList<>();
        for (int i = 0; i < adapter.getCount(); i++) {
            View action = adapter.getView(i, null, list);
            if (hub == null && Boolean.TRUE.equals(action.getTag(R.id.alpha_power_hub))) {
                hub = action;
            } else {
                tiles.add(action);
            }
        }
        if (hub == null && !tiles.isEmpty()) hub = tiles.remove(0);
        if (hub == null) {
            list.removeAllViews();
            mOrbit = null;
            return;
        }
        if (mOrbit == null || mOrbit.getParent() != list) {
            list.removeAllViews();
            mOrbit = new OrbitalMenu(context, adapter.showsLabels());
            list.addView(mOrbit, new LinearLayout.LayoutParams(
                    LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        }
        // Focus moves from the hub down the arc.
        View last = hub;
        for (View tile : tiles) {
            last.setNextFocusForwardId(tile.getId());
            last = tile;
        }
        mOrbit.show(mLayout, restart, hub, tiles);
    }

    private void updateHoneycomb(LinearLayout list, GlobalActionsDialogLite.MyAdapter adapter) {
        Context context = getContext();
        Cluster cluster = new Cluster(context);
        List<View> actions = new ArrayList<>();
        for (int i = 0; i < adapter.getCount(); i++) {
            actions.add(adapter.getView(i, null, cluster));
        }
        float gap = px(context, R.dimen.alpha_power_menu_gap);
        // Never past the screen's width; there a label wraps sooner instead.
        float room = Math.min(getResources().getConfiguration().screenWidthDp
                * getResources().getDisplayMetrics().density
                - 2 * px(context, R.dimen.alpha_power_menu_margin),
                px(context, R.dimen.alpha_power_menu_stack_max_width))
                - 2 * px(context, R.dimen.alpha_power_menu_padding);
        float limit = PowerMenuLayout.honeycombMaxRadius(room, gap);
        float radius = adapter.showsLabels() ? fitLabels(actions, limit) : Math.min(limit,
                getResources().getDimension(R.dimen.alpha_power_menu_hex_compact_radius));
        int cellWidth = Math.round(2 * radius);
        int cellHeight = Math.round(SQRT3 * radius);
        float corner = getResources().getDimension(com.android.internal.R.dimen.alpha_shape_action);
        float[] cells = PowerMenuLayout.honeycomb(actions.size(), radius, gap, corner);
        View last = null;
        for (int i = 0; i < actions.size(); i++) {
            View action = actions.get(i);
            cluster.add(action, cells[2 * i], cells[2 * i + 1], cellWidth, cellHeight, true);
            if (last != null) last.setNextFocusForwardId(action.getId());
            last = action;
        }
        boolean restart = adapter.isShowingRestartOptions();
        if (restart) {
            float backRadius = getResources().getDimension(
                    R.dimen.alpha_power_menu_hex_back_radius);
            View back = backButton(context, adapter);
            // Square, so the small hexagon still takes a whole fingertip.
            int size = Math.round(2 * backRadius);
            cluster.add(back, 0, PowerMenuLayout.honeycombBack(cells, radius, gap, corner,
                    backRadius), size, size, false);
            if (last != null) last.setNextFocusForwardId(back.getId());
        }
        show(list, cluster, restart);
    }

    /**
     * Puts Honeycomb's menu on screen. Opening Restart's options sweeps the menu out and the
     * options in along the diagonal from the top start to the bottom end; closing them sweeps
     * back the other way.
     */
    private void show(LinearLayout list, Cluster cluster, boolean restart) {
        boolean sweep = mStage != null && mStageRestart != restart && isLaidOut();
        mStageRestart = restart;
        if (!sweep) {
            list.removeAllViews();
            mStage = new FrameLayout(getContext());
            list.addView(mStage, new LinearLayout.LayoutParams(
                    LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
            mStage.addView(cluster, centred());
            return;
        }
        boolean focused = mStage.hasFocus();
        List<Cluster> leaving = new ArrayList<>();
        for (int i = 0; i < mStage.getChildCount(); i++) {
            leaving.add((Cluster) mStage.getChildAt(i));
        }
        mStage.addView(cluster, centred());
        // One diagonal across both menus, so the new one follows the old one in.
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        for (int i = 0; i <= leaving.size(); i++) {
            Cluster each = i < leaving.size() ? leaving.get(i) : cluster;
            for (int j = 0; j < each.getChildCount(); j++) {
                min = Math.min(min, each.key(j));
                max = Math.max(max, each.key(j));
            }
        }
        float travel = getResources().getDimension(R.dimen.alpha_power_menu_hex_sweep);
        FrameLayout stage = mStage;
        for (Cluster old : leaving) {
            old.sweep(false, restart, min, max, travel, () -> stage.removeView(old));
        }
        cluster.sweep(true, restart, min, max, travel, null);
        if (focused) cluster.getChildAt(0).requestFocus();
    }

    private static FrameLayout.LayoutParams centred() {
        return new FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
    }

    /** Closes Restart's options, as the back gesture does. */
    private static View backButton(Context context, GlobalActionsDialogLite.MyAdapter adapter) {
        ImageView back = new ImageView(context);
        back.setId(View.generateViewId());
        ActionFaceDrawable face = actionFace(context, false);
        back.setBackground(ripple(context, face));
        back.setImageResource(R.drawable.ic_alpha_power_back);
        back.setImageTintList(ColorStateList.valueOf(face.getInk()));
        back.setScaleType(ImageView.ScaleType.CENTER);
        back.setContentDescription(context.getString(R.string.accessibility_back));
        back.setOnClickListener(v -> adapter.closeRestartOptions());
        return back;
    }

    /**
     * The hexagons' radius for their labels, up to {@code limit}, with the labels sized to it. A
     * hexagon narrows away from its middle, so a label gets the width at the content's lower
     * edge. Labels take one line where the base size holds them; otherwise two, with every
     * hexagon wide enough for the widest word, so the language sets the size.
     */
    private float fitLabels(List<View> actions, float limit) {
        Context context = getContext();
        float labelSize = getResources().getDimension(R.dimen.alpha_power_menu_hex_label_size);
        int spacing = px(context, R.dimen.alpha_power_menu_hex_spacing);
        int icon = px(context, R.dimen.alpha_power_menu_hex_icon_size);
        List<TextView> labels = new ArrayList<>();
        float widest = 0;
        float widestWord = 0;
        int line = 0;
        for (View action : actions) {
            TextView label = action.findViewById(com.android.internal.R.id.message);
            if (label == null) continue;
            label.setTextSize(TypedValue.COMPLEX_UNIT_PX, labelSize);
            String text = label.getText().toString();
            int padding = label.getTotalPaddingLeft() + label.getTotalPaddingRight();
            widest = Math.max(widest, padding + label.getPaint().measureText(text));
            for (String word : text.split("\\s+")) {
                widestWord = Math.max(widestWord, padding + label.getPaint().measureText(word));
            }
            line = Math.max(line, label.getLineHeight());
            labels.add(label);
        }
        float base = px(context, R.dimen.alpha_power_menu_hex_radius);
        int lines = 1;
        float radius = hexRadius(widest, icon + spacing + line, spacing);
        if (radius > Math.min(base, limit)) {
            lines = 2;
            radius = hexRadius(widestWord, icon + spacing + 2 * line, spacing);
        }
        radius = Math.min(Math.max(base, radius), limit);
        float content = icon + spacing + lines * line;
        int labelWidth = (int) Math.ceil(2 * (radius - content / 2 / SQRT3) - 2 * spacing);
        for (TextView label : labels) {
            label.setMaxLines(lines);
            label.setLayoutParams(new LinearLayout.LayoutParams(labelWidth,
                    LayoutParams.WRAP_CONTENT));
        }
        return radius;
    }

    /** The radius at which {@code width} of label fits below the middle of the content. */
    private static float hexRadius(float width, float content, float spacing) {
        return width / 2 + spacing + content / 2 / SQRT3;
    }

    /**
     * Honeycomb's hexagons, each centred where the geometry puts it, the whole centred on its
     * bounds. A touch goes to the hexagon it lands in.
     */
    private static final class Cluster extends ViewGroup {
        private static final long SPREAD_MS = 220;
        private static final long BEHIND_MS = 150;
        private static final long MOVE_MS = 240;
        private static final long FADE_MS = 200;
        private static final float HIDDEN_SCALE = 0.6f;
        private static final Interpolator MOVE = new PathInterpolator(0.2f, 0f, 0f, 1f);
        private static final Interpolator FADE = new LinearInterpolator();

        private static final class Cell {
            final RectF frame;
            final boolean hexagon;

            Cell(RectF frame, boolean hexagon) {
                this.frame = frame;
                this.hexagon = hexagon;
            }
        }

        private final List<Cell> mCells = new ArrayList<>();
        private final RectF mBounds = new RectF();
        private AnimatorSet mSweep;
        private boolean mLeaving;

        Cluster(Context context) {
            super(context);
        }

        private boolean rtl() {
            return getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        }

        /**
         * Adds {@code child}, {@code width} by {@code height}, centred at x and y from the
         * geometry's origin; a {@code hexagon} takes only the touches inside its outline.
         */
        void add(View child, float x, float y, int width, int height, boolean hexagon) {
            RectF frame = new RectF(x - width / 2f, y - height / 2f, x + width / 2f,
                    y + height / 2f);
            if (mCells.isEmpty()) mBounds.set(frame);
            else mBounds.union(frame);
            mCells.add(new Cell(frame, hexagon));
            addView(child);
        }

        /** Where a child lies on the sweep's diagonal: right and down from the middle. */
        float key(int index) {
            RectF frame = mCells.get(index).frame;
            float x = frame.centerX() - mBounds.centerX();
            return (rtl() ? -x : x) + frame.centerY() - mBounds.centerY();
        }

        /**
         * Sweeps the cells in or out along the diagonal, each when the line from {@code min} to
         * {@code max} reaches it: forward from the top start, else from the bottom end. Leaving
         * cells travel on and shrink as they fade; arriving ones grow in from behind the line.
         */
        void sweep(boolean in, boolean forward, float min, float max, float travel,
                Runnable done) {
            if (mSweep != null) mSweep.cancel();
            mLeaving = !in;
            if (!in) {
                setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
            }
            float along = forward ? travel : -travel;
            float offset = in ? 0 : along;
            float alongX = rtl() ? -offset : offset;
            float scale = in ? 1 : HIDDEN_SCALE;
            List<Animator> parts = new ArrayList<>();
            for (int i = 0; i < getChildCount(); i++) {
                View cell = getChildAt(i);
                if (in) {
                    cell.setAlpha(0);
                    cell.setTranslationX(rtl() ? along : -along);
                    cell.setTranslationY(-along);
                    cell.setScaleX(HIDDEN_SCALE);
                    cell.setScaleY(HIDDEN_SCALE);
                }
                float t = max > min ? (key(i) - min) / (max - min) : 0;
                long delay = (in ? BEHIND_MS : 0) + Math.round((forward ? t : 1 - t) * SPREAD_MS);
                ObjectAnimator move = ObjectAnimator.ofPropertyValuesHolder(cell,
                        PropertyValuesHolder.ofFloat(TRANSLATION_X, alongX),
                        PropertyValuesHolder.ofFloat(TRANSLATION_Y, offset),
                        PropertyValuesHolder.ofFloat(SCALE_X, scale),
                        PropertyValuesHolder.ofFloat(SCALE_Y, scale));
                move.setDuration(MOVE_MS);
                move.setInterpolator(MOVE);
                move.setStartDelay(delay);
                ObjectAnimator fade = ObjectAnimator.ofFloat(cell, ALPHA, in ? 1 : 0);
                fade.setDuration(FADE_MS);
                fade.setInterpolator(FADE);
                fade.setStartDelay(delay);
                parts.add(move);
                parts.add(fade);
            }
            mSweep = new AnimatorSet();
            mSweep.playTogether(parts);
            mSweep.addListener(new AnimatorListenerAdapter() {
                private boolean mCanceled;

                @Override
                public void onAnimationCancel(Animator animation) {
                    mCanceled = true;
                }

                @Override
                public void onAnimationEnd(Animator animation) {
                    if (!mCanceled && done != null) done.run();
                }
            });
            mSweep.start();
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            return !mLeaving && super.dispatchTouchEvent(event);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            for (int i = 0; i < getChildCount(); i++) {
                RectF frame = mCells.get(i).frame;
                getChildAt(i).measure(
                        MeasureSpec.makeMeasureSpec(Math.round(frame.width()), MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(Math.round(frame.height()),
                                MeasureSpec.EXACTLY));
            }
            setMeasuredDimension(Math.round(mBounds.width()), Math.round(mBounds.height()));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            float sign = rtl() ? -1 : 1;
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                RectF frame = mCells.get(i).frame;
                int left = Math.round((r - l) / 2f
                        + sign * (frame.centerX() - mBounds.centerX())
                        - child.getMeasuredWidth() / 2f);
                int top = Math.round((b - t) / 2f + frame.centerY() - mBounds.centerY()
                        - child.getMeasuredHeight() / 2f);
                child.layout(left, top, left + child.getMeasuredWidth(),
                        top + child.getMeasuredHeight());
            }
        }

        @Override
        protected boolean isTransformedTouchPointInView(float x, float y, View child,
                PointF outLocalPoint) {
            if (!super.isTransformedTouchPointInView(x, y, child, outLocalPoint)) return false;
            if (!mCells.get(indexOfChild(child)).hexagon) return true;
            // The cells' bounds overlap where the hexagons fit together.
            float dx = Math.abs(x + getScrollX() - (child.getLeft() + child.getRight()) / 2f);
            float dy = Math.abs(y + getScrollY() - (child.getTop() + child.getBottom()) / 2f);
            float radius = child.getWidth() / 2f;
            return dy <= radius * SQRT3 / 2 && SQRT3 * dx + dy <= SQRT3 * radius;
        }
    }

    /** Closes Restart's options from an Orbital menu's hub. */
    private static View orbitalBack(Context context, GlobalActionsDialogLite.MyAdapter adapter,
            int layout) {
        View back = android.view.LayoutInflater.from(context).inflate(
                R.layout.global_actions_grid_item_lite, null, false);
        back.setId(View.generateViewId());
        ImageView icon = back.findViewById(com.android.internal.R.id.icon);
        TextView label = back.findViewById(com.android.internal.R.id.message);
        icon.setImageResource(R.drawable.ic_alpha_power_back);
        label.setText(R.string.accessibility_back);
        bindAction(back, layout, adapter.showsLabels(), false, false, false);
        back.setOnClickListener(v -> adapter.closeRestartOptions());
        return back;
    }

    /**
     * Preserve each action's content and listeners while changing only its arrangement, with its
     * {@code labels} or its icon alone. Power off is the {@code hub} an Orbital menu centres on; a
     * {@code sub} item is one of Restart's options, which a panel shows as Restart's sub-items.
     */
    public static void bindAction(View view, int layout, boolean labels, boolean sub,
            boolean hub, boolean emergency) {
        if (!(view instanceof LinearLayout item)) return;
        ImageView icon = view.findViewById(com.android.internal.R.id.icon);
        TextView label = view.findViewById(com.android.internal.R.id.message);
        if (icon == null || label == null) return;
        view.setTag(R.id.alpha_power_hub, hub);
        label.setSingleLine(false);
        label.setMaxLines(3);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        label.setSelected(false);
        if (layout == PowerMenuLayout.HONEYCOMB || PowerMenuLayout.isOrbital(layout)) {
            bindShaped(item, icon, label, emergency, layout == PowerMenuLayout.HONEYCOMB,
                    labels);
        } else {
            bindPanel(item, icon, label, emergency, layout == PowerMenuLayout.VERTICAL, labels,
                    sub);
        }
        label.setVisibility(labels ? VISIBLE : GONE);
        if (!labels) {
            // An icon alone, centred and grown to the compact size, named by its hidden label.
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            ((LinearLayout.LayoutParams) icon.getLayoutParams()).bottomMargin = 0;
            item.setContentDescription(label.getText());
        }
    }

    /**
     * A panel's action: the style's button holding the icon, centred in a square without its
     * {@code labels}, and the label after the icon in a {@code vertical} panel's row and under it
     * in a horizontal one's cell. A {@code sub} option sits directly on the thinner inner bar
     * without its own button box, taking a smaller icon and a masked ripple on press.
     */
    private static void bindPanel(LinearLayout item, ImageView icon, TextView label,
            boolean emergency, boolean vertical, boolean labels, boolean sub) {
        Context context = item.getContext();
        Resources res = context.getResources();
        float density = res.getDisplayMetrics().density;
        item.setMinimumHeight(0);
        item.setBackgroundTintList(null);
        int fg;
        if (sub) {
            item.setTag(R.id.alpha_power_face, null);
            android.graphics.drawable.GradientDrawable mask =
                    new android.graphics.drawable.GradientDrawable();
            mask.setColor(Color.WHITE);
            mask.setCornerRadius(res.getDimension(com.android.internal.R.dimen.alpha_shape_control));
            int rPad = Math.round(3f * density);
            item.setBackground(new InsetDrawable(
                    new RippleDrawable(highlight(context), null, mask), rPad, rPad, rPad, rPad));
            fg = context.getColor(com.android.internal.R.color.alpha_role_text);
        } else {
            // At most a pill one action high, so a taller labelled cell stays concentric with
            // its panel and its label clear of the curve.
            ActionFaceDrawable face = new ActionFaceDrawable(context, emergency, Math.min(
                    res.getDimension(com.android.internal.R.dimen.alpha_shape_action),
                    PowerMenuPanel.CELL / 2f * density), true);
            item.setTag(R.id.alpha_power_face, face);
            item.setBackground(ripple(context, face));
            fg = face.getInk();
        }
        item.setClipChildren(true);
        icon.setBackground(null);
        icon.setPadding(0, 0, 0, 0);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        icon.setImageTintList(ColorStateList.valueOf(fg));
        label.setTextColor(fg);
        label.setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(
                sub ? R.dimen.alpha_power_menu_sub_label_size
                        : R.dimen.alpha_power_menu_label_size));
        int size = px(context, sub
                ? labels ? R.dimen.alpha_power_menu_sub_icon_size
                        : R.dimen.alpha_power_menu_sub_compact_icon_size
                : labels ? R.dimen.alpha_power_menu_icon_size
                        : R.dimen.alpha_power_menu_compact_icon_size);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(size, size);
        if (vertical) {
            if (labels) {
                // An option starts at the inner bar's side, an action inside the capsule's
                // padding: the option's icon centres under the actions' and its label starts
                // with theirs.
                float shift = sub ? PowerMenuPanel.PADDING - PowerMenuPanel.CORE_INSET : 0f;
                int start = Math.round((PowerMenuPanel.CELL / 2f + shift) * density - size / 2f);
                int labelStart = Math.round((PowerMenuPanel.CELL + shift) * density);
                item.setOrientation(HORIZONTAL);
                item.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                item.setPaddingRelative(start, 0, 0, 0);
                ip.setMarginEnd(labelStart - start - size);
            } else {
                item.setOrientation(HORIZONTAL);
                item.setGravity(Gravity.CENTER);
                item.setPaddingRelative(0, 0, 0, 0);
            }
            label.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        } else {
            if (labels) {
                int topPad = Math.round((sub ? 7f * density
                        : (PowerMenuPanel.CELL * density - size) / 2f));
                item.setOrientation(VERTICAL);
                item.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
                item.setPaddingRelative(0, topPad, 0, 0);
                ip.bottomMargin = Math.round((sub ? 3f : PowerMenuPanel.GAP) * density);
            } else {
                item.setOrientation(VERTICAL);
                item.setGravity(Gravity.CENTER);
                item.setPaddingRelative(0, 0, 0, 0);
            }
            label.setGravity(Gravity.CENTER);
        }
        icon.setLayoutParams(ip);
    }

    /**
     * Honeycomb's and the Orbital menus' cell: the icon over its label, or alone without
     * {@code labels}, on a face in the cell's shape, a {@code hexagon} or the sector the Orbital
     * menu gives it.
     */
    private static void bindShaped(LinearLayout item, ImageView icon, TextView label,
            boolean emergency, boolean hexagon, boolean labels) {
        Context context = item.getContext();
        item.setOrientation(VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setMinimumHeight(0);
        item.setPaddingRelative(0, 0, 0, 0);
        item.setBackgroundTintList(null);
        ActionFaceDrawable face = actionFace(context, emergency);
        item.setTag(R.id.alpha_power_face, face);
        item.setBackground(hexagon ? ripple(context, face) : new LayerDrawable(new Drawable[] {
                face, new RippleDrawable(highlight(context), null, face.mask())}));
        // An Orbital action's icon and label travel past its cell as the menus trade places.
        item.setClipChildren(hexagon);
        item.setClipToPadding(hexagon);
        icon.setBackground(null);
        icon.setPadding(0, 0, 0, 0);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        icon.setImageTintList(ColorStateList.valueOf(face.getInk()));
        label.setTextColor(face.getInk());
        int size = px(context, !labels ? R.dimen.alpha_power_menu_compact_icon_size
                : hexagon ? R.dimen.alpha_power_menu_hex_icon_size
                : R.dimen.alpha_power_menu_orbit_icon_size);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(size, size);
        ip.bottomMargin = px(context, hexagon ? R.dimen.alpha_power_menu_hex_spacing
                : R.dimen.alpha_power_menu_orbit_spacing);
        icon.setLayoutParams(ip);
        label.setGravity(Gravity.CENTER);
    }

    /** An action's face, or Emergency's, at the stacked actions' corner. */
    private static ActionFaceDrawable actionFace(Context context, boolean emergency) {
        return new ActionFaceDrawable(context, emergency, context.getResources().getDimension(
                com.android.internal.R.dimen.alpha_shape_action));
    }

    /** {@code face} with a ripple in its shape. */
    private static Drawable ripple(Context context, Drawable face) {
        return new RippleDrawable(highlight(context), face, null);
    }

    private static ColorStateList highlight(Context context) {
        TypedValue highlight = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.colorControlHighlight, highlight, true);
        return ColorStateList.valueOf(highlight.data);
    }

    private static int px(Context context, int dimen) {
        return context.getResources().getDimensionPixelSize(dimen);
    }
}
