/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.globalactions;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.android.systemui.HardwareBgDrawable;
import com.android.systemui.res.R;

import org.lineageos.internal.util.PowerMenuLayout;

import java.util.ArrayList;
import java.util.List;

/** Three arrangements of the existing global actions, independent of the style overlay. */
public class GlobalActionsLayoutStack extends GlobalActionsLayout {
    private int mLayout;
    private View mPanel;

    public GlobalActionsLayoutStack(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOnClickListener(v -> { });
    }

    private static PowerMenuLayout.Metrics metrics(Resources res) {
        return new PowerMenuLayout.Metrics(dp(res, R.dimen.alpha_power_menu_margin),
                dp(res, R.dimen.alpha_power_menu_padding),
                dp(res, R.dimen.alpha_power_menu_max_width),
                dp(res, R.dimen.alpha_power_menu_gap),
                dp(res, R.dimen.alpha_power_menu_utility_width));
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        mLayout = Integer.parseInt((String) getTag());
        mPanel = findViewById(R.id.alpha_power_panel);
        if (mLayout == PowerMenuLayout.VERTICAL) mPanel.setBackground(null);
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
        if (mPanel == null || mLayout == PowerMenuLayout.VERTICAL) return;
        // Swap the complete face: tinting a layered drawable also recolors its edges and satin.
        mPanel.setBackgroundResource(Color.alpha(color) < 255
                ? R.drawable.global_actions_stack_panel
                : R.drawable.global_actions_stack_panel_opaque);
    }

    @Override
    protected boolean shouldReverseListItems() {
        return false;
    }

    @Override
    public float getAnimationOffsetX() {
        return mLayout == PowerMenuLayout.VERTICAL
                ? px(getContext(), R.dimen.alpha_power_menu_slide) : 0;
    }

    @Override
    public float getAnimationOffsetY() {
        return mLayout == PowerMenuLayout.VERTICAL
                ? 0 : px(getContext(), R.dimen.alpha_power_menu_slide);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // The stack and the rail are as wide as their actions need, up to the cap; Split's
        // columns share the panel.
        int width = Math.min(MeasureSpec.getSize(widthMeasureSpec), px(getContext(),
                mLayout == PowerMenuLayout.VERTICAL ? R.dimen.alpha_power_menu_stack_max_width
                        : R.dimen.alpha_power_menu_max_width));
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, mLayout == PowerMenuLayout.SPLIT
                ? MeasureSpec.EXACTLY : MeasureSpec.AT_MOST), heightMeasureSpec);
    }

    @Override
    public void onUpdateList() {
        LinearLayout list = (LinearLayout) getListView();
        list.removeAllViews();
        GlobalActionsDialogLite.MyAdapter adapter = (GlobalActionsDialogLite.MyAdapter) mAdapter;
        if (mLayout == PowerMenuLayout.HORIZONTAL) {
            updateHorizontalList(list, adapter);
            return;
        }
        Context context = getContext();
        int gap = px(context, R.dimen.alpha_power_menu_gap);
        boolean submenu = adapter.isShowingRestartOptions();
        LinearLayout primary = row();
        LinearLayout utility = row();
        if (mLayout == PowerMenuLayout.SPLIT && !submenu) list.addView(primary);
        if (mLayout != PowerMenuLayout.VERTICAL && !submenu) list.addView(utility);
        Configuration config = getResources().getConfiguration();
        int utilityColumns = PowerMenuLayout.utilityColumns(config.screenWidthDp,
                config.fontScale, metrics(getResources()));
        View last = null;
        for (int i = 0; i < adapter.getCount(); i++) {
            View action = adapter.getView(i, null, list);
            boolean tile = Boolean.TRUE.equals(action.getTag(R.id.alpha_power_primary));
            if (mLayout == PowerMenuLayout.VERTICAL || submenu) {
                if (submenu) {
                    bindAction(action, PowerMenuLayout.VERTICAL, false, false,
                            mLayout != PowerMenuLayout.VERTICAL);
                }
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                params.topMargin = list.getChildCount() == 0 ? 0 : gap;
                list.addView(action, params);
            } else {
                if (mLayout == PowerMenuLayout.SPLIT && !tile
                        && utility.getChildCount() >= utilityColumns) {
                    utility = row();
                    ((LinearLayout.LayoutParams) utility.getLayoutParams()).topMargin =
                            px(context, R.dimen.alpha_power_menu_row_gap);
                    list.addView(utility);
                }
                LinearLayout target = mLayout == PowerMenuLayout.SPLIT && tile ? primary : utility;
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        0, LayoutParams.WRAP_CONTENT, 1f);
                params.setMarginStart(target.getChildCount() == 0 ? 0 : gap);
                target.addView(action, params);
            }
            if (last != null) last.setNextFocusForwardId(action.getId());
            last = action;
        }
        primary.setVisibility(primary.getChildCount() == 0 ? GONE : VISIBLE);
        utility.setVisibility(utility.getChildCount() == 0 ? GONE : VISIBLE);
        if (primary.getChildCount() > 0 && list.getChildCount() > 1) {
            ((LinearLayout.LayoutParams) list.getChildAt(1).getLayoutParams()).topMargin =
                    px(context, R.dimen.alpha_power_menu_section_gap);
        }
    }

    private void updateHorizontalList(LinearLayout list,
            GlobalActionsDialogLite.MyAdapter adapter) {
        HorizontalScrollView scroll = new HorizontalScrollView(getContext());
        scroll.setFillViewport(true);
        scroll.setHorizontalScrollBarEnabled(true);
        scroll.setScrollbarFadingEnabled(false);
        scroll.setScrollBarStyle(SCROLLBARS_INSIDE_INSET);
        scroll.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout rail = row();
        scroll.addView(rail, new HorizontalScrollView.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        list.addView(scroll, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        Context context = getContext();
        Resources res = getResources();
        Configuration config = res.getConfiguration();
        int gap = px(context, R.dimen.alpha_power_menu_gap);
        List<View> actions = new ArrayList<>();
        int widest = 0;
        int widestWord = 0;
        for (int i = 0; i < adapter.getCount(); i++) {
            View action = adapter.getView(i, null, rail);
            // The label, not its cell: a cell's width ignores children that fill it.
            TextView label = action.findViewById(com.android.internal.R.id.message);
            if (label != null) {
                label.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
                widest = Math.max(widest, label.getMeasuredWidth());
                int padding = label.getTotalPaddingLeft() + label.getTotalPaddingRight();
                for (String word : label.getText().toString().split("\\s+")) {
                    widestWord = Math.max(widestWord, padding
                            + (int) Math.ceil(label.getPaint().measureText(word)));
                }
            }
            actions.add(action);
        }
        // Cells meet edge to edge, each the widest label with a gap on either side, so the
        // language sets the width. Where that overflows the screen the labels wrap between
        // words; no cell is narrower than a word or the minimum, so past the screen the rail
        // scrolls instead.
        int count = Math.max(1, actions.size());
        float inner = metrics(res).inner(config.screenWidthDp) * res.getDisplayMetrics().density;
        float minimum = Math.max(widestWord,
                px(context, R.dimen.alpha_power_menu_cell_width) * Math.max(1f, config.fontScale));
        int width = (int) Math.max(minimum, Math.min(widest + 2 * gap, inner / count));
        View last = null;
        for (View action : actions) {
            rail.addView(action, new LinearLayout.LayoutParams(width, LayoutParams.WRAP_CONTENT));
            if (last != null) last.setNextFocusForwardId(action.getId());
            last = action;
        }
        scroll.setVisibility(rail.getChildCount() == 0 ? GONE : VISIBLE);
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(HORIZONTAL);
        // Top, so a cell grown by a wrapped label doesn't lift its neighbours' icons.
        row.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        return row;
    }

    /**
     * Preserve each action's content and listeners while changing only its arrangement. Off a
     * panel, a pill carries the panel's color under its face, so its label reads over the dim.
     */
    public static void bindAction(View view, int layout, boolean primary, boolean emergency,
            boolean onPanel) {
        if (!(view instanceof LinearLayout item)) return;
        ImageView icon = view.findViewById(com.android.internal.R.id.icon);
        TextView label = view.findViewById(com.android.internal.R.id.message);
        if (icon == null || label == null) return;
        view.setTag(R.id.alpha_power_primary, primary);
        Context context = view.getContext();
        boolean pill = layout == PowerMenuLayout.VERTICAL;
        boolean tile = layout == PowerMenuLayout.SPLIT && primary;
        label.setSingleLine(false);
        label.setMaxLines(3);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        label.setSelected(false);
        item.setMinimumHeight(px(context, pill ? R.dimen.alpha_power_menu_pill_height
                : tile ? R.dimen.alpha_power_menu_tile_height
                : R.dimen.alpha_power_menu_cell_height));
        item.setGravity(Gravity.CENTER);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        if (pill || tile) {
            int horizontal = px(context, R.dimen.alpha_power_menu_face_padding_horizontal);
            int vertical = px(context, R.dimen.alpha_power_menu_face_padding_vertical);
            item.setOrientation(pill ? HORIZONTAL : VERTICAL);
            item.setPaddingRelative(horizontal, vertical, horizontal, vertical);
            item.setBackgroundTintList(null);
            item.setBackground(face(context, emergency
                    ? R.drawable.global_actions_stack_emergency
                    : onPanel ? R.drawable.global_actions_stack_button
                    : R.drawable.global_actions_stack_pill));
            icon.setBackground(null);
            icon.setPadding(0, 0, 0, 0);
            int foreground = context.getColor(emergency
                    ? R.color.global_actions_lite_emergency_icon
                    : R.color.global_actions_lite_button_icon);
            icon.setImageTintList(ColorStateList.valueOf(foreground));
            label.setTextColor(foreground);
            int size = px(context, R.dimen.alpha_power_menu_icon_size);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(size, size);
            if (pill) ip.setMarginEnd(horizontal);
            else ip.bottomMargin = vertical;
            icon.setLayoutParams(ip);
            label.setGravity(pill ? Gravity.START | Gravity.CENTER_VERTICAL : Gravity.CENTER);
            label.setLayoutParams(new LinearLayout.LayoutParams(
                    pill ? 0 : LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, pill ? 1 : 0));
        } else {
            if (emergency) {
                icon.setImageTintList(ColorStateList.valueOf(
                        context.getColor(R.color.global_actions_lite_emergency_icon)));
            }
            int size = px(context, R.dimen.alpha_power_menu_circle_size);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(size, size);
            ip.bottomMargin = px(context, R.dimen.alpha_power_menu_gap);
            icon.setLayoutParams(ip);
            int padding = px(context, R.dimen.alpha_power_menu_circle_padding);
            icon.setPadding(padding, padding, padding, padding);
            label.setGravity(Gravity.CENTER);
            label.setMaxLines(2);
            // A wrapped label hangs below its icon, which stays where a one-line label puts it.
            label.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
            int content = size + ip.bottomMargin + label.getMeasuredHeight();
            item.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            item.setPaddingRelative(0, Math.max(0, (item.getMinimumHeight() - content) / 2), 0, 0);
        }
    }

    private static Drawable face(Context context, int drawable) {
        TypedValue highlight = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.colorControlHighlight, highlight, true);
        return new RippleDrawable(ColorStateList.valueOf(highlight.data),
                context.getDrawable(drawable).mutate(), null);
    }

    private static int px(Context context, int dimen) {
        return context.getResources().getDimensionPixelSize(dimen);
    }

    private static float dp(Resources res, int dimen) {
        return res.getDimension(dimen) / res.getDisplayMetrics().density;
    }
}
