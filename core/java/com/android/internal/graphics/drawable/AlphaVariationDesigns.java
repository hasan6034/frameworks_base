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

    private static final float[] STOPS_HALF = {0f, .5f, 1f};

    private final AlphaQsDesigns mRoles;
    private final int mVariation;
    private final float mDensity;
    private final boolean mNight;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mRect = new RectF();
    private final RectF mOuterRect = new RectF();
    private final RectF mInnerRect = new RectF();
    private final float[] mRadii = new float[8];
    private final float[] mOuterRadii = new float[8];
    private final float[] mInnerRadii = new float[8];
    private final float[] mRad = new float[4];
    private final float[] mInsetRad = new float[4];
    private final Path mClipPath = new Path();
    private final Path mDrawPath = new Path();

    AlphaVariationDesigns(AlphaQsDesigns roles, int variation, float density, boolean night) {
        mRoles = roles;
        mVariation = variation;
        mDensity = density;
        mNight = night;
    }

    int variation() {
        return mVariation;
    }

    float density() {
        return mDensity;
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

    /** The ledge below a notification's body, in pixels: Ledge's, as deep as its slider's. */
    float notificationLedge() {
        return mVariation == 11 ? AlphaQsDesigns.LEDGE * mDensity : 0f;
    }

    /**
     * The pill behind a notification's expand chevron: the accent wherever {@link #card} edges the
     * notification in the accent ({@code mark} or {@code glassMark}), or 0.
     */
    int expandPill() {
        return accentEdge() != 0 ? mRoles.control : 0;
    }

    /** A notification's edge where {@link #card} draws it in the accent, or 0. */
    int accentEdge() {
        final AlphaQsDesigns t = mRoles;
        switch (mVariation) {
            case 11:
            case 12:
            case 22:
            case 52:
            case 61:
                return t.mark;
            case 31:
                return alpha(t.glassMark, .65f);
            case 71:
                return t.glassMark;
            case 72:
                return alpha(t.mark, .55f);
            default:
                return 0;
        }
    }

    /** The width of {@link #accentEdge()}, in dp. */
    float accentEdgeWidth() {
        switch (mVariation) {
            case 11:
            case 72:
                return 1f;
            case 52:
            case 71:
                return 1.4f;
            default:
                return 1.5f;
        }
    }

    /** The light over the top of {@link #accentEdge()}, or 0. */
    int accentEdgeLight() {
        switch (mVariation) {
            case 22:
                return 0x47FFFFFF;
            case 31:
                return alpha(WHITE, .26f);
            case 71:
                return alpha(WHITE, .42f);
            case 72:
                return alpha(WHITE, .36f);
            default:
                return 0;
        }
    }

    /** The chevron and count on {@link #expandPill()}. */
    int onExpandPill() {
        return mRoles.onControl;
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
                case 52:
                    return t.mark;
                case 21:
                case 71:
                    return t.onMark;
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
        if (surface == NOTIFICATION && (d == 11 || d == 12)) {
            return enabled ? t.notificationFill() : t.disabledTrack;
        }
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
        final float[] rad = mRad;
        for (int i = 0; i < 4; i++) {
            rad[i] = Math.min(radii[i] / mDensity, Math.min(w, h) / 2f);
        }
        if (isOpen(surface)) c.clipRect(0f, 0f, w, h);
        else c.clipPath(shape(mClipPath, 0f, 0f, w, h, rad, 0f));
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
        // A gradient drawn row by row would stripe the group; joined rows take the body's flat
        // colour.
        final boolean whole = edges == EDGES;
        final int n = neutral();
        switch (mVariation) {
            case 11:
                // Ledge: the style's own groups already stand on the ledge; a notification is
                // the active part of its QS slider on the slider's ledge, tinted only on tinted
                // surfaces.
                boolean notif = surface == NOTIFICATION;
                float ledge = notif && bottom ? AlphaQsDesigns.LEDGE : 0f;
                if (ledge > 0f) fill(c, 0f, ledge, w, h, rad, AlphaSliderDesigns.LEDGE_SHADE);
                fill(c, 0f, 0f, w, h - ledge, rad, notif ? t.notificationFill() : n);
                ring(c, 0f, 0f, w, h - ledge, rad, edges, 0f, accentEdgeWidth(),
                        notif ? accentEdge() : t.boundary);
                break;
            case 12:
                if (surface == NOTIFICATION) {
                    // A notification is a lit tile, tinted only on tinted surfaces.
                    fill(c, w, h, rad, t.notificationFill());
                    if (top) topShade(c, w, AlphaQsDesigns.CHAMBER_LIGHT, t.chamberLight());
                    ring(c, 0f, 0f, w, h, rad, edges, 0f, accentEdgeWidth(), accentEdge());
                    break;
                }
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
                if (surface == NOTIFICATION) {
                    // The QS tile's lit edge (AlphaQsDesigns, Signal plate).
                    gradientRing(c, 0f, 0f, w, h, rad, edges, 0f, accentEdgeWidth(),
                            accentEdgeLight(), accentEdge(), 0);
                } else {
                    gradientRing(c, 0f, 0f, w, h, rad, edges, 0f, 1f, alpha(WHITE, .24f),
                            t.boundary, 0);
                }
                break;
            case 31:
                fill(c, w, h, rad, n);
                if (top) glow(c, w, h, alpha(t.glassMark, .24f), .68f);
                gradientRing(c, 0f, 0f, w, h, rad, edges, 0f, accentEdgeWidth(),
                        accentEdgeLight(), accentEdge(), 0);
                break;
            case 32:
                fill(c, w, h, rad, n);
                if (top) sheen(c, w, h, alpha(WHITE, .12f), Color.TRANSPARENT, .45f);
                gradientRing(c, 0f, 0f, w, h, rad, edges, 0f, 1.2f,
                        alpha(WHITE, .28f), alpha(t.boundary, .65f), 0);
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
                    ring(c, 0f, 0f, w, h, rad, edges, 0f, accentEdgeWidth(),
                            surface == NOTIFICATION ? accentEdge() : t.boundary);
                }
                break;
            case 61:
                fill(c, w, h, rad, n);
                ring(c, 0f, 0f, w, h, rad, edges, 0f, accentEdgeWidth(),
                        surface == NOTIFICATION ? accentEdge() : t.boundary);
                ring(c, 0f, 0f, w, h, rad, edges, 1.5f, 2f, t.track);
                break;
            case 62:
                fill(c, w, h, rad, n);
                ring(c, 0f, 0f, w, h, rad, edges, 0f, 1f, t.boundary);
                break;
            case 71:
                if (top) sheen(c, w, h, alpha(WHITE, .14f), Color.TRANSPARENT, 1f);
                // A notification's rim is its lit tile's accent.
                gradientRing(c, 0f, 0f, w, h, rad, edges, 0f, accentEdgeWidth(),
                        accentEdgeLight(), surface == NOTIFICATION ? accentEdge() : rim(), 0);
                break;
            case 72:
                if (top) sheen(c, w, h, alpha(WHITE, .08f), Color.TRANSPARENT, 1f);
                gradientRing(c, 0f, 0f, w, h, rad, edges, 0f, accentEdgeWidth(),
                        accentEdgeLight(), accentEdge(), 0);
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
            case 51:
                fill(c, w, h, rad, t.mark);
                fillInset(c, w, h, rad, 1f, t.track);
                fillInset(c, w, h, rad, 3f, t.control);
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
            case 51:
                fill(c, w, h, rad, filled ? t.mark : t.boundary);
                fillInset(c, w, h, rad, 1f, t.track);
                fillInset(c, w, h, rad, 3.5f, face);
                if (filled) ring(c, 0f, 0f, w, h, rad, EDGES, 3.5f, 1.2f, t.mark);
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

    private boolean fillRectAndRadii(RectF rect, float[] dstRadii, float l, float t, float r,
            float b, float[] rad, float in) {
        rect.set(l + in, t + in, r - in, b - in);
        if (rect.isEmpty()) return false;
        final float max = Math.min(rect.width(), rect.height()) / 2f;
        for (int i = 0; i < 4; i++) {
            float corner = Math.max(0f, Math.min(rad[i] - in, max));
            dstRadii[2 * i] = corner;
            dstRadii[2 * i + 1] = corner;
        }
        return true;
    }

    private Path shape(Path path, float l, float t, float r, float b, float[] rad, float in) {
        path.reset();
        if (fillRectAndRadii(mRect, mRadii, l, t, r, b, rad, in)) {
            path.addRoundRect(mRect, mRadii, Path.Direction.CW);
        }
        return path;
    }

    private void drawRoundedBox(Canvas c, float l, float t, float r, float b, float[] rad) {
        if (rad[0] == rad[1] && rad[0] == rad[2] && rad[0] == rad[3]) {
            final float corner = Math.max(0f, Math.min(rad[0], Math.min(r - l, b - t) / 2f));
            c.drawRoundRect(l, t, r, b, corner, corner, mPaint);
        } else {
            c.drawPath(shape(mDrawPath, l, t, r, b, rad, 0f), mPaint);
        }
    }

    private void fill(Canvas c, float w, float h, float[] rad, int color) {
        fill(c, 0f, 0f, w, h, rad, color);
    }

    /** The outline's box {@code by} inside it, its corners {@code by} smaller. */
    private void fillInset(Canvas c, float w, float h, float[] rad, float by, int color) {
        for (int i = 0; i < 4; i++) mInsetRad[i] = Math.max(0f, rad[i] - by);
        fill(c, by, by, w - by, h - by, mInsetRad, color);
    }

    private void fill(Canvas c, float l, float t, float r, float b, float[] rad, int color) {
        if (r <= l || b <= t) return;
        mPaint.setShader(null);
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(color);
        drawRoundedBox(c, l, t, r, b, rad);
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
        if (!fillRectAndRadii(mOuterRect, mOuterRadii, l, top, r, bottom, rad, from)) return;
        final boolean hasInner =
                fillRectAndRadii(mInnerRect, mInnerRadii, l, top, r, bottom, rad, from + width);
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
                        STOPS_HALF,
                        Shader.TileMode.CLAMP);
            } else {
                shader = new LinearGradient(0f, t, 0f, b,
                        new int[] {color, color, litBottom},
                        STOPS_HALF,
                        Shader.TileMode.CLAMP);
            }
            mPaint.setColor(WHITE);
            mPaint.setShader(shader);
        } else {
            mPaint.setShader(null);
            mPaint.setColor(color);
        }
        // drawDoubleRoundRect keeps Skia on its hardware DRRect path instead of rasterizing and
        // uploading an EVEN_ODD software mask whenever a notification card resizes.
        if (hasInner) {
            c.drawDoubleRoundRect(mOuterRect, mOuterRadii, mInnerRect, mInnerRadii, mPaint);
        } else {
            mDrawPath.reset();
            mDrawPath.addRoundRect(mOuterRect, mOuterRadii, Path.Direction.CW);
            c.drawPath(mDrawPath, mPaint);
        }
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
        drawRoundedBox(c, 0f, 0f, w, h, rad);
        mPaint.setShader(null);
    }

    private static int alpha(int color, float amount) {
        return ColorUtils.setAlphaComponent(color,
                Math.round(Color.alpha(color) * Math.max(0f, Math.min(1f, amount))));
    }
}
