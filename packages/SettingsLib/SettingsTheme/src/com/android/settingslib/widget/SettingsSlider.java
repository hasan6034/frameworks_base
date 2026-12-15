/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.settingslib.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;

import com.android.settingslib.widget.theme.R;
import com.google.android.material.slider.Slider;

/** Material input/labels/accessibility, with optional resource-selected thumb and track rim. */
public class SettingsSlider extends Slider {
    private Drawable mMaterialEdge;
    private Drawable mDesignTrack;
    private Paint mTrackBehind;
    // A round face (a dial, a lens, a knob) keeps its own size. SliderPreference sets the style's
    // bar thumb after binding, and Material scales a custom thumb until its larger side fills
    // that thumb: a 20dp dial would grow to the bar's length.
    private int mRoundFace;

    public SettingsSlider(Context context) { this(context, null); }
    public SettingsSlider(Context context, AttributeSet attrs) {
        this(context, attrs, com.google.android.material.R.attr.sliderStyle);
    }
    public SettingsSlider(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        int designId = getResources().getIdentifier("alpha_style_slider", "integer", "android");
        if (designId != 0 && getResources().getInteger(designId) != 0) {
            Drawable thumb = getContext().getDrawable(R.drawable.settingslib_slider_design_thumb);
            mDesignTrack = getContext().getDrawable(R.drawable.settingslib_slider_design_track);
            mTrackBehind = new Paint();
            mTrackBehind.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OVER));
            if (thumb.getIntrinsicWidth() == thumb.getIntrinsicHeight()) {
                mRoundFace = thumb.getIntrinsicWidth();
            }
            setThumbWidth(thumb.getIntrinsicWidth());
            setThumbHeight(thumb.getIntrinsicHeight());
            setTrackHeight(mDesignTrack.getIntrinsicHeight());
            setTrackTintList(ColorStateList.valueOf(Color.TRANSPARENT));
            setTrackStopIndicatorSize(0);
            setCustomThumbDrawable(new MaterialThumb(thumb));
            return;
        }
        // getContext() includes Material's theme wrapper. Null keeps the native path intact.
        final Drawable thumb = StyleDrawables.optional(getContext(), R.drawable.settingslib_slider_material_thumb);
        if (thumb != null) {
            mMaterialEdge = StyleDrawables.optional(getContext(), R.drawable.settingslib_slider_material_edge);
            setCustomThumbDrawable(new MaterialThumb(thumb));
        }
    }

    @Override
    public void setThumbWidth(int width) {
        super.setThumbWidth(mRoundFace > 0 ? mRoundFace : width);
    }

    @Override
    public void setThumbHeight(int height) {
        super.setThumbHeight(mRoundFace > 0 ? mRoundFace : height);
    }

    // The design draws the whole track; SliderPreference would add the style's stop dot.
    @Override
    public void setTrackStopIndicatorSize(int size) {
        super.setTrackStopIndicatorSize(mDesignTrack != null ? 0 : size);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mDesignTrack == null) {
            super.onDraw(canvas);
            return;
        }
        // The thumb callback supplies Material's exact center and rotation. Its track goes
        // behind this isolated native layer, preserving ticks, track icons and the focus halo.
        int save = canvas.saveLayer(0f, 0f, getWidth(), getHeight(), null);
        super.onDraw(canvas);
        canvas.restoreToCount(save);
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
            if (mDesignTrack != null && getTrackWidth() > 0) {
                float fraction = (getValue() - getValueFrom()) / (getValueTo() - getValueFrom());
                boolean reversed = SettingsSlider.this.getLayoutDirection() == LAYOUT_DIRECTION_RTL || isVertical();
                float physical = reversed ? 1f - fraction : fraction;
                int x = getTrackSidePadding() + (int) (physical * getTrackWidth());
                int saved = canvas.save();
                canvas.translate(getBounds().width() / 2f - x, getBounds().height() / 2f);
                int half = getTrackHeight() / 2;
                mDesignTrack.setBounds(getTrackSidePadding(), -half,
                        getTrackSidePadding() + getTrackWidth(), getTrackHeight() - half);
                mDesignTrack.setLevel(Math.round(fraction * 10000f));
                mDesignTrack.setLayoutDirection(reversed ? LAYOUT_DIRECTION_RTL : LAYOUT_DIRECTION_LTR);
                mDesignTrack.setState(SettingsSlider.this.getDrawableState());
                int behind = canvas.saveLayer(null, mTrackBehind);
                mDesignTrack.draw(canvas);
                canvas.restoreToCount(behind);
                canvas.restoreToCount(saved);
            }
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
                    return new MaterialThumb(mFaceState == null ? mFace : mFaceState.newDrawable().mutate());
                }
                @Override public int getChangingConfigurations() {
                    return mFaceState == null ? mFace.getChangingConfigurations() : mFaceState.getChangingConfigurations();
                }
            };
        }
    }
}
