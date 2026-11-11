/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.internal.graphics.drawable;

import android.graphics.Path;
import android.graphics.RectF;

/** Fixed outer arc and tangent inner fillet, shared by split sliders and switches. @hide */
public final class SplitTrackPath {
    private SplitTrackPath() {}

    public static Path create(
            float left,
            float top,
            float right,
            float bottom,
            float outer,
            float inside,
            boolean vertical,
            boolean atStart,
            float inset) {
        RectF rect = new RectF(left + inset, top + inset, right - inset, bottom - inset);
        Path path = new Path();
        if (rect.isEmpty()) return path;
        float length = vertical ? rect.height() : rect.width();
        float thickness = vertical ? rect.width() : rect.height();
        float far = Math.max(0f, outer - inset);
        float near = Math.min(Math.max(0f, inside - inset), thickness / 2f);
        if (length < 2f * near) return path;
        float joinY;
        float joinAngle;
        if (length >= far + near) {
            joinY = near;
            joinAngle = 270f;
        } else {
            float dx = length - near - far;
            float distance = far - near;
            float dy = (float) Math.sqrt(Math.max(0f, distance * distance - dx * dx));
            joinY = far - dy;
            joinAngle = 360f + (float) Math.toDegrees(Math.atan2(-dy, dx));
        }
        Contour c = new Contour(path, rect, vertical, atStart);
        c.move(0f, far);
        c.arc(far, far, far, 180f, joinAngle - 180f);
        c.arc(length - near, joinY, near, joinAngle, 360f - joinAngle);
        c.line(length, thickness - joinY);
        c.arc(length - near, thickness - joinY, near, 0f, 360f - joinAngle);
        c.arc(far, thickness - far, far, 360f - joinAngle, joinAngle - 180f);
        path.close();
        return path;
    }

    private static final class Contour {
        final Path path;
        final RectF bounds;
        final boolean vertical;
        final boolean atStart;
        final RectF oval = new RectF();

        Contour(Path path, RectF bounds, boolean vertical, boolean atStart) {
            this.path = path;
            this.bounds = bounds;
            this.vertical = vertical;
            this.atStart = atStart;
        }

        float x(float along, float across) {
            return vertical
                    ? bounds.left + across
                    : atStart ? bounds.left + along : bounds.right - along;
        }

        float y(float along, float across) {
            return !vertical
                    ? bounds.top + across
                    : atStart ? bounds.top + along : bounds.bottom - along;
        }

        void move(float along, float across) {
            path.moveTo(x(along, across), y(along, across));
        }

        void line(float along, float across) {
            path.lineTo(x(along, across), y(along, across));
        }

        void arc(float along, float across, float radius, float start, float sweep) {
            if (radius <= 0f) {
                line(along, across);
                return;
            }
            float cx = x(along, across), cy = y(along, across);
            oval.set(cx - radius, cy - radius, cx + radius, cy + radius);
            float angle =
                    vertical
                            ? (atStart ? 90f - start : start - 90f)
                            : atStart ? start : 180f - start;
            path.arcTo(oval, angle, sweep * (vertical == atStart ? -1f : 1f), false);
        }
    }
}
