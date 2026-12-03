/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.internal.util;

import android.graphics.Path;
import android.graphics.RectF;

import com.android.internal.graphics.drawable.AlphaOutline;

/**
 * Where an Orbital power menu puts its actions: Power off, or Back in Restart's options, in a hub
 * by the screen's edge, and the other actions round it as sectors of one arc, the first at the
 * top. Lengths are in dp, from the middle of the edge the menu stands on, x growing toward that
 * edge; the menu lies at x below 0.
 * <ul>
 * <li>{@link PowerMenuLayout#ORBITAL_SOCKET}: a round hub with the arc round it.
 * <li>{@link PowerMenuLayout#DOCKED_KEYSTONE}: the arc's centre past the edge; the hub follows
 *     the arc's inner curve, carries on its end edges and closes with a straight side.
 * <li>{@link PowerMenuLayout#INTERLOCKING_CRADLE}: the hub is a sector of the arc itself, between
 *     the first and last actions, which reach in to its inner edge.
 * </ul>
 * @hide
 */
public final class PowerMenuOrbit {
    /** The scale of a menu without labels, whose icons alone need less room, at the least. */
    public static final float COMPACT = 0.7f;
    private static final float COMPACT_STEP = 0.02f;
    // The bezel margin, and each layout's sizes and angles (degrees clockwise from the x axis,
    // y growing down) for the menu, then for Restart's options.
    private static final float MARGIN = 16f;
    private static final float SOCKET_HUB = 45f;
    private static final float[] SOCKET_OUTER = {166f, 170f};
    private static final float[][] SOCKET_ARC = {{96f, 264f}, {88f, 272f}};
    private static final float KEYSTONE_CENTRE = 8f;
    private static final float KEYSTONE_HUB = 100f;
    private static final float[] KEYSTONE_OUTER = {222f, 224f};
    private static final float[][] KEYSTONE_ARC = {{116f, 244f}, {108f, 252f}};
    private static final float CRADLE_INNER = 76f;
    private static final float CRADLE_HUB = 148f;
    private static final float[] CRADLE_OUTER = {232f, 236f};
    private static final float[][] CRADLE_ARC = {{122f, 238f}, {114f, 246f}};
    /** Fewest slots the cradle divides its arc into, so a hub always lies between two ends. */
    private static final int CRADLE_SLOTS = 4;
    /** How far toward its outer edge a cradle's full-depth action holds its icon and label. */
    private static final float CRADLE_LIFT = 8f;
    /** A larger corner would round a sector's sides away. */
    private static final float MAX_CORNER = 0.4f;
    // place(): its steps along a sector and across it (dp), how far across it looks, and how
    // much a dp from the middle costs against a dp of label.
    private static final float PLACE_STEP = 3f;
    private static final float PLACE_SIDE_STEP = 4f;
    private static final float PLACE_SIDE = 16f;
    private static final float PLACE_CENTRE = 0.1f;

    /** The hub. */
    public final Shape hub;
    /** The arc's actions, the first at the top. */
    public final Shape[] tiles;
    /** Where the hub's icon and label centre, x then y. */
    public final float[] hubAnchor = new float[2];
    /** Where each action's icon and label centre, x then y. */
    public final float[] anchors;

    private PowerMenuOrbit(Shape hub, Shape[] tiles) {
        this.hub = hub;
        this.tiles = tiles;
        anchors = new float[2 * tiles.length];
    }

    /**
     * The Orbital {@code layout} with {@code count} actions round its hub: the menu's, or with
     * {@code restart} Restart's options. {@code scale} sizes it all but {@code gap}, the space
     * between neighbours.
     */
    public static PowerMenuOrbit arrange(int layout, int count, boolean restart, float scale,
            float gap) {
        int page = restart ? 1 : 0;
        count = Math.max(1, count);
        PowerMenuOrbit orbit;
        if (layout == PowerMenuLayout.DOCKED_KEYSTONE) {
            float cx = KEYSTONE_CENTRE * scale;
            float r = KEYSTONE_HUB * scale;
            float a0 = KEYSTONE_ARC[page][0];
            float a1 = KEYSTONE_ARC[page][1];
            Shape hub = new Shape().sector(cx, 0f, 0f, r, a0, a1, 0f, 0f);
            hub.spine = -MARGIN * scale;
            orbit = new PowerMenuOrbit(hub, ring(cx, r + gap, KEYSTONE_OUTER[page] * scale,
                    a0, a1, count, gap));
            orbit.hubAnchor[0] = (cx - r + hub.spine) / 2f;
        } else if (layout == PowerMenuLayout.INTERLOCKING_CRADLE) {
            orbit = cradle(count, page, scale, gap);
        } else {
            float r = SOCKET_HUB * scale;
            float cx = -MARGIN * scale - r;
            Shape hub = new Shape().circle(cx, 0f, r);
            orbit = new PowerMenuOrbit(hub, ring(cx, r + gap, SOCKET_OUTER[page] * scale,
                    SOCKET_ARC[page][0], SOCKET_ARC[page][1], count, gap));
            orbit.hubAnchor[0] = cx;
        }
        for (int i = 0; i < orbit.tiles.length; i++) {
            Shape tile = orbit.tiles[i];
            float lift = layout == PowerMenuLayout.INTERLOCKING_CRADLE
                    && tile.ri < orbit.hub.ro ? CRADLE_LIFT * scale : 0f;
            double mid = Math.toRadians((tile.a0 + tile.a1) / 2f);
            float radius = (tile.ri + tile.ro) / 2f + lift;
            orbit.anchors[2 * i] = tile.px + radius * (float) Math.cos(mid);
            orbit.anchors[2 * i + 1] = tile.py + radius * (float) Math.sin(mid);
        }
        return orbit;
    }

    /** {@code count} sectors sharing the arc from a0 to a1 equally, the first at a1. */
    private static Shape[] ring(float cx, float ri, float ro, float a0, float a1, int count,
            float gap) {
        Shape[] tiles = new Shape[count];
        float step = (a1 - a0) / count;
        for (int i = 0; i < count; i++) {
            float end = i == 0 ? a1 : a1 - i * step;
            float start = i == count - 1 ? a0 : end - step;
            tiles[i] = new Shape().sector(cx, 0f, ri, ro, start, end,
                    i == count - 1 ? 0f : gap / 2f, i == 0 ? 0f : gap / 2f);
        }
        return tiles;
    }

    /**
     * The cradle: its arc in slots, the first action in the top one and the last in the bottom
     * one, both from the inner edge out; the hub over the slots between, the other actions
     * sharing the outer band beside it. With none there the hub takes the whole depth; a lone
     * action takes the outer band from end to end.
     */
    private static PowerMenuOrbit cradle(int count, int page, float scale, float gap) {
        float a0 = CRADLE_ARC[page][0];
        float a1 = CRADLE_ARC[page][1];
        float inner = CRADLE_INNER * scale;
        float outer = CRADLE_OUTER[page] * scale;
        float band = CRADLE_HUB * scale + gap;
        // The hub's inner corner at the top end touches the bezel margin.
        float cx = -MARGIN * scale - inner * (float) Math.cos(Math.toRadians(a0));
        int slots = Math.max(count, CRADLE_SLOTS);
        float step = (a1 - a0) / slots;
        float h0 = a0 + step;
        float h1 = a1 - step;
        int middle = count - 2;
        Shape hub = new Shape().sector(cx, 0f, inner, middle > 0 ? band - gap : outer, h0, h1,
                gap / 2f, gap / 2f);
        Shape[] tiles = new Shape[count];
        if (count == 1) {
            // Alone, it takes the outer band beside the hub from end to end.
            hub.ro = band - gap;
            tiles[0] = new Shape().sector(cx, 0f, band, outer, a0, a1, 0f, 0f);
        } else {
            tiles[0] = new Shape().sector(cx, 0f, inner, outer, h1, a1, gap / 2f, 0f);
            tiles[count - 1] = new Shape().sector(cx, 0f, inner, outer, a0, h0, 0f, gap / 2f);
            float share = (h1 - h0) / Math.max(1, middle);
            for (int i = 0; i < middle; i++) {
                float end = h1 - i * share;
                tiles[i + 1] = new Shape().sector(cx, 0f, band, outer, end - share, end,
                        gap / 2f, gap / 2f);
            }
        }
        PowerMenuOrbit orbit = new PowerMenuOrbit(hub, tiles);
        orbit.hubAnchor[0] = cx - (hub.ri + hub.ro) / 2f;
        return orbit;
    }

    /**
     * The scale at which the {@code layout}'s {@code count} actions hold their icons alone, each
     * an {@code icon} square {@code inset} inside its shape at its anchor: {@link #COMPACT}, grown
     * where many actions narrow their sectors, up to the full size. Lengths are in dp.
     */
    public static float compactScale(int layout, int count, boolean restart, float icon,
            float inset, float gap) {
        float scale = COMPACT;
        while (scale < 1f && !holds(arrange(layout, count, restart, scale, gap), icon, inset)) {
            scale = Math.min(1f, scale + COMPACT_STEP);
        }
        return scale;
    }

    /** Whether every shape holds an {@code icon} square at its anchor, {@code inset} inside. */
    private static boolean holds(PowerMenuOrbit orbit, float icon, float inset) {
        float half = icon / 2f;
        for (int i = 0; i <= orbit.tiles.length; i++) {
            boolean hub = i == orbit.tiles.length;
            Shape shape = hub ? orbit.hub : orbit.tiles[i];
            float x = hub ? orbit.hubAnchor[0] : orbit.anchors[2 * i];
            float y = hub ? orbit.hubAnchor[1] : orbit.anchors[2 * i + 1];
            for (int corner = 0; corner < 4; corner++) {
                if (!shape.contains(x + (corner % 2 == 0 ? -half : half),
                        y + (corner < 2 ? -half : half), -inset)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * The roomiest place in {@code shape} for an icon {@code icon} square over a label
     * {@code lines} lines of {@code line} high, {@code spacing} apart: along the sector's middle
     * and a little either side of it, the label centred on the widest stretch all its lines have
     * inside the shape shrunk by {@code inset}, the icon inside too. Room past {@code enough}
     * counts for less than being near the middle. A {@code fixed} place keeps (x, y) and only
     * centres the label there. {@code dp} is a dp in the shape's units.
     * @return x and y of the icon and label's middle, and the label's width; 0 wide where
     *         nothing fits
     */
    public static float[] place(Shape shape, float x, float y, boolean fixed, float icon,
            float spacing, float line, int lines, float inset, float enough, float dp) {
        float[] best = {x, y, 0f};
        float bestScore = -Float.MAX_VALUE;
        float height = icon + spacing + lines * line;
        float[] span = new float[2];
        double mid = Math.toRadians((shape.a0 + shape.a1) / 2f);
        float middle = (shape.ri + shape.ro) / 2f;
        float from = fixed ? 0f : shape.ri - middle;
        float to = fixed ? 0f : shape.ro - middle;
        float sides = fixed ? 0f : PLACE_SIDE * dp;
        for (float along = from; along <= to; along += PLACE_STEP * dp) {
            for (float side = -sides; side <= sides; side += PLACE_SIDE_STEP * dp) {
                float cx = fixed ? x : shape.px + (middle + along) * (float) Math.cos(mid);
                float cy = (fixed ? y : shape.py + (middle + along) * (float) Math.sin(mid))
                        + side;
                float top = cy - height / 2f;
                float labelTop = top + icon + spacing;
                float bottom = cy + height / 2f;
                float left = -Float.MAX_VALUE;
                float right = Float.MAX_VALUE;
                boolean inside = true;
                for (int row = 0; row < 3 && inside; row++) {
                    float ry = labelTop + (bottom - labelTop) * (0.1f + 0.4f * row);
                    inside = shape.span(cx, ry, inset, span);
                    left = Math.max(left, span[0]);
                    right = Math.min(right, span[1]);
                }
                float width = right - left;
                if (!inside || width <= 0f) continue;
                float centre = (left + right) / 2f;
                float half = icon / 2f;
                float edge = -inset / 2f;
                if (!shape.contains(centre - half, top, edge)
                        || !shape.contains(centre + half, top, edge)
                        || !shape.contains(centre - half, top + icon, edge)
                        || !shape.contains(centre + half, top + icon, edge)) {
                    continue;
                }
                float score = Math.min(width, enough)
                        - PLACE_CENTRE * (Math.abs(along) + Math.abs(side));
                if (score > bestScore) {
                    bestScore = score;
                    best[0] = centre;
                    best[1] = cy;
                    best[2] = width;
                }
            }
        }
        return best;
    }

    /** The space every shape takes, as bounds from the edge's middle. */
    public void bounds(RectF out) {
        RectF each = new RectF();
        hub.bounds(out);
        for (Shape tile : tiles) {
            tile.bounds(each);
            out.union(each);
        }
    }

    /**
     * A circle, or an annular sector round (px, py): from ri to ro (ri 0 for a wedge from the
     * centre), from angle a0 to a1 clockwise. Each straight side runs parallel to its angle's
     * radius, off0 and off1 inside it, so neighbours keep one gap from end to end. A wedge may
     * stop at a straight side across x = {@link #spine}, toward the edge.
     */
    public static final class Shape {
        public float px, py, ri, ro, a0, a1, off0, off1;
        public float spine = Float.NaN;
        public boolean circle;
        // The sides' normals, kept for the angles they were worked out for.
        private float mTrig0 = Float.NaN, mTrig1 = Float.NaN;
        private float mN0x, mN0y, mN1x, mN1y;

        public Shape circle(float x, float y, float radius) {
            px = x;
            py = y;
            ri = 0f;
            ro = radius;
            a0 = 0f;
            a1 = 360f;
            off0 = off1 = 0f;
            spine = Float.NaN;
            circle = true;
            return this;
        }

        public Shape sector(float x, float y, float inner, float outer, float start, float end,
                float startOffset, float endOffset) {
            px = x;
            py = y;
            ri = inner;
            ro = outer;
            a0 = start;
            a1 = end;
            off0 = startOffset;
            off1 = endOffset;
            spine = Float.NaN;
            circle = false;
            return this;
        }

        public Shape set(Shape other) {
            px = other.px;
            py = other.py;
            ri = other.ri;
            ro = other.ro;
            a0 = other.a0;
            a1 = other.a1;
            off0 = other.off0;
            off1 = other.off1;
            spine = other.spine;
            circle = other.circle;
            return this;
        }

        /** The shape {@code t} of the way from {@code from} to {@code to}, both alike. */
        public Shape lerp(Shape from, Shape to, float t) {
            set(from);
            px = mix(from.px, to.px, t);
            py = mix(from.py, to.py, t);
            ri = mix(from.ri, to.ri, t);
            ro = mix(from.ro, to.ro, t);
            a0 = mix(from.a0, to.a0, t);
            a1 = mix(from.a1, to.a1, t);
            off0 = mix(from.off0, to.off0, t);
            off1 = mix(from.off1, to.off1, t);
            if (!Float.isNaN(from.spine) && !Float.isNaN(to.spine)) {
                spine = mix(from.spine, to.spine, t);
            }
            return this;
        }

        /** The rounding the shape takes for the shape layer's {@code corner}. */
        public float corner(float corner) {
            return circle ? 0f : new Edges(this, 0f, Math.max(0f, corner)).round;
        }

        /** Whether (x, y) lies in the shape grown by {@code slop}, or shrunk where negative. */
        public boolean contains(float x, float y, float slop) {
            float vx = x - px;
            float vy = y - py;
            float r = (float) Math.sqrt(vx * vx + vy * vy);
            if (r > ro + slop) return false;
            if (circle) return true;
            if (ri > 0f && r < ri - slop) return false;
            if (a0 != mTrig0 || a1 != mTrig1) {
                double t0 = Math.toRadians(a0);
                double t1 = Math.toRadians(a1);
                mN0x = (float) -Math.sin(t0);
                mN0y = (float) Math.cos(t0);
                mN1x = (float) Math.sin(t1);
                mN1y = (float) -Math.cos(t1);
                mTrig0 = a0;
                mTrig1 = a1;
            }
            if (mN0x * vx + mN0y * vy < off0 - slop) return false;
            if (mN1x * vx + mN1y * vy < off1 - slop) return false;
            return Float.isNaN(spine) || x <= spine + slop;
        }

        /**
         * The stretch of the line through (x, y) along the x axis that the shape shrunk by
         * {@code inset} holds around x, to the nearest dp, as {@code out}'s left and right;
         * false where (x, y) is outside it.
         */
        public boolean span(float x, float y, float inset, float[] out) {
            if (!contains(x, y, -inset)) return false;
            out[0] = x - reach(x, y, inset, -1f);
            out[1] = x + reach(x, y, inset, 1f);
            return true;
        }

        private float reach(float x, float y, float inset, float way) {
            float in = 0f;
            float out = 4f;
            while (out < 1000f && contains(x + way * out, y, -inset)) {
                in = out;
                out += 4f;
            }
            while (out - in > 1f) {
                float mid = (in + out) / 2f;
                if (contains(x + way * mid, y, -inset)) in = mid;
                else out = mid;
            }
            return in;
        }

        /** The box the shape takes, its corners square. */
        public void bounds(RectF out) {
            if (circle) {
                out.set(px - ro, py - ro, px + ro, py + ro);
                return;
            }
            Edges e = new Edges(this, 0f, 0f);
            out.set(px + e.ax, py + e.ay, px + e.ax, py + e.ay);
            out.union(px + e.bx, py + e.by);
            out.union(px + e.cx, py + e.cy);
            out.union(px + e.dx, py + e.dy);
            for (int deg = -360; deg < 720; deg += 90) {
                if (deg > e.outerStart && deg < e.outerStart + e.outerSweep) {
                    double t = Math.toRadians(deg);
                    out.union(px + e.ro * (float) Math.cos(t), py + e.ro * (float) Math.sin(t));
                }
            }
        }

        /**
         * Adds the shape, moved in by {@code inset} all round and rounded to {@code corner}, to
         * {@code path}, each point (x, y) drawn at (ox + sx * x, oy + sy * y).
         */
        public void addTo(Path path, float inset, float corner, float ox, float oy, float sx,
                float sy) {
            Pen pen = new Pen(path, ox, oy, sx, sy);
            if (circle) {
                float r = ro - inset;
                if (r <= 0f) return;
                pen.arc(px, py, r, 0f, 180f, true);
                pen.arc(px, py, r, 180f, 180f, false);
                path.close();
                return;
            }
            Edges e = new Edges(this, inset, Math.max(0f, corner));
            if (e.ro <= e.ri) return;
            if (e.round > 0f) pen.arc(px + e.fax, py + e.fay, e.round, e.faStart, e.faSweep, true);
            else pen.move(px + e.ax, py + e.ay);
            pen.arc(px, py, e.ro, e.outerStart, e.outerSweep, false);
            if (e.round > 0f) pen.arc(px + e.fbx, py + e.fby, e.round, e.fbStart, e.fbSweep, false);
            else pen.line(px + e.bx, py + e.by);
            if (e.round > 0f) pen.arc(px + e.fcx, py + e.fcy, e.round, e.fcStart, e.fcSweep, false);
            else pen.line(px + e.cx, py + e.cy);
            if (e.spined) {
                pen.line(px + e.dSpineX, py + e.dSpineY);
            } else {
                pen.arc(px, py, e.ri, e.innerStart, e.innerSweep, false);
            }
            if (e.round > 0f) pen.arc(px + e.fdx, py + e.fdy, e.round, e.fdStart, e.fdSweep, false);
            else pen.line(px + e.dx, py + e.dy);
            path.close();
        }

        /**
         * The shape as a face's outline in a box of its {@link #bounds}, mirrored across the
         * box where asked. A box inset by the same amount all round holds the shape inset by as
         * much; any more on one side stretches it to fit, as a ledge lifts a face off its edge.
         */
        public AlphaOutline outline(boolean mirror) {
            return (path, l, t, r, b, corner) -> {
                RectF box = new RectF();
                bounds(box);
                float w = box.width();
                float h = box.height();
                float inset = Math.max(0f, Math.min(Math.min(l, t), Math.min(w - r, h - b)));
                float sx = w - 2f * inset > 0f ? (r - l) / (w - 2f * inset) : 1f;
                float sy = h - 2f * inset > 0f ? (b - t) / (h - 2f * inset) : 1f;
                float ox = mirror ? l + (box.right - inset) * sx : l - (box.left + inset) * sx;
                float oy = t - (box.top + inset) * sy;
                path.reset();
                addTo(path, inset, corner, ox, oy, mirror ? -sx : sx, sy);
            };
        }
    }

    /**
     * A sector's corners for one inset, from its centre: a to d clockwise from the start side's
     * outer corner, square, then the circles that round each and where they meet the sides.
     */
    private static final class Edges {
        final float ri, ro, round;
        final boolean spined;
        float ax, ay, bx, by, cx, cy, dx, dy;
        float outerStart, outerSweep, innerStart, innerSweep;
        float fax, fay, faStart, faSweep, fbx, fby, fbStart, fbSweep;
        float fcx, fcy, fcStart, fcSweep, fdx, fdy, fdStart, fdSweep;
        float dSpineX, dSpineY;

        Edges(Shape s, float inset, float corner) {
            ro = s.ro - inset;
            spined = s.ri <= 0f && !Float.isNaN(s.spine);
            ri = s.ri > 0f ? s.ri + inset : 0f;
            double t0 = Math.toRadians(s.a0);
            double t1 = Math.toRadians(s.a1);
            // Each side as n . v = c, n pointing in; v from the centre.
            float u0x = (float) Math.cos(t0), u0y = (float) Math.sin(t0);
            float n0x = -u0y, n0y = u0x;
            float u1x = (float) Math.cos(t1), u1y = (float) Math.sin(t1);
            float n1x = u1y, n1y = -u1x;
            float c0 = s.off0 + inset;
            float c1 = s.off1 + inset;
            // The spine, x <= spine - inset, as -x >= c.
            float cs = spined ? s.px + inset - s.spine : 0f;

            float thickness = ro - ri;
            float across = spined ? spineLength(u0x, u0y, n0x, n0y, c0, u1x, u1y, n1x, n1y, c1, cs)
                    : 2f * ri * (float) Math.sin((t1 - t0) / 2) - c0 - c1;
            float r = Math.min(corner, MAX_CORNER * Math.max(0f, Math.min(thickness,
                    spined || ri <= 0f ? Math.max(across, 0f) : across)));
            round = Math.max(0f, r);

            // a: start side meets the outer circle; b: outer meets the end side.
            float[] p = onCircle(n0x, n0y, u0x, u0y, c0, ro, round, true);
            fax = p[0]; fay = p[1]; ax = p[2]; ay = p[3];
            float aOnArcX = p[4], aOnArcY = p[5];
            p = onCircle(n1x, n1y, u1x, u1y, c1, ro, round, true);
            fbx = p[0]; fby = p[1]; bx = p[2]; by = p[3];
            float bOnArcX = p[4], bOnArcY = p[5];
            outerStart = angle(aOnArcX, aOnArcY);
            outerSweep = positive(angle(bOnArcX, bOnArcY) - outerStart);
            faStart = angle(ax - fax, ay - fay);
            faSweep = positive(angle(aOnArcX - fax, aOnArcY - fay) - faStart);
            fbStart = angle(bOnArcX - fbx, bOnArcY - fby);
            fbSweep = positive(angle(bx - fbx, by - fby) - fbStart);
            // The tangent points on the sides become the square corners when unrounded.
            if (round <= 0f) {
                ax = aOnArcX; ay = aOnArcY;
                bx = bOnArcX; by = bOnArcY;
            }

            if (spined) {
                // c: end side meets the spine; d: spine meets the start side.
                float[] q = onLines(n1x, n1y, c1, -1f, 0f, cs, round);
                fcx = q[0]; fcy = q[1];
                float cOnSide1X = q[2], cOnSide1Y = q[3];
                cx = q[4]; cy = q[5];
                q = onLines(-1f, 0f, cs, n0x, n0y, c0, round);
                fdx = q[0]; fdy = q[1];
                dSpineX = q[2]; dSpineY = q[3];
                dx = q[4]; dy = q[5];
                fcStart = angle(cOnSide1X - fcx, cOnSide1Y - fcy);
                fcSweep = positive(angle(cx - fcx, cy - fcy) - fcStart);
                fdStart = angle(dSpineX - fdx, dSpineY - fdy);
                fdSweep = positive(angle(dx - fdx, dy - fdy) - fdStart);
                if (round <= 0f) {
                    cx = cOnSide1X; cy = cOnSide1Y;
                }
            } else {
                // c: end side meets the inner circle; d: inner meets the start side.
                p = onCircle(n1x, n1y, u1x, u1y, c1, ri, round, false);
                fcx = p[0]; fcy = p[1];
                float cOnSideX = p[2], cOnSideY = p[3];
                cx = p[4]; cy = p[5];
                p = onCircle(n0x, n0y, u0x, u0y, c0, ri, round, false);
                fdx = p[0]; fdy = p[1];
                dx = p[2]; dy = p[3];
                float dOnArcX = p[4], dOnArcY = p[5];
                innerStart = angle(cx, cy);
                innerSweep = -positive(innerStart - angle(dOnArcX, dOnArcY));
                fcStart = angle(cOnSideX - fcx, cOnSideY - fcy);
                fcSweep = positive(angle(cx - fcx, cy - fcy) - fcStart);
                fdStart = angle(dOnArcX - fdx, dOnArcY - fdy);
                fdSweep = positive(angle(dx - fdx, dy - fdy) - fdStart);
                if (round <= 0f) {
                    dx = dOnArcX; dy = dOnArcY;
                }
            }
        }

        /**
         * Where a circle {@code round} across, inside the side n . v = c and the circle
         * {@code radius} round the centre (inside it when outer, outside it otherwise), sits:
         * its centre, where it meets the side, where it meets the circle.
         */
        private static float[] onCircle(float nx, float ny, float ux, float uy, float c,
                float radius, float round, boolean outer) {
            float reach = outer ? radius - round : radius + round;
            float along = c + round;
            float t = (float) Math.sqrt(Math.max(0f, reach * reach - along * along));
            float fx = along * nx + t * ux;
            float fy = along * ny + t * uy;
            float k = reach > 0f ? radius / reach : 0f;
            return new float[] {fx, fy, fx - round * nx, fy - round * ny, fx * k, fy * k};
        }

        /**
         * Where a circle {@code round} across, inside sides n . v = c and m . v = d, sits: its
         * centre, where it meets the first, where it meets the second.
         */
        private static float[] onLines(float nx, float ny, float c, float mx, float my, float d,
                float round) {
            float det = nx * my - ny * mx;
            float e = c + round;
            float f = d + round;
            float x = (e * my - ny * f) / det;
            float y = (nx * f - e * mx) / det;
            return new float[] {x, y, x - round * nx, y - round * ny, x - round * mx,
                    y - round * my};
        }

        /** How long the spine runs between the two sides. */
        private static float spineLength(float u0x, float u0y, float n0x, float n0y, float c0,
                float u1x, float u1y, float n1x, float n1y, float c1, float cs) {
            float[] top = onLines(n1x, n1y, c1, -1f, 0f, cs, 0f);
            float[] bottom = onLines(-1f, 0f, cs, n0x, n0y, c0, 0f);
            return Math.abs(bottom[1] - top[1]);
        }

        private static float angle(float x, float y) {
            return (float) Math.toDegrees(Math.atan2(y, x));
        }

        private static float positive(float degrees) {
            float d = degrees % 360f;
            return d < 0f ? d + 360f : d;
        }
    }

    /** Draws into a path through a scale and a move, mirrored where a scale is negative. */
    private static final class Pen {
        private final Path path;
        private final float ox, oy, sx, sy;
        private final RectF oval = new RectF();

        Pen(Path path, float ox, float oy, float sx, float sy) {
            this.path = path;
            this.ox = ox;
            this.oy = oy;
            this.sx = sx;
            this.sy = sy;
        }

        void move(float x, float y) {
            path.moveTo(ox + sx * x, oy + sy * y);
        }

        void line(float x, float y) {
            path.lineTo(ox + sx * x, oy + sy * y);
        }

        void arc(float cx, float cy, float r, float start, float sweep, boolean move) {
            float x = ox + sx * cx;
            float y = oy + sy * cy;
            float rx = Math.abs(sx) * r;
            float ry = Math.abs(sy) * r;
            oval.set(x - rx, y - ry, x + rx, y + ry);
            if (sx < 0f) {
                start = 180f - start;
                sweep = -sweep;
            }
            if (sy < 0f) {
                start = -start;
                sweep = -sweep;
            }
            path.arcTo(oval, start, sweep, move);
        }
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
