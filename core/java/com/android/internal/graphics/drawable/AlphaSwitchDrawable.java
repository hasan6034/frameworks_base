/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.graphics.drawable;

import static com.android.internal.graphics.drawable.AlphaSwitchDesigns.ALLOY_PLATE;
import static com.android.internal.graphics.drawable.AlphaSwitchDesigns.ALLOY_ROCKER;
import static com.android.internal.graphics.drawable.AlphaSwitchDesigns.ATMOS_HALO;
import static com.android.internal.graphics.drawable.AlphaSwitchDesigns.ATMOS_LENS;
import static com.android.internal.graphics.drawable.AlphaSwitchDesigns.CHANNEL_BAND;
import static com.android.internal.graphics.drawable.AlphaSwitchDesigns.CHANNEL_RAIL;
import static com.android.internal.graphics.drawable.AlphaSwitchDesigns.DASHBOARD_BLADE;
import static com.android.internal.graphics.drawable.AlphaSwitchDesigns.DASHBOARD_CHAMBERS;
import static com.android.internal.graphics.drawable.AlphaSwitchDesigns.FILAMENT_FRAME;
import static com.android.internal.graphics.drawable.AlphaSwitchDesigns.FILAMENT_TWIN;
import static com.android.internal.graphics.drawable.AlphaSwitchDesigns.GLASS_SPLIT;
import static com.android.internal.graphics.drawable.AlphaSwitchDesigns.GLASS_TINT;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.content.res.Resources;
import android.content.res.Resources.Theme;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.util.AttributeSet;
import android.view.View;

import com.android.internal.R;
import com.android.internal.graphics.ColorUtils;
import com.android.internal.graphics.alpha.AlphaPalette;
import com.android.internal.graphics.alpha.AlphaThemeSettings;
import com.android.internal.graphics.cam.Cam;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;

/**
 * One part of a switch: its track, the edge over the track, or its thumb. XML names the part in
 * android:tag and the style's own drawable for it in android:drawable.
 *
 * <p>While the selection draws the style's own switch ({@link #OWN}), this is that drawable and
 * nothing else: every call goes to it. For any other design this draws the part itself, from the
 * framework's roles and the shape's switch corners. The design is the framework's
 * {@code alpha_style_switch}, read when this is inflated;
 * the theme coordinator sets it, and a change of it reloads every resource.
 *
 * <p>A part is drawn in dp from its own top left corner: the track and the edge fill a 52x32
 * track; the thumb occupies a 32dp slot and each design draws its handle within it.
 * @hide
 */
public class AlphaSwitchDrawable extends DrawableWrapper {
    /** The style's own drawables. */
    public static final int OWN = 0;
    /** Terrace: a track deepened until white reads on it, under a white key on a ledge. */
    public static final int TERRACE_DEEP = 11;
    /** Terrace: the whole well stands on a ledge, and the key is flat. */
    public static final int TERRACE_STEP = 12;

    // The designs each style offers after its own, in the order the choice counts them.
    private static final int[] TERRACE = {TERRACE_DEEP, TERRACE_STEP};
    private static final int[] ALLOY = {ALLOY_PLATE, ALLOY_ROCKER};
    private static final int[] ATMOS = {ATMOS_HALO, ATMOS_LENS};
    private static final int[] CHANNEL = {CHANNEL_BAND, CHANNEL_RAIL};
    private static final int[] FILAMENT = {FILAMENT_FRAME, FILAMENT_TWIN};
    private static final int[] DASHBOARD = {DASHBOARD_CHAMBERS, DASHBOARD_BLADE};
    private static final int[] GLASS = {GLASS_TINT, GLASS_SPLIT};
    private static final int[] NONE = {};

    private static final int TRACK = 0;
    private static final int EDGE = 1;
    private static final int THUMB = 2;
    private static final int ICON = 3;

    // obtainAttributes requires ascending resource IDs; tag precedes drawable.
    private static final int[] ATTRS = {android.R.attr.tag, android.R.attr.drawable};

    private static final float HANDLE = 24f;
    private static final float LEDGE = 2f;
    /** The ledge a whole well stands on. */
    private static final float STEP = 3f;
    /** APCA's floor for a white handle on a filled track. */
    private static final double WHITE_ON_TRACK = 62.0;
    private static final int DEEP = 0xFF0A0C10;

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mRect = new RectF();

    private int mDesign = OWN;
    private int mPart = TRACK;
    private float mDensity = 1f;
    private float mTrackRadius;
    private float mThumbRadius;
    private int mMark;
    private int mDeepTrack;
    private int mInset;
    private int mBoundary;
    private int mDisabledTrack;
    private int mDisabledControl;
    private boolean mChecked;
    private boolean mEnabled = true;
    private AlphaSwitchDesigns mFace;

    public AlphaSwitchDrawable() {
        super(null);
    }

    /** How many switches {@code style} offers, its own included. */
    public static int count(@Nullable String style) {
        return 1 + designs(style).length;
    }

    /**
     * The design for a style's {@code choice}: {@link #OWN} for 0, for Stock, and for a choice
     * the style does not offer.
     */
    public static int design(@Nullable String style, int choice) {
        final int[] designs = designs(style);
        return choice >= 1 && choice <= designs.length ? designs[choice - 1] : OWN;
    }

    private static int[] designs(@Nullable String style) {
        if (AlphaThemeSettings.STYLE_TERRACE.equals(style)) return TERRACE;
        if (AlphaThemeSettings.STYLE_ALLOY.equals(style)) return ALLOY;
        if (AlphaThemeSettings.STYLE_ATMOS.equals(style)
                || AlphaThemeSettings.STYLE_ATMOS_SOLID.equals(style)) return ATMOS;
        if (AlphaThemeSettings.STYLE_CHANNEL.equals(style)) return CHANNEL;
        if (AlphaThemeSettings.STYLE_FILAMENT.equals(style)) return FILAMENT;
        if (AlphaThemeSettings.STYLE_DASHBOARD.equals(style)) return DASHBOARD;
        if (AlphaThemeSettings.STYLE_DASHBOARD_GLASS.equals(style)) return GLASS;
        return NONE;
    }

    @Override
    public void inflate(@NonNull Resources r, @NonNull XmlPullParser parser,
            @NonNull AttributeSet attrs, @Nullable Theme theme)
            throws XmlPullParserException, IOException {
        super.inflate(r, parser, attrs, theme);
        final TypedArray a = obtainAttributes(r, theme, attrs, ATTRS);
        final String part = a.getString(0);
        final int wrappedId = a.getResourceId(1, 0);
        setDrawable(a.getDrawable(1));
        a.recycle();
        mPart = "thumb".equals(part) ? THUMB : "edge".equals(part) ? EDGE
                : "icon".equals(part) ? ICON : TRACK;
        mDesign = r.getInteger(R.integer.alpha_style_switch);
        if (mDesign == OWN) {
            return;
        }
        mDensity = r.getDisplayMetrics().density;
        mTrackRadius = r.getDimension(R.dimen.alpha_shape_switch_track) / mDensity;
        mThumbRadius = r.getDimension(R.dimen.alpha_shape_switch_thumb) / mDensity;
        mMark = r.getColor(R.color.alpha_role_mark, theme);
        mInset = r.getColor(R.color.alpha_role_inset, theme);
        mBoundary = r.getColor(R.color.alpha_role_boundary, theme);
        mDisabledTrack = r.getColor(R.color.alpha_role_disabled_track, theme);
        mDisabledControl = r.getColor(R.color.alpha_role_disabled_control, theme);
        if (mDesign == TERRACE_DEEP) {
            mDeepTrack = deepTrack(r.getColor(R.color.alpha_role_control, theme),
                    r.getColor(R.color.alpha_role_accent, theme), mInset);
        }
        if (mDesign >= ALLOY_PLATE) {
            mFace = new AlphaSwitchDesigns();
            mFace.mark = mDesign == ATMOS_HALO || mDesign == ATMOS_LENS
                    || mDesign == GLASS_TINT || mDesign == GLASS_SPLIT
                    ? r.getColor(R.color.alpha_role_glass_mark, theme) : mMark;
            mFace.panel = r.getColor(R.color.alpha_role_panel, theme);
            mFace.page = r.getColor(R.color.alpha_role_page, theme);
            mFace.inset = mInset;
            mFace.active = r.getColor(R.color.alpha_role_active, theme);
            mFace.track = r.getColor(R.color.alpha_role_track, theme);
            mFace.boundary = mBoundary;
            mFace.line = r.getColor(R.color.alpha_role_line, theme);
            mFace.sub = r.getColor(R.color.alpha_role_sub, theme);
            mFace.text = r.getColor(R.color.alpha_role_text, theme);
            mFace.disabledTrack = mDisabledTrack;
            mFace.disabledControl = mDisabledControl;
            mFace.coat = trackOpacity(r, theme, wrappedId, mDesign);
        }
    }

    static float trackOpacity(Resources r, Theme theme, int wrappedId, int design) {
        // Only glass has a coat. Alloy deliberately sets its tint to @null: its drawable
        // supplies the bevel colors, and Resources.getColorStateList cannot load that null.
        boolean glass = design == ATMOS_HALO || design == ATMOS_LENS
                || design == GLASS_TINT || design == GLASS_SPLIT;
        if (!glass || wrappedId == 0) return 1f;
        // The app's overlay owns the material's coat, including its solid fallback.
        int coatId = r.getIdentifier("settingslib_expressive_color_switch_track",
                "color", r.getResourcePackageName(wrappedId));
        if (coatId == 0) return 1f;
        int color = r.getColorStateList(coatId, theme).getColorForState(
                new int[] {android.R.attr.state_enabled}, Color.BLACK);
        return Color.alpha(color) / 255f;
    }

    @Override
    public int getIntrinsicWidth() {
        return mDesign == OWN || mPart == ICON ? super.getIntrinsicWidth()
                : Math.round((mPart == THUMB ? 32f : 52f) * mDensity);
    }

    @Override
    public int getIntrinsicHeight() {
        return mDesign == OWN || mPart == ICON ? super.getIntrinsicHeight()
                : Math.round(32f * mDensity);
    }

    @Override
    public boolean getPadding(@NonNull Rect padding) {
        if (mDesign == OWN) return super.getPadding(padding);
        padding.setEmpty();
        return false;
    }

    @Override
    public Insets getOpticalInsets() {
        return mDesign == OWN ? super.getOpticalInsets() : Insets.NONE;
    }

    @Override
    protected boolean onLevelChange(int level) {
        if (mDesign == OWN) return super.onLevelChange(level);
        invalidateSelf();
        return true;
    }

    @Override
    public boolean onLayoutDirectionChanged(int layoutDirection) {
        boolean changed = super.onLayoutDirectionChanged(layoutDirection);
        if (mDesign == OWN) return changed;
        invalidateSelf();
        return true;
    }

    @Override
    public boolean isStateful() {
        return mDesign != OWN || super.isStateful();
    }

    @Override
    protected boolean onStateChange(@NonNull int[] state) {
        final boolean changed = super.onStateChange(state);
        if (mDesign == OWN) {
            return changed;
        }
        boolean checked = false;
        boolean enabled = false;
        for (int s : state) {
            if (s == android.R.attr.state_checked) {
                checked = true;
            } else if (s == android.R.attr.state_enabled) {
                enabled = true;
            }
        }
        if (checked == mChecked && enabled == mEnabled) {
            return changed;
        }
        mChecked = checked;
        mEnabled = enabled;
        invalidateSelf();
        return true;
    }

    @Override
    public int getOpacity() {
        return mDesign == OWN ? super.getOpacity() : PixelFormat.TRANSLUCENT;
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        if (mDesign == OWN) {
            super.draw(canvas);
            return;
        }
        if (mPart == EDGE || mPart == ICON) {
            return;
        }
        final Rect bounds = getBounds();
        final int save = canvas.save();
        canvas.translate(bounds.left, bounds.top);
        canvas.scale(mDensity, mDensity);
        final float width = bounds.width() / mDensity;
        final float height = bounds.height() / mDensity;
        if (mFace != null) {
            // Level zero is an unconnected caller; 1..10000 carries the native thumb position.
            float position = getLevel() == 0 ? (mChecked ? 1f : 0f)
                    : Math.max(0f, Math.min(1f, (getLevel() - 1) / 9999f));
            boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            if (mPart == TRACK) {
                canvas.scale(width / 52f, height / 32f);
                mFace.track(canvas, mDesign, mTrackRadius, position, mChecked, mEnabled, rtl);
            } else {
                canvas.scale(width / 32f, height / 32f);
                mFace.thumb(canvas, mDesign, mThumbRadius, position, mChecked, mEnabled, rtl);
            }
        } else if (mPart == TRACK) {
            drawTrack(canvas, width, height);
        } else {
            drawThumb(canvas, (width - HANDLE) / 2f, (height - HANDLE) / 2f);
        }
        canvas.restoreToCount(save);
    }

    private void drawTrack(Canvas canvas, float width, float height) {
        final boolean on = mChecked && mEnabled;
        final int edge = !mEnabled ? mDisabledControl : on ? mMark : mBoundary;
        switch (mDesign) {
            case TERRACE_DEEP:
                fill(canvas, 0f, 0f, width, height, mTrackRadius,
                        !mEnabled ? mDisabledTrack : on ? mDeepTrack : mInset);
                edge(canvas, 0f, 0f, width, height, mTrackRadius,
                        on ? ColorUtils.blendARGB(mMark, Color.WHITE, 0.15f) : edge);
                break;
            case TERRACE_STEP:
                if (mEnabled) {
                    fill(canvas, 0f, STEP, width, height, mTrackRadius,
                            ColorUtils.blendARGB(edge, mInset, on ? 0.45f : 0.65f));
                }
                fill(canvas, 0f, 0f, width, height - STEP, mTrackRadius,
                        mEnabled ? mInset : mDisabledTrack);
                edge(canvas, 0f, 0f, width, height - STEP, mTrackRadius, edge);
                break;
            default:
                break;
        }
    }

    /** The handle, from its box's top left corner. */
    private void drawThumb(Canvas canvas, float left, float top) {
        final boolean on = mChecked && mEnabled;
        switch (mDesign) {
            case TERRACE_DEEP: {
                if (!mEnabled) {
                    fill(canvas, left, top, left + HANDLE, top + HANDLE, mThumbRadius,
                            mDisabledControl);
                    break;
                }
                final int face = on ? Color.WHITE : mBoundary;
                fill(canvas, left, top + LEDGE, left + HANDLE, top + HANDLE, mThumbRadius,
                        ColorUtils.blendARGB(face, Color.BLACK, on ? 0.38f : 0.42f));
                fill(canvas, left, top, left + HANDLE, top + HANDLE - LEDGE, mThumbRadius, face);
                break;
            }
            case TERRACE_STEP:
                // The key is centered in the well, which the track's ledge raises.
                fill(canvas, left, top - STEP / 2f, left + HANDLE, top + HANDLE - STEP / 2f,
                        mThumbRadius, !mEnabled ? mDisabledControl : on ? mMark : mBoundary);
                break;
            default:
                break;
        }
    }

    private void fill(Canvas canvas, float left, float top, float right, float bottom,
            float radius, int color) {
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(color);
        mRect.set(left, top, right, bottom);
        final float r = Math.min(radius, Math.min(mRect.width(), mRect.height()) / 2f);
        canvas.drawRoundRect(mRect, r, r, mPaint);
    }

    /** A 1dp line just inside an outline. */
    private void edge(Canvas canvas, float left, float top, float right, float bottom,
            float radius, int color) {
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(1f);
        mPaint.setColor(color);
        mRect.set(left + 0.5f, top + 0.5f, right - 0.5f, bottom - 0.5f);
        final float r = Math.max(0f,
                Math.min(radius, Math.min(mRect.width(), mRect.height()) / 2f) - 0.5f);
        canvas.drawRoundRect(mRect, r, r, mPaint);
    }

    /** The catalog's deep face, kept separate from the brighter accent rim. */
    static int deepTrack(int control, int accent, int inset) {
        final int face;
        if (Cam.fromInt(control).getChroma() < 12f) {
            face = ColorUtils.blendARGB(inset, Color.BLACK, 0.25f);
        } else if (AlphaPalette.fillLabelContrast(Color.WHITE, control) >= WHITE_ON_TRACK) {
            face = control;
        } else {
            face = ColorUtils.blendARGB(accent, DEEP, 0.38f);
        }
        // The preview uses representative colors; also guard custom accents and contrast levels.
        int color = face;
        for (int i = 0; i < 24
                && AlphaPalette.fillLabelContrast(Color.WHITE, color) < WHITE_ON_TRACK; i++) {
            color = ColorUtils.blendARGB(color, DEEP, 0.06f);
        }
        return color;
    }
}
