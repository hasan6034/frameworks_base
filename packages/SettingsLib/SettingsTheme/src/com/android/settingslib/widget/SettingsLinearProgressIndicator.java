/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.settingslib.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;

import com.android.settingslib.widget.theme.R;
import com.google.android.material.progressindicator.LinearProgressIndicator;

/** Native determinate/indeterminate behavior, with an optional empty-center material rim. */
public class SettingsLinearProgressIndicator extends LinearProgressIndicator {
    private Drawable mMaterialEdge;

    public SettingsLinearProgressIndicator(Context context) { this(context, null); }
    public SettingsLinearProgressIndicator(Context context, AttributeSet attrs) {
        this(context, attrs, com.google.android.material.R.attr.linearProgressIndicatorStyle);
    }
    public SettingsLinearProgressIndicator(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        mMaterialEdge = StyleDrawables.optional(getContext(), R.drawable.settingslib_progress_material_edge);
    }

    @Override
    protected synchronized void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (mMaterialEdge == null) return;
        final Drawable current = getCurrentDrawable();
        if (current == null || !current.isVisible()) return;
        final boolean animating = isIndeterminate()
                ? getIndeterminateDrawable().isShowing() || getIndeterminateDrawable().isHiding()
                : getProgressDrawable().isShowing() || getProgressDrawable().isHiding();
        if (animating) return;
        final Rect bounds = current.getBounds();
        final int thickness = getTrackThickness();
        // Match LinearDrawingDelegate's bottom alignment when a host is taller than its track.
        final float center = bounds.exactCenterY() + Math.max(0, (bounds.height() - thickness) / 2f);
        mMaterialEdge.setBounds(bounds.left, Math.round(center - thickness / 2f),
                bounds.right, Math.round(center + thickness / 2f));
        mMaterialEdge.setState(getDrawableState());
        final int saved = canvas.save();
        canvas.translate(getPaddingLeft(), getPaddingTop());
        mMaterialEdge.draw(canvas);
        canvas.restoreToCount(saved);
    }
}
