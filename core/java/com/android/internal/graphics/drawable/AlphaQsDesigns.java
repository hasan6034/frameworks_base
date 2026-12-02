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
    /** Ledge's lower edge, as deep as its slider's. */
    private static final float LEDGE = 2f;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();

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

    static int glassNeutral(int page, int inset) {
        return ColorUtils.blendARGB(page, inset, .56f);
    }

    static boolean splitTile(int d) {
        return d == 41;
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

    void draw(
            Canvas c, int d, int part, float w, float h, float radius, boolean on, boolean enabled) {
        draw(c, d, part, w, h, radius, on, enabled, 60f);
    }

    void draw(Canvas c, int d, int part, float w, float h, float radius, boolean on,
            boolean enabled, float splitAt) {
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
            case 41:
                splitBlock(c, part, w, h, r, on, enabled, splitAt);
                break;
            case 42:
                facet(c, part, w, h, r, on, enabled);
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
        if (d == 41) {
            if (!enabled) return disabledTrack;
            // Unlit, both pieces take the neutral of the slider's track and the panels.
            if (!lit) return inset;
            return part == WIDE_TILE ? active : control;
        }
        if (d == 42) return !enabled ? disabledTrack : lit ? active : panel;
        int neutral = inactiveColor(d, page, inset);
        if (d == 52) return enabled && lit ? wash() : neutral;
        if (!enabled) return disabledTrack;
        if (d == 11) return lit ? control : neutral;
        if (d == 12) return lit ? active : neutral;
        if (d == 21) {
            // The chamber is the face's colour, recessed: lit, the mark is the accent itself.
            if (part == KEY) {
                return on ? recess(mark, onMark, .16f)
                        : readableBlend(neutral, Color.BLACK, .12f, text, page);
            }
            return lit ? control : neutral;
        }
        // Signal plate stays neutral metal: lit, it takes the panel's tone.
        if (d == 22) return lit ? panel : neutral;
        if (d == 31) return lit ? active : neutral;
        if (d == 32) {
            if (part == KEY || part == KNOB) {
                return lit ? readableBlend(neutral, glassMark, .2f, text, page)
                        : ColorUtils.blendARGB(neutral, glassMark, .03f);
            }
            return lit ? readableBlend(neutral, glassMark, .12f, text, page) : neutral;
        }
        // Bar meter's lit key stays neutral: its edge and signal light instead.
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
        if (d == 41 || d == 42) {
            if (!enabled) return onDisabledTrack;
            if (!on && part != KNOB) return text;
            return d == 41 && part != WIDE_TILE ? onControl : onActive;
        }
        if (d == 52) return enabled ? text : disabled;
        if (!enabled) return onDisabledTrack;
        if (d == 11) return on || part == KNOB ? onControl : text;
        if (d == 12) return on || part == KNOB ? onActive : text;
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

    private void splitBlock(Canvas c, int part, float w, float h, float r, boolean on,
            boolean enabled, float splitAt) {
        if (part == KEY || part == RIM) return;
        if (part == WIDE_TILE && w > h) {
            float cut = Math.max(4f, Math.min(splitAt, w - 7f));
            piece(c, 0f, cut, h, r, true, face(41, TILE, on, enabled));
            piece(c, cut + 3f, w, h, r, false, face(41, WIDE_TILE, on, enabled));
        } else if (part == BAR) {
            float block = (w - 6f) / 3f;
            int fill = face(41, BAR, false, enabled);
            piece(c, 0f, block, h, r, true, fill);
            fill(c, block + 3f, 0f, 2f * block + 3f, h, 2f, fill);
            piece(c, 2f * block + 6f, w, h, r, false, fill);
        } else {
            fill(c, 0f, 0f, w, h, r, face(41, part, on, enabled));
        }
    }

    private void piece(Canvas c, float left, float right, float h, float r, boolean start,
            int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        c.drawPath(SplitTrackPath.create(left, 0f, right, h, r, 2f, false, start, 0f), paint);
    }

    private void facet(Canvas c, int part, float w, float h, float r, boolean on,
            boolean enabled) {
        facet(c, part, w, h, r, on, enabled, face(42, part, on, enabled));
    }

    private void facet(Canvas c, int part, float w, float h, float r, boolean on,
            boolean enabled, int base) {
        if (part == KEY) return;
        if (part == RIM) {
            stroke(c, 0f, 0f, w, h, r, boundary, 1f);
            return;
        }
        fill(c, 0f, 0f, w, h, r, base);
        if (!enabled) return;
        int save = c.save();
        Path outline = new Path(outline(0f, 0f, w, h, r));
        c.clipPath(outline);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(on || part == KNOB
                ? readableBlend(base, control, .28f, ink(42, part, on, true), page) : inset);
        c.drawPath(facetPath(w, h, on || part == KNOB ? .6f : .64f), paint);
        c.restoreToCount(save);
    }

    /**
     * Ribbon bar's diagonal: what lies past a line 20° off vertical that crosses the face at [at]
     * of its width, half way down.
     */
    static Path facetPath(float w, float h, float at) {
        Path facet = new Path();
        float cut = w * at;
        facet.moveTo(cut + h * .18f, 0f);
        facet.lineTo(w, 0f);
        facet.lineTo(w, h);
        facet.lineTo(cut - h * .18f, h);
        facet.close();
        return facet;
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
        } else if (d == 42) facet(c, part, w, h, r, on, true, color);
        else if (d == 51) litWell(c, part, w, h, r, on, true, color);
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
        Path outline = new Path(outline(0f, 0f, w, h, r));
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
                        new int[] {top, body, bottom}, new float[] {0f, .46f, 1f},
                        Shader.TileMode.CLAMP));
                c.drawPath(outline, paint);
                paint.setShader(null);
            }
        }
        c.restoreToCount(save);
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
                    ? readableBlend(base, Color.BLACK, .22f, onControl, page)
                    : readableBlend(base, Color.BLACK, .1f, text, page), 1f);
        }
        int edge = card ? ColorUtils.setAlphaComponent(boundary, 128) : lit ? mark : boundary;
        gradientRim(c, 0f, 0f, w, h, r, 0x47FFFFFF, edge, 0x61000000, card ? 1f : 1.5f);
    }

    // Signal plate: neutral metal in a satin light, its state on an accent edge. Lit, the plate
    // takes the panel's tone and an accent bar runs along its lower edge.
    private void plate(Canvas c, int part, float w, float h, float r, boolean on, boolean enabled,
            int base) {
        if (part == KEY) return;
        if (!enabled) {
            disabled(c, part, w, h, r);
            return;
        }
        boolean lit = on || part == KNOB;
        boolean card = part == MEDIA || part == RIM;
        if (part != RIM) {
            gradient(c, w, h, r, h * .7f, readableBlend(base, Color.WHITE, .14f, text, page), base,
                    1f);
        }
        int edge = card ? ColorUtils.setAlphaComponent(boundary, 128) : lit ? mark : boundary;
        if (lit && !card) {
            int save = c.save();
            clip(c, 0f, 0f, w, h, r);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(mark);
            c.drawRect(0f, h - 3f, w, h, paint);
            c.restoreToCount(save);
            gradientRim(c, 0f, 0f, w, h, r, 0x47FFFFFF, edge, 0, 1.5f);
        } else {
            gradientRim(c, 0f, 0f, w, h, r, 0x2EFFFFFF, edge, 0x4D000000, card ? 1f : 1.5f);
        }
    }

    // Lumen: a smoked face with a fine rim. Lit, light gathers under the top of the face and the
    // rim glows.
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
            gradientRim(c, 0f, 0f, w, h, r, 0x2EFFFFFF,
                    ColorUtils.setAlphaComponent(boundary, card ? 128 : 115), 0,
                    card ? 1f : 1.5f);
            return;
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setShader(new RadialGradient(w / 2f, h * .15f, Math.max(h, w * .6f),
                readableBlend(active, glassMark, .38f, onActive, page), base,
                Shader.TileMode.CLAMP));
        c.drawPath(outline(0f, 0f, w, h, r), paint);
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
            gradient(c, w, h, r, 0f, lit ? readableBlend(neutral, glassMark, .36f, text, page)
                    : readableBlend(base, Color.WHITE, .14f, text, page), base, lit ? .54f : .46f);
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
        paint.setShader(new LinearGradient(0f, 0f, dx * end, h * end, from, to,
                Shader.TileMode.CLAMP));
        c.drawPath(outline(0f, 0f, w, h, r), paint);
        paint.setShader(null);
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
        Shader shader;
        if (topLight != 0 && bottomShade != 0) {
            float reach = Math.min(.45f, Math.max(8f, radius) / span);
            shader = new LinearGradient(0f, t, 0f, b,
                    new int[] {topColor, baseEdge, baseEdge, botColor},
                    new float[] {0f, reach, 1f - reach, 1f},
                    Shader.TileMode.CLAMP);
        } else if (topLight != 0) {
            shader = new LinearGradient(0f, t, 0f, b,
                    new int[] {topColor, baseEdge, baseEdge},
                    new float[] {0f, .5f, 1f},
                    Shader.TileMode.CLAMP);
        } else {
            shader = new LinearGradient(0f, t, 0f, b,
                    new int[] {baseEdge, baseEdge, botColor},
                    new float[] {0f, .5f, 1f},
                    Shader.TileMode.CLAMP);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.WHITE);
        paint.setStrokeWidth(width);
        paint.setShader(shader);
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
        fill(c, 0f, LEDGE, w, h, r,
                lit ? ColorUtils.blendARGB(base, Color.BLACK, .45f) : boundary);
        fill(c, 0f, 0f, w, face, r, base);
        stroke(c, 0f, 0f, w, face, r, part == MEDIA ? rim : lit ? mark : boundary, 1f);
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
        boolean lit = on || part == KNOB;
        fill(c, 0f, 0f, w, h, r, base);
        if (lit) {
            int save = c.save();
            clip(c, 0f, 0f, w, h, r);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            paint.setShader(new LinearGradient(0f, 0f, 0f, 3f,
                    ColorUtils.setAlphaComponent(boundary, 115), Color.TRANSPARENT,
                    Shader.TileMode.CLAMP));
            c.drawRect(0f, 0f, w, 3f, paint);
            paint.setShader(null);
            c.restoreToCount(save);
        }
        stroke(c, 0f, 0f, w, h, r, lit ? mark : boundary, 1.5f);
    }

    // Bar meter: a neutral key in a frame of its slider's track. Lit, an accent edge and a lit
    // signal; the face stays neutral.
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
        stroke(c, 0f, 0f, w, h, r, lit ? mark
                : ColorUtils.setAlphaComponent(boundary, card ? 128 : 166), edge);
        if ((part == TILE || part == WIDE_TILE) && w >= 48f && h >= 40f) {
            // The signal: four bars at the bottom end, below the labels. A round corner moves
            // them inward, 5dp inside its edge. A RTL canvas arrives mirrored.
            float corner = Math.min(r, Math.min(w, h) / 2f), end = w - 11f;
            if (corner > 7f) {
                end = Math.min(end, w - corner + (float) Math.sqrt(
                        (corner - 5f) * (corner - 5f) - (corner - 7f) * (corner - 7f)));
            }
            int bar = lit ? mark : ColorUtils.setAlphaComponent(text, 64);
            for (int i = 0; i < 4; i++) {
                fill(c, end - 3f - i * 5f, h - 11f, end - i * 5f, h - 7f, 1f, bar);
            }
        }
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
        float frame = part == BUTTON ? 2f : 3f;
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
            stroke(c, 0f, 0f, w, h, r, boundary, 1.4f);
        }
    }

    private int wash() {
        return wireframeWash(page, mark);
    }

    private static int faded(int color) {
        return ColorUtils.setAlphaComponent(color, 153);
    }

    private Path outline(float l, float t, float r, float b, float radius) {
        float corner = Math.min(radius, Math.min(r - l, b - t) / 2f);
        if (contour != null) {
            contour.inscribe(path, l, t, r, b, corner);
            return path;
        }
        path.reset();
        rect.set(l, t, r, b);
        path.addRoundRect(rect, corner, corner, Path.Direction.CW);
        return path;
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
