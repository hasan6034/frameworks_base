/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.settingslib.widget;

/** View-independent group metadata, shared by the adapter and the host regression harness. */
public final class ChannelGroupPolicy {
    public static final int FIRST = 1;
    public static final int LAST = 2;
    public static final int MIDDLE = 4;

    private ChannelGroupPolicy() {}

    public static boolean[] iconLanes(int[] positions, boolean[] icons) {
        if (positions.length != icons.length) throw new IllegalArgumentException("Row count");
        boolean[] lanes = new boolean[positions.length];
        int start = -1;
        boolean hasIcon = false;
        for (int i = 0; i <= positions.length; i++) {
            int state = i < positions.length ? positions[i] : 0;
            if (start >= 0 && (state == 0 || (state & FIRST) != 0)) {
                java.util.Arrays.fill(lanes, start, i, hasIcon);
                start = -1;
                hasIcon = false;
            }
            if (state == 0) continue;
            if (start < 0) start = i;
            hasIcon |= icons[i];
            if ((state & LAST) != 0) {
                java.util.Arrays.fill(lanes, start, i + 1, hasIcon);
                start = -1;
                hasIcon = false;
            }
        }
        return lanes;
    }
}
