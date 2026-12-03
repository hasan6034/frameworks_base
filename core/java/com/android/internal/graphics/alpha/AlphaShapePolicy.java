/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.graphics.alpha;

/** Outer-corner policy shared by object styles, independent of their materials and colors.
 * Native keeps each style's current geometry; the other presets choose shared corners. Under
 * Native, Dashboard draws its study's corners: see {@link #radiusDp(String, int, String)}.
 * @hide
 */
public final class AlphaShapePolicy {
    public static final String TIGHT = "tight";
    public static final String ROUNDED_SQUARE = "rounded_square";
    public static final String NATIVE = "native";
    public static final String SOFT = "soft";
    public static final String ROUND = "round";
    public static final String ADAPTIVE = "adaptive";

    /** Square to round. Every role is at least as round at each step as at the one before. */
    public static final String[] LADDER = {TIGHT, ROUNDED_SQUARE, NATIVE, SOFT, ROUND};

    public static final int GROUP = 0;
    public static final int BUTTON = 1;
    public static final int DIALOG = 2;
    public static final int CONTROL = 3;
    public static final int TOOLTIP = 4;
    public static final int PROGRESS = 5;
    public static final int GROUP_FILL = 6;
    public static final int SWITCH_TRACK = 7;
    public static final int SWITCH_THUMB = 8;
    /** A step rounder than the preference group, so the search bar follows the shape. */
    public static final int SEARCH = 9;
    /** QS tiles and the sound controls: large faces, on which the button corner reads square. */
    public static final int TILE = 10;
    /**
     * The power menu's actions, in every layout: the button corner, except that Adaptive, which
     * makes controls pills, keeps these large faces at Native's.
     */
    public static final int ACTION = 11;
    /**
     * A panel of actions, the power menu's Vertical and Horizontal: the action corner and the
     * panel's padding round it, so the two are concentric. Where actions are pills, the corner
     * of a pill one action high, so a panel one action wide or high is a pill too.
     */
    public static final int PANEL = 12;
    /** A panel's padding round its buttons and their height (PowerMenuPanel PADDING, CELL). */
    private static final int PANEL_PADDING = 8;
    private static final int PANEL_BUTTON = 48;
    private static final int PILL = 99;

    private static final String[] RESOURCES = {
            "alpha_shape_group", "alpha_shape_button", "alpha_shape_dialog",
            "alpha_shape_control", "alpha_shape_tooltip", "alpha_shape_progress",
            "alpha_shape_group_fill", "alpha_shape_switch_track", "alpha_shape_switch_thumb",
            "alpha_shape_search", "alpha_shape_tile", "alpha_shape_action", "alpha_shape_panel"
    };

    // A corner reads by its share of the object's height: a 40dp button face, a 32dp switch
    // track, a 56dp field. Buttons take 0.1, 0.2, 0.3 and 0.4 of their height up the ladder,
    // then a pill. The control radius also rounds rows inside a group, so it stays about 4dp
    // inside the group's corner, where Alloy's raised rows follow the well's curve.
    // Native is the proven legacy geometry. Adaptive gives pill controls on moderate surfaces.
    // Each row: group, button, dialog, control, tooltip, progress.
    private static final int[] TIGHT_DP = {4, 4, 4, 4, 4, 4};
    private static final int[] ROUNDED_SQUARE_DP = {10, 8, 16, 6, 8, 8};
    private static final int[] NATIVE_DP = {16, 12, 32, 12, 28, 28};
    private static final int[] SOFT_DP = {24, 16, 32, 20, 99, 99};
    private static final int[] ROUND_DP = {32, 99, 40, 28, 99, 99};
    private static final int[] ADAPTIVE_DP = {20, 99, 28, 14, 99, 99};
    // The settings dashboard study's 14px card, 10px plate and 11px search field, at the ×1.4
    // its type and touch targets take. It draws no button, dialog, tooltip or bar corner.
    private static final int[] DASHBOARD_NATIVE_DP = {20, 12, 32, 14, 28, 28};
    private static final int DASHBOARD_NATIVE_SEARCH = 15;

    private AlphaShapePolicy() {}

    public static String knownName(String name) {
        return switch (name == null ? "" : name) {
            case TIGHT, ROUNDED_SQUARE, SOFT, ROUND, ADAPTIVE -> name;
            default -> NATIVE;
        };
    }

    public static int resourceCount() {
        return RESOURCES.length;
    }

    public static String resourceName(int index) {
        return RESOURCES[index];
    }

    /**
     * As {@link #radiusDp(String, int)} for the style overlay {@code style}. Under Native,
     * Dashboard and Dashboard glass take the study's group, control and search corners; the
     * search field is less round than the cards. Every other preset is shared.
     */
    public static int radiusDp(String policy, int index, String style) {
        if (index == ACTION) return radiusDp(actionPolicy(policy), BUTTON, style);
        if (index == PANEL) return panel(radiusDp(policy, ACTION, style));
        if ((!AlphaThemeSettings.STYLE_DASHBOARD.equals(style)
                && !AlphaThemeSettings.STYLE_DASHBOARD_GLASS.equals(style))
                || !NATIVE.equals(knownName(policy))
                || index == SWITCH_TRACK || index == SWITCH_THUMB || index == TILE) {
            return radiusDp(policy, index);
        }
        if (index == GROUP_FILL) return DASHBOARD_NATIVE_DP[GROUP] - 1;
        if (index == SEARCH) return DASHBOARD_NATIVE_SEARCH;
        return DASHBOARD_NATIVE_DP[index];
    }

    public static int radiusDp(String policy, int index) {
        final String known = knownName(policy);
        if (index == ACTION) return radiusDp(actionPolicy(known), BUTTON);
        if (index == PANEL) return panel(radiusDp(known, ACTION));
        // Both current styles have a 1dp group border and a 4dp inset switch handle.
        // Keep their inner curves concentric as the outer policy changes.
        if (index == GROUP_FILL) return Math.max(0, radiusDp(known, GROUP) - 1);
        if (index == SWITCH_TRACK) {
            return switch (known) {
                case TIGHT -> 4;
                case ROUNDED_SQUARE -> 8;
                case NATIVE -> 12;
                default -> 99;
            };
        }
        if (index == SWITCH_THUMB) return Math.max(0, radiusDp(known, SWITCH_TRACK) - 4);
        // Native is AOSP's active tile. A tile draws AOSP's own corners under Native and does
        // not read it; the value keeps the ladder in order.
        if (index == TILE) {
            return switch (known) {
                case TIGHT -> 4;
                case ROUNDED_SQUARE -> 14;
                case NATIVE -> 24;
                case SOFT -> 26;
                default -> 99;
            };
        }
        // The search bar follows the same preset as the preference group, one step rounder.
        if (index == SEARCH) return radiusDp(known, GROUP) + 4;
        final int[] values = switch (known) {
            case TIGHT -> TIGHT_DP;
            case ROUNDED_SQUARE -> ROUNDED_SQUARE_DP;
            case SOFT -> SOFT_DP;
            case ROUND -> ROUND_DP;
            case ADAPTIVE -> ADAPTIVE_DP;
            default -> NATIVE_DP;
        };
        return values[index];
    }

    private static int panel(int action) {
        return Math.min(action, PANEL_BUTTON / 2) + PANEL_PADDING;
    }

    private static String actionPolicy(String policy) {
        final String known = knownName(policy);
        return ADAPTIVE.equals(known) ? NATIVE : known;
    }
}
