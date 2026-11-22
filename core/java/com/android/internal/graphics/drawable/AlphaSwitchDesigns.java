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

/** The alternative switch faces in the component catalog, in its 52x32dp coordinates. */
final class AlphaSwitchDesigns {
    static final int ALLOY_PLATE = 21, ALLOY_ROCKER = 22;
    static final int ATMOS_HALO = 31, ATMOS_LENS = 32;
    static final int CHANNEL_BAND = 41, CHANNEL_RAIL = 42;
    static final int FILAMENT_FRAME = 51, FILAMENT_TWIN = 52;
    static final int DASHBOARD_CHAMBERS = 61, DASHBOARD_BLADE = 62;
    static final int GLASS_TINT = 71, GLASS_SPLIT = 72;
    int mark, panel, page, inset, active, track, boundary, line, sub, text;
    int disabledTrack, disabledControl;
    float coat = 1f;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();

    void track(
            Canvas c,
            int design,
            float radius,
            float position,
            boolean on,
            boolean enabled,
            boolean rtl) {
        int edge = enabled ? (on ? mark : boundary) : disabledControl;
        int bed = enabled ? inset : disabledTrack;
        int tonal = enabled ? (on ? active : track) : disabledTrack;
        int glass = mix(page, inset, design >= GLASS_TINT ? .56f : .52f);
        int save = c.save();
        if (rtl) {
            c.translate(52f, 0f);
            c.scale(-1f, 1f);
        }
        switch (design) {
            case ALLOY_PLATE:
                if (enabled) fill(c, .5f, 2f, 51.5f, 31.5f, radius, 0x73000000);
                fill(c, .5f, .5f, 51.5f, 30f, radius, enabled && on ? active : bed);
                stroke(c, .5f, .5f, 51.5f, 30f, radius, edge, 1f);
                break;
            case ALLOY_ROCKER:
                fill(c, .5f, .5f, 51.5f, 31.5f, radius, bed);
                stroke(c, .6f, .6f, 51.4f, 31.4f, radius, edge, 1.2f);
                line(c, 26f, 3f, 26f, 29f, enabled ? line : disabledControl, 1f);
                if (enabled)
                    stroke(c, 2.5f, 2.5f, 49.5f, 29.5f, Math.max(0f, radius - 2f), 0x1FFFFFFF, 1f);
                break;
            case ATMOS_HALO:
                fill(
                        c,
                        .7f,
                        .7f,
                        51.3f,
                        31.3f,
                        radius,
                        glass(enabled ? (on ? mix(glass, mark, .28f) : glass) : bed, enabled));
                stroke(c, .7f, .7f, 51.3f, 31.3f, radius, edge, 1.4f);
                if (enabled)
                    stroke(c, 2.5f, 2.5f, 49.5f, 29.5f, Math.max(0f, radius - 2f), 0x38FFFFFF, .8f);
                break;
            case ATMOS_LENS:
                fill(
                        c,
                        1f,
                        9f,
                        51f,
                        23f,
                        Math.min(7f, radius),
                        glass(enabled ? (on ? mix(glass, mark, .32f) : glass) : bed, enabled));
                stroke(c, 1f, 9f, 51f, 23f, Math.min(7f, radius), edge, 1f);
                break;
            case CHANNEL_BAND:
                roundedPath(0f, 0f, 52f, 32f, radius);
                c.clipPath(path);
                fill(c, 0f, 0f, 52f, 32f, 0f, tonal);
                fill(c, 0f, 0f, 6f, 32f, 0f, edge);
                if (!on || !enabled) stroke(c, .5f, .5f, 51.5f, 31.5f, radius, edge, 1f);
                break;
            case CHANNEL_RAIL:
                fill(c, 0f, 8f, 52f, 24f, Math.min(8f, radius), enabled ? track : bed);
                if (on && enabled) {
                    fill(c, 0f, 8f, 13f + 26f * position, 24f, Math.min(8f, radius), active);
                    stroke(
                            c,
                            .5f,
                            8.5f,
                            12.5f + 26f * position,
                            23.5f,
                            Math.min(8f, radius),
                            mark,
                            1f);
                }
                break;
            case FILAMENT_FRAME:
                stroke(c, .625f, .625f, 51.375f, 31.375f, radius, edge, 1.25f);
                break;
            case FILAMENT_TWIN:
                fill(c, .75f, .75f, 51.25f, 31.25f, radius, enabled ? track : bed);
                stroke(
                        c,
                        .75f,
                        .75f,
                        51.25f,
                        31.25f,
                        radius,
                        enabled && on ? mix(mark, Color.WHITE, .45f) : edge,
                        1.5f);
                stroke(
                        c,
                        3.5f,
                        3.5f,
                        48.5f,
                        28.5f,
                        Math.max(0f, radius - 2.5f),
                        !enabled ? disabledControl : on ? 0x73FFFFFF : mix(line, Color.BLACK, .25f),
                        1f);
                break;
            case DASHBOARD_CHAMBERS:
                fill(c, .5f, .5f, 51.5f, 31.5f, radius, tonal);
                stroke(c, .5f, .5f, 51.5f, 31.5f, radius, edge, 1f);
                for (float y = 1f; y < 31f; y += 4f) line(c, 26f, y, 26f, y + 2f, edge, 1f);
                if (on) fill(c, 11f, 12f, 13f, 20f, 1f, edge);
                else
                    stroke(
                            c,
                            36.5f,
                            13.5f,
                            41.5f,
                            18.5f,
                            2.5f,
                            enabled ? sub : disabledControl,
                            1.2f);
                break;
            case DASHBOARD_BLADE:
                fill(c, 1f, 6f, 51f, 26f, Math.min(10f, radius), tonal);
                stroke(c, 1f, 6f, 51f, 26f, Math.min(10f, radius), edge, 1f);
                line(c, 8f, 12f, 8f, 20f, enabled ? (on ? mark : sub) : edge, 1.2f);
                line(c, 44f, 12f, 44f, 20f, enabled ? (on ? mark : sub) : edge, 1.2f);
                break;
            case GLASS_TINT:
                roundedPath(2f, 2f, 50f, 30f, radius);
                c.clipPath(path);
                fill(
                        c,
                        2f,
                        2f,
                        50f,
                        30f,
                        radius,
                        glass(enabled ? (on ? mix(glass, mark, .36f) : glass) : bed, enabled));
                gradientStroke(
                        c,
                        2.6f,
                        2.6f,
                        49.4f,
                        29.4f,
                        Math.max(0f, radius - .6f),
                        enabled ? 0x66FFFFFF : 0,
                        !enabled ? edge : on ? mix(mark, Color.WHITE, .35f) : mix(text, page, .68f),
                        1.2f);
                break;
            case GLASS_SPLIT:
                float thumbLeft = 2f + 24f * position;
                segment(
                        c,
                        2f,
                        thumbLeft - 3f,
                        true,
                        Math.min(8f, radius),
                        glass(enabled ? mix(glass, mark, .42f) : bed, enabled),
                        enabled ? mark : edge);
                segment(
                        c,
                        thumbLeft + 27f,
                        50f,
                        false,
                        Math.min(8f, radius),
                        glass(enabled ? glass : bed, enabled),
                        enabled ? boundary : edge);
                break;
            default:
                throw new IllegalArgumentException("Unknown switch design " + design);
        }
        c.restoreToCount(save);
    }

    void thumb(
            Canvas c,
            int design,
            float radius,
            float position,
            boolean on,
            boolean enabled,
            boolean rtl) {
        // The caller's 32dp thumb slot moves 20dp; narrow and split keys have their own travel.
        float offset = 0f, width = 24f, top = 4f, bottom = 28f;
        if (design == CHANNEL_BAND) offset = 4f * (1f - position);
        if (design == CHANNEL_RAIL) {
            offset = 6f * position;
            width = 18f;
            top = 2f;
            bottom = 30f;
            radius = Math.min(7f, radius);
        }
        if (design == DASHBOARD_BLADE) {
            offset = 2f + 6f * position;
            width = 14f;
            top = 2f;
            bottom = 30f;
            radius = Math.min(5f, radius);
        }
        if (design == GLASS_TINT) {
            offset = 2f;
            width = 20f;
            top = 6f;
            bottom = 26f;
        }
        if (design == GLASS_SPLIT) offset = -2f + 4f * position;
        float left = 4f + offset;
        if (rtl) left = 32f - left - width;
        float right = left + width;
        int key = enabled ? (on ? mark : boundary) : disabledControl;
        if (!enabled) {
            if (design == FILAMENT_FRAME && !on)
                stroke(c, left + .75f, top + .75f, right - .75f, bottom - .75f,
                        radius, key, 1.5f);
            else fill(c, left, top, right, bottom, radius, key);
            return;
        }
        switch (design) {
            case ALLOY_PLATE:
                fill(c, left, top - .5f, right, bottom - 1.5f, radius, on ? mark : panel);
                stroke(c, left, top - .5f, right, bottom - 1.5f, radius, Color.WHITE, 1.2f);
                stroke(
                        c,
                        left + 3f,
                        top + 2.5f,
                        right - 3f,
                        bottom - 4.5f,
                        Math.max(0f, radius - 2f),
                        0x47000000,
                        1f);
                break;
            case ALLOY_ROCKER:
                fill(c, left, top, right, bottom, radius, key);
                stroke(c, left, top, right, bottom, radius, 0x66FFFFFF, 1f);
                fill(c, left + 10.5f, top + 5f, left + 13.5f, top + 19f, 1.5f, 0x52000000);
                break;
            case ATMOS_HALO:
                fill(c, left, top, right, bottom, radius, on ? mix(panel, mark, .25f) : panel);
                stroke(c, left, top, right, bottom, radius, key, 1.2f);
                float core = on ? 5.5f : 3.5f;
                fill(
                        c,
                        left + 12f - core,
                        top + 12f - core,
                        left + 12f + core,
                        top + 12f + core,
                        core,
                        key);
                break;
            case ATMOS_LENS:
                fill(c, left, top, right, bottom, radius, on ? mark : mix(panel, boundary, .55f));
                gradientStroke(c, left, top, right, bottom, radius, 0x99FFFFFF, 0x66FFFFFF, 1.2f);
                break;
            case CHANNEL_BAND:
                fill(c, left, top, right, bottom, radius, key);
                glyph(c, left, top, on, on ? active : track);
                break;
            case CHANNEL_RAIL:
                fill(c, left, top, right, bottom, Math.min(7f, radius), key);
                stroke(c, left, top, right, bottom, Math.min(7f, radius), panel, 1.5f);
                break;
            case FILAMENT_FRAME:
                if (on) fill(c, left, top, right, bottom, radius, key);
                else
                    stroke(
                            c,
                            left + .75f,
                            top + .75f,
                            right - .75f,
                            bottom - .75f,
                            radius,
                            boundary,
                            1.5f);
                break;
            case FILAMENT_TWIN:
                fill(c, left, top, right, bottom, radius, on ? mix(panel, mark, .5f) : panel);
                stroke(
                        c,
                        left,
                        top,
                        right,
                        bottom,
                        radius,
                        on ? mix(mark, Color.WHITE, .55f) : boundary,
                        1.5f);
                fill(
                        c,
                        left + 10.5f,
                        top + 6f,
                        left + 13.5f,
                        top + 18f,
                        1.5f,
                        on ? Color.WHITE : boundary);
                break;
            case DASHBOARD_CHAMBERS:
                fill(c, left, top, right, bottom, radius, key);
                break;
            case DASHBOARD_BLADE:
                fill(c, left, top, right, bottom, Math.min(5f, radius), key);
                stroke(c, left, top, right, bottom, Math.min(5f, radius), panel, 1f);
                fill(c, left + 6f, 7f, left + 8f, 25f, 1f, Color.WHITE);
                break;
            case GLASS_TINT:
            case GLASS_SPLIT:
                fill(c, left, top, right, bottom, radius, key);
                stroke(
                        c,
                        left,
                        top,
                        right,
                        bottom,
                        radius,
                        design == GLASS_TINT ? 0xCCFFFFFF : on ? Color.WHITE : 0x80FFFFFF,
                        design == GLASS_SPLIT && !on ? 1f : 1.2f);
                break;
            default:
                throw new IllegalArgumentException("Unknown switch design " + design);
        }
    }

    private void segment(
            Canvas c, float left, float right, boolean start, float radius, int face, int edge) {
        if (right - left < 4f) return;
        Path outline = SplitTrackPath.create(left, 2f, right, 30f, radius, 2f, false, start, 0f);
        int save = c.save();
        c.clipPath(outline);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(face);
        c.drawPath(outline, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        paint.setColor(edge);
        c.drawPath(outline, paint);
        c.restoreToCount(save);
    }

    private int glass(int color, boolean enabled) {
        return ColorUtils.setAlphaComponent(color, enabled ? Math.round(255f * coat) : 255);
    }

    private static int mix(int a, int b, float weight) {
        return ColorUtils.blendARGB(a, b, weight);
    }

    private void roundedPath(float l, float t, float r, float b, float radius) {
        rect.set(l, t, r, b);
        path.reset();
        float corner = Math.min(radius, Math.min(r - l, b - t) / 2f);
        path.addRoundRect(rect, corner, corner, Path.Direction.CW);
    }

    private void fill(Canvas c, float l, float t, float r, float b, float radius, int color) {
        rect.set(l, t, r, b);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        float corner = Math.min(radius, Math.min(r - l, b - t) / 2f);
        c.drawRoundRect(rect, corner, corner, paint);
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
            stroke(c, l, t, r, b, radius, baseEdge, width);
            return;
        }
        rect.set(l, t, r, b);
        int topColor = ColorUtils.compositeColors(topLight, baseEdge);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.WHITE);
        paint.setStrokeWidth(width);
        paint.setShader(
                new LinearGradient(
                        0f,
                        t,
                        0f,
                        Math.max(t + 1f, b),
                        new int[] {topColor, baseEdge, baseEdge},
                        new float[] {0f, .5f, 1f},
                        Shader.TileMode.CLAMP));
        float corner = Math.min(radius, Math.min(r - l, b - t) / 2f);
        c.drawRoundRect(rect, corner, corner, paint);
        paint.setShader(null);
    }

    private void stroke(
            Canvas c, float l, float t, float r, float b, float radius, int color, float width) {
        rect.set(l, t, r, b);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(color);
        paint.setStrokeWidth(width);
        float corner = Math.min(radius, Math.min(r - l, b - t) / 2f);
        c.drawRoundRect(rect, corner, corner, paint);
    }

    private void line(Canvas c, float x1, float y1, float x2, float y2, int color, float width) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(color);
        paint.setStrokeWidth(width);
        c.drawLine(x1, y1, x2, y2, paint);
    }

    private void glyph(Canvas c, float l, float t, boolean checked, int color) {
        path.reset();
        if (checked) {
            path.moveTo(l + 6f, t + 12f);
            path.lineTo(l + 10f, t + 16f);
            path.lineTo(l + 18f, t + 8f);
        } else {
            path.moveTo(l + 8f, t + 8f);
            path.lineTo(l + 16f, t + 16f);
            path.moveTo(l + 16f, t + 8f);
            path.lineTo(l + 8f, t + 16f);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        paint.setColor(color);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        c.drawPath(path, paint);
        paint.setStrokeCap(Paint.Cap.BUTT);
        paint.setStrokeJoin(Paint.Join.MITER);
    }
}
