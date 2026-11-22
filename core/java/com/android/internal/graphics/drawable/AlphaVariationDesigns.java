/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.internal.graphics.drawable;

import static com.android.internal.graphics.drawable.AlphaVariationSurfaces.CARD;
import static com.android.internal.graphics.drawable.AlphaVariationSurfaces.DIVIDER;
import static com.android.internal.graphics.drawable.AlphaVariationSurfaces.EDGES;
import static com.android.internal.graphics.drawable.AlphaVariationSurfaces.EDGE_BOTTOM;
import static com.android.internal.graphics.drawable.AlphaVariationSurfaces.EDGE_TOP;
import static com.android.internal.graphics.drawable.AlphaVariationSurfaces.FILLED;
import static com.android.internal.graphics.drawable.AlphaVariationSurfaces.NOTIFICATION;
import static com.android.internal.graphics.drawable.AlphaVariationSurfaces.OUTLINED;
import static com.android.internal.graphics.drawable.AlphaVariationSurfaces.WELL;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import com.android.internal.graphics.ColorUtils;

/**
 * The surfaces of one variation, drawn from the palette's roles; see
 * {@link AlphaVariationSurfaces}. Sizes are pixels; the marks are specified in dp.
 */
final class AlphaVariationDesigns {
    private static final int WHITE = Color.WHITE;
    private static final int BLACK = Color.BLACK;

    private final AlphaQsDesigns mRoles;
    private final int mVariation;
    private final float mDensity;
    private final boolean mNight;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mRect = new RectF();
    private final float[] mRadii = new float[8];

    AlphaVariationDesigns(AlphaQsDesigns roles, int variation, float density, boolean night) {
        mRoles = roles;
        mVariation = variation;
        mDensity = density;
        mNight = night;
    }

    int variation() {
        return mVariation;
    }

    /** Whether this variation draws {@code surface}; where it does not, the style's own stays. */
    boolean has(int surface) {
        if (surface == DIVIDER) return mVariation / 10 == 5 || mVariation / 10 == 6;
        return true;
    }

    /**
     * Filament's rows stay open on the page: a row is its leading rule, with no body under its
     * content.
     */
    boolean isOpen(int surface) {
        return surface == CARD && mVariation / 10 == 5;
    }

    /**
     * Dashboard glass keeps the style's own body under its cards, notifications and outlined
     * buttons, for its blur and its coat; this draws the variation's marks over it. Its filled
     * button is the package's lit glass, as the QS button is, not the style's accent.
     */
    boolean keepsOwnBody(int surface) {
        return AlphaQsDesigns.glass(mVariation)
                && (surface == CARD || surface == NOTIFICATION || surface == OUTLINED);
    }

    /** Dashboard's dividers run the group's full width. */
    boolean dividerFullWidth() {
        return mVariation / 10 == 6;
    }

    /** The divider's height, for the painter that places it. */
    float dividerHeight() {
        return (mVariation == 51 ? 3f : 1f) * mDensity;
    }

    /** The colour text and icons take on {@code surface}. */
    int ink(int surface, boolean enabled) {
        final AlphaQsDesigns t = mRoles;
        final int d = mVariation;
        if (surface == FILLED) return t.ink(d, AlphaQsDesigns.BUTTON, true, enabled);
        if (surface == OUTLINED && !enabled) return t.onDisabledTrack;
        if (surface == WELL) {
            switch (d) {
                case 12:
                case 22:
                case 42:
                case 52:
                    return t.mark;
                case 21:
                case 71:
                    return t.onMark;
                case 41:
                case 51:
                    return t.onControl;
                default:
                    return t.text;
            }
        }
        return t.text;
    }

    /** The body's main colour: the one its ink is read against. */
    int body(int surface, boolean enabled) {
        final AlphaQsDesigns t = mRoles;
        final int d = mVariation;
        if (surface == FILLED) return t.face(d, AlphaQsDesigns.BUTTON, true, enabled);
        if (surface == OUTLINED && !enabled) return t.disabledTrack;
        if (surface == WELL) return wellFace();
        if (isOpen(surface)) return t.page;
        return neutral();
    }

    /**
     * Draws {@code surface} in a {@code width} × {@code height} box at the canvas origin.
     * {@code radii} are its corners from the top left, clockwise; {@code edges} says which of the
     * group's edges the piece has.
     */
    void draw(Canvas c, int surface, float width, float height, float[] radii, int edges,
            boolean enabled, boolean rtl) {
        if (!has(surface) || width <= 0f || height <= 0f) return;
        final int save = c.save();
        if (rtl) c.scale(-1f, 1f, width / 2f, 0f);
        c.scale(mDensity, mDensity);
        final float w = width / mDensity;
        final float h = height / mDensity;
        final float[] rad = new float[4];
        for (int i = 0; i < 4; i++) {
            rad[i] = Math.min(radii[i] / mDensity, Math.min(w, h) / 2f);
        }
        if (isOpen(surface)) c.clipRect(0f, 0f, w, h);
        else c.clipPath(shape(0f, 0f, w, h, rad, 0f));
        switch (surface) {
            case CARD:
            case NOTIFICATION:
                card(c, surface, w, h, rad, edges);
                break;
            case WELL:
                well(c, w, h, rad);
                break;
            case FILLED:
            case OUTLINED:
                if (enabled) button(c, surface == FILLED, w, h, rad);
                else disabled(c, w, h, rad);
                break;
            case DIVIDER:
                divider(c, w, h);
                break;
            default:
                break;
        }
        c.restoreToCount(save);
    }

    // The bodies and marks below follow design/variation-specimens-2026-11-14 (app.js,
    // getVariationSettingsCss), with every neutral body in its QS package's paint.

    private void card(Canvas c, int surface, float w, float h, float[] rad, int edges) {
        final AlphaQsDesigns t = mRoles;
        final boolean top = (edges & EDGE_TOP) != 0;
        final boolean bottom = (edges & EDGE_BOTTOM) != 0;
        // A gradient or a slanted facet drawn row by row would stripe the group; joined rows
        // take the body's flat colour and a straight facet.
        final boolean whole = edges == EDGES;
        final int n = neutral();
        switch (mVariation) {
            case 11:
                // Ledge: the style's own groups already stand on the ledge; a notification
                // stands on its own.
                float ledge = surface == NOTIFICATION && bottom ? 2.5f : 0f;
                if (ledge > 0f) fill(c, w, h, rad, t.boundary);
                fill(c, 0f, 0f, w, h - ledge, rad, n);
                ring(c, 0f, 0f, w, h - ledge, rad, edges, 0f, 1f, t.boundary);
                break;
            case 12:
                fill(c, w, h, rad, n);
                if (top) topShade(c, w, 3.5f, alpha(BLACK, .22f));
                ring(c, 0f, 0f, w, h, rad, edges, 0f, 1.5f, t.boundary);
                break;
            case 21:
                if (whole) {
                    linear(c, w, h, rad, 160f, new int[] {n,
                            ColorUtils.blendARGB(t.panel, BLACK, .1f)}, null);
                } else {
                    fill(c, w, h, rad, n);
                }
                gradientRing(c, 0f, 0f, w, h, rad, edges, 0f, 1.5f,
                        alpha(WHITE, .28f), t.boundary, alpha(BLACK, .38f));
                break;
            case 22:
                if (whole) {
                    linear(c, w, h, rad, 145f, new int[] {
                            ColorUtils.blendARGB(n, WHITE, .14f), n}, null);
                } else {
                    fill(c, w, h, rad, n);
                }
                if (bottom) band(c, w, h - 3f, h, t.mark);
                gradientRing(c, 0f, 0f, w, h, rad, edges, 0f, 1f, alpha(WHITE, .24f), t.boundary, 0);
                break;
            case 31:
                fill(c, w, h, rad, n);
                if (top) glow(c, w, h, alpha(t.glassMark, .24f), .68f);
                gradientRing(c, 0f, 0f, w, h, rad, edges, 0f, 1.5f,
                        alpha(WHITE, .26f), alpha(t.glassMark, .65f), 0);
                break;
            case 32:
                fill(c, w, h, rad, n);
                if (top) sheen(c, w, h, alpha(WHITE, .12f), Color.TRANSPARENT, .45f);
                gradientRing(c, 0f, 0f, w, h, rad, edges, 0f, 1.2f,
                        alpha(WHITE, .28f), alpha(t.boundary, .65f), 0);
                break;
            case 41:
                fill(c, w, h, rad, n);
                band(c, 0f, 6f, 0f, h, t.control);
                break;
            case 42:
                fill(c, w, h, rad, n);
                if (whole) facet(c, w, h, t.inset, .68f);
                else band(c, w * .68f, w, 0f, h, t.inset);
                break;
            case 51:
                if (surface == CARD) {
                    band(c, 0f, 1f, 0f, h, t.mark);
                    band(c, 1f, 4f, 0f, h, t.track);
                } else {
                    fill(c, w, h, rad, n);
                    ring(c, 0f, 0f, w, h, rad, edges, 0f, 1f, t.boundary);
                    ring(c, 0f, 0f, w, h, rad, edges, 1f, 2.5f, t.track);
                }
                break;
            case 52:
                if (surface == CARD) {
                    band(c, 0f, 1.5f, 0f, h, t.mark);
                } else {
                    fill(c, w, h, rad, n);
                    ring(c, 0f, 0f, w, h, rad, edges, 0f, 1.4f, t.boundary);
                }
                break;
            case 61:
                fill(c, w, h, rad, n);
                ring(c, 0f, 0f, w, h, rad, edges, 0f, 1.5f, t.boundary);
                ring(c, 0f, 0f, w, h, rad, edges, 1.5f, 2f, t.track);
                break;
            case 62:
                fill(c, w, h, rad, n);
                ring(c, 0f, 0f, w, h, rad, edges, 0f, 1f, t.boundary);
                break;
            case 71:
                if (top) sheen(c, w, h, alpha(WHITE, .14f), Color.TRANSPARENT, 1f);
                gradientRing(c, 0f, 0f, w, h, rad, edges, 0f, 1.4f, alpha(WHITE, .42f), rim(), 0);
                break;
            case 72:
                if (top) sheen(c, w, h, alpha(WHITE, .08f), Color.TRANSPARENT, 1f);
                gradientRing(c, 0f, 0f, w, h, rad, edges, 0f, 1f,
                        alpha(WHITE, .36f), alpha(t.mark, .55f), 0);
                break;
            default:
                break;
        }
    }

    private void well(Canvas c, float w, float h, float[] rad) {
        final AlphaQsDesigns t = mRoles;
        // Every well takes the corner it is given, the shape's: a lens or a dial is round only
        // where the shape is.
        switch (mVariation) {
            case 11:
                fill(c, w, h, rad, t.boundary);
                fill(c, 0f, 0f, w, h - 1.5f, rad, wellFace());
                break;
            case 12:
                fill(c, w, h, rad, t.panel);
                ring(c, 0f, 0f, w, h, rad, EDGES, 0f, 1f, t.mark);
                break;
            case 21:
                fill(c, w, h, rad, t.mark);
                topShade(c, w, 2f, alpha(BLACK, .25f));
                band(c, w, h - 1f, h, alpha(WHITE, .25f));
                break;
            case 22:
                fill(c, w, h, rad, wellFace());
                band(c, w, h - 2f, h, t.mark);
                break;
            case 31:
                fill(c, w, h, rad, wellFace());
                ring(c, 0f, 0f, w, h, rad, EDGES, 0f, 1f, alpha(t.glassMark, .6f));
                break;
            case 32:
                fill(c, w, h, rad, wellFace());
                gradientRing(c, 0f, 0f, w, h, rad, EDGES, 0f, 1f,
                        alpha(WHITE, .32f), t.glassMark, 0);
                break;
            case 41: {
                // The icon block: its outer corners the group's, its inner ones tight.
                float outer = Math.min(rad[0], 10f);
                float[] block = {outer, 2f, 2f, outer};
                reclip(c, w, h, block);
                fill(c, w, h, block, t.control);
                break;
            }
            case 42:
                fill(c, w, h, rad, wellFace());
                break;
            case 51:
                fill(c, w, h, rad, t.mark);
                fill(c, 1f, 1f, w - 1f, h - 1f, inset(rad, 1f), t.track);
                fill(c, 3f, 3f, w - 3f, h - 3f, inset(rad, 3f), t.control);
                break;
            case 52:
                ring(c, 0f, 0f, w, h, rad, EDGES, 0f, 1.4f, t.mark);
                break;
            case 61:
                fill(c, w, h, rad, wellFace());
                ring(c, 0f, 0f, w, h, rad, EDGES, 0f, 1f, t.boundary);
                break;
            case 62:
                fill(c, w, h, rad, t.panel);
                ring(c, 0f, 0f, w, h, rad, EDGES, 0f, 2f, t.mark);
                break;
            case 71:
                fill(c, w, h, rad, t.mark);
                gradientRing(c, 0f, 0f, w, h, rad, EDGES, 0f, 1.2f,
                        alpha(WHITE, .42f), t.onMark, 0);
                break;
            case 72:
                fill(c, w, h, rad, wellFace());
                gradientRing(c, 0f, 0f, w, h, rad, EDGES, 0f, 1f,
                        alpha(WHITE, .36f), alpha(t.mark, .75f), 0);
                break;
            default:
                break;
        }
    }

    private void button(Canvas c, boolean filled, float w, float h, float[] rad) {
        final AlphaQsDesigns t = mRoles;
        final int face = filled ? body(FILLED, true) : neutral();
        switch (mVariation) {
            case 11:
                fill(c, w, h, rad, filled ? ColorUtils.blendARGB(t.control, BLACK, .45f)
                        : t.boundary);
                fill(c, 0f, 0f, w, h - 2.5f, rad, face);
                ring(c, 0f, 0f, w, h - 2.5f, rad, EDGES, 0f, 1f,
                        filled ? t.mark : t.boundary);
                break;
            case 12:
                fill(c, w, h, rad, face);
                if (filled) topShade(c, w, 2f, alpha(t.boundary, .45f));
                ring(c, 0f, 0f, w, h, rad, EDGES, 0f, 1.5f, filled ? t.mark : t.boundary);
                break;
            case 21:
                if (filled) {
                    linear(c, w, h, rad, 160f, new int[] {face,
                            ColorUtils.blendARGB(t.control, BLACK, .18f)}, null);
                } else {
                    fill(c, w, h, rad, face);
                }
                gradientRing(c, 0f, 0f, w, h, rad, EDGES, 0f, 1.5f,
                        alpha(WHITE, filled ? .34f : .24f), filled ? t.mark : t.boundary,
                        alpha(BLACK, filled ? .38f : .35f));
                break;
            case 22:
                linear(c, w, h, rad, 145f, new int[] {
                        ColorUtils.blendARGB(face, WHITE, .14f), face}, null);
                if (filled) {
                    band(c, w, h - 3f, h, t.mark);
                    gradientRing(c, 0f, 0f, w, h, rad, EDGES, 0f, 1.2f,
                            alpha(WHITE, .30f), t.mark, 0);
                } else {
                    gradientRing(c, 0f, 0f, w, h, rad, EDGES, 0f, 1f,
                            alpha(WHITE, .22f), t.boundary, 0);
                }
                break;
            case 31:
                fill(c, w, h, rad, face);
                if (filled) {
                    glow(c, w, h, alpha(t.glassMark, .42f), .72f);
                    gradientRing(c, 0f, 0f, w, h, rad, EDGES, 0f, 1.5f,
                            alpha(WHITE, .34f), t.glassMark, 0);
                } else {
                    gradientRing(c, 0f, 0f, w, h, rad, EDGES, 0f, 1.2f,
                            alpha(WHITE, .24f), alpha(t.boundary, .7f), 0);
                }
                break;
            case 32:
                fill(c, w, h, rad, face);
                if (filled) {
                    sheen(c, w, h, alpha(WHITE, .16f), alpha(t.glassMark, .28f), 1f);
                    gradientRing(c, 0f, 0f, w, h, rad, EDGES, 0f, 1.4f,
                            alpha(WHITE, .36f), t.glassMark, 0);
                } else {
                    gradientRing(c, 0f, 0f, w, h, rad, EDGES, 0f, 1f,
                            alpha(WHITE, .26f), t.boundary, 0);
                }
                break;
            case 41:
                fill(c, w, h, rad, face);
                if (!filled) band(c, 0f, 6f, 0f, h, t.boundary);
                break;
            case 42:
                fill(c, w, h, rad, face);
                if (filled) {
                    facet(c, w, h, AlphaQsDesigns.readableBlend(face, t.control, .28f,
                            ink(FILLED, true), t.page), .64f);
                } else {
                    facet(c, w, h, ColorUtils.blendARGB(t.panel, t.inset, .65f), .68f);
                    ring(c, 0f, 0f, w, h, rad, EDGES, 0f, 1f, alpha(t.boundary, .55f));
                }
                break;
            case 51:
                fill(c, w, h, rad, filled ? t.mark : t.boundary);
                fill(c, 1f, 1f, w - 1f, h - 1f, inset(rad, 1f), t.track);
                fill(c, 3.5f, 3.5f, w - 3.5f, h - 3.5f, inset(rad, 3.5f), face);
                if (filled) {
                    ring(c, 3.5f, 3.5f, w - 3.5f, h - 3.5f, inset(rad, 3.5f), EDGES, 0f, 1.2f,
                            t.mark);
                }
                break;
            case 52:
                fill(c, w, h, rad, filled ? face : t.page);
                ring(c, 0f, 0f, w, h, rad, EDGES, 0f, filled ? 1.6f : 1.4f,
                        filled ? t.mark : t.boundary);
                break;
            case 61:
                fill(c, w, h, rad, face);
                ring(c, 0f, 0f, w, h, rad, EDGES, 0f, 1.5f, filled ? t.mark : t.boundary);
                ring(c, 0f, 0f, w, h, rad, EDGES, 1.5f, 2f, t.track);
                break;
            case 62:
                fill(c, w, h, rad, face);
                ring(c, 0f, 0f, w, h, rad, EDGES, 0f, filled ? 1.4f : 1f,
                        filled ? t.mark : t.boundary);
                break;
            case 71:
                if (filled) {
                    fill(c, w, h, rad, face);
                    sheen(c, w, h, alpha(WHITE, .18f), alpha(t.glassMark, .36f), 1f);
                    gradientRing(c, 0f, 0f, w, h, rad, EDGES, 0f, 1.4f,
                            alpha(WHITE, .46f), t.glassMark, 0);
                } else {
                    gradientRing(c, 0f, 0f, w, h, rad, EDGES, 0f, 1.2f,
                            alpha(WHITE, .38f), rim(), 0);
                }
                break;
            case 72:
                if (filled) {
                    fill(c, w, h, rad, alpha(frostedFace(), .82f));
                    gradientRing(c, 0f, 0f, w, h, rad, EDGES, 0f, 1.2f,
                            alpha(WHITE, .42f), alpha(t.mark, .85f), 0);
                } else {
                    gradientRing(c, 0f, 0f, w, h, rad, EDGES, 0f, 1f,
                            alpha(WHITE, .34f), rim(), 0);
                }
                break;
            default:
                break;
        }
    }

    private void disabled(Canvas c, float w, float h, float[] rad) {
        fill(c, w, h, rad, mRoles.disabledTrack);
        ring(c, 0f, 0f, w, h, rad, EDGES, 0f, 1f, alpha(mRoles.disabledControl, .55f));
    }

    private void divider(Canvas c, float w, float h) {
        final AlphaQsDesigns t = mRoles;
        if (mVariation == 51) {
            band(c, w, 0f, 1f, alpha(t.boundary, .45f));
            band(c, w, 1f, h, t.track);
        } else {
            band(c, w, 0f, h, alpha(t.boundary, .45f));
        }
    }

    /** The package's neutral body: its inactive tile and its QS slider's unfilled track. */
    private int neutral() {
        return mRoles.face(mVariation, AlphaQsDesigns.TILE, false, true);
    }

    private int wellFace() {
        final AlphaQsDesigns t = mRoles;
        switch (mVariation) {
            case 12:
            case 62:
                return t.panel;
            case 21:
            case 71:
                return t.mark;
            case 31:
                return ColorUtils.blendARGB(neutral(), t.glassMark, .2f);
            case 32:
                return ColorUtils.blendARGB(t.panel, t.glassMark, .22f);
            case 41:
            case 51:
                return t.control;
            case 52:
                return t.page;
            case 72:
                return ColorUtils.compositeColors(alpha(frostedFace(), .78f), t.page);
            default:
                // An inset well on a card that is the inset itself would vanish.
                return neutral() == t.inset ? t.panel : t.inset;
        }
    }

    private int frostedFace() {
        return ColorUtils.blendARGB(mRoles.inset, mRoles.mark, .38f);
    }

    /** Dashboard glass's rim: a light edge at night, the boundary by day. */
    private int rim() {
        return mNight ? alpha(WHITE, .28f) : alpha(mRoles.boundary, .5f);
    }

    // Drawing, in dp. Every surface is already clipped to its outline.

    private Path shape(float l, float t, float r, float b, float[] rad, float in) {
        final Path path = new Path();
        mRect.set(l + in, t + in, r - in, b - in);
        if (mRect.isEmpty()) return path;
        final float max = Math.min(mRect.width(), mRect.height()) / 2f;
        for (int i = 0; i < 4; i++) {
            float corner = Math.max(0f, Math.min(rad[i] - in, max));
            mRadii[2 * i] = corner;
            mRadii[2 * i + 1] = corner;
        }
        path.addRoundRect(mRect, mRadii, Path.Direction.CW);
        return path;
    }

    private static float[] inset(float[] rad, float by) {
        float[] out = new float[4];
        for (int i = 0; i < 4; i++) out[i] = Math.max(0f, rad[i] - by);
        return out;
    }

    private void reclip(Canvas c, float w, float h, float[] rad) {
        c.clipPath(shape(0f, 0f, w, h, rad, 0f));
    }

    private void fill(Canvas c, float w, float h, float[] rad, int color) {
        fill(c, 0f, 0f, w, h, rad, color);
    }

    private void fill(Canvas c, float l, float t, float r, float b, float[] rad, int color) {
        if (r <= l || b <= t) return;
        mPaint.setShader(null);
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(color);
        c.drawPath(shape(l, t, r, b, rad, 0f), mPaint);
    }

    /**
     * A line {@code width} wide, {@code from} inside the outline of the box. A side the piece
     * joins its neighbour on has none: the line runs on past it.
     */
    private void ring(Canvas c, float l, float t, float r, float b, float[] rad, int edges,
            float from, float width, int color) {
        gradientRing(c, l, t, r, b, rad, edges, from, width, 0, color, 0);
    }

    /**
     * A unified perimeter ring following every closed edge and corner, transitioning smoothly
     * from {@code topLight} (when the top edge is closed) into {@code color} and optionally
     * {@code bottomShade} (when the bottom edge is closed).
     */
    private void gradientRing(Canvas c, float l, float t, float r, float b, float[] rad, int edges,
            float from, float width, int topLight, int color, int bottomShade) {
        final float open = from + width + 1f;
        final boolean hasTop = (edges & EDGE_TOP) != 0;
        final boolean hasBottom = (edges & EDGE_BOTTOM) != 0;
        final float top = hasTop ? t : t - open;
        final float bottom = hasBottom ? b : b + open;
        final Path ring = shape(l, top, r, bottom, rad, from);
        ring.addPath(shape(l, top, r, bottom, rad, from + width));
        ring.setFillType(Path.FillType.EVEN_ODD);
        final int litTop = hasTop && topLight != 0
                ? ColorUtils.compositeColors(topLight, color) : color;
        final int litBottom = hasBottom && bottomShade != 0
                ? ColorUtils.compositeColors(bottomShade, color) : color;
        mPaint.setStyle(Paint.Style.FILL);
        if (litTop != color || litBottom != color) {
            final float span = Math.max(1f, b - t);
            final Shader shader;
            if (litTop != color && litBottom != color) {
                final float corner = Math.max(rad[0], rad[1]);
                final float reach = Math.min(.42f, Math.max(8f, corner) / span);
                shader = new LinearGradient(0f, t, 0f, b,
                        new int[] {litTop, color, color, litBottom},
                        new float[] {0f, reach, 1f - reach, 1f},
                        Shader.TileMode.CLAMP);
            } else if (litTop != color) {
                shader = new LinearGradient(0f, t, 0f, b,
                        new int[] {litTop, color, color},
                        new float[] {0f, .5f, 1f},
                        Shader.TileMode.CLAMP);
            } else {
                shader = new LinearGradient(0f, t, 0f, b,
                        new int[] {color, color, litBottom},
                        new float[] {0f, .5f, 1f},
                        Shader.TileMode.CLAMP);
            }
            mPaint.setColor(WHITE);
            mPaint.setShader(shader);
        } else {
            mPaint.setShader(null);
            mPaint.setColor(color);
        }
        c.drawPath(ring, mPaint);
        mPaint.setShader(null);
    }

    /** A full-width band from {@code top} to {@code bottom}. */
    private void band(Canvas c, float w, float top, float bottom, int color) {
        band(c, 0f, w, top, bottom, color);
    }

    private void band(Canvas c, float l, float r, float t, float b, int color) {
        mPaint.setShader(null);
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(color);
        c.drawRect(l, t, r, b, mPaint);
    }

    /** A shade along the top, fading out {@code depth} down. */
    private void topShade(Canvas c, float w, float depth, int color) {
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setShader(new LinearGradient(0f, 0f, 0f, depth, color, Color.TRANSPARENT,
                Shader.TileMode.CLAMP));
        c.drawRect(0f, 0f, w, depth, mPaint);
        mPaint.setShader(null);
    }

    /** From {@code from} at the top to {@code to} at {@code end} of the height. */
    private void sheen(Canvas c, float w, float h, int from, int to, float end) {
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setShader(new LinearGradient(0f, 0f, 0f, h * end, from, to,
                Shader.TileMode.CLAMP));
        c.drawRect(0f, 0f, w, h, mPaint);
        mPaint.setShader(null);
    }

    /** A glow from the top centre, gone at {@code end} of the way to the far corners. */
    private void glow(Canvas c, float w, float h, int color, float end) {
        float reach = (float) Math.hypot(w / 2f, h) * end;
        if (reach <= 0f) return;
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setShader(new RadialGradient(w / 2f, 0f, reach, color, Color.TRANSPARENT,
                Shader.TileMode.CLAMP));
        c.drawRect(0f, 0f, w, h, mPaint);
        mPaint.setShader(null);
    }

    /** A CSS linear-gradient at {@code degrees} over the outline. */
    private void linear(Canvas c, float w, float h, float[] rad, float degrees, int[] colors,
            float[] stops) {
        double a = Math.toRadians(degrees);
        float dx = (float) Math.sin(a);
        float dy = (float) -Math.cos(a);
        float length = Math.abs(w * dx) + Math.abs(h * dy);
        float cx = w / 2f;
        float cy = h / 2f;
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(WHITE);
        if (stops == null) {
            stops = new float[colors.length];
            for (int i = 0; i < colors.length; i++) stops[i] = i / (colors.length - 1f);
        }
        mPaint.setShader(new LinearGradient(cx - dx * length / 2f, cy - dy * length / 2f,
                cx + dx * length / 2f, cy + dy * length / 2f, colors, stops,
                Shader.TileMode.CLAMP));
        c.drawPath(shape(0f, 0f, w, h, rad, 0f), mPaint);
        mPaint.setShader(null);
    }

    /** Facet's second tone, past a line 20° off vertical at {@code at} of the width. */
    private void facet(Canvas c, float w, float h, int color, float at) {
        mPaint.setShader(null);
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(color);
        c.drawPath(AlphaQsDesigns.facetPath(w, h, at), mPaint);
    }

    private static int alpha(int color, float amount) {
        return ColorUtils.setAlphaComponent(color,
                Math.round(Color.alpha(color) * Math.max(0f, Math.min(1f, amount))));
    }
}
