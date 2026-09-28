/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.settingslib.widget;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;

/** Optional applied-resource hooks. An @null alias is not a drawable to inflate. */
final class StyleDrawables {
    private StyleDrawables() {}

    static Drawable optional(Context context, int id) {
        final TypedValue value = new TypedValue();
        context.getResources().getValue(id, value, true);
        // Resources.getValue(..., true) leaves an @null drawable item as a reference to ID 0.
        // TYPE_NULL alone misses that case and getDrawable() then crashes Stock Settings.
        if (value.type == TypedValue.TYPE_NULL
                || (value.type == TypedValue.TYPE_REFERENCE && value.data == 0)) {
            return null;
        }
        return context.getDrawable(id);
    }
}
