/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.internal.graphics.drawable;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

import com.android.internal.graphics.ColorUtils;
import com.android.internal.graphics.alpha.AlphaPalette;

/**
 * Each style's own look, design family × 10: the material its QS, its panels and the Theme page
 * draw when no QS package is chosen. Unlike a package's, an own face takes its color and ink from
 * its caller, which picks them per surface. Coordinates are dp; an outline's corners run from the
 * top left, clockwise.
 */
final class AlphaOwnLooks {
    /** A bevelled face's satin runs from its top right to its bottom left. */
    private static final int SATIN_CORNERS = 0;
    /** Across a vertical track: from its right to its left. */
    private static final int SATIN_ACROSS_VERTICAL = 1;
    /** Across a horizontal track: from its top to its bottom. */
    private static final int SATIN_ACROSS_HORIZONTAL = 2;
    private final AlphaQsDesigns mRoles;
    /** The shape's control corner: the least a recessed ring or chamber is rounded. */
    private final float mControlCorner;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mRect = new RectF();
    private final Path mOuter = new Path();
    private final Path mInner = new Path();
    private final float[] mRadii = new float[8];
    /** Alloy's bevel: the light and shade of an active and an inactive face, their outlines. */
    private int mActiveLight, mActiveShade, mInactiveLight, mInactiveShade;
    private int mActiveOutline, mInactiveOutline;
    /** How far Alloy's satin may wash a face toward white and black. */
    private float mSatin;
    /** Which way a bevelled face's satin runs. */
    private int mSatinAcross = SATIN_CORNERS;
    /** How much of Dashboard glass's coat transparency its wells keep. */
    private float mWellShare = 1f;

    AlphaOwnLooks(AlphaQsDesigns roles, float controlCorner) {
        mRoles = roles;
        mControlCorner = controlCorner;
    }

    void setAlloyMaterial(int activeLight, int activeShade, int inactiveLight, int inactiveShade,
            int activeOutline, int inactiveOutline, float satin) {
        mActiveLight = activeLight;
        mActiveShade = activeShade;
        mInactiveLight = inactiveLight;
        mInactiveShade = inactiveShade;
        mActiveOutline = activeOutline;
        mInactiveOutline = inactiveOutline;
        mSatin = satin;
    }

    void setWellShare(float share) {
        mWellShare = share;
    }

    /** Whether {@code family} is a style's, Terrace 1 to Dashboard glass 7. */
    static boolean has(int family) {
        return family >= 1 && family <= 7;
    }

    void draw(Canvas c, int d, int part, float w, float h, float[] radii, int face, int ink,
            boolean on, boolean enabled, boolean innerTarget, boolean iconTile, boolean rtl) {
        switch (d) {
            case 10:
                if (part == AlphaQsDesigns.RIM) steppedDishRim(c, w, h, radii);
                else steppedDish(c, w, h, radii, face, ink, on, enabled);
                break;
            case 20:
                if (part == AlphaQsDesigns.RIM) bevelRim(c, w, h, radii);
                else bevel(c, w, h, radii, face, ink, on, enabled);
                break;
            case 30:
                if (part == AlphaQsDesigns.RIM) lumenHaloRim(c, w, h, radii);
                else lumenHalo(c, w, h, radii, face, ink, on, enabled);
                break;
            case 40:
                if (part == AlphaQsDesigns.RIM) chambersRim(c, w, h, radii);
                else chambers(c, w, h, radii, face, ink, on, enabled, innerTarget, rtl);
                break;
            case 50:
                if (part == AlphaQsDesigns.RIM) twinContourRim(c, w, h, radii);
                else twinContour(c, w, h, radii, face, on, enabled);
                break;
            case 60:
                if (part == AlphaQsDesigns.RIM) cockpitRim(c, w, h, radii);
                else cockpit(c, w, h, radii, face, ink, on, enabled, iconTile);
                break;
            case 70:
                outline(mOuter, w, h, radii, 0f);
                if (part == AlphaQsDesigns.RIM) {
                    glassRim(c, h);
                } else {
                    boolean well = ColorUtils.setAlphaComponent(face, 255) == mRoles.inset;
                    glass(c, mOuter, h, face, ink, on, enabled, well);
                }
                break;
            default:
                throw new IllegalArgumentException("No own look for design " + d);
        }
    }

    /** A View panel's edge over its native fill of {@code base}, at the drawable's alpha. */
    void drawPanel(Canvas c, int d, float w, float h, float[] radii, int base, int alpha) {
        switch (d) {
            case 10:
                steppedPanel(c, w, h, radii, base, alpha);
                break;
            case 20:
                bevelPanel(c, w, h, radii, alpha);
                break;
            case 30:
                lumenHaloPanel(c, w, h, radii, base, alpha);
                break;
            case 40:
                chambersPanel(c, w, h, radii, base, alpha);
                break;
            case 50:
                // As shipped, Filament's edge stays opaque while its panel fades.
                twinContourRim(c, w, h, radii);
                break;
            case 60:
                cockpitPanel(c, w, h, radii, alpha);
                break;
            case 70:
                glassPanel(c, w, h, radii, alpha);
                break;
            default:
                throw new IllegalArgumentException("No own panel for design " + d);
        }
    }

    /**
     * Terrace's Concentric Stepped Dish: a sculpted outer terrace with a contour rim around a
     * raised inner island, whose satin when on stays within its ink's contrast tier.
     */
    private void steppedDish(Canvas c, float w, float h, float[] radii, int face, int ink,
            boolean on, boolean enabled) {
        face = ColorUtils.setAlphaComponent(face, 255);
        int edge = mRoles.boundary;
        int outerFill;
        int outerRim;
        int innerTop = face;
        int innerBottom = face;
        int rimTop;
        int rimBottom;
        if (!enabled) {
            outerFill = ColorUtils.blendARGB(face, Color.BLACK, .14f);
            outerRim = ColorUtils.blendARGB(face, edge, .28f);
            rimTop = ColorUtils.blendARGB(face, Color.WHITE, .10f);
            rimBottom = ColorUtils.blendARGB(face, edge, .20f);
        } else if (on) {
            outerFill = ColorUtils.blendARGB(face, Color.BLACK, .30f);
            outerRim = ColorUtils.blendARGB(face, Color.WHITE, .52f);
            innerTop = ContrastSafeSatinDrawable.endpoint(face, ink, Color.WHITE, .18f);
            innerBottom = ContrastSafeSatinDrawable.endpoint(face, ink, Color.BLACK, .18f);
            rimTop = ColorUtils.blendARGB(face, Color.WHITE, .48f);
            rimBottom = ColorUtils.blendARGB(face, Color.BLACK, .22f);
        } else {
            outerFill = ColorUtils.blendARGB(face, Color.BLACK, .16f);
            outerRim = ColorUtils.blendARGB(face, edge, .46f);
            rimTop = ColorUtils.blendARGB(face, Color.WHITE, .20f);
            rimBottom = ColorUtils.blendARGB(face, edge, .36f);
        }
        float step = Math.min(w, h) >= 48f ? 5f : 3.5f;
        float end = Math.max(h - step, step + 1f);
        int save = c.save();
        c.clipPath(outline(mOuter, w, h, radii, 0f));
        fill(c, mOuter, outerFill);
        shaded(c, mOuter, Paint.Style.STROKE, 3f,
                new LinearGradient(0f, 0f, 0f, h, 0x28000000, Color.TRANSPARENT,
                        Shader.TileMode.CLAMP));
        stroke(c, mOuter, outerRim, 4f);
        stroke(c, outline(mInner, w, h, radii, step), 0x24000000, 2f);
        c.clipPath(mInner);
        shaded(c, mInner, Paint.Style.FILL, 0f,
                new LinearGradient(0f, step, 0f, end, innerTop, innerBottom,
                        Shader.TileMode.CLAMP));
        shaded(c, mInner, Paint.Style.STROKE, 2f,
                new LinearGradient(0f, step, 0f, end, rimTop, rimBottom, Shader.TileMode.CLAMP));
        c.restoreToCount(save);
    }

    /** Terrace's media card edge over its artwork: the contour and the island's lit rim. */
    private void steppedDishRim(Canvas c, float w, float h, float[] radii) {
        int edge = mRoles.boundary;
        int save = c.save();
        c.clipPath(outline(mOuter, w, h, radii, 0f));
        stroke(c, mOuter, edge, 4f);
        shaded(c, outline(mInner, w, h, radii, 5f), Paint.Style.STROKE, 1f,
                new LinearGradient(0f, 0f, 0f, h, 0x48FFFFFF,
                        ColorUtils.setAlphaComponent(edge, 140), Shader.TileMode.CLAMP));
        c.restoreToCount(save);
    }

    /** Terrace's View panel: a contour and a lit inner rim, 4dp in. */
    private void steppedPanel(Canvas c, float w, float h, float[] radii, int base, int alpha) {
        int edge = ColorUtils.blendARGB(base, mRoles.boundary, .48f);
        float step = 4f;
        int save = c.save();
        c.clipPath(outline(mOuter, w, h, radii, 0f));
        mPaint.setShader(null);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setColor(edge);
        mPaint.setAlpha(((edge >>> 24) * alpha + 127) / 255);
        mPaint.setStrokeWidth(4f);
        c.drawPath(mOuter, mPaint);
        outline(mInner, w, h, radii, step);
        mPaint.setStrokeWidth(1f);
        mPaint.setColor(Color.BLACK);
        mPaint.setAlpha(alpha);
        mPaint.setShader(new LinearGradient(0f, step, 0f, Math.max(h - step, step),
                ColorUtils.blendARGB(base, Color.WHITE, .22f),
                ColorUtils.blendARGB(base, mRoles.boundary, .36f), Shader.TileMode.CLAMP));
        c.drawPath(mInner, mPaint);
        mPaint.setShader(null);
        c.restoreToCount(save);
    }

    /**
     * Alloy's own face: the face with a satin wash fitted to its ink, a rim lit from above, and an
     * outline. Disabled, it keeps only its face and outline.
     */
    private void bevel(Canvas c, float w, float h, float[] radii, int face, int ink, boolean on,
            boolean enabled) {
        face = ColorUtils.setAlphaComponent(face, 255);
        int save = c.save();
        c.clipPath(outline(mOuter, w, h, radii, 0f));
        fill(c, mOuter, face);
        if (enabled && mSatin > 0f) {
            shaded(c, mOuter, Paint.Style.FILL, 0f, new LinearGradient(0f, 0f, w, h,
                    ContrastSafeSatinDrawable.endpoint(face, ink, Color.WHITE, mSatin),
                    ContrastSafeSatinDrawable.endpoint(face, ink, Color.BLACK, mSatin),
                    Shader.TileMode.CLAMP));
        }
        if (enabled) {
            // The outer half of each stroke is clipped; its inner half is the rim.
            shaded(c, mOuter, Paint.Style.STROKE, 4f, new LinearGradient(0f, 0f, 0f, h,
                    on ? mActiveLight : mInactiveLight, on ? mActiveShade : mInactiveShade,
                    Shader.TileMode.CLAMP));
        }
        stroke(c, mOuter, on ? mActiveOutline : mInactiveOutline, 2f);
        c.restoreToCount(save);
    }

    /** Alloy's media card edge over its artwork: its lit rim and outline. */
    private void bevelRim(Canvas c, float w, float h, float[] radii) {
        int save = c.save();
        c.clipPath(outline(mOuter, w, h, radii, 0f));
        shaded(c, mOuter, Paint.Style.STROKE, 4f, new LinearGradient(0f, 0f, 0f, h,
                mInactiveLight, mInactiveShade, Shader.TileMode.CLAMP));
        stroke(c, mOuter, mInactiveOutline, 2f);
        c.restoreToCount(save);
    }

    /** Alloy's View panel: its lit rim and outline over the native fill. */
    private void bevelPanel(Canvas c, float w, float h, float[] radii, int alpha) {
        int save = c.save();
        c.clipPath(outline(mOuter, w, h, radii, 0f));
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(4f);
        mPaint.setColor(Color.BLACK);
        mPaint.setAlpha(alpha);
        mPaint.setShader(new LinearGradient(0f, 0f, 0f, h, mInactiveLight, mInactiveShade,
                Shader.TileMode.CLAMP));
        c.drawPath(mOuter, mPaint);
        mPaint.setShader(null);
        mPaint.setColor(mInactiveOutline);
        mPaint.setAlpha(((mInactiveOutline >>> 24) * alpha + 127) / 255);
        mPaint.setStrokeWidth(2f);
        c.drawPath(mOuter, mPaint);
        c.restoreToCount(save);
    }

    /**
     * Alloy's slider: the sunk well along the whole track, lit from below and washed with satin
     * across the track, so the part left unfilled is the tile's shade wherever the value stands,
     * and the raised active face over it up to the value, cut square there.
     */
    private void bevelTrack(Canvas c, float w, float h, boolean vertical, boolean rtl,
            float fraction, float radius, int activeFace, boolean enabled, boolean thumbless) {
        float l = 0f;
        float t = 0f;
        float r = w;
        float b = h;
        if (vertical) t = h * (1 - fraction);
        else if (rtl) l = w * (1 - fraction);
        else r = w * fraction;
        if (enabled) {
            int well = mRoles.panel;
            int satinFrom = 0;
            int satinTo = 0;
            if (mSatin > 0f) {
                satinFrom = ContrastSafeSatinDrawable.endpoint(well, mRoles.text, Color.WHITE,
                        mSatin);
                satinTo = ContrastSafeSatinDrawable.endpoint(well, mRoles.text, Color.BLACK,
                        mSatin);
            }
            mSatinAcross = vertical ? SATIN_ACROSS_VERTICAL : SATIN_ACROSS_HORIZONTAL;
            bevelFace(c, w, h, well, mInactiveShade, mInactiveLight, satinFrom, satinTo,
                    mInactiveOutline, radius);
            mSatinAcross = SATIN_CORNERS;
            int save = c.save();
            c.clipRect(l, t, r, b);
            bevelFace(c, w, h, activeFace, mActiveLight, mActiveShade, 0, 0, mActiveOutline,
                    radius);
            c.restoreToCount(save);
        } else {
            bevelFace(c, w, h, mRoles.disabledTrack, 0, 0, 0, 0, mInactiveOutline, radius);
            int save = c.save();
            c.clipRect(l, t, r, b);
            bevelFace(c, w, h, mRoles.disabledControl, 0, 0, 0, 0, mInactiveOutline, radius);
            c.restoreToCount(save);
        }
        if (thumbless && fraction > 0f && fraction < 1f) {
            // The lit face's outline across its end, which the knob would cover.
            float rim = 1f;
            float half = rim / 2f;
            int save = c.save();
            mRect.set(0f, 0f, w, h);
            mInner.reset();
            mInner.addRoundRect(mRect, radius, radius, Path.Direction.CW);
            c.clipPath(mInner);
            mPaint.setShader(null);
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(rim);
            mPaint.setColor(enabled ? mActiveOutline : mInactiveOutline);
            if (vertical) c.drawLine(0f, t + half, w, t + half, mPaint);
            else if (rtl) c.drawLine(l + half, 0f, l + half, h, mPaint);
            else c.drawLine(r - half, 0f, r - half, h, mPaint);
            c.restoreToCount(save);
        }
    }

    /**
     * One bevelled face: {@code fill}, a rim lit from {@code light} at the top to {@code shade},
     * {@code fill} or its satin inside the rim, and the {@code outline}. A face without light
     * ({@code light} and {@code shade} both 0) is flat; without satin, both satin ends are 0.
     */
    private void bevelFace(Canvas c, float w, float h, int fill, int light, int shade,
            int satinFrom, int satinTo, int outline, float radius) {
        float rim = 1f;
        mPaint.setShader(null);
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(fill);
        mRect.set(0f, 0f, w, h);
        c.drawRoundRect(mRect, radius, radius, mPaint);
        if (light != 0 || shade != 0) {
            mPaint.setColor(Color.BLACK);
            mPaint.setShader(new LinearGradient(0f, 0f, 0f, h, light, shade,
                    Shader.TileMode.CLAMP));
            c.drawRoundRect(mRect, radius, radius, mPaint);
            mRect.set(rim, rim, rim + Math.max(w - 2f * rim, 0f), rim + Math.max(h - 2f * rim, 0f));
            float inner = Math.max(radius - rim, 0f);
            if (satinFrom != 0 || satinTo != 0) {
                float x0 = mSatinAcross == SATIN_ACROSS_HORIZONTAL ? 0f : w - rim;
                float y0 = mSatinAcross == SATIN_ACROSS_VERTICAL ? 0f : rim;
                float x1 = mSatinAcross == SATIN_ACROSS_HORIZONTAL ? 0f : rim;
                float y1 = mSatinAcross == SATIN_ACROSS_VERTICAL ? 0f : h - rim;
                mPaint.setShader(new LinearGradient(x0, y0, x1, y1, satinFrom, satinTo,
                        Shader.TileMode.CLAMP));
            } else {
                mPaint.setShader(null);
                mPaint.setColor(fill);
            }
            c.drawRoundRect(mRect, inner, inner, mPaint);
            mPaint.setShader(null);
        }
        float half = rim / 2f;
        mRect.set(half, half, w - half, h - half);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(rim);
        mPaint.setColor(outline);
        float corner = Math.max(radius - half, 0f);
        c.drawRoundRect(mRect, corner, corner, mPaint);
    }

    /**
     * Atmos's Lumen Dual-Halo: a satin body, a soft halo bloom band inside the edge framed by a
     * fine inner halo, and a crisp accent-tinted rim, white when on.
     */
    private void lumenHalo(Canvas c, float w, float h, float[] radii, int face, int ink,
            boolean on, boolean enabled) {
        face = ColorUtils.setAlphaComponent(face, 255);
        int edge = mRoles.boundary;
        int bodyTop = face;
        int bloomTop;
        int bloomBottom;
        int haloTop;
        int haloBottom;
        int rimTop;
        int rimBottom;
        if (!enabled) {
            bloomTop = ColorUtils.setAlphaComponent(edge, 0x22);
            bloomBottom = ColorUtils.setAlphaComponent(edge, 0x10);
            haloTop = ColorUtils.blendARGB(face, edge, .24f);
            haloBottom = ColorUtils.blendARGB(face, edge, .16f);
            rimTop = ColorUtils.blendARGB(face, edge, .34f);
            rimBottom = ColorUtils.blendARGB(face, edge, .24f);
        } else if (on) {
            bodyTop = ContrastSafeSatinDrawable.endpoint(face, ink, Color.WHITE, .18f);
            bloomTop = 0x48FFFFFF;
            bloomBottom = 0x24FFFFFF;
            haloTop = ColorUtils.blendARGB(face, Color.WHITE, .56f);
            haloBottom = ColorUtils.blendARGB(face, Color.WHITE, .26f);
            rimTop = ColorUtils.blendARGB(face, Color.WHITE, .80f);
            rimBottom = ColorUtils.blendARGB(face, Color.WHITE, .48f);
        } else {
            int bloom = ColorUtils.blendARGB(mRoles.chip, mRoles.accent, .35f);
            bloomTop = ColorUtils.setAlphaComponent(bloom, 0x62);
            bloomBottom = ColorUtils.setAlphaComponent(bloom, 0x2E);
            haloTop = ColorUtils.blendARGB(face, mRoles.accent, .38f);
            haloBottom = ColorUtils.blendARGB(face, edge, .30f);
            rimTop = ColorUtils.blendARGB(ColorUtils.blendARGB(face, mRoles.accent, .34f),
                    Color.WHITE, .38f);
            rimBottom = ColorUtils.blendARGB(face, edge, .48f);
        }
        float step = Math.min(w, h) >= 48f ? 4.5f : 3f;
        float bottom = Math.max(h, 1f);
        int save = c.save();
        c.clipPath(outline(mOuter, w, h, radii, 0f));
        shaded(c, mOuter, Paint.Style.FILL, 0f,
                new LinearGradient(0f, 0f, 0f, bottom, bodyTop, face, Shader.TileMode.CLAMP));
        shaded(c, mOuter, Paint.Style.STROKE, 2f * step, new LinearGradient(0f, 0f, 0f, bottom,
                bloomTop, bloomBottom, Shader.TileMode.CLAMP));
        shaded(c, outline(mInner, w, h, radii, step), Paint.Style.STROKE, 1.25f,
                new LinearGradient(0f, step, 0f, Math.max(h - step, step + 1f), haloTop,
                        haloBottom, Shader.TileMode.CLAMP));
        shaded(c, mOuter, Paint.Style.STROKE, 3f, new LinearGradient(0f, 0f, 0f, bottom, rimTop,
                rimBottom, Shader.TileMode.CLAMP));
        c.restoreToCount(save);
    }

    /** Atmos's media card edge over its artwork: the chip's bloom, the inner halo and the rim. */
    private void lumenHaloRim(Canvas c, float w, float h, float[] radii) {
        int save = c.save();
        c.clipPath(outline(mOuter, w, h, radii, 0f));
        shaded(c, mOuter, Paint.Style.STROKE, 9f, new LinearGradient(0f, 0f, 0f, h,
                ColorUtils.setAlphaComponent(mRoles.chip, 92),
                ColorUtils.setAlphaComponent(mRoles.chip, 41), Shader.TileMode.CLAMP));
        shaded(c, outline(mInner, w, h, radii, 4.5f), Paint.Style.STROKE, 1.25f,
                new LinearGradient(0f, 0f, 0f, h, ColorUtils.setAlphaComponent(mRoles.accent, 140),
                        ColorUtils.setAlphaComponent(mRoles.boundary, 115),
                        Shader.TileMode.CLAMP));
        shaded(c, mOuter, Paint.Style.STROKE, 3f, new LinearGradient(0f, 0f, 0f, h, 0x99FFFFFF,
                ColorUtils.setAlphaComponent(mRoles.accent, 166), Shader.TileMode.CLAMP));
        c.restoreToCount(save);
    }

    /** Atmos's View panel: the bloom, the inner halo and the rim over the native fill. */
    private void lumenHaloPanel(Canvas c, float w, float h, float[] radii, int base, int alpha) {
        int bloom = ColorUtils.blendARGB(mRoles.chip, mRoles.accent, .35f);
        float step = 4.5f;
        int save = c.save();
        c.clipPath(outline(mOuter, w, h, radii, 0f));
        mPaint.setColor(Color.BLACK);
        mPaint.setAlpha(alpha);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(2f * step);
        mPaint.setShader(new LinearGradient(0f, 0f, 0f, h,
                ColorUtils.setAlphaComponent(bloom, 0x58),
                ColorUtils.setAlphaComponent(bloom, 0x28), Shader.TileMode.CLAMP));
        c.drawPath(mOuter, mPaint);
        mPaint.setStrokeWidth(1.25f);
        mPaint.setShader(new LinearGradient(0f, step, 0f, Math.max(h - step, step),
                ColorUtils.blendARGB(base, mRoles.accent, .38f),
                ColorUtils.blendARGB(base, mRoles.boundary, .30f), Shader.TileMode.CLAMP));
        c.drawPath(outline(mInner, w, h, radii, step), mPaint);
        mPaint.setStrokeWidth(3f);
        mPaint.setShader(new LinearGradient(0f, 0f, 0f, h,
                ColorUtils.blendARGB(ColorUtils.blendARGB(base, mRoles.accent, .34f), Color.WHITE,
                        .38f),
                ColorUtils.blendARGB(base, mRoles.boundary, .48f), Shader.TileMode.CLAMP));
        c.drawPath(mOuter, mPaint);
        mPaint.setShader(null);
        c.restoreToCount(save);
    }

    /**
     * Channel's Chambers: a satin body inside a contour rim and a top glint. A square tile carries
     * a recessed ring around its glyph, as round as the tile's corner carried in to it and never
     * squarer than a control; a wide tile without a target of its own, a recessed leading chamber
     * behind a seam. The satin lights the top left corner and fades into the face by the middle,
     * so from there on the body is the neutral the slider's track and the panels share.
     */
    private void chambers(Canvas c, float w, float h, float[] radii, int face, int ink,
            boolean on, boolean enabled, boolean innerTarget, boolean rtl) {
        face = ColorUtils.setAlphaComponent(face, 255);
        int edge = mRoles.boundary;
        int light = face;
        int chamber = face;
        int outerRim;
        int glint;
        int conduitTop;
        int conduitBottom;
        if (!enabled) {
            outerRim = ColorUtils.blendARGB(face, edge, .28f);
            glint = ColorUtils.blendARGB(face, Color.WHITE, .10f);
            conduitTop = ColorUtils.blendARGB(face, edge, .30f);
            conduitBottom = ColorUtils.blendARGB(face, Color.WHITE, .10f);
        } else {
            light = ContrastSafeSatinDrawable.endpoint(face, ink, Color.WHITE, on ? .14f : .12f);
            chamber = ContrastSafeSatinDrawable.endpoint(face, ink, Color.BLACK,
                    on ? .22f : .20f);
            if (on) {
                outerRim = ColorUtils.blendARGB(face, Color.WHITE, .44f);
                glint = ColorUtils.blendARGB(face, Color.WHITE, .54f);
                conduitTop = ColorUtils.blendARGB(face, Color.WHITE, .58f);
                conduitBottom = ColorUtils.blendARGB(face, Color.BLACK, .24f);
            } else {
                outerRim = ColorUtils.blendARGB(face, edge, .46f);
                glint = ColorUtils.blendARGB(face, Color.WHITE, .24f);
                conduitTop = ColorUtils.blendARGB(face, edge, .52f);
                conduitBottom = ColorUtils.blendARGB(face, Color.WHITE, .22f);
            }
        }
        float min = Math.min(w, h);
        boolean squareWell = !innerTarget && Math.abs(w - h) <= min * .22f && min >= 46f;
        boolean splitChamber = !innerTarget && !squareWell && h >= 52f && h <= 96f
                && w >= h * 1.65f && w <= h * 3.4f;
        int save = c.save();
        c.clipPath(outline(mOuter, w, h, radii, 0f));
        shaded(c, mOuter, Paint.Style.FILL, 0f,
                new LinearGradient(0f, 0f, w / 2f, h / 2f, light, face, Shader.TileMode.CLAMP));
        if (squareWell) {
            float ring = min * .30f;
            float corner = Math.min(
                    Math.max(mControlCorner, Math.min(radii[0], min / 2f) - (min / 2f - ring)),
                    ring);
            float shadow = Math.max(ring - 1.25f, 1f);
            float shadowCorner = Math.max(corner - (ring - shadow), 0f);
            float cx = w / 2f;
            float cy = h / 2f;
            mPaint.setShader(null);
            mPaint.setStyle(Paint.Style.FILL);
            mPaint.setColor(chamber);
            c.drawRoundRect(cx - ring, cy - ring, cx + ring, cy + ring, corner, corner, mPaint);
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(2.5f);
            mPaint.setColor(0x33000000);
            c.drawRoundRect(cx - shadow, cy - shadow, cx + shadow, cy + shadow, shadowCorner,
                    shadowCorner, mPaint);
            mPaint.setStrokeWidth(1.5f);
            mPaint.setColor(Color.BLACK);
            mPaint.setShader(new LinearGradient(0f, cy - ring, 0f, cy + ring, conduitTop,
                    conduitBottom, Shader.TileMode.CLAMP));
            c.drawRoundRect(cx - ring, cy - ring, cx + ring, cy + ring, corner, corner, mPaint);
            mPaint.setShader(null);
        } else if (splitChamber) {
            float width = Math.min(60f, w * .38f);
            float seam = rtl ? w - width : width;
            float left = rtl ? w - width : 0f;
            mPaint.setShader(null);
            mPaint.setStyle(Paint.Style.FILL);
            mPaint.setColor(chamber);
            c.drawRect(left, 0f, left + width, h, mPaint);
            float shadowX = rtl ? seam + 1.25f : seam - 1.25f;
            mPaint.setStrokeWidth(2.5f);
            mPaint.setColor(0x2E000000);
            c.drawLine(shadowX, 0f, shadowX, h, mPaint);
            mPaint.setStrokeWidth(1.5f);
            mPaint.setColor(Color.BLACK);
            mPaint.setShader(new LinearGradient(0f, 0f, 0f, h, conduitTop, conduitBottom,
                    Shader.TileMode.CLAMP));
            c.drawLine(seam, 0f, seam, h, mPaint);
            mPaint.setShader(null);
        }
        // The outer half of each stroke is clipped; its inner half is the rim.
        shaded(c, mOuter, Paint.Style.STROKE, 2f, new LinearGradient(0f, 0f, 0f, h * .45f, glint,
                Color.TRANSPARENT, Shader.TileMode.CLAMP));
        stroke(c, mOuter, outerRim, 3f);
        c.restoreToCount(save);
    }

    /** Channel's media card edge over its artwork: the top glint and the contour. */
    private void chambersRim(Canvas c, float w, float h, float[] radii) {
        int save = c.save();
        c.clipPath(outline(mOuter, w, h, radii, 0f));
        shaded(c, mOuter, Paint.Style.STROKE, 2f, new LinearGradient(0f, 0f, 0f, h / 2f,
                0x42FFFFFF, Color.TRANSPARENT, Shader.TileMode.CLAMP));
        stroke(c, mOuter, mRoles.boundary, 3f);
        c.restoreToCount(save);
    }

    /** Channel's View panel: the top glint and the contour over the native fill. */
    private void chambersPanel(Canvas c, float w, float h, float[] radii, int base, int alpha) {
        int edge = ColorUtils.blendARGB(base, mRoles.boundary, .46f);
        int save = c.save();
        c.clipPath(outline(mOuter, w, h, radii, 0f));
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(2f);
        mPaint.setColor(Color.BLACK);
        mPaint.setAlpha(alpha);
        mPaint.setShader(new LinearGradient(0f, 0f, 0f, h / 2f,
                ColorUtils.blendARGB(base, Color.WHITE, .24f), 0x00FFFFFF,
                Shader.TileMode.CLAMP));
        c.drawPath(mOuter, mPaint);
        mPaint.setShader(null);
        mPaint.setColor(edge);
        mPaint.setAlpha(((edge >>> 24) * alpha + 127) / 255);
        mPaint.setStrokeWidth(3f);
        c.drawPath(mOuter, mPaint);
        c.restoreToCount(save);
    }

    /**
     * Dashboard glass's own face: one coat with a reflective upper face, and a unified perimeter
     * gradient border that carries the top neutral light smoothly into the edge. Lit, disabled or
     * solid it is opaque; a well keeps only part of the coat's transparency. {@code path} is the
     * face's outline, {@code h} the height its light spans.
     */
    private void glass(Canvas c, Path path, float h, int face, int ink, boolean on,
            boolean enabled, boolean well) {
        glass(c, path, 0f, h, face, ink, on, enabled, well);
    }

    private void glass(Canvas c, Path path, float top, float bottom, int face, int ink, boolean on,
            boolean enabled, boolean well) {
        boolean solid = mRoles.solid;
        float opacity = on || solid || !enabled ? 1f
                : 1f - (1f - mRoles.coat) * (well ? mWellShare : 1f);
        int body = ColorUtils.setAlphaComponent(
                on || !enabled ? face : well ? mRoles.inset : mRoles.panel,
                Math.round(opacity * 255f));
        float end = Math.max(top + 1f, bottom);
        int save = c.save();
        c.clipPath(path);
        if (solid || !enabled) {
            fill(c, path, body);
        } else {
            int reflect = reflectiveFace(body, ink, mRoles.page, mRoles.reflection);
            shaded(c, path, Paint.Style.FILL, 0f, new LinearGradient(0f, top, 0f, end,
                    new int[] {reflect, body, body}, new float[] {0f, .34f, 1f},
                    Shader.TileMode.CLAMP));
        }
        // The outer half of the stroke is clipped; its inner half is one unified gradient border.
        glassBorder(c, path, top, end, !solid && enabled, 255);
        c.restoreToCount(save);
    }

    /**
     * One unified perimeter border along {@code path} (already clipped): top neutral light
     * composited over {@code mRoles.edge}, fading smoothly into {@code mRoles.edge} halfway down.
     */
    private void glassBorder(Canvas c, Path path, float top, float bottom, boolean lit, int alpha) {
        if (lit && mRoles.glint > 0f) {
            int glint = ColorUtils.setAlphaComponent(Color.WHITE, Math.round(mRoles.glint * 255f));
            int topRim = ColorUtils.compositeColors(glint, mRoles.edge);
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(2f);
            mPaint.setColor(Color.BLACK);
            mPaint.setAlpha(alpha);
            mPaint.setShader(new LinearGradient(0f, top, 0f, Math.max(top + 1f, bottom),
                    new int[] {topRim, mRoles.edge, mRoles.edge}, new float[] {0f, .5f, 1f},
                    Shader.TileMode.CLAMP));
            c.drawPath(path, mPaint);
            mPaint.setShader(null);
            mPaint.setAlpha(255);
        } else {
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(2f);
            mPaint.setShader(null);
            mPaint.setColor(mRoles.edge);
            mPaint.setAlpha(((mRoles.edge >>> 24) * alpha + 127) / 255);
            c.drawPath(path, mPaint);
            mPaint.setAlpha(255);
        }
    }

    /**
     * {@code face} washed toward white by up to {@code strength}, as far as {@code ink} keeps its
     * contrast tier on it over {@code backdrop}. The face keeps its alpha.
     */
    private static int reflectiveFace(int face, int ink, int backdrop, float strength) {
        int background = ColorUtils.setAlphaComponent(backdrop, 255);
        int foreground = ColorUtils.setAlphaComponent(ink, 255);
        int base = ColorUtils.compositeColors(face, background);
        boolean label = AlphaPalette.isLabelInk(foreground);
        double actual = contrast(label, foreground, base);
        double floor = actual;
        for (double tier : label ? new double[] {75.0, 67.5, 54.0}
                : new double[] {7.0, 5.5, 4.5, 3.5, 3.0}) {
            if (actual >= tier) {
                floor = tier;
                break;
            }
        }
        boolean red = AlphaPalette.isRed(base);
        int opaque = ColorUtils.setAlphaComponent(face, 255);
        for (int step = (int) (255 * strength); step > 0; step--) {
            int blended = ColorUtils.blendARGB(opaque, Color.WHITE, step / 255f);
            if (red && !AlphaPalette.isRed(blended)) continue;
            int candidate = ColorUtils.setAlphaComponent(blended, Color.alpha(face));
            if (contrast(label, foreground, ColorUtils.compositeColors(candidate, background))
                    >= floor) {
                return candidate;
            }
        }
        return face;
    }

    private static double contrast(boolean label, int foreground, int background) {
        return label ? AlphaPalette.fillLabelContrast(foreground, background)
                : ColorUtils.calculateContrast(foreground, background);
    }

    /** Dashboard glass's media card edge over its artwork: one unified gradient rim. */
    private void glassRim(Canvas c, float h) {
        int save = c.save();
        c.clipPath(mOuter);
        glassBorder(c, mOuter, 0f, h, !mRoles.solid, 255);
        c.restoreToCount(save);
    }

    /**
     * Dashboard glass's View panel, whose blur and veil the consumer owns: one unified gradient
     * border at the drawable's alpha.
     */
    private void glassPanel(Canvas c, float w, float h, float[] radii, int alpha) {
        int save = c.save();
        c.clipPath(outline(mOuter, w, h, radii, 0f));
        glassBorder(c, mOuter, 0f, h, !mRoles.solid, alpha);
        c.restoreToCount(save);
    }

    /** {@code path} in {@code shader}, opaque: a stroke of {@code width}, or a fill. */
    private void shaded(Canvas c, Path path, Paint.Style style, float width, Shader shader) {
        mPaint.setStyle(style);
        mPaint.setStrokeWidth(width);
        mPaint.setColor(Color.BLACK);
        mPaint.setShader(shader);
        c.drawPath(path, mPaint);
        mPaint.setShader(null);
    }

    /**
     * Filament's Concentric Twin-Filament: a solid body (the accent when on), a 2dp outer border,
     * and a fine filament ring inset by a body-colored gap.
     */
    private void twinContour(Canvas c, float w, float h, float[] radii, int face, boolean on,
            boolean enabled) {
        face = ColorUtils.setAlphaComponent(face, 255);
        int body = face;
        int border;
        int filament;
        float filamentWidth = 1f;
        if (!enabled) {
            border = ColorUtils.blendARGB(face, mRoles.boundary, .30f);
            filament = ColorUtils.blendARGB(face, mRoles.boundary, .18f);
        } else if (on) {
            body = mRoles.accent;
            border = ColorUtils.blendARGB(mRoles.accent, Color.WHITE, .60f);
            filament = 0x6BFFFFFF;
            filamentWidth = 1.5f;
        } else {
            border = ColorUtils.blendARGB(mRoles.boundary, mRoles.accent, .28f);
            filament = ColorUtils.blendARGB(mRoles.line, Color.TRANSPARENT, .35f);
        }
        float gap = Math.min(w, h) >= 48f ? 4.5f : 3.5f;
        int save = c.save();
        c.clipPath(outline(mOuter, w, h, radii, 0f));
        fill(c, mOuter, body);
        stroke(c, outline(mInner, w, h, radii, gap), filament, filamentWidth);
        // Clipped, a double-width stroke leaves exactly its width inside.
        stroke(c, mOuter, border, 4f);
        c.restoreToCount(save);
    }

    /** Filament's media card edge over its artwork: the border and filament, no body. */
    private void twinContourRim(Canvas c, float w, float h, float[] radii) {
        int save = c.save();
        c.clipPath(outline(mOuter, w, h, radii, 0f));
        stroke(c, outline(mInner, w, h, radii, 4.5f),
                ColorUtils.blendARGB(mRoles.line, Color.TRANSPARENT, .35f), 1.25f);
        stroke(c, mOuter, ColorUtils.blendARGB(mRoles.boundary, mRoles.accent, .28f), 4f);
        c.restoreToCount(save);
    }

    /**
     * Dashboard's Cockpit: a solid body with a light along its top, a shade along its bottom and
     * a 1.5dp rim. A tile without labels also gets a chamber around its glyph, as round as the
     * tile's corner carried in to it and never squarer than a control.
     */
    private void cockpit(Canvas c, float w, float h, float[] radii, int face, int ink, boolean on,
            boolean enabled, boolean iconTile) {
        face = ColorUtils.setAlphaComponent(face, 255);
        int edge = mRoles.boundary;
        int topBevel;
        int bottomBevel;
        int outerRim;
        int chamber;
        int chamberRim;
        if (!enabled) {
            topBevel = 0x18FFFFFF;
            bottomBevel = 0x22000000;
            outerRim = ColorUtils.blendARGB(face, edge, .25f);
            chamber = face;
            chamberRim = ColorUtils.blendARGB(face, edge, .20f);
        } else if (on) {
            topBevel = 0x73FFFFFF;
            bottomBevel = 0x59000000;
            outerRim = 0x4DFFFFFF;
            // The study's 18% white, as far as the glyph on it keeps its contrast tier.
            chamber = ContrastSafeSatinDrawable.endpoint(face, ink, Color.WHITE, .18f);
            chamberRim = 0x6BFFFFFF;
        } else {
            topBevel = 0x38FFFFFF;
            bottomBevel = 0x52000000;
            outerRim = ColorUtils.setAlphaComponent(edge, 140);
            chamber = mRoles.inset;
            chamberRim = mRoles.line;
        }
        int save = c.save();
        c.clipPath(outline(mOuter, w, h, radii, 0f));
        fill(c, mOuter, face);
        if (iconTile) {
            float min = Math.min(w, h);
            // A small tile keeps a margin of its own face around the chamber.
            float size = Math.min(42f, min * .66f);
            float r = Math.min(
                    Math.max(mControlCorner, Math.min(radii[0], min / 2f) - (min - size) / 2f),
                    size / 2f);
            float left = (w - size) / 2f;
            float top = (h - size) / 2f;
            mPaint.setShader(null);
            mPaint.setStyle(Paint.Style.FILL);
            mPaint.setColor(chamber);
            c.drawRoundRect(left, top, left + size, top + size, r, r, mPaint);
            float rim = 1.5f;
            float inner = Math.max(r - rim / 2f, 0f);
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(rim);
            mPaint.setColor(chamberRim);
            c.drawRoundRect(left + rim / 2f, top + rim / 2f, left + size - rim / 2f,
                    top + size - rim / 2f, inner, inner, mPaint);
        }
        // The outer half of the stroke is clipped; its inner half is one unified bevelled rim.
        perimeterBevels(c, mOuter, h, Math.max(radii[0], radii[1]), topBevel, bottomBevel,
                outerRim, 255);
        c.restoreToCount(save);
    }

    /** Dashboard's media card edge over its artwork: one unified bevelled rim. */
    private void cockpitRim(Canvas c, float w, float h, float[] radii) {
        int save = c.save();
        c.clipPath(outline(mOuter, w, h, radii, 0f));
        perimeterBevels(c, mOuter, h, Math.max(radii[0], radii[1]), 0x38FFFFFF, 0x52000000,
                ColorUtils.setAlphaComponent(mRoles.boundary, 140), 255);
        c.restoreToCount(save);
    }

    /** Dashboard's View panel: one unified bevelled rim over the native fill. */
    private void cockpitPanel(Canvas c, float w, float h, float[] radii, int alpha) {
        int save = c.save();
        c.clipPath(outline(mOuter, w, h, radii, 0f));
        perimeterBevels(c, mOuter, h, Math.max(radii[0], radii[1]), 0x38FFFFFF, 0x52000000,
                ColorUtils.setAlphaComponent(mRoles.boundary, 140), alpha);
        c.restoreToCount(save);
    }

    /**
     * A unified 1.5dp inner perimeter gradient stroke following {@code outline}: top light
     * composited over {@code rim}, fading smoothly into {@code rim} and then bottom shade.
     */
    private void perimeterBevels(Canvas c, Path outline, float h, float corner, int light,
            int shade, int rim, int alpha) {
        float span = Math.max(1f, h);
        float reach = Math.min(span * .42f, Math.max(8f, corner)) / span;
        int topColor = ColorUtils.compositeColors(light, rim);
        int botColor = ColorUtils.compositeColors(shade, rim);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(3f);
        mPaint.setColor(Color.BLACK);
        mPaint.setAlpha(alpha);
        mPaint.setShader(new LinearGradient(0f, 0f, 0f, span,
                new int[] {topColor, rim, rim, botColor},
                new float[] {0f, reach, 1f - reach, 1f},
                Shader.TileMode.CLAMP));
        c.drawPath(outline, mPaint);
        mPaint.setShader(null);
        mPaint.setAlpha(255);
    }

    /**
     * A QS slider's track at {@code fraction}. Filament's and Dashboard glass's split around a
     * thumb at {@code split}; when {@code thumbless}, they stay one continuous rounded track
     * parted cleanly at {@code split}. The others fill a conduit inside a sunk well.
     */
    void drawTrack(Canvas c, int d, float w, float h, boolean vertical, boolean rtl,
            float fraction, float split, float cut, float outer, float inside, float minSegment,
            int activeFace, int inactiveFace, int activeInk, boolean enabled, boolean thumbless) {
        if (d == 70) {
            if (thumbless) {
                glassContinuous(c, w, h, vertical, rtl, fraction, outer, activeFace, inactiveFace,
                        activeInk, enabled);
                return;
            }
            boolean reversed = vertical || rtl;
            float length = vertical ? h : w;
            glassSegment(c, w, h, vertical, 0f, clamp(split - cut, 0f, length), !reversed, true,
                    outer, inside, minSegment, activeFace, inactiveFace, activeInk, enabled);
            glassSegment(c, w, h, vertical, clamp(split + cut, 0f, length), length, reversed,
                    false, outer, inside, minSegment, activeFace, inactiveFace, activeInk,
                    enabled);
        } else if (d == 50) {
            if (thumbless) {
                filamentContinuous(c, w, h, vertical, rtl, fraction, outer, activeFace,
                        inactiveFace, enabled);
                return;
            }
            boolean reversed = vertical || rtl;
            float length = vertical ? h : w;
            segment(c, w, h, vertical, 0f, clamp(split - cut, 0f, length), !reversed, true,
                    outer, inside, minSegment, activeFace, inactiveFace, enabled);
            segment(c, w, h, vertical, clamp(split + cut, 0f, length), length, reversed, false,
                    outer, inside, minSegment, activeFace, inactiveFace, enabled);
        } else if (d == 10 || d == 30 || d == 40 || d == 60) {
            conduit(c, w, h, vertical, rtl, fraction, outer, activeFace, inactiveFace, enabled,
                    thumbless);
        } else if (d == 20) {
            bevelTrack(c, w, h, vertical, rtl, fraction, outer, activeFace, enabled, thumbless);
        } else {
            throw new IllegalArgumentException("No own slider for design " + d);
        }
    }

    /**
     * Terrace's slider, also Channel's, Atmos's and Dashboard's: a sunk well with a rim, and the
     * value as a satin conduit inside it, with its own lit rim.
     */
    private void conduit(Canvas c, float w, float h, boolean vertical, boolean rtl,
            float fraction, float radius, int activeFace, int inactiveFace, boolean enabled,
            boolean thumbless) {
        mPaint.setShader(null);
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(inactiveFace);
        mRect.set(0f, 0f, w, h);
        c.drawRoundRect(mRect, radius, radius, mPaint);
        float rim = 1.5f;
        mRect.set(rim / 2f, rim / 2f, rim / 2f + Math.max(w - rim, 0f),
                rim / 2f + Math.max(h - rim, 0f));
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(rim);
        mPaint.setColor(ColorUtils.blendARGB(mRoles.panel, mRoles.boundary,
                enabled ? .55f : .28f));
        float wellCorner = Math.max(radius - rim / 2f, 0f);
        c.drawRoundRect(mRect, wellCorner, wellCorner, mPaint);
        float inset = 4f;
        float innerW = Math.max(w - 2f * inset, 0f);
        float innerH = Math.max(h - 2f * inset, 0f);
        float innerRadius = Math.max(radius - inset, 3f);
        int save = c.save();
        mInner.reset();
        mRect.set(inset, inset, w - inset, h - inset);
        mInner.addRoundRect(mRect, innerRadius, innerRadius, Path.Direction.CW);
        c.clipPath(mInner);
        if (vertical) {
            c.clipRect(inset, h - inset - innerH * fraction, w - inset, h - inset);
        } else if (rtl) {
            c.clipRect(w - inset - innerW * fraction, inset, w - inset, h - inset);
        } else {
            c.clipRect(inset, inset, inset + innerW * fraction, h - inset);
        }
        mRect.set(inset, inset, inset + innerW, inset + innerH);
        if (enabled) {
            mPaint.setStyle(Paint.Style.FILL);
            mPaint.setColor(Color.BLACK);
            mPaint.setShader(new LinearGradient(0f, 0f, 0f, h,
                    ContrastSafeSatinDrawable.endpoint(activeFace, mRoles.onControl, Color.WHITE,
                            .18f),
                    ContrastSafeSatinDrawable.endpoint(activeFace, mRoles.onControl, Color.BLACK,
                            .18f),
                    Shader.TileMode.CLAMP));
            c.drawRoundRect(mRect, innerRadius, innerRadius, mPaint);
            float line = 1f;
            mRect.set(inset + line / 2f, inset + line / 2f,
                    inset + line / 2f + Math.max(innerW - line, 0f),
                    inset + line / 2f + Math.max(innerH - line, 0f));
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(line);
            mPaint.setShader(new LinearGradient(0f, inset, 0f, h - inset, 0x66FFFFFF, 0x26000000,
                    Shader.TileMode.CLAMP));
            float lineCorner = Math.max(innerRadius - line / 2f, 0f);
            c.drawRoundRect(mRect, lineCorner, lineCorner, mPaint);
            if (thumbless && fraction > 0f && fraction < 1f) {
                // The conduit's own line across its end, which a thumb would cover.
                float half = line / 2f;
                if (vertical) {
                    float y = h - inset - innerH * fraction + half;
                    c.drawLine(inset, y, w - inset, y, mPaint);
                } else {
                    float x = rtl ? w - inset - innerW * fraction + half
                            : inset + innerW * fraction - half;
                    c.drawLine(x, inset, x, h - inset, mPaint);
                }
            }
            mPaint.setShader(null);
        } else {
            mPaint.setStyle(Paint.Style.FILL);
            mPaint.setColor(activeFace);
            c.drawRoundRect(mRect, innerRadius, innerRadius, mPaint);
        }
        c.restoreToCount(save);
    }

    /**
     * Dashboard glass's segment: the glass face, its upper light and gradient border spanning this
     * segment's own vertical bounds so both vertical segments receive top light.
     */
    private void glassSegment(Canvas c, float w, float h, boolean vertical, float start,
            float end, boolean active, boolean atStart, float outer, float inside,
            float minSegment, int activeFace, int inactiveFace, int activeInk, boolean enabled) {
        if (end - start < minSegment) return;
        float segTop = vertical ? start : 0f;
        float segBottom = vertical ? end : h;
        Path path = SplitTrackPath.create(vertical ? 0f : start, segTop,
                vertical ? w : end, segBottom, Math.min(outer, Math.min(w, h) / 2f),
                inside, vertical, atStart, 0f);
        glass(c, path, segTop, segBottom, active ? activeFace : inactiveFace,
                active ? activeInk : mRoles.text, active, enabled, false);
    }

    /** Dashboard glass's thumbless track: one rounded outline, parted cleanly without a gap. */
    private void glassContinuous(Canvas c, float w, float h, boolean vertical, boolean rtl,
            float fraction, float outer, int activeFace, int inactiveFace, int activeInk,
            boolean enabled) {
        float corner = Math.min(outer, Math.min(w, h) / 2f);
        mOuter.reset();
        mRect.set(0f, 0f, w, h);
        mOuter.addRoundRect(mRect, corner, corner, Path.Direction.CW);
        boolean solid = mRoles.solid;
        float inactiveOpacity = solid || !enabled ? 1f : mRoles.coat;
        int unlitBody = ColorUtils.setAlphaComponent(
                enabled ? mRoles.panel : inactiveFace, Math.round(inactiveOpacity * 255f));
        int litBody = ColorUtils.setAlphaComponent(activeFace, 255);
        int save = c.save();
        c.clipPath(mOuter);
        // Paint inactive and active coats separately so the active fill never doubles a glass coat.
        float split = vertical ? h * (1f - fraction) : rtl ? w * (1f - fraction) : w * fraction;
        if (fraction < 1f) {
            int half = c.save();
            if (vertical) c.clipRect(0f, 0f, w, split);
            else if (rtl) c.clipRect(0f, 0f, split, h);
            else c.clipRect(split, 0f, w, h);
            if (solid || !enabled) {
                fill(c, mOuter, unlitBody);
            } else {
                int reflect = reflectiveFace(unlitBody, mRoles.text, mRoles.page, mRoles.reflection);
                shaded(c, mOuter, Paint.Style.FILL, 0f, new LinearGradient(0f, 0f, 0f, h,
                        new int[] {reflect, unlitBody, unlitBody}, new float[] {0f, .34f, 1f},
                        Shader.TileMode.CLAMP));
            }
            c.restoreToCount(half);
        }
        if (fraction > 0f) {
            int half = c.save();
            if (vertical) c.clipRect(0f, split, w, h);
            else if (rtl) c.clipRect(split, 0f, w, h);
            else c.clipRect(0f, 0f, split, h);
            if (solid || !enabled) {
                fill(c, mOuter, litBody);
            } else {
                int reflect = reflectiveFace(litBody, activeInk, mRoles.page, mRoles.reflection);
                shaded(c, mOuter, Paint.Style.FILL, 0f, new LinearGradient(0f, 0f, 0f, h,
                        new int[] {reflect, litBody, litBody}, new float[] {0f, .34f, 1f},
                        Shader.TileMode.CLAMP));
            }
            c.restoreToCount(half);
        }
        if (fraction > 0f && fraction < 1f) {
            mPaint.setShader(null);
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(1f);
            mPaint.setColor(mRoles.edge);
            if (vertical) c.drawLine(0f, split, w, split, mPaint);
            else c.drawLine(split, 0f, split, h, mPaint);
        }
        glassBorder(c, mOuter, 0f, h, !solid && enabled, 255);
        c.restoreToCount(save);
    }

    /** Filament's thumbless track: one continuous twin-filament outline parted cleanly at split. */
    private void filamentContinuous(Canvas c, float w, float h, boolean vertical, boolean rtl,
            float fraction, float outer, int activeFace, int inactiveFace, boolean enabled) {
        float corner = Math.min(outer, Math.min(w, h) / 2f);
        mOuter.reset();
        mRect.set(0f, 0f, w, h);
        mOuter.addRoundRect(mRect, corner, corner, Path.Direction.CW);
        float inset = 5.5f;
        mInner.reset();
        boolean hasInner = w > 2f * inset && h > 2f * inset;
        if (hasInner) {
            mRect.set(inset, inset, w - inset, h - inset);
            float innerCorner = Math.max(0f, corner - inset);
            mInner.addRoundRect(mRect, innerCorner, innerCorner, Path.Direction.CW);
        }
        int offBorder = !enabled ? ColorUtils.blendARGB(inactiveFace, mRoles.boundary, .30f)
                : ColorUtils.blendARGB(mRoles.boundary, mRoles.accent, .28f);
        int offFilament = !enabled ? ColorUtils.blendARGB(inactiveFace, mRoles.boundary, .18f)
                : ColorUtils.blendARGB(mRoles.line, Color.TRANSPARENT, .35f);
        int onBorder = !enabled ? ColorUtils.blendARGB(activeFace, mRoles.boundary, .30f)
                : ColorUtils.blendARGB(mRoles.accent, Color.WHITE, .60f);
        int onFilament = !enabled ? ColorUtils.blendARGB(activeFace, mRoles.boundary, .18f)
                : 0x6BFFFFFF;
        float split = vertical ? h * (1f - fraction) : rtl ? w * (1f - fraction) : w * fraction;
        int save = c.save();
        c.clipPath(mOuter);
        if (fraction < 1f) {
            int half = c.save();
            if (vertical) c.clipRect(0f, 0f, w, split);
            else if (rtl) c.clipRect(0f, 0f, split, h);
            else c.clipRect(split, 0f, w, h);
            fill(c, mOuter, inactiveFace);
            stroke(c, mOuter, offBorder, 4f);
            if (hasInner) stroke(c, mInner, offFilament, 1f);
            c.restoreToCount(half);
        }
        if (fraction > 0f) {
            int half = c.save();
            if (vertical) c.clipRect(0f, split, w, h);
            else if (rtl) c.clipRect(split, 0f, w, h);
            else c.clipRect(0f, 0f, split, h);
            fill(c, mOuter, activeFace);
            stroke(c, mOuter, onBorder, 4f);
            if (hasInner) stroke(c, mInner, onFilament, 1.5f);
            c.restoreToCount(half);
        }
        if (fraction > 0f && fraction < 1f) {
            mPaint.setShader(null);
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(1.5f);
            mPaint.setColor(onBorder);
            if (vertical) c.drawLine(0f, split, w, split, mPaint);
            else c.drawLine(split, 0f, split, h, mPaint);
        }
        c.restoreToCount(save);
    }

    /** Filament's segment: its face, a 2dp outer contour and a fine filament inside it. */
    private void segment(Canvas c, float w, float h, boolean vertical, float start, float end,
            boolean active, boolean atStart, float outer, float inside, float minSegment,
            int activeFace, int inactiveFace, boolean enabled) {
        if (end - start < minSegment) return;
        int face = active ? activeFace : inactiveFace;
        int border;
        int filament;
        if (!enabled) {
            border = ColorUtils.blendARGB(face, mRoles.boundary, .30f);
            filament = ColorUtils.blendARGB(face, mRoles.boundary, .18f);
        } else if (active) {
            border = ColorUtils.blendARGB(mRoles.accent, Color.WHITE, .60f);
            filament = 0x6BFFFFFF;
        } else {
            border = ColorUtils.blendARGB(mRoles.boundary, mRoles.accent, .28f);
            filament = ColorUtils.blendARGB(mRoles.line, Color.TRANSPARENT, .35f);
        }
        float l = vertical ? 0f : start;
        float t = vertical ? start : 0f;
        float r = vertical ? w : end;
        float b = vertical ? end : h;
        float corner = Math.min(outer, Math.min(w, h) / 2f);
        Path path = SplitTrackPath.create(l, t, r, b, corner, inside, vertical, atStart, 0f);
        int save = c.save();
        c.clipPath(path);
        fill(c, path, face);
        stroke(c, path, border, 4f);
        Path filamentPath =
                SplitTrackPath.create(l, t, r, b, corner, inside, vertical, atStart, 5.5f);
        if (!filamentPath.isEmpty()) stroke(c, filamentPath, filament, active ? 1.5f : 1f);
        c.restoreToCount(save);
    }

    /**
     * A QS slider's thumb, {@code radius} round; disabled, a plain {@code disabledFace}. Alloy's
     * knob takes {@code edge} as its outline and turns its light over while {@code held};
     * Dashboard glass's key takes it as its edge while enabled.
     */
    void drawThumb(Canvas c, int d, float w, float h, float radius, int disabledFace, int edge,
            boolean enabled, boolean held) {
        boolean capsule = d == 50;
        if (!capsule && d != 10 && d != 20 && d != 30 && d != 40 && d != 60 && d != 70) {
            throw new IllegalArgumentException("No own slider for design " + d);
        }
        radius = Math.min(radius, Math.min(w, h) / 2f);
        if (d == 70) {
            // Dashboard glass's key: white, or disabled, inside a 1dp edge.
            mRect.set(0f, 0f, w, h);
            mPaint.setShader(null);
            mPaint.setStyle(Paint.Style.FILL);
            mPaint.setColor(enabled ? Color.WHITE : disabledFace);
            c.drawRoundRect(mRect, radius, radius, mPaint);
            float rim = 1f;
            mRect.set(rim / 2f, rim / 2f, rim / 2f + Math.max(w - rim, 0f),
                    rim / 2f + Math.max(h - rim, 0f));
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(rim);
            mPaint.setColor(enabled ? edge : mRoles.edge);
            float inner = Math.max(radius - rim / 2f, 0f);
            c.drawRoundRect(mRect, inner, inner, mPaint);
            return;
        }
        if (d == 20) {
            mRect.set(0f, 0f, w, h);
            if (enabled) {
                bevelFace(c, w, h, Color.WHITE, held ? mInactiveShade : mInactiveLight,
                        held ? mInactiveLight : mInactiveShade, 0, 0, edge, radius);
            } else {
                bevelFace(c, w, h, mRoles.disabledControl, 0, 0, 0, 0, mInactiveOutline, radius);
            }
            return;
        }
        mRect.set(0f, 0f, w, h);
        mPaint.setShader(null);
        mPaint.setStyle(Paint.Style.FILL);
        if (!enabled) {
            mPaint.setColor(disabledFace);
            c.drawRoundRect(mRect, radius, radius, mPaint);
            return;
        }
        if (!capsule) {
            conduitThumb(c, w, h, radius);
            return;
        }
        // Filament's capsule: a core lit by a soft halo of itself runs across the track.
        mPaint.setColor(ColorUtils.blendARGB(mRoles.panel, mRoles.control, .45f));
        c.drawRoundRect(mRect, radius, radius, mPaint);
        float border = 2f;
        mRect.set(border / 2f, border / 2f, Math.max(w - border / 2f, border / 2f),
                Math.max(h - border / 2f, border / 2f));
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(border);
        mPaint.setColor(ColorUtils.blendARGB(mRoles.control, Color.WHITE, .65f));
        float inner = Math.max(radius - border / 2f, 0f);
        c.drawRoundRect(mRect, inner, inner, mPaint);
        boolean acrossX = w < h;
        float thin = Math.min(4f, Math.min(w, h) * .4f);
        float along = clamp(Math.max(w, h) * .45f, 10f, 22f);
        float coreW = acrossX ? thin : along;
        float coreH = acrossX ? along : thin;
        float glow = 2f;
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(0x52FFFFFF);
        mRect.set((w - coreW) / 2f - glow, (h - coreH) / 2f - glow, (w + coreW) / 2f + glow,
                (h + coreH) / 2f + glow);
        float round = Math.min(coreW, coreH) / 2f;
        c.drawRoundRect(mRect, round + glow, round + glow, mPaint);
        mPaint.setColor(Color.WHITE);
        mRect.set((w - coreW) / 2f, (h - coreH) / 2f, (w + coreW) / 2f, (h + coreH) / 2f);
        c.drawRoundRect(mRect, round, round, mPaint);
    }

    /** Terrace's thumb: a lit body in a white border, with a white core across the track. */
    private void conduitThumb(Canvas c, float w, float h, float radius) {
        mPaint.setColor(ColorUtils.blendARGB(mRoles.panel, mRoles.control, .70f));
        c.drawRoundRect(mRect, radius, radius, mPaint);
        float border = 2f;
        mRect.set(border / 2f, border / 2f, border / 2f + Math.max(w - border, 0f),
                border / 2f + Math.max(h - border, 0f));
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(border);
        mPaint.setColor(Color.WHITE);
        float inner = Math.max(radius - border / 2f, 0f);
        c.drawRoundRect(mRect, inner, inner, mPaint);
        boolean horizontal = w > h;
        float coreW = horizontal ? clamp(w * .45f, 10f, 18f) : Math.min(4f, w * .4f);
        float coreH = horizontal ? Math.min(4f, h * .4f) : clamp(h * .45f, 10f, 18f);
        float round = Math.min(coreW, coreH) / 2f;
        mPaint.setStyle(Paint.Style.FILL);
        mRect.set((w - coreW) / 2f, (h - coreH) / 2f, (w + coreW) / 2f, (h + coreH) / 2f);
        c.drawRoundRect(mRect, round, round, mPaint);
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    /**
     * The outline inset by {@code inset}, each corner smaller by as much. A shape of its own
     * takes the first corner.
     */
    private Path outline(Path path, float w, float h, float[] radii, float inset) {
        if (mRoles.contour != null) {
            mRoles.contour.inscribe(path, inset, inset, w - inset, h - inset,
                    Math.max(radii[0] - inset, 0f));
            return path;
        }
        path.reset();
        mRect.set(inset, inset, Math.max(w - inset, inset), Math.max(h - inset, inset));
        for (int i = 0; i < 4; i++) {
            float r = Math.max(radii[i] - inset, 0f);
            mRadii[2 * i] = r;
            mRadii[2 * i + 1] = r;
        }
        path.addRoundRect(mRect, mRadii, Path.Direction.CW);
        return path;
    }

    private void fill(Canvas c, Path path, int color) {
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setShader(null);
        mPaint.setColor(color);
        c.drawPath(path, mPaint);
    }

    private void stroke(Canvas c, Path path, int color, float width) {
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setShader(null);
        mPaint.setStrokeWidth(width);
        mPaint.setColor(color);
        c.drawPath(path, mPaint);
    }
}
