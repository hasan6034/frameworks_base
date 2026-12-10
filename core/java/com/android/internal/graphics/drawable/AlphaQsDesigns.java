/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.internal.graphics.drawable;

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
 * The faces a QS design gives the tiles, buttons, media card and sound control. A design is the
 * one its QS slider has. Coordinates are dp.
 */
final class AlphaQsDesigns {
    static final int TILE = 0;
    static final int BUTTON = 1;
    static final int MEDIA = 2;
    static final int BAR = 3;
    static final int KNOB = 4;
    static final int KEY = 5;
    static final int RIM = 6;
    static final int WIDE_TILE = 7;

    int mark, control, onControl, panel, page, inset, active, onActive, track, boundary, text;
    int disabled, disabledTrack, onDisabledTrack, disabledControl;
    int glassMark, onGlassMark, onMark;
    /** The own looks' roles. */
    int accent, line, chip, edge;
    float coat = 1f, reflection, glint;
    boolean solid;
    /** The shape every face takes in its box, or null for the box's rounded rectangle. */
    AlphaOutline contour;
    /**
     * The faces are the notification shade's buttons: Signal plate edges them as lit; Ledge, Inset
     * chamber and Lumen draw them as their notifications; Lit well, Wireframe, Bar meter and
     * Dashboard glass's packages edge them as their notifications.
     */
    boolean notification;
    /**
     * The selected background's surfaces are tinted rather than gray. Ledge's and Inset chamber's
     * notifications and their buttons take the selected tint only on tinted surfaces.
     */
    boolean tintedSurfaces = true;
    /** Ledge's lower edge, as deep as its slider's. */
    static final float LEDGE = 2f;
    /**
     * How far Ledge's and Inset chamber's notifications move the selected tint, darker by night
     * and lighter by day: over a whole card it reads paler at night, and deeper by day, than on
     * the slider's narrow fill or a tile.
     */
    private static final float NOTIFICATION_TINT_SHIFT = .1f;
    /** How deep the light under a lit Inset chamber's top reaches. */
    static final float CHAMBER_LIGHT = 3f;
    private static final float[] STOPS_GLASS_BODY = {0f, .46f, 1f};
    private static final float[] STOPS_HALF = {0f, .5f, 1f};
    private static final int CACHE_SIZE = 16;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();
    private final Path clipPath = new Path();
    private final RectF pieceRect = new RectF();
    private final float[] pieceRadii = new float[8];
    // Flat ring caches avoid repeating contrast-solving loops and allocating identical immutable
    // LinearGradients across 20+ tiles every frame.
    private final int[] blendBase = new int[CACHE_SIZE];
    private final int[] blendTint = new int[CACHE_SIZE];
    private final int[] blendAmt = new int[CACHE_SIZE];
    private final int[] blendInk = new int[CACHE_SIZE];
    private final int[] blendPage = new int[CACHE_SIZE];
    private final int[] blendVal = new int[CACHE_SIZE];
    private int blendCount;
    private int blendNext;

    private final int[] gradX1 = new int[CACHE_SIZE];
    private final int[] gradY1 = new int[CACHE_SIZE];
    private final int[] gradFrom = new int[CACHE_SIZE];
    private final int[] gradTo = new int[CACHE_SIZE];
    private final LinearGradient[] gradVal = new LinearGradient[CACHE_SIZE];
    private int gradCount;
    private int gradNext;

    private final int[] rimT = new int[CACHE_SIZE];
    private final int[] rimB = new int[CACHE_SIZE];
    private final int[] rimTop = new int[CACHE_SIZE];
    private final int[] rimBase = new int[CACHE_SIZE];
    private final int[] rimBot = new int[CACHE_SIZE];
    private final int[] rimMode = new int[CACHE_SIZE];
    private final LinearGradient[] rimVal = new LinearGradient[CACHE_SIZE];
    private int rimCount;
    private int rimNext;
    /** The whole split tile's corner, which both its pieces keep away from the cut. */
    private float splitCorner;
    /** A split tile's pieces: the start one, and the end one. */
    private final AlphaOutline splitStart = (p, l, t, r, b, corner) -> piece(p, l, t, r, b, corner,
            true);
    private final AlphaOutline splitEnd = (p, l, t, r, b, corner) -> piece(p, l, t, r, b, corner,
            false);

    /** Each style's QS choices 1 and 2 have a package; choice 0 keeps the style's own faces. */
    static boolean has(int d) {
        int family = d / 10, choice = d % 10;
        return family >= 1 && family <= 7 && (choice == 1 || choice == 2);
    }

    static boolean iconKey(int d) {
        return d == 21 || d == 32 || d == 51 || d == 62 || d == 71;
    }

    static boolean glass(int d) {
        return d == 71 || d == 72;
    }

    /**
     * Machined key cuts a large tile in two at its icon's key: a key that holds the icon, and one
     * that holds the labels, its slider's gap apart.
     */
    static boolean splitTile(int d) {
        return d == 21;
    }

    /** The gap between a split tile's pieces. */
    static float splitGap(int d) {
        return splitTile(d) ? 2f : 0f;
    }

    static int glassNeutral(int page, int inset) {
        return ColorUtils.blendARGB(page, inset, .56f);
    }

    /** The shared neutral body of a package's tile, QS track and neighbouring surfaces. */
    static int inactiveColor(int d, int page, int inset) {
        if (d == 52) return page;
        // Atmos's smoked neutral, as its QS sliders' unfilled track.
        if (d / 10 == 3) return ColorUtils.blendARGB(page, inset, .55f);
        return inset;
    }

    static int wireframeWash(int page, int mark) {
        return ColorUtils.blendARGB(page, mark, .2f);
    }

    /**
     * As {@link #draw}, a {@link #WIDE_TILE} of a {@link #splitTile} package cut at {@code
     * splitAt}: two faces, {@link #splitGap} apart, their outer corners the tile's and those at the
     * cut tight. A RTL canvas arrives mirrored, so the icon's piece leads.
     */
    void draw(Canvas c, int d, int part, float w, float h, float radius, boolean on,
            boolean enabled, float splitAt) {
        float gap = splitGap(d);
        if (part != WIDE_TILE || !splitTile(d) || contour != null || splitAt <= 0f
                || splitAt + gap >= w) {
            draw(c, d, part, w, h, radius, on, enabled);
            return;
        }
        int save = c.save();
        splitCorner = Math.min(radius, Math.min(w, h) / 2f);
        contour = splitStart;
        draw(c, d, part, splitAt, h, radius, on, enabled);
        c.translate(splitAt + gap, 0f);
        contour = splitEnd;
        draw(c, d, part, w - splitAt - gap, h, radius, on, enabled);
        contour = null;
        c.restoreToCount(save);
    }

    /**
     * One piece of a split tile in {@code path}: rounded to the whole tile's corner away from the
     * cut, and to {@link AlphaSliderDesigns#INNER_CORNER} at it, both drawn in by the box's inset.
     * A piece narrower than the tile is tall still meets the tile's outline: the {@code corner} it
     * is given, held to half its own width, is not used.
     */
    private void piece(Path path, float l, float t, float r, float b, float corner,
            boolean start) {
        float outer = Math.max(0f, splitCorner - t);
        float tight = Math.max(0f, AlphaSliderDesigns.INNER_CORNER - t);
        float lead = start ? outer : tight;
        float trail = start ? tight : outer;
        pieceRadii[0] = pieceRadii[1] = pieceRadii[6] = pieceRadii[7] = lead;
        pieceRadii[2] = pieceRadii[3] = pieceRadii[4] = pieceRadii[5] = trail;
        pieceRect.set(l, t, r, b);
        path.reset();
        path.addRoundRect(pieceRect, pieceRadii, Path.Direction.CW);
    }

    void draw(
            Canvas c, int d, int part, float w, float h, float radius, boolean on, boolean enabled) {
        float r = Math.min(radius, Math.min(w, h) / 2f);
        switch (d) {
            case 11:
                ledge(c, part, w, h, r, on, enabled);
                break;
            case 12:
                chamber(c, part, w, h, r, on, enabled);
                break;
            case 21:
                machined(c, part, w, h, r, on, enabled);
                break;
            case 22:
                plate(c, part, w, h, r, on, enabled, face(22, part, on, enabled));
                break;
            case 31:
                lumen(c, part, w, h, r, on, enabled);
                break;
            case 32:
                frost(c, part, w, h, r, on, enabled, face(32, part, on, enabled));
                break;
            case 51:
                litWell(c, part, w, h, r, on, enabled);
                break;
            case 52:
                wireframe(c, part, w, h, r, on, enabled);
                break;
            case 61:
                meter(c, part, w, h, r, on, enabled);
                break;
            case 62:
                dial(c, part, w, h, r, on, enabled);
                break;
            case 71:
            case 72:
                glass(c, d, part, w, h, r, on, enabled, face(d, part, on, enabled));
                break;
            default:
                throw new IllegalArgumentException("No QS faces for design " + d);
        }
    }

    /** A face's main color, which its ink is read against. */
    int face(int d, int part, boolean on, boolean enabled) {
        boolean lit = on || part == KNOB;
        if (glass(d)) {
            if (!enabled) return disabledTrack;
            if (d == 71 && (part == KEY || part == KNOB))
                return lit ? glassMark : glassNeutral(page, inset);
            int body = glassNeutral(page, inset);
            if (lit) body = ColorUtils.blendARGB(body, glassMark, d == 71 ? .18f : .38f);
            return ColorUtils.setAlphaComponent(body, Math.round(255f * (solid ? 1f : coat)));
        }
        int neutral = inactiveColor(d, page, inset);
        if (d == 52) return enabled && lit ? wash() : neutral;
        if (!enabled) return disabledTrack;
        if (d == 11) return lit ? control : notification ? notificationFill() : neutral;
        if (d == 12) return lit ? active : notification ? notificationFill() : neutral;
        if (d == 21) {
            // The chamber is the face's colour, recessed: lit, the mark is the accent itself.
            if (part == KEY) {
                return on ? recess(mark, onMark, .16f)
                        : cachedReadableBlend(neutral, Color.BLACK, .12f, text, page);
            }
            return lit ? control : neutral;
        }
        // Signal plate stays neutral metal: lit, it takes the panel's tone.
        if (d == 22) return lit ? panel : neutral;
        if (d == 31) return lit ? active : neutral;
        if (d == 32) {
            if (part == KEY || part == KNOB) {
                return lit ? cachedReadableBlend(neutral, glassMark, .2f, text, page)
                        : ColorUtils.blendARGB(neutral, glassMark, .03f);
            }
            return lit ? cachedReadableBlend(neutral, glassMark, .12f, text, page) : neutral;
        }
        // Bar meter's lit key stays neutral: its edge lights instead.
        if (d == 61) return lit ? panel : neutral;
        if (d == 62) return part == KEY || part == KNOB ? panel : lit ? active : neutral;
        if (part == KEY) return on ? control : panel;
        if (part == KNOB || part == BUTTON) return lit ? control : neutral;
        return on ? active : neutral;
    }

    int ink(int d, int part, boolean on, boolean enabled) {
        if (glass(d)) {
            if (!enabled) return onDisabledTrack;
            if (d == 71 && (part == KEY || part == KNOB) && (on || part == KNOB))
                return onGlassMark;
            return text;
        }
        if (d == 52) return enabled ? text : disabled;
        if (!enabled) return onDisabledTrack;
        if (d == 11) return on || part == KNOB ? onControl : tintedNotification() ? onActive : text;
        if (d == 12) return on || part == KNOB || tintedNotification() ? onActive : text;
        if (d == 21) {
            if (part == KEY) return on ? onMark : text;
            return on || part == KNOB ? onControl : text;
        }
        if (d == 22 || d == 32) return text;
        if (d == 31) return on || part == KNOB ? onActive : text;
        if (d == 61) return text;
        if (d == 62) return on && part != KEY && part != KNOB ? onActive : text;
        boolean key = part == KEY || part == KNOB || part == BUTTON;
        if (key) return on || part == KNOB ? onControl : text;
        return on ? onActive : text;
    }

    /**
     * [base] [amount] deeper, while [ink] reads on it at 4.5:1 or at least as well as on [base];
     * otherwise as much lighter, which only parts them further.
     */
    private static int recess(int base, int ink, float amount) {
        int deeper = ColorUtils.blendARGB(base, Color.BLACK, amount);
        double before = ColorUtils.calculateContrast(ink, base);
        if (ColorUtils.calculateContrast(ink, deeper) >= Math.min(4.5, before)) return deeper;
        return ColorUtils.blendARGB(base, Color.WHITE, amount);
    }

    /**
     * Ledge's and Inset chamber's notifications and their buttons: on tinted surfaces, the
     * selected tint Ledge's slider and Inset chamber's lit tiles wear, set for a card; on gray
     * ones, their neutral body.
     */
    int notificationFill() {
        if (!tintedSurfaces) return inset;
        boolean night = ColorUtils.calculateLuminance(page) < .5;
        return ColorUtils.blendARGB(
                active, night ? Color.BLACK : Color.WHITE, NOTIFICATION_TINT_SHIFT);
    }

    private boolean tintedNotification() {
        return notification && tintedSurfaces;
    }

    /** The light under a lit Inset chamber's top, {@link #CHAMBER_LIGHT} deep. */
    int chamberLight() {
        return ColorUtils.setAlphaComponent(boundary, 115);
    }

    private int cachedReadableBlend(int base, int tint, float amount, int ink, int page) {
        final int amtBits = Float.floatToRawIntBits(amount);
        for (int i = 0; i < blendCount; i++) {
            if (blendBase[i] == base && blendTint[i] == tint && blendAmt[i] == amtBits
                    && blendInk[i] == ink && blendPage[i] == page) {
                return blendVal[i];
            }
        }
        final int result = readableBlend(base, tint, amount, ink, page);
        final int slot = blendCount < CACHE_SIZE ? blendCount++ : (blendNext++ & (CACHE_SIZE - 1));
        blendBase[slot] = base;
        blendTint[slot] = tint;
        blendAmt[slot] = amtBits;
        blendInk[slot] = ink;
        blendPage[slot] = page;
        blendVal[slot] = result;
        return result;
    }

    private LinearGradient cachedTwoStop(float x1, float y1, int from, int to) {
        final int x1Bits = Float.floatToRawIntBits(x1);
        final int y1Bits = Float.floatToRawIntBits(y1);
        for (int i = 0; i < gradCount; i++) {
            if (gradX1[i] == x1Bits && gradY1[i] == y1Bits && gradFrom[i] == from
                    && gradTo[i] == to) {
                return gradVal[i];
            }
        }
        final LinearGradient shader = new LinearGradient(0f, 0f, x1, y1, from, to,
                Shader.TileMode.CLAMP);
        final int slot = gradCount < CACHE_SIZE ? gradCount++ : (gradNext++ & (CACHE_SIZE - 1));
        gradX1[slot] = x1Bits;
        gradY1[slot] = y1Bits;
        gradFrom[slot] = from;
        gradTo[slot] = to;
        gradVal[slot] = shader;
        return shader;
    }

    private LinearGradient cachedRimShader(float t, float b, int topColor, int baseEdge,
            int botColor, float reachMode) {
        final int tBits = Float.floatToRawIntBits(t);
        final int bBits = Float.floatToRawIntBits(b);
        final int modeBits = Float.floatToRawIntBits(reachMode);
        for (int i = 0; i < rimCount; i++) {
            if (rimT[i] == tBits && rimB[i] == bBits && rimTop[i] == topColor
                    && rimBase[i] == baseEdge && rimBot[i] == botColor && rimMode[i] == modeBits) {
                return rimVal[i];
            }
        }
        final LinearGradient shader;
        if (reachMode >= 0f) {
            shader = new LinearGradient(0f, t, 0f, b,
                    new int[] {topColor, baseEdge, baseEdge, botColor},
                    new float[] {0f, reachMode, 1f - reachMode, 1f},
                    Shader.TileMode.CLAMP);
        } else if (reachMode == -1f) {
            shader = new LinearGradient(0f, t, 0f, b,
                    new int[] {topColor, baseEdge, baseEdge},
                    STOPS_HALF,
                    Shader.TileMode.CLAMP);
        } else {
            shader = new LinearGradient(0f, t, 0f, b,
                    new int[] {baseEdge, baseEdge, botColor},
                    STOPS_HALF,
                    Shader.TileMode.CLAMP);
        }
        final int slot = rimCount < CACHE_SIZE ? rimCount++ : (rimNext++ & (CACHE_SIZE - 1));
        rimT[slot] = tBits;
        rimB[slot] = bBits;
        rimTop[slot] = topColor;
        rimBase[slot] = baseEdge;
        rimBot[slot] = botColor;
        rimMode[slot] = modeBits;
        rimVal[slot] = shader;
        return shader;
    }

    /** Up to [amount] of [tint] over [base], as far as [ink] still reads on it at 4.5:1. */
    static int readableBlend(int base, int tint, float amount, int ink, int page) {
        for (int step = Math.round(amount * 100f); step > 0; step--) {
            int color = ColorUtils.blendARGB(base, tint, step / 100f);
            if (ColorUtils.calculateContrast(ink, ColorUtils.compositeColors(color, page)) >= 4.5)
                return color;
        }
        return base;
    }

    /** A View keeps its native animated fill and corners while the package supplies its material. */
    void drawSurface(Canvas c, int d, int part, float w, float h, float r, boolean on, int color) {
        r = Math.min(r, Math.min(w, h) / 2f);
        if (d == 11) ledge(c, part, w, h, r, on, true, color);
        else if (d == 12) chamber(c, part, w, h, r, on, true, color);
        else if (d == 21) machined(c, part, w, h, r, on, true, color);
        else if (d == 22) plate(c, part, w, h, r, on, true, color);
        else if (d == 31) lumen(c, part, w, h, r, on, true, color);
        else if (d == 32) {
            // The selected sound mode is the lens.
            frost(c, color == face(32, KNOB, true, true) ? KNOB : part, w, h, r, on, true, color);
        } else if (d == 51) litWell(c, part, w, h, r, on, true, color);
        else if (d == 52) {
            fill(c, 0f, 0f, w, h, r, color);
            stroke(c, 0f, 0f, w, h, r, on ? mark : boundary, on ? 1.8f : 1.4f);
        } else if (d == 61 || d == 62) edged(c, d, w, h, r, on, color);
        else if (d == 71 || d == 72) {
            int p = d == 71 && color == face(71, KNOB, true, true) ? KNOB : part;
            glass(c, d, p, w, h, r, on, true, color);
        } else fill(c, 0f, 0f, w, h, r, color);
    }

    // Bar meter's and Dial's View buttons: the animated fill, edged as their QS buttons. Lit, the
    // edge is the accent; the selected sound mode's neutral face is Dial's dial.
    private void edged(Canvas c, int d, float w, float h, float r, boolean on, int color) {
        fill(c, 0f, 0f, w, h, r, color);
        if (d == 61) {
            stroke(c, 1.5f, 1.5f, w - 1.5f, h - 1.5f, Math.max(0f, r - 1.5f), track, 2f);
            stroke(c, 0f, 0f, w, h, r,
                    on ? mark : ColorUtils.setAlphaComponent(boundary, 166), 1.5f);
        } else {
            stroke(c, 0f, 0f, w, h, r, on ? mark : boundary, on && color == panel ? 2f : 1f);
        }
    }

    private void glass(Canvas c, int d, int part, float w, float h, float r, boolean on,
            boolean enabled, int base) {
        if (part == KEY && (d != 71 || !on || !enabled)) return;
        boolean lens = d == 71 && (part == KEY || part == KNOB);
        if (lens) {
            fill(c, 0f, 0f, w, h, r, base);
            int rimEdge = enabled ? onGlassMark : disabledControl;
            int topLight = !solid && enabled && glint > 0f
                    ? ColorUtils.setAlphaComponent(Color.WHITE, Math.round(255f * glint)) : 0;
            gradientRim(c, 0f, 0f, w, h, r, topLight, rimEdge, 0, 1.2f);
            return;
        }
        int save = c.save();
        Path outline = outlineInto(clipPath, 0f, 0f, w, h, r);
        c.clipPath(outline);
        if (part != RIM) {
            // The gradient replaces the coat's RGB; it does not add another translucent surface.
            int body = ColorUtils.setAlphaComponent(base, Math.round(255f *
                    (!enabled || solid ? 1f : coat)));
            if (!enabled || solid) {
                fill(c, 0f, 0f, w, h, r, body);
            } else {
                int top = ColorUtils.blendARGB(body, ColorUtils.setAlphaComponent(Color.WHITE,
                        body >>> 24), d == 71 ? reflection : Math.min(reflection, .08f));
                int bottom = d == 71 && on
                        ? ColorUtils.blendARGB(body, ColorUtils.setAlphaComponent(glassMark,
                                body >>> 24), .18f) : body;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.WHITE);
                paint.setShader(new LinearGradient(0f, 0f, 0f, h,
                        new int[] {top, body, bottom}, STOPS_GLASS_BODY,
                        Shader.TileMode.CLAMP));
                c.drawPath(outline, paint);
                paint.setShader(null);
            }
        }
        c.restoreToCount(save);
        if (notification && enabled && !on) {
            // The notification's card (AlphaVariationDesigns).
            int light = ColorUtils.setAlphaComponent(Color.WHITE, d == 71 ? 107 : 92);
            int rim = d == 71 ? glassMark
                    : ColorUtils.setAlphaComponent(mark, Math.round(Color.alpha(mark) * .55f));
            gradientRim(c, 0f, 0f, w, h, r, light, rim, 0, d == 71 ? 1.4f : 1f);
            return;
        }
        int edge = !enabled ? disabledControl : on ? glassMark : boundary;
        int topLight = !solid && enabled && glint > 0f
                ? ColorUtils.setAlphaComponent(Color.WHITE, Math.round(255f * glint)) : 0;
        gradientRim(c, 0f, 0f, w, h, r, topLight, edge, 0, d == 71 ? 1.4f : 1f);
    }

    // Machined key: a satin face inside a unified bevelled perimeter rim, and the icon in a
    // recessed chamber. Lit, the face is the accent and the chamber the mark.
    private void machined(
            Canvas c, int part, float w, float h, float r, boolean on, boolean enabled) {
        machined(c, part, w, h, r, on, enabled, face(21, part, on, enabled));
    }

    private void machined(Canvas c, int part, float w, float h, float r, boolean on,
            boolean enabled, int base) {
        if (!enabled) {
            disabled(c, part, w, h, r);
            return;
        }
        if (part == KEY) {
            fill(c, 0f, 0f, w, h, r, base);
            // Recessed: shaded along its top rim, caught by the light along its lower rim.
            gradientRim(c, 0f, 0f, w, h, r, 0x38000000, Color.TRANSPARENT, 0x38FFFFFF, 1.2f);
            return;
        }
        boolean lit = on || part == KNOB;
        boolean card = part == MEDIA || part == RIM;
        if (part != RIM) {
            gradient(c, w, h, r, h * .36f, base, lit
                    ? cachedReadableBlend(base, Color.BLACK, .22f, onControl, page)
                    : cachedReadableBlend(base, Color.BLACK, .1f, text, page), 1f);
        }
        int edge = card ? ColorUtils.setAlphaComponent(boundary, 128) : lit ? mark : boundary;
        gradientRim(c, 0f, 0f, w, h, r, 0x47FFFFFF, edge, 0x61000000, card ? 1f : 1.5f);
    }

    // Signal plate: neutral metal in a satin light, its state on an accent edge. Lit, the plate
    // takes the panel's tone. The notification shade's buttons wear the lit edge on their own
    // face, as the notifications do.
    private void plate(Canvas c, int part, float w, float h, float r, boolean on, boolean enabled,
            int base) {
        if (part == KEY) return;
        if (!enabled) {
            disabled(c, part, w, h, r);
            return;
        }
        boolean card = part == MEDIA || part == RIM;
        if (part != RIM) {
            gradient(c, w, h, r, h * .7f, cachedReadableBlend(base, Color.WHITE, .14f, text, page),
                    base, 1f);
        }
        if (card) {
            gradientRim(c, 0f, 0f, w, h, r, 0x2EFFFFFF, ColorUtils.setAlphaComponent(boundary, 128),
                    0x4D000000, 1f);
        } else if (on || part == KNOB || notification) {
            gradientRim(c, 0f, 0f, w, h, r, 0x47FFFFFF, mark, 0, 1.5f);
        } else {
            gradientRim(c, 0f, 0f, w, h, r, 0x2EFFFFFF, boundary, 0x4D000000, 1.5f);
        }
    }

    // Lumen: a smoked face with a fine rim. Lit, light gathers under the top of the face and the
    // rim glows. The notification shade's buttons take the notifications' look.
    private void lumen(Canvas c, int part, float w, float h, float r, boolean on, boolean enabled) {
        boolean lit = (on || part == KNOB) && part != MEDIA && part != RIM;
        lumen(c, part, w, h, r, on, enabled, lit ? active : face(31, part, false, true));
    }

    private void lumen(Canvas c, int part, float w, float h, float r, boolean on, boolean enabled,
            int base) {
        if (part == KEY) return;
        if (!enabled) {
            disabled(c, part, w, h, r);
            return;
        }
        boolean card = part == MEDIA || part == RIM;
        if (!(on || part == KNOB) || card) {
            if (part != RIM) fill(c, 0f, 0f, w, h, r, base);
            if (notification) {
                // The notification's card (AlphaVariationDesigns, Lumen).
                float reach = (float) Math.hypot(w / 2f, h) * .68f;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.WHITE);
                paint.setShader(new RadialGradient(w / 2f, 0f, reach,
                        ColorUtils.setAlphaComponent(glassMark, 61), Color.TRANSPARENT,
                        Shader.TileMode.CLAMP));
                drawFilledOutline(c, w, h, r);
                paint.setShader(null);
                gradientRim(c, 0f, 0f, w, h, r, 0x42FFFFFF,
                        ColorUtils.setAlphaComponent(glassMark, 166), 0, 1.5f);
                return;
            }
            gradientRim(c, 0f, 0f, w, h, r, 0x2EFFFFFF,
                    ColorUtils.setAlphaComponent(boundary, card ? 128 : 115), 0,
                    card ? 1f : 1.5f);
            return;
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setShader(new RadialGradient(w / 2f, h * .15f, Math.max(h, w * .6f),
                cachedReadableBlend(active, glassMark, .38f, onActive, page), base,
                Shader.TileMode.CLAMP));
        drawFilledOutline(c, w, h, r);
        paint.setShader(null);
        stroke(c, 1.5f, 1.5f, w - 1.5f, h - 1.5f, Math.max(0f, r - 1.5f),
                ColorUtils.setAlphaComponent(glassMark, 36), 4f);
        gradientRim(c, 0f, 0f, w, h, r, 0x45FFFFFF, glassMark, 0, 1.5f);
    }

    // Frost lens: a soft reflection over the face, and the icon in a floating lens. Lit, the
    // reflection takes the glass accent and the face a trace of it.
    private void frost(Canvas c, int part, float w, float h, float r, boolean on, boolean enabled,
            int base) {
        if (!enabled) {
            disabled(c, part, w, h, r);
            return;
        }
        boolean night = ColorUtils.calculateLuminance(page) < .5;
        if (part == KEY || part == KNOB) {
            fill(c, 0f, 0f, w, h, r, base);
            gradientRim(c, 0f, 0f, w, h, r, 0x38FFFFFF,
                    on || part == KNOB ? glassMark : boundary, 0, 1f);
            return;
        }
        boolean card = part == MEDIA || part == RIM;
        boolean lit = on && !card;
        int neutral = inactiveColor(32, page, inset);
        if (part != RIM) {
            gradient(c, w, h, r, 0f,
                    lit ? cachedReadableBlend(neutral, glassMark, .36f, text, page)
                            : cachedReadableBlend(base, Color.WHITE, .14f, text, page),
                    base, lit ? .54f : .46f);
        }
        int edge = lit ? glassMark : night && !card ? ColorUtils.setAlphaComponent(Color.WHITE, 71)
                : ColorUtils.setAlphaComponent(boundary, 128);
        gradientRim(c, 0f, 0f, w, h, r,
                ColorUtils.setAlphaComponent(Color.WHITE, night ? 92 : 153), edge, 0, 1f);
    }

    private void disabled(Canvas c, int part, float w, float h, float r) {
        if (part == KEY) return;
        if (part != RIM) fill(c, 0f, 0f, w, h, r, disabledTrack);
        stroke(c, 0f, 0f, w, h, r, faded(disabledControl), 1f);
    }

    /** Fills the face with [from] at its top, turning to [to] by [end] of the way to (dx, h). */
    private void gradient(Canvas c, float w, float h, float r, float dx, int from, int to,
            float end) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setShader(cachedTwoStop(dx * end, h * end, from, to));
        drawFilledOutline(c, w, h, r);
        paint.setShader(null);
    }

    private void drawFilledOutline(Canvas c, float w, float h, float r) {
        if (contour != null) {
            c.drawPath(outline(0f, 0f, w, h, r), paint);
        } else {
            float corner = Math.min(r, Math.min(w, h) / 2f);
            c.drawRoundRect(0f, 0f, w, h, corner, corner, paint);
        }
    }

    /**
     * A single unified perimeter stroke along the rounded outline, carrying top neutral light
     * and/or bottom shade smoothly into {@code baseEdge} around every corner.
     */
    private void gradientRim(Canvas c, float l, float t, float r, float b, float radius,
            int topLight, int baseEdge, int bottomShade, float width) {
        if (topLight == 0 && bottomShade == 0) {
            if (baseEdge != 0) stroke(c, l, t, r, b, radius, baseEdge, width);
            return;
        }
        float half = width / 2f;
        rect.set(l + half, t + half, r - half, b - half);
        if (rect.isEmpty()) return;
        float corner = Math.max(0f, Math.min(radius, Math.min(r - l, b - t) / 2f) - half);
        int topColor = topLight != 0 ? ColorUtils.compositeColors(topLight, baseEdge) : baseEdge;
        int botColor = bottomShade != 0
                ? ColorUtils.compositeColors(bottomShade, baseEdge) : baseEdge;
        float span = Math.max(1f, b - t);
        float reachMode;
        if (topLight != 0 && bottomShade != 0) {
            reachMode = Math.min(.45f, Math.max(8f, radius) / span);
        } else if (topLight != 0) {
            reachMode = -1f;
        } else {
            reachMode = -2f;
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.WHITE);
        paint.setStrokeWidth(width);
        paint.setShader(cachedRimShader(t, b, topColor, baseEdge, botColor, reachMode));
        shape(c, corner);
        paint.setShader(null);
    }

    // Ledge: a clean face over one lower edge, as its slider's track. Lit, the face is the accent
    // and the edge its shade.
    private void ledge(
            Canvas c, int part, float w, float h, float r, boolean on, boolean enabled) {
        ledge(c, part, w, h, r, on, enabled, face(11, part, on, enabled));
    }

    private void ledge(Canvas c, int part, float w, float h, float r, boolean on,
            boolean enabled, int base) {
        if (part == KEY) return;
        float face = h - LEDGE;
        int rim = ColorUtils.setAlphaComponent(boundary, 128);
        if (part == RIM) {
            // Artwork covers the media card's face and its edge alike: draw the edge again.
            int save = c.save();
            clip(c, 0f, 0f, w, h, r);
            c.clipOutPath(outline(0f, 0f, w, face, r));
            fill(c, 0f, 0f, w, h, r, boundary);
            c.restoreToCount(save);
            stroke(c, 0f, 0f, w, face, r, rim, 1f);
            return;
        }
        if (!enabled) {
            fill(c, 0f, 0f, w, h, r, disabledTrack);
            stroke(c, 0f, 0f, w, h, r, faded(disabledControl), 1f);
            return;
        }
        boolean lit = on || part == KNOB;
        fill(c, 0f, LEDGE, w, h, r, lit ? ColorUtils.blendARGB(base, Color.BLACK, .45f)
                : notification ? AlphaSliderDesigns.LEDGE_SHADE : boundary);
        fill(c, 0f, 0f, w, face, r, base);
        stroke(c, 0f, 0f, w, face, r,
                part == MEDIA ? rim : lit || notification ? mark : boundary, 1f);
    }

    // Inset chamber: a recessed tonal face. Lit, an accent frame holds it, shaded under its top.
    private void chamber(
            Canvas c, int part, float w, float h, float r, boolean on, boolean enabled) {
        chamber(c, part, w, h, r, on, enabled, face(12, part, on, enabled));
    }

    private void chamber(Canvas c, int part, float w, float h, float r, boolean on,
            boolean enabled, int base) {
        if (part == KEY) return;
        if (!enabled) {
            if (part != RIM) fill(c, 0f, 0f, w, h, r, disabledTrack);
            stroke(c, 0f, 0f, w, h, r, faded(disabledControl), 1f);
            return;
        }
        if (part == MEDIA || part == RIM) {
            if (part == MEDIA) fill(c, 0f, 0f, w, h, r, base);
            stroke(c, 0f, 0f, w, h, r, ColorUtils.setAlphaComponent(boundary, 128), 1f);
            return;
        }
        // The notification shade's buttons wear the lit look, as its notifications do.
        boolean lit = on || part == KNOB || notification;
        fill(c, 0f, 0f, w, h, r, base);
        if (lit) {
            int save = c.save();
            clip(c, 0f, 0f, w, h, r);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            paint.setShader(new LinearGradient(0f, 0f, 0f, CHAMBER_LIGHT,
                    chamberLight(), Color.TRANSPARENT, Shader.TileMode.CLAMP));
            c.drawRect(0f, 0f, w, CHAMBER_LIGHT, paint);
            paint.setShader(null);
            c.restoreToCount(save);
        }
        stroke(c, 0f, 0f, w, h, r, lit ? mark : boundary, 1.5f);
    }

    // Bar meter: a neutral key in a frame of its slider's track. Lit, an accent edge; the face
    // stays neutral.
    private void meter(
            Canvas c, int part, float w, float h, float r, boolean on, boolean enabled) {
        if (part == KEY) return;
        if (!enabled) {
            if (part != RIM) fill(c, 0f, 0f, w, h, r, disabledTrack);
            stroke(c, 0f, 0f, w, h, r, faded(disabledControl), 1f);
            return;
        }
        boolean lit = on || part == KNOB;
        boolean card = part == MEDIA || part == RIM;
        float edge = card ? 1f : 1.5f;
        if (part != RIM) fill(c, 0f, 0f, w, h, r, face(61, part, on, true));
        stroke(c, edge, edge, w - edge, h - edge, Math.max(0f, r - edge), track, 2f);
        // The notification shade's buttons wear the lit edge, as its notifications do.
        stroke(c, 0f, 0f, w, h, r, lit || notification ? mark
                : ColorUtils.setAlphaComponent(boundary, card ? 128 : 166), edge);
    }

    // Dial: a quiet face, and the icon in a dial ringed in the accent when lit. The selected
    // sound mode is the dial.
    private void dial(Canvas c, int part, float w, float h, float r, boolean on, boolean enabled) {
        if (!enabled) {
            if (part == KEY) return;
            if (part != RIM) fill(c, 0f, 0f, w, h, r, disabledTrack);
            stroke(c, 0f, 0f, w, h, r, faded(disabledControl), 1f);
            return;
        }
        if (part == KEY || part == KNOB) {
            fill(c, 0f, 0f, w, h, r, panel);
            stroke(c, 0f, 0f, w, h, r, on || part == KNOB ? mark : boundary, 2f);
            return;
        }
        if (part != RIM) fill(c, 0f, 0f, w, h, r, face(62, part, on, true));
        stroke(c, 0f, 0f, w, h, r, part == MEDIA || part == RIM
                ? ColorUtils.setAlphaComponent(boundary, 128) : on ? mark : boundary, 1f);
    }

    // Lit well: a frame around a recessed well, as its slider's track. A tile lights its well
    // inside one accent contour, and an accent key holds its icon. A button lit is the key.
    private void litWell(
            Canvas c, int part, float w, float h, float r, boolean on, boolean enabled) {
        litWell(c, part, w, h, r, on, enabled, face(51, part, on, enabled));
    }

    private void litWell(Canvas c, int part, float w, float h, float r, boolean on,
            boolean enabled, int base) {
        int edge = enabled ? boundary : ColorUtils.setAlphaComponent(disabledControl, 153);
        switch (part) {
            case KEY:
                if (!enabled) return;
                fill(c, 0f, 0f, w, h, r, on ? control : panel);
                if (!on) stroke(c, 0f, 0f, w, h, r, boundary, 1f);
                return;
            case KNOB:
                fill(c, 0f, 0f, w, h, r, enabled ? base : disabledTrack);
                if (!enabled) stroke(c, 0f, 0f, w, h, r, edge, 1f);
                return;
            case RIM:
                stroke(c, 0f, 0f, w, h, r, track, 3f);
                stroke(c, 0f, 0f, w, h, r, edge, 1f);
                return;
            default:
                break;
        }
        // As the notification's card, whose track frames its body 3.5dp deep.
        float frame = part != BUTTON ? 3f : notification && !on ? 3.5f : 2f;
        boolean key = on && part == BUTTON;
        float inner = Math.max(2f, r - frame);
        fill(c, 0f, 0f, w, h, r, track);
        stroke(c, 0f, 0f, w, h, r, edge, 1f);
        fill(c, frame, frame, w - frame, h - frame, inner, base);
        if (on && !key && enabled) {
            stroke(c, frame, frame, w - frame, h - frame, inner, mark, 1.2f);
        }
    }

    // Wireframe: an open face in one contour. On is an accent wash inside the accent contour.
    private void wireframe(
            Canvas c, int part, float w, float h, float r, boolean on, boolean enabled) {
        if (part == KEY) return;
        boolean lit = enabled && (on || part == KNOB);
        if (part != RIM) fill(c, 0f, 0f, w, h, r, face(52, part, on, enabled));
        if (!enabled) {
            stroke(c, 0f, 0f, w, h, r, ColorUtils.setAlphaComponent(disabledControl, 153), 1f);
        } else if (lit) {
            stroke(c, 0f, 0f, w, h, r, mark, 1.8f);
        } else if (part == MEDIA || part == RIM) {
            stroke(c, 0f, 0f, w, h, r, ColorUtils.setAlphaComponent(boundary, 128), 1f);
        } else {
            stroke(c, 0f, 0f, w, h, r, notification ? mark : boundary, 1.4f);
        }
    }

    private int wash() {
        return wireframeWash(page, mark);
    }

    private static int faded(int color) {
        return ColorUtils.setAlphaComponent(color, 153);
    }

    private Path outline(float l, float t, float r, float b, float radius) {
        return outlineInto(path, l, t, r, b, radius);
    }

    private Path outlineInto(Path target, float l, float t, float r, float b, float radius) {
        float corner = Math.min(radius, Math.min(r - l, b - t) / 2f);
        if (contour != null) {
            contour.inscribe(target, l, t, r, b, corner);
            return target;
        }
        target.reset();
        rect.set(l, t, r, b);
        target.addRoundRect(rect, corner, corner, Path.Direction.CW);
        return target;
    }

    /**
     * {@link #rect} rounded to {@code corner}, or the {@link #contour} it holds, in
     * {@link #paint}.
     */
    private void shape(Canvas c, float corner) {
        if (contour != null) {
            contour.inscribe(path, rect.left, rect.top, rect.right, rect.bottom, corner);
            c.drawPath(path, paint);
        } else {
            c.drawRoundRect(rect, corner, corner, paint);
        }
    }

    private void clip(Canvas c, float l, float t, float r, float b, float radius) {
        c.clipPath(outline(l, t, r, b, radius));
    }

    private void fill(Canvas c, float l, float t, float r, float b, float radius, int color) {
        if (r <= l || b <= t) return;
        rect.set(l, t, r, b);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        shape(c, Math.min(radius, Math.min(r - l, b - t) / 2f));
    }

    /** A line inside the edge of the shape. */
    private void stroke(
            Canvas c, float l, float t, float r, float b, float radius, int color, float width) {
        float half = width / 2f;
        rect.set(l + half, t + half, r - half, b - half);
        if (rect.isEmpty()) return;
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(color);
        paint.setStrokeWidth(width);
        shape(c, Math.max(0f, Math.min(radius, Math.min(r - l, b - t) / 2f) - half));
    }
}
