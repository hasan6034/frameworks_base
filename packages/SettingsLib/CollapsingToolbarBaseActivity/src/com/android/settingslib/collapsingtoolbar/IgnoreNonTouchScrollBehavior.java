/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.settingslib.collapsingtoolbar;

import android.content.Context;
import android.content.res.Configuration;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.view.ViewCompat;

import com.google.android.material.appbar.AppBarLayout;

/**
 * A physical keyboard moves focus with the arrow keys, and that programmatic scroll fights the
 * collapsing toolbar. Ignore those non-touch scrolls only while a keyboard is connected. A finger
 * fling is the same non-touch type, and it must still open and close the bar.
 */
public class IgnoreNonTouchScrollBehavior extends AppBarLayout.Behavior {

    public IgnoreNonTouchScrollBehavior() {
        super();
    }

    public IgnoreNonTouchScrollBehavior(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    public boolean onStartNestedScroll(
            @NonNull CoordinatorLayout parent,
            @NonNull AppBarLayout child,
            @NonNull View directTargetChild,
            @NonNull View target,
            int nestedScrollAxes,
            int type) {
        if (ignore(child, type)) {
            return false;
        }
        return super.onStartNestedScroll(
                parent, child, directTargetChild, target, nestedScrollAxes, type);
    }

    @Override
    public void onNestedPreScroll(
            @NonNull CoordinatorLayout coordinatorLayout,
            @NonNull AppBarLayout child,
            @NonNull View target,
            int dx,
            int dy,
            @NonNull int[] consumed,
            int type) {
        if (ignore(child, type)) {
            return;
        }
        super.onNestedPreScroll(coordinatorLayout, child, target, dx, dy, consumed, type);
    }

    @Override
    public void onNestedScroll(
            @NonNull CoordinatorLayout coordinatorLayout,
            @NonNull AppBarLayout child,
            @NonNull View target,
            int dxConsumed,
            int dyConsumed,
            int dxUnconsumed,
            int dyUnconsumed,
            int type,
            @NonNull int[] consumed) {
        if (ignore(child, type)) {
            return;
        }
        super.onNestedScroll(
                coordinatorLayout,
                child,
                target,
                dxConsumed,
                dyConsumed,
                dxUnconsumed,
                dyUnconsumed,
                type,
                consumed);
    }

    /** A hardware keyboard is attached and not folded away. */
    private static boolean ignore(AppBarLayout bar, int type) {
        if (type == ViewCompat.TYPE_TOUCH) {
            return false;
        }
        final Configuration config = bar.getResources().getConfiguration();
        return config.keyboard != Configuration.KEYBOARD_NOKEYS
                && config.hardKeyboardHidden != Configuration.HARDKEYBOARDHIDDEN_YES;
    }
}
