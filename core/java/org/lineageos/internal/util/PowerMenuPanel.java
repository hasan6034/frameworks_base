/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.internal.util;

import android.graphics.Path;
import android.graphics.RectF;

/**
 * Where the Vertical and Horizontal power menus put their actions on a capsule panel: each a
 * square holding its icon, or grown to hold its label too. Tapping Restart opens the capsule to
 * reveal a thinner inner bar holding Restart's options: in the Vertical column the outer capsule
 * parts after Restart into an upper cap and a lower cap with the thinner inner bar emerging
 * between them; in the Horizontal row the thinner inner bar slides out from inside the capsule's
 * underside. Lengths are in dp from the top left, laid out left to right; the menu mirrors them
 * right to left.
 * @hide
 */
public final class PowerMenuPanel {
    /** An action's side without its label, and its least side with one: a whole fingertip. */
    public static final float CELL = 48f;
    /** A Restart sub-option's height without labels, and its least side in a row. */
    public static final float SUB_CELL = 40f;
    /** Between neighbouring main actions inside a capsule cap. */
    public static final float GAP = 4f;
    /** Between an outer capsule cap's edge and its main actions. */
    public static final float PADDING = 8f;
    /** How far the thinner inner bar steps in from the Vertical capsule's sides. */
    public static final float CORE_INSET = 8f;
    /** How far the thinner inner bar steps in from the Horizontal capsule's ends. */
    public static final float ROW_CORE_INSET = 12f;
    /** Breathing room inside the thinner inner bar at its ends. */
    public static final float CORE_PADDING = 4f;
    /** How far the inner bar extends under an overhanging cap before clipping out the cap. */
    private static final float TUCK = 32f;

    /** Overall bounds of the open or closed menu, from 0, 0. */
    public final RectF panel = new RectF();
    /** Upper (or sole) outer capsule shell. */
    public final RectF capA = new RectF();
    /** Lower outer capsule shell when a Vertical capsule has parted; empty otherwise. */
    public final RectF capB = new RectF();
    /** Full thinner inner bar (including the ends tucked behind the caps); empty when unexposed. */
    public final RectF core = new RectF();
    /** Exposed span of the thinner inner bar between or under the caps; empty when unexposed. */
    public final RectF exposedCore = new RectF();
    /** The main actions, Restart among them. */
    public final RectF[] actions;
    /** Restart's options riding inside the thinner inner bar as it opens and closes. */
    public final RectF[] options;
    private float mCoreRound;

    private PowerMenuPanel(int count, int options) {
        actions = new RectF[count];
        for (int i = 0; i < count; i++) actions[i] = new RectF();
        this.options = new RectF[options];
        for (int i = 0; i < options; i++) this.options[i] = new RectF();
    }

    /**
     * Arranges {@code count} main actions ({@code width} by {@code height}, at least
     * {@link #CELL}) and {@code optionCount} Restart sub-options at default sub-height.
     */
    public static PowerMenuPanel arrange(boolean vertical, int count, int restart,
            int optionCount, float open, float width, float height, float corner) {
        float subH = vertical || height <= CELL ? SUB_CELL : Math.max(SUB_CELL, height - 14f);
        return arrange(vertical, count, restart, optionCount, open, width, height, subH, corner);
    }

    /**
     * Arranges {@code count} main actions ({@code width} by {@code height}) and
     * {@code optionCount} Restart sub-options (height {@code subHeight}, at least
     * {@link #SUB_CELL}), closed at {@code open} 0 and open at 1. {@code corner} rounds the inner
     * bar's exposed ends.
     */
    public static PowerMenuPanel arrange(boolean vertical, int count, int restart,
            int optionCount, float open, float width, float height, float subHeight, float corner) {
        if (restart < 0 || restart >= count || optionCount <= 0) {
            restart = -1;
            optionCount = 0;
            open = 0f;
        }
        open = Math.max(0f, Math.min(1f, open));
        PowerMenuPanel p = new PowerMenuPanel(count, optionCount);
        float w = Math.max(CELL, width);
        float h = Math.max(CELL, height);
        float sh = Math.max(SUB_CELL, subHeight);
        p.mCoreRound = Math.max(4f, Math.min(corner, sh / 2f));
        if (vertical) {
            p.column(restart, w, h, sh, open);
        } else {
            p.row(restart, w, h, sh, open);
        }
        return p;
    }

    /**
     * Adds the thinner inner bar's unclipped silhouette to {@code path}; callers clip out the
     * outer capsule shells ({@link #capA} and {@link #capB}) so the bar tucks cleanly into their
     * rounded ends without painting under translucent shells.
     */
    public void addCore(Path path) {
        if (core.isEmpty()) return;
        float r = radius(mCoreRound, core);
        path.addRoundRect(core, r, r, Path.Direction.CW);
    }

    private void column(int restart, float w, float h, float subH, float open) {
        float outerW = w + 2f * PADDING;
        if (restart < 0) {
            float y = PADDING;
            for (int i = 0; i < actions.length; i++) {
                if (i > 0) y += GAP;
                actions[i].set(PADDING, y, PADDING + w, y + h);
                y += h;
            }
            panel.set(0f, 0f, outerW, y + PADDING);
            capA.set(panel);
            return;
        }

        float y = PADDING;
        for (int i = 0; i <= restart; i++) {
            if (i > 0) y += GAP;
            actions[i].set(PADDING, y, PADDING + w, y + h);
            y += h;
        }
        float restartBottom = y;
        float splitA = restartBottom + PADDING;
        float coreLeft = CORE_INSET;
        float coreRight = outerW - CORE_INSET;
        float coreSpan = 2f * CORE_PADDING + options.length * subH;
        boolean hasLower = restart < actions.length - 1;

        if (hasLower) {
            float seamShift = 2f * PADDING - GAP;
            float travel = seamShift + coreSpan;
            float shift = travel * open;
            float nextTop = restartBottom + GAP + shift;
            float ly = nextTop;
            for (int i = restart + 1; i < actions.length; i++) {
                if (i > restart + 1) ly += GAP;
                actions[i].set(PADDING, ly, PADDING + w, ly + h);
                ly += h;
            }
            float totalH = ly + PADDING;
            panel.set(0f, 0f, outerW, totalH);

            if (shift <= seamShift + 0.01f) {
                capA.set(panel);
            } else {
                float exposed = shift - seamShift;
                capA.set(0f, 0f, outerW, splitA);
                capB.set(0f, splitA + exposed, outerW, totalH);
                exposedCore.set(coreLeft, capA.bottom, coreRight, capB.top);
                float tuckTop = Math.max(PADDING / 2f, capA.bottom - TUCK);
                float tuckBottom = Math.min(totalH - PADDING / 2f, capB.top + TUCK);
                core.set(coreLeft, tuckTop, coreRight, tuckBottom);
            }

            float optBase = (nextTop - PADDING) - coreSpan + CORE_PADDING;
            for (int j = 0; j < options.length; j++) {
                float oy = optBase + j * subH;
                options[j].set(coreLeft, oy, coreRight, oy + subH);
            }
        } else {
            float exposed = coreSpan * open;
            float totalH = splitA + exposed;
            panel.set(0f, 0f, outerW, totalH);
            capA.set(0f, 0f, outerW, splitA);
            if (exposed > 0.01f) {
                exposedCore.set(coreLeft, splitA, coreRight, totalH);
                core.set(coreLeft, Math.max(PADDING / 2f, splitA - TUCK), coreRight, totalH);
            }
            float optBase = totalH - coreSpan + CORE_PADDING;
            for (int j = 0; j < options.length; j++) {
                float oy = optBase + j * subH;
                options[j].set(coreLeft, oy, coreRight, oy + subH);
            }
        }
    }

    private void row(int restart, float w, float h, float subH, float open) {
        float x = PADDING;
        for (int i = 0; i < actions.length; i++) {
            if (i > 0) x += GAP;
            actions[i].set(x, PADDING, x + w, PADDING + h);
            x += w;
        }
        float rowW = x + PADDING;
        float capAH = h + 2f * PADDING;
        if (restart < 0) {
            panel.set(0f, 0f, rowW, capAH);
            capA.set(panel);
            return;
        }

        int n = options.length;
        // Keep each sub-option at least SUB_CELL wide (or proportional when cells are wider).
        float minSlotW = w > CELL ? Math.max(SUB_CELL, w - 12f) : SUB_CELL;
        float minOuterW = n * minSlotW + 2f * CORE_PADDING + 2f * ROW_CORE_INSET;
        float outerW = lerp(rowW, Math.max(rowW, minOuterW), open);
        float shiftX = (outerW - rowW) / 2f;
        for (RectF each : actions) each.offset(shiftX, 0f);

        float coreSpan = 2f * CORE_PADDING + subH;
        float exposed = coreSpan * open;
        float totalH = capAH + exposed;
        panel.set(0f, 0f, outerW, totalH);
        capA.set(0f, 0f, outerW, capAH);

        float coreLeft = ROW_CORE_INSET;
        float coreRight = outerW - ROW_CORE_INSET;
        if (exposed > 0.01f) {
            exposedCore.set(coreLeft, capAH, coreRight, totalH);
            core.set(coreLeft, Math.max(PADDING / 2f, capAH - TUCK), coreRight, totalH);
        }

        float innerW = Math.max(1f, (coreRight - coreLeft) - 2f * CORE_PADDING);
        float slotW = innerW / n;
        float optTop = totalH - coreSpan + CORE_PADDING;
        for (int j = 0; j < n; j++) {
            float ox = coreLeft + CORE_PADDING + j * slotW;
            options[j].set(ox, optTop, ox + slotW, optTop + subH);
        }
    }

    private static float radius(float round, RectF box) {
        return Math.min(round, Math.min(box.width(), box.height()) / 2f);
    }

    private static float lerp(float from, float to, float fraction) {
        return from + (to - from) * fraction;
    }
}
