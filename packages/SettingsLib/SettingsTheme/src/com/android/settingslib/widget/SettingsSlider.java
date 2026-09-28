/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.settingslib.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;

import com.android.settingslib.widget.theme.R;
import com.google.android.material.slider.Slider;

/** Material input/labels/accessibility, with optional resource-selected thumb and track rim. */
public class SettingsSlider extends Slider {
    private Drawable mMaterialEdge;

    public SettingsSlider(Context context) { this(context, null); }
    public SettingsSlider(Context context, AttributeSet attrs) {
        this(context, attrs, com.google.android.material.R.attr.sliderStyle);
    }
    public SettingsSlider(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        // getContext() includes Material's theme wrapper. Null keeps the native path intact.
        final Drawable thumb = StyleDrawables.optional(getContext(), R.drawable.settingslib_slider_material_thumb);
        if (thumb != null) {
            mMaterialEdge = StyleDrawables.optional(getContext(), R.drawable.settingslib_slider_material_edge);
            setCustomThumbDrawable(new MaterialThumb(thumb));
        }
    }

    /**
     * Material clones custom thumbs and does not forward its drawable state to them. Keep the
     * clone linked to this view's state. Drawing the rim here also uses Material's actual track
     * center/rotation (including floating labels), without copying its private layout formulas.
     */
    private final class MaterialThumb extends Drawable {
        private final Drawable mFace;
        private final ConstantState mFaceState;

        MaterialThumb(Drawable face) { mFace = face; mFaceState = face.getConstantState(); }

        @Override
        public void draw(Canvas canvas) {
            if (mMaterialEdge != null && getTrackWidth() > 0) {
                float fraction = (getValue() - getValueFrom()) / (getValueTo() - getValueFrom());
                if (getLayoutDirection() == LAYOUT_DIRECTION_RTL || isVertical()) fraction = 1 - fraction;
                // BaseSlider uses integer pixel positioning before translating the thumb canvas.
                final int x = getTrackSidePadding() + (int) (fraction * getTrackWidth());
                final int saved = canvas.save();
                canvas.clipOutRect(getBounds()); // The rim must never paint over the handle.
                canvas.translate(getBounds().width() / 2f - x, getBounds().height() / 2f);
                final int halfHeight = getTrackHeight() / 2;
                mMaterialEdge.setBounds(getTrackSidePadding() - getTrackCornerSize(), -halfHeight,
                        getTrackSidePadding() + getTrackWidth() + getTrackCornerSize(), halfHeight);
                mMaterialEdge.setState(SettingsSlider.this.getDrawableState());
                mMaterialEdge.draw(canvas);
                canvas.restoreToCount(saved);
            }
            mFace.setBounds(getBounds());
            mFace.setState(SettingsSlider.this.getDrawableState());
            mFace.draw(canvas);
        }
        @Override public int getIntrinsicWidth() { return mFace.getIntrinsicWidth(); }
        @Override public int getIntrinsicHeight() { return mFace.getIntrinsicHeight(); }
        @Override public void setAlpha(int alpha) { mFace.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter filter) { mFace.setColorFilter(filter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public ConstantState getConstantState() {
            return new ConstantState() {
                @Override public Drawable newDrawable() {
                    return new MaterialThumb(mFaceState.newDrawable().mutate());
                }
                @Override public int getChangingConfigurations() {
                    return mFaceState.getChangingConfigurations();
                }
            };
        }
    }
}
