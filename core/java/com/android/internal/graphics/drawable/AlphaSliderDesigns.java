/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.internal.graphics.drawable;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

import com.android.internal.graphics.ColorUtils;

/** Selected slider faces; coordinates are dp along the value axis. */
final class AlphaSliderDesigns {
    int mark, control, onControl, panel, page, inset, active, onActive, track, boundary, sub;
    int disabledTrack, disabledControl;
    float coat = 1f;
    boolean thumbIcon;
    /** No thumb covers the lit part's end, so a lit outline closes it. */
    boolean thumbless;
    /**
     * When true, the caller rotated the canvas -90°, so local +x points to screen-top and local
     * x = 0 sits at screen-bottom. Directional light and ledges follow screen-vertical.
     */
    boolean vertical;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();

    static float trackHeight(int d) {
        return switch (d) {
            case 11, 31, 62, 71 -> 12f;
            case 12, 61 -> 14f;
            case 21, 41 -> 16f;
            case 22, 52 -> 10f;
            case 32 -> 6f;
            case 42 -> 22f;
            case 51 -> 8f;
            case 72 -> 20f;
            default -> 16f;
        };
    }

    static float thumbWidth(int d, boolean qs) {
        return switch (d) {
            case 11 -> qs ? 14f : 16f;
            case 12 -> qs ? 12f : 14f;
            case 21 -> qs ? 14f : 15f;
            case 41 -> qs ? 12f : 15f;
            case 22 -> qs ? 16f : 18f;
            case 31 -> qs ? 16f : 20f;
            case 32, 62 -> qs ? 24f : 20f;
            case 42 -> 10f;
            case 51 -> qs ? 12f : 18f;
            case 52 -> qs ? 12f : 14f;
            case 72 -> qs ? 13f : 14f;
            case 61 -> 12f;
            case 71 -> 20f;
            default -> 4f;
        };
    }

    static float thumbHeight(int d, boolean qs) {
        // A bar stands as far across the track as AOSP's own thumb: never shorter than the track.
        // Only a lens or a dial sits inside it.
        if (qs)
            return switch (d) {
                case 32, 62 -> 24f;
                case 71 -> 20f;
                default -> 44f;
            };
        return switch (d) {
            case 11, 22, 52 -> 22f;
            case 12, 21, 41, 61, 72 -> 24f;
            case 31, 32, 62, 71 -> 20f;
            case 42 -> 16f;
            case 51 -> 18f;
            default -> 24f;
        };
    }

    static float gap(int d) {
        return d == 12 || d == 21 || d == 41 ? 3f : 0f;
    }

    void setColorFilter(ColorFilter filter) {
        paint.setColorFilter(filter);
    }

    void track(
            Canvas c,
            int d,
            boolean qs,
            float w,
            float h,
            float x,
            float lit,
            float fraction,
            float thumb,
            float radius,
            boolean enabled) {
        float r = Math.min(radius, h / 2f), cy = h / 2f;
        int edge = enabled ? boundary : disabledControl;
        int ink = enabled ? mark : disabledControl;
        int bed = enabled ? inset : disabledTrack;
        int neutral = enabled ? track : disabledTrack;
        int wash = enabled ? active : disabledTrack;
        int fill = enabled ? (qs ? control : mark) : disabledTrack;
        int glass = d / 10 == 7 ? AlphaQsDesigns.glassNeutral(page, inset)
                : mix(page, inset, .55f);
        if (gap(d) > 0f) {
            // Channel's split carries its leading band at Settings size only; in QS it is flat.
            boolean band = d == 41 && !qs;
            int activeFace = band ? wash : fill;
            int activeEdge = d == 21 && enabled ? 0x61FFFFFF : d == 12 || d == 41 ? 0 : edge;
            int unlitFace = band ? neutral : bed;
            int unlitEdge = d == 41 ? 0 : edge;
            if (thumbless) {
                continuous(
                        c,
                        w,
                        h,
                        lit,
                        r,
                        unlitFace,
                        activeFace,
                        unlitEdge,
                        activeEdge,
                        d == 41 ? 0f : 1f,
                        d == 21 && enabled ? 0x52FFFFFF : 0);
                if (band && enabled && lit > 0f) {
                    int save = c.save();
                    clip(c, 0f, 0f, w, h, r);
                    fill(c, 0f, 0f, Math.min(6f, lit), h, 0f, ink);
                    c.restoreToCount(save);
                }
                return;
            }
            float cut = thumb / 2f + gap(d);
            int topLight = d == 21 && enabled ? 0x52FFFFFF : 0;
            segment(c, 0f, Math.max(0f, x - cut), h, r, true, activeFace, activeEdge, topLight);
            segment(
                    c,
                    Math.min(w, x + cut),
                    w,
                    h,
                    r,
                    false,
                    unlitFace,
                    unlitEdge,
                    topLight);
            if (band && enabled) {
                Path outline = split(0f, Math.max(0f, x - cut), h, r, true);
                int save = c.save();
                c.clipPath(outline);
                fill(c, 0f, 0f, 6f, h, 0f, ink);
                c.restoreToCount(save);
            }
            return;
        }
        switch (d) {
            case 11:
                if (qs && enabled) {
                    if (vertical) {
                        fill(c, 0f, 0f, w, h, r, 0x66000000);
                        int save = c.save();
                        c.translate(2f, 0f);
                        continuous(
                                c,
                                Math.max(0f, w - 2f),
                                h,
                                Math.max(0f, lit - 2f),
                                r,
                                bed,
                                wash,
                                edge,
                                ink,
                                1f,
                                0);
                        c.restoreToCount(save);
                    } else {
                        fill(c, 0f, 2f, w, h, r, 0x66000000);
                        continuous(c, w, h - 2f, lit, r, bed, wash, edge, ink, 1f, 0);
                    }
                } else {
                    continuous(c, w, qs ? h - 2f : h, lit, r, bed, wash, edge, ink, 1f, 0);
                }
                break;
            case 22:
                fill(c, 0f, 0f, w, h, r, bed);
                stroke(c, 0f, 0f, w, h, r, edge, 1.2f);
                inner(c, w, h, lit, r, qs ? 2f : 1.5f, fill);
                break;
            case 31:
                continuous(
                        c,
                        w,
                        h,
                        lit,
                        r,
                        glass(glass, enabled),
                        glass(mix(glass, mark, .35f), enabled),
                        edge,
                        ink,
                        1.2f,
                        enabled ? 0x45FFFFFF : 0);
                if (!qs) innerBar(c, w, h, r, lit, 2f, 4f, ink);
                break;
            case 32:
                if (!qs && enabled && lit > 0f) {
                    int glow = c.save();
                    c.clipRect(0f, -2f, lit, h + 2f);
                    fill(c, 0f, -2f, w, h + 2f, r + 2f, ColorUtils.setAlphaComponent(mark, 56));
                    c.restoreToCount(glow);
                }
                continuous(
                        c,
                        w,
                        h,
                        lit,
                        r,
                        glass(glass, enabled),
                        qs ? glass(mix(glass, control, .62f), enabled) : ink,
                        edge,
                        0,
                        1f,
                        enabled ? 0x45FFFFFF : 0);
                break;
            case 42:
                if (qs) {
                    ribbon(c, w, h, lit, r, enabled);
                    break;
                }
                continuous(c, w, h, lit, r, neutral, wash, 0, 0, 0f);
                break;
            case 51:
                if (qs) {
                    // Lit well: a frame, a recessed well, and the lit part of the well in one
                    // contour.
                    float frame = h * .1f, well = Math.max(2f, r - frame);
                    fill(c, 0f, 0f, w, h, r, neutral);
                    stroke(c, 0f, 0f, w, h, r, edge, 1f);
                    fill(c, frame, frame, w - frame, h - frame, well, bed);
                    litPart(c, frame, frame, w - frame, h - frame, well, lit, wash, ink, 1.4f);
                    break;
                }
                int rail = c.save();
                c.translate(0f, cy - 4f);
                continuous(c, w, 8f, lit, innerCorner(r, h, 8f), neutral, wash, edge, ink, 1f);
                c.restoreToCount(rail);
                break;
            case 52:
                if (qs) {
                    // Match the tile's neutral and wash regardless of the surface below the track.
                    int body = enabled ? AlphaQsDesigns.inactiveColor(d, page, inset) : disabledTrack;
                    int tint = enabled ? AlphaQsDesigns.wireframeWash(page, mark) : disabledTrack;
                    continuous(c, w, h, lit, r, body, tint, edge, 0, 1.2f);
                    litPart(c, 0f, 0f, w, h, r, lit, 0, ink, 1.8f);
                    break;
                }
                continuous(c, w, h, lit, r, 0, 0, edge, ink, 1.2f);
                if (lit > 4f) line(c, 4f, cy, lit, cy, ink, 2f);
                break;
            case 61:
                if (qs) {
                    bars(c, w, h, r, fraction, enabled);
                    break;
                }
                continuous(c, w, h, lit, r, neutral, wash, edge, ink, 1f);
                for (float f : new float[] {.25f, .5f, .75f}) {
                    float tick = w * f;
                    int tone = enabled ? (tick < lit ? mark : sub) : edge;
                    line(c, tick, cy - 4f, tick, cy + 4f, tone, 1f);
                }
                break;
            case 62:
                if (qs) {
                    // Full-face dial: the fill takes the whole thickness and meets the dial as any
                    // lit part does.
                    continuous(c, w, h, lit, r, bed, mix(bed, fill, .6f), 0, 0, 0f);
                    stroke(c, 0f, 0f, w, h, r, edge, 1f);
                    break;
                }
                fill(c, 0f, 0f, w, h, r, neutral);
                stroke(c, 0f, 0f, w, h, r, ink, 1f);
                inner(c, w, h, lit, r, 2.5f, fill);
                for (float end : new float[] {14f, 9f, 4f})
                    if (w > end)
                        line(c, w - end, cy - 3f, w - end, cy + 3f, enabled ? sub : edge, 1f);
                break;
            case 71:
                if (qs) {
                    // Glass lens: tinted glass through the whole thickness, smooth upper
                    // reflection and one unified screen-vertical gradient border.
                    int tint =
                            ColorUtils.setAlphaComponent(
                                    enabled ? mark : disabledTrack,
                                    enabled ? Math.round(255f * (1f - (1f - coat) * .45f)) : 255);
                    continuous(c, w, h, lit, r, glass(glass, enabled), tint, 0, 0, 0f, 0);
                    if (enabled) {
                        int shine = c.save();
                        clip(c, 0f, 0f, w, h, r);
                        paint.setStyle(Paint.Style.FILL);
                        paint.setColor(Color.WHITE);
                        paint.setShader(
                                topDownShader(
                                        0f,
                                        0f,
                                        w,
                                        h,
                                        new int[] {0x28FFFFFF, Color.TRANSPARENT, Color.TRANSPARENT},
                                        new float[] {0f, .46f, 1f}));
                        c.drawRect(0f, 0f, w, h, paint);
                        paint.setShader(null);
                        c.restoreToCount(shine);
                    }
                    gradientStroke(c, 0f, 0f, w, h, r, enabled ? 0x66FFFFFF : 0, edge, 1.2f);
                    break;
                }
                fill(c, 0f, 0f, w, h, r, glass(enabled ? glass : disabledTrack, enabled));
                gradientStroke(c, 0f, 0f, w, h, r, enabled ? 0x59FFFFFF : 0, edge, 1f);
                innerBar(c, w, h, r, lit, 2f, 6f, ink);
                break;
            case 72:
                continuous(
                        c,
                        w,
                        h,
                        lit,
                        r,
                        glass(glass, enabled),
                        glass(mix(glass, mark, .38f), enabled),
                        edge,
                        ink,
                        1.2f,
                        enabled ? 0x59FFFFFF : 0);
                break;
            default:
                throw new IllegalArgumentException("Unknown slider design " + d);
        }
    }

    void thumb(Canvas c, int d, boolean qs, float w, float h, float radius, boolean enabled) {
        // The bar meter's thumb is one of the track's bars.
        if (qs && AlphaSliderLayout.barThumb(d)) return;
        float r = Math.min(radius, Math.min(w, h) / 2f), cx = w / 2f, cy = h / 2f;
        // The control corner is cut for a 28dp thumb; a larger dial or lens keeps that roundness.
        if (qs && AlphaSliderLayout.thumbIcon(d))
            r = Math.min(radius * Math.min(w, h) / 28f, Math.min(w, h) / 2f);
        if (!enabled) {
            fill(c, 0f, 0f, w, h, r, disabledControl);
            return;
        }
        switch (d) {
            case 11:
                if (vertical) {
                    fill(c, 0f, 0f, w, h, r, mix(mark, Color.BLACK, .45f));
                    fill(c, 2f, 0f, w, h, r, mark);
                } else {
                    fill(c, 0f, 2f, w, h, r, mix(mark, Color.BLACK, .45f));
                    fill(c, 0f, 0f, w, h - 2f, r, mark);
                }
                break;
            case 12:
                fill(c, 0f, 0f, w, h, r, mark);
                stroke(c, 0f, 0f, w, h, r, Color.WHITE, 1.5f);
                break;
            case 21:
                fill(c, 0f, 0f, w, h, r, mark);
                stroke(c, 0f, 0f, w, h, r, 0x80FFFFFF, 1f);
                fill(c, cx - 1f, cy - 6f, cx + 1f, cy + 6f, 1f, 0x59000000);
                break;
            case 22:
                fill(c, 0f, 0f, w, h, r, panel);
                stroke(c, 0f, 0f, w, h, r, Color.WHITE, 1.2f);
                fill(c, cx - 1.5f, 4f, cx + 1.5f, h - 4f, 1.5f, mark);
                break;
            case 31:
                fill(c, 0f, 0f, w, h, r, panel);
                stroke(c, 0f, 0f, w, h, r, mark, 1.4f);
                fill(c, cx - 4.5f, cy - 4.5f, cx + 4.5f, cy + 4.5f, 4.5f, mark);
                break;
            case 32:
                fill(
                        c,
                        0f,
                        0f,
                        w,
                        h,
                        r,
                        ColorUtils.setAlphaComponent(
                                mix(panel, Color.WHITE, .22f),
                                Math.round(255f * (1f - (1f - coat) * .2f))));
                gradientStroke(c, 0f, 0f, w, h, r, 0x99FFFFFF, mark, 1.4f);
                float dot = Math.min(w, h) * .16f;
                fill(c, cx - dot, cy - dot, cx + dot, cy + dot, dot, mark);
                break;
            case 41:
                fill(c, 0f, 0f, w, h, r, mark);
                if (!qs) fill(c, cx - 1f, cy - 6f, cx + 1f, cy + 6f, 1f, active);
                break;
            case 42:
                if (qs) {
                    // The accent, held apart from the lit part by its ink.
                    fill(c, 0f, 0f, w, h, r, control);
                    stroke(c, 0f, 0f, w, h, r, onControl, 1.5f);
                    break;
                }
                fill(c, 0f, 0f, w, h, r, mark);
                break;
            case 51:
                if (qs) {
                    // The lit well in small: a frame around a core lit in the accent.
                    fill(c, 0f, 0f, w, h, r, track);
                    stroke(c, 0f, 0f, w, h, r, boundary, 1f);
                    fill(c, 2.5f, 2.5f, w - 2.5f, h - 2.5f, Math.max(1f, r - 2.5f), control);
                    break;
                }
                fill(c, 0f, 0f, w, h, r, control);
                fill(c, cx - 1f, h * .28f, cx + 1f, h * .72f, 1f, onControl);
                break;
            case 52:
                fill(c, 0f, 0f, w, h, r, panel);
                stroke(c, 0f, 0f, w, h, r, mark, qs ? 1.8f : 1.5f);
                if (!qs) fill(c, cx - 1f, cy - 5f, cx + 1f, cy + 5f, 1f, mark);
                break;
            case 61:
                fill(c, 0f, 0f, w, h, r, mark);
                stroke(c, 0f, 0f, w, h, r, panel, 1f);
                fill(c, cx - .75f, cy - 6f, cx + .75f, cy + 6f, 0f, Color.WHITE);
                break;
            case 62:
                fill(c, 0f, 0f, w, h, r, panel);
                stroke(c, 0f, 0f, w, h, r, mark, 2f);
                if (qs) {
                    float ring = Math.min(w, h) * .14f;
                    stroke(
                            c,
                            ring,
                            ring,
                            w - ring,
                            h - ring,
                            Math.max(0f, r - ring),
                            ColorUtils.setAlphaComponent(mark, 89),
                            1f);
                }
                if (!qs || !thumbIcon) {
                    line(c, cx, cy, cx, 4f, mark, 2f);
                    fill(c, cx - 1.8f, cy - 1.8f, cx + 1.8f, cy + 1.8f, 1.8f, mark);
                }
                break;
            case 71:
                fill(c, 0f, 0f, w, h, r, mark);
                gradientStroke(c, 0f, 0f, w, h, r, 0xCCFFFFFF, 0x80FFFFFF, 1.3f);
                break;
            case 72:
                fill(c, 0f, 0f, w, h, r, mix(panel, Color.WHITE, .25f));
                gradientStroke(c, 0f, 0f, w, h, r, 0x73FFFFFF, mark, 1.3f);
                fill(c, cx - 1f, cy - 5f, cx + 1f, cy + 5f, 1f, mark);
                break;
            default:
                throw new IllegalArgumentException("Unknown slider design " + d);
        }
    }

    private int glass(int color, boolean enabled) {
        return ColorUtils.setAlphaComponent(
                enabled ? color : disabledTrack, enabled ? Math.round(coat * 255f) : 255);
    }

    private static int mix(int a, int b, float f) {
        return ColorUtils.blendARGB(a, b, f);
    }

    private Path split(float l, float r, float h, float radius, boolean start) {
        return r - l < 4f
                ? new Path()
                : SplitTrackPath.create(l, 0f, r, h, radius, 2f, false, start, 0f);
    }

    private void segment(
            Canvas c,
            float l,
            float r,
            float h,
            float radius,
            boolean start,
            int face,
            int edge,
            int topLight) {
        if (r - l < 4f) return;
        Path p = split(l, r, h, radius, start);
        int save = c.save();
        c.clipPath(p);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(face);
        c.drawPath(p, paint);
        if (edge != 0) {
            if (topLight != 0) {
                gradientPathStroke(c, p, l, 0f, r, h, topLight, edge, 2f);
            } else {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2f);
                paint.setColor(edge);
                c.drawPath(p, paint);
            }
        }
        c.restoreToCount(save);
    }

    /**
     * The lit part's outline: the track's own end, and 2dp corners where it meets the thumb, as a
     * split segment has. Nothing under 4dp.
     */
    private Path litPath(float l, float t, float r, float b, float radius, float to) {
        float corner = Math.min(radius, Math.min(r - l, b - t) / 2f);
        if (to < r) {
            if (to - l < 4f) return new Path();
            return SplitTrackPath.create(l, t, to, b, corner, 2f, false, true, 0f);
        }
        Path whole = new Path();
        rect.set(l, t, r, b);
        whole.addRoundRect(rect, corner, corner, Path.Direction.CW);
        return whole;
    }

    private void continuous(
            Canvas c,
            float w,
            float h,
            float x,
            float r,
            int bed,
            int active,
            int edge,
            int rim,
            float stroke) {
        continuous(c, w, h, x, r, bed, active, edge, rim, stroke, 0);
    }

    private void continuous(
            Canvas c,
            float w,
            float h,
            float x,
            float r,
            int bed,
            int active,
            int edge,
            int rim,
            float stroke,
            int topLight) {
        Path lit = litPath(0f, 0f, w, h, r, x);
        int save = c.save();
        clip(c, 0f, 0f, w, h, r);
        // One coat, parted where the lit part ends; never an active translucent coat over a base
        // coat.
        int half = c.save();
        c.clipPath(lit);
        fill(c, 0f, 0f, w, h, r, active);
        if (rim != 0 && thumbless) {
            // Inside the lit part's own outline, its end and 2dp corners too.
            if (topLight != 0) {
                gradientPathStroke(c, lit, 0f, 0f, w, h, topLight, rim, stroke * 2f);
            } else {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(stroke * 2f);
                paint.setColor(rim);
                c.drawPath(lit, paint);
            }
        } else if (rim != 0) {
            if (topLight != 0) gradientStroke(c, 0f, 0f, w, h, r, topLight, rim, stroke);
            else stroke(c, 0f, 0f, w, h, r, rim, stroke);
        }
        c.restoreToCount(half);
        half = c.save();
        c.clipOutPath(lit);
        fill(c, 0f, 0f, w, h, r, bed);
        if (edge != 0) {
            if (topLight != 0) gradientStroke(c, 0f, 0f, w, h, r, topLight, edge, stroke);
            else stroke(c, 0f, 0f, w, h, r, edge, stroke);
        }
        c.restoreToCount(half);
        c.restoreToCount(save);
    }

    /**
     * Ribbon bar in QS: its tiles' faces, off along the track and on in the lit part, both cut by
     * the tiles' diagonal. The edge keeps the track apart from a body of the same neutral.
     */
    private void ribbon(Canvas c, float w, float h, float lit, float r, boolean enabled) {
        Path facet = AlphaQsDesigns.facetPath(w, h, .64f);
        int save = c.save();
        clip(c, 0f, 0f, w, h, r);
        fill(c, 0f, 0f, w, h, r, enabled ? panel : disabledTrack);
        if (enabled) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(inset);
            c.drawPath(facet, paint);
            Path litPart = litPath(0f, 0f, w, h, r, lit);
            if (!litPart.isEmpty()) {
                c.clipPath(litPart);
                fill(c, 0f, 0f, w, h, r, active);
                paint.setColor(AlphaQsDesigns.readableBlend(active, control, .28f, onActive, page));
                c.drawPath(facet, paint);
            }
        }
        c.restoreToCount(save);
        stroke(c, 0f, 0f, w, h, r, enabled ? boundary : disabledControl, 1f);
    }

    /** A lit bar inside the track's edge. */
    private void inner(Canvas c, float w, float h, float x, float r, float inset, int color) {
        litPart(c, inset, inset, w - inset, h - inset, Math.max(0f, r - inset), x, color, 0, 0f);
    }

    /** The lit part as a shape of its own: filled, and outlined inside its edge. */
    private void litPart(
            Canvas c,
            float l,
            float t,
            float r,
            float b,
            float corner,
            float x,
            int face,
            int contour,
            float width) {
        Path lit = litPath(l, t, r, b, corner, x);
        if (lit.isEmpty()) return;
        int save = c.save();
        clip(c, l, t, r, b, corner);
        c.clipPath(lit);
        if (face != 0) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(face);
            c.drawPath(lit, paint);
        }
        if (contour != 0) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(width * 2f);
            paint.setColor(contour);
            c.drawPath(lit, paint);
        }
        c.restoreToCount(save);
    }

    /** The bar meter: the bars before the value are lit, and the bar at the value is the thumb. */
    private void bars(Canvas c, float w, float h, float r, float fraction, boolean enabled) {
        AlphaSliderLayout.Bars meter = AlphaSliderLayout.bars(w, h, r, fraction);
        float corner = AlphaSliderLayout.Bars.CORNER, top = meter.inset, bottom = h - meter.inset;
        fill(c, 0f, 0f, w, h, r, enabled ? track : disabledTrack);
        for (int i = 0; i < meter.count; i++) {
            float l = meter.left(i), e = l + meter.width(i);
            Path bar;
            if (i == 0 || i == meter.count - 1) {
                bar =
                        SplitTrackPath.create(
                                l, top, e, bottom, meter.well, corner, false, i == 0, 0f);
            } else {
                bar = new Path();
                rect.set(l, top, e, bottom);
                bar.addRoundRect(rect, corner, corner, Path.Direction.CW);
            }
            paint.setStyle(Paint.Style.FILL);
            if (i != meter.index) {
                paint.setColor(
                        i < meter.index
                                ? (enabled ? control : disabledControl)
                                : (enabled ? inset : disabledTrack));
                c.drawPath(bar, paint);
                continue;
            }
            // The thumb's frame is drawn inside its bar.
            paint.setColor(enabled ? panel : disabledTrack);
            c.drawPath(bar, paint);
            int save = c.save();
            c.clipPath(bar);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3.6f);
            paint.setColor(enabled ? mark : disabledControl);
            c.drawPath(bar, paint);
            c.restoreToCount(save);
        }
        stroke(c, 0f, 0f, w, h, r, enabled ? boundary : disabledControl, 1f);
    }

    /** A bar along the middle of the track, inside its outline and as round as it is. */
    private void innerBar(Canvas c, float w, float h, float r, float x, float inset, float height,
            int color) {
        if (x <= inset) return;
        float top = (h - height) / 2f;
        int save = c.save();
        clip(c, 0f, 0f, w, h, r);
        fill(c, inset, top, Math.min(w - inset, x), top + height, innerCorner(r, h, height),
                color);
        c.restoreToCount(save);
    }

    /** The corner of a bar {@code height} tall inside a track {@code h} tall with corner r. */
    private static float innerCorner(float r, float h, float height) {
        return Math.min(height / 2f, r * height / h);
    }

    private void clip(Canvas c, float l, float t, float r, float b, float radius) {
        rect.set(l, t, r, b);
        path.reset();
        path.addRoundRect(
                rect,
                Math.min(radius, Math.min(r - l, b - t) / 2f),
                Math.min(radius, Math.min(r - l, b - t) / 2f),
                Path.Direction.CW);
        c.clipPath(path);
    }

    private void fill(Canvas c, float l, float t, float r, float b, float radius, int color) {
        if (r <= l || b <= t) return;
        rect.set(l, t, r, b);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        float corner = Math.min(radius, Math.min(r - l, b - t) / 2f);
        c.drawRoundRect(rect, corner, corner, paint);
    }

    /** Screen-vertical gradient in local track/thumb coordinates. */
    private Shader topDownShader(
            float l, float t, float r, float b, int[] colors, float[] stops) {
        if (vertical) {
            return new LinearGradient(
                    r, 0f, Math.min(r - 1f, l), 0f, colors, stops, Shader.TileMode.CLAMP);
        }
        return new LinearGradient(
                0f, t, 0f, Math.max(t + 1f, b), colors, stops, Shader.TileMode.CLAMP);
    }

    private void gradientStroke(
            Canvas c,
            float l,
            float t,
            float r,
            float b,
            float radius,
            int topLight,
            int baseEdge,
            float width) {
        if (topLight == 0) {
            if (baseEdge != 0) stroke(c, l, t, r, b, radius, baseEdge, width);
            return;
        }
        float half = width / 2f;
        rect.set(l + half, t + half, r - half, b - half);
        if (rect.isEmpty()) return;
        int topColor = ColorUtils.compositeColors(topLight, baseEdge);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.WHITE);
        paint.setStrokeWidth(width);
        paint.setShader(
                topDownShader(
                        l,
                        t,
                        r,
                        b,
                        new int[] {topColor, baseEdge, baseEdge},
                        new float[] {0f, .5f, 1f}));
        float corner = Math.max(0f, Math.min(radius, Math.min(r - l, b - t) / 2f) - half);
        c.drawRoundRect(rect, corner, corner, paint);
        paint.setShader(null);
    }

    private void gradientPathStroke(
            Canvas c,
            Path p,
            float l,
            float t,
            float r,
            float b,
            int topLight,
            int baseEdge,
            float width) {
        int topColor = ColorUtils.compositeColors(topLight, baseEdge);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.WHITE);
        paint.setStrokeWidth(width);
        paint.setShader(
                topDownShader(
                        l,
                        t,
                        r,
                        b,
                        new int[] {topColor, baseEdge, baseEdge},
                        new float[] {0f, .5f, 1f}));
        c.drawPath(p, paint);
        paint.setShader(null);
    }

    private void stroke(
            Canvas c, float l, float t, float r, float b, float radius, int color, float width) {
        float half = width / 2f;
        rect.set(l + half, t + half, r - half, b - half);
        if (rect.isEmpty()) return;
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(color);
        paint.setStrokeWidth(width);
        float corner = Math.max(0f, Math.min(radius, Math.min(r - l, b - t) / 2f) - half);
        c.drawRoundRect(rect, corner, corner, paint);
    }

    private void line(Canvas c, float x, float y, float xx, float yy, int color, float width) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setColor(color);
        c.drawLine(x, y, xx, yy, paint);
    }
}
