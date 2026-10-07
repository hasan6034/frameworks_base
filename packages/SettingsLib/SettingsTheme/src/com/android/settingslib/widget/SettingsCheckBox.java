/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.widget;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.AnimatedStateListDrawable;
import android.graphics.drawable.AnimatedVectorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.graphics.drawable.VectorDrawable;
import android.util.AttributeSet;
import android.widget.CheckBox;

import com.android.settingslib.widget.theme.R;

/**
 * Stock with Native keeps Material's checkbox, its 2dp corner and the check animation. A shape
 * preset writes a different button corner, and the box then takes the control corner: 4dp at
 * Tight, 6dp on a rounded square. A corner at least half of the 18dp box meets as a circle.
 * The check is the hole Material already cuts, so the row shows through it. A style that has
 * replaced the button drawable is left alone. The radio stays a circle.
 */
public class SettingsCheckBox extends CheckBox {
    /** Material's checkbox drawable is 32dp, and the box inside it is 18dp with a 2dp stroke. */
    private static final float CANVAS_DP = 32f;
    private static final float BOX_DP = 18f;
    private static final float STROKE_DP = 2f;

    public SettingsCheckBox(android.content.Context context) {
        super(context);
        applyShape();
    }

    public SettingsCheckBox(android.content.Context context, AttributeSet attrs) {
        super(context, attrs);
        applyShape();
    }

    public SettingsCheckBox(android.content.Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        applyShape();
    }

    private void applyShape() {
        Resources resources = getResources();
        if (resources == null || !materialBox(getButtonDrawable())) {
            return;
        }
        ColorStateList tint = getButtonTintList();
        if (tint == null) {
            int id = resources.getIdentifier("control_checkable_material", "color", "android");
            if (id != 0) {
                tint = resources.getColorStateList(id, getContext().getTheme());
            }
        }
        if (tint == null) {
            return;
        }
        if (resources.getBoolean(R.bool.alpha_style_alloy)) {
            // Alloy's raised satin face is brighter than the flat panel. Keep the original
            // unchecked and disabled states; only the enabled checked fill needs this role.
            int enabled = android.R.attr.state_enabled;
            int checked = android.R.attr.state_checked;
            int selected = resources.getColor(R.color.settingslib_alloy_control_on_panel,
                    getContext().getTheme());
            tint = new ColorStateList(new int[][] {
                    {-enabled, checked}, {-enabled}, {checked}, {}
            }, new int[] {
                    tint.getColorForState(new int[] {checked}, tint.getDefaultColor()),
                    tint.getColorForState(new int[] {}, tint.getDefaultColor()),
                    selected, tint.getDefaultColor()
            });
            setButtonTintList(tint);
        }
        int shapeButton = resources.getDimensionPixelSize(R.dimen.settingslib_shape_button_radius);
        int nativeButton = resources.getDimensionPixelSize(R.dimen.settingslib_shape_native_button);
        if (shapeButton == nativeButton) {
            return;
        }
        float density = resources.getDisplayMetrics().density;
        int radius = resources.getDimensionPixelSize(R.dimen.settingslib_shape_control_radius);
        Box box = new Box(Math.round(CANVAS_DP * density), Math.round(BOX_DP * density),
                Math.round(STROKE_DP * density), radius);
        setButtonDrawable(box);
        box.setState(getDrawableState());
        setButtonTintList(tint);
    }

    /** Material's animated checkbox. A style's own shape or layer is left in place. */
    private static boolean materialBox(Drawable drawable) {
        while (drawable instanceof DrawableWrapper) {
            Drawable inner = ((DrawableWrapper) drawable).getDrawable();
            if (inner == null || inner == drawable) {
                break;
            }
            drawable = inner;
        }
        return drawable instanceof VectorDrawable
                || drawable instanceof AnimatedVectorDrawable
                || drawable instanceof AnimatedStateListDrawable;
    }

    /**
     * The 18dp box. Checked, the control color with Material's check cut out. Unchecked, the
     * same box as a 2dp ring. The tint list supplies checked, unchecked and disabled.
     */
    private static final class Box extends Drawable {
        /** Material's check, in the box's own units, origin at the box center. */
        private static final float[] CHECK = {
                -2f, 5f, -7f, 0f, -5.586f, -1.414f, -2f, 2.172f, 5.586f, -5.414f, 7f, -4f
        };

        private final int mCanvas;
        private final int mBox;
        private final int mStroke;
        private final int mRadius;
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path mPath = new Path();
        private ColorStateList mTint;
        private boolean mChecked;
        private boolean mBuilt;

        Box(int canvas, int box, int stroke, int radius) {
            mCanvas = canvas;
            mBox = box;
            mStroke = stroke;
            mRadius = radius;
            mPaint.setStyle(Paint.Style.FILL);
        }

        @Override
        public void draw(Canvas canvas) {
            if (!mBuilt) {
                build();
            }
            if (mPath.isEmpty()) {
                return;
            }
            mPaint.setColor(mTint == null ? Color.WHITE
                    : mTint.getColorForState(getState(), mTint.getDefaultColor()));
            canvas.drawPath(mPath, mPaint);
        }

        @Override
        public void setTintList(ColorStateList tint) {
            mTint = tint;
            invalidateSelf();
        }

        @Override
        public boolean isStateful() {
            return true;
        }

        @Override
        protected boolean onStateChange(int[] state) {
            boolean checked = false;
            for (int value : state) {
                if (value == android.R.attr.state_checked) {
                    checked = true;
                    break;
                }
            }
            if (checked == mChecked) {
                return mTint != null;
            }
            mChecked = checked;
            mBuilt = false;
            return true;
        }

        @Override
        protected void onBoundsChange(android.graphics.Rect bounds) {
            mBuilt = false;
        }

        private void build() {
            mBuilt = true;
            mPath.rewind();
            android.graphics.Rect bounds = getBounds();
            float cx = bounds.exactCenterX();
            float cy = bounds.exactCenterY();
            float half = mBox / 2f;
            float radius = Math.min(mRadius, half);
            mPath.addRoundRect(cx - half, cy - half, cx + half, cy + half, radius, radius,
                    Path.Direction.CW);
            if (mChecked) {
                float unit = mBox / 18f;
                mPath.moveTo(cx + CHECK[0] * unit, cy + CHECK[1] * unit);
                for (int i = 2; i < CHECK.length; i += 2) {
                    mPath.lineTo(cx + CHECK[i] * unit, cy + CHECK[i + 1] * unit);
                }
                mPath.close();
            } else {
                float inset = mStroke;
                float inner = Math.max(0f, radius - inset);
                mPath.addRoundRect(cx - half + inset, cy - half + inset, cx + half - inset,
                        cy + half - inset, inner, inner, Path.Direction.CW);
            }
            // rewind() puts the fill back to winding, and a winding fill paints the check solid.
            mPath.setFillType(Path.FillType.EVEN_ODD);
        }

        @Override
        public int getIntrinsicWidth() {
            return mCanvas;
        }

        @Override
        public int getIntrinsicHeight() {
            return mCanvas;
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }

        @Override
        public void setAlpha(int alpha) {
            mPaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter filter) {
            mPaint.setColorFilter(filter);
        }
    }
}
