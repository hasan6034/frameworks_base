/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.internal.graphics.drawable;

import android.annotation.Nullable;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.content.res.Resources.Theme;
import android.graphics.Canvas;

import com.android.internal.R;

/**
 * A variation's surfaces outside QS: a preference group's rows, the well an icon sits on, filled
 * and outlined buttons, the divider between rows and a notification's body. A variation is the
 * design its QS package has, family × 10 + choice. Its bodies take that package's paints, so a
 * card, a notification, an inactive tile and the QS slider's unfilled track are one colour.
 *
 * <p>Choice 0, the style's own look, has no surfaces here: its own drawables stay. Neither does a
 * surface a variation leaves as the style has it, such as most variations' dividers; see
 * {@link #draws(int)}.
 *
 * <p>Every mark is drawn inside the surface's outline. A row is one piece of its group: the
 * group's top marks are drawn only on a piece that has the top edge, its bottom marks only on one
 * that has the bottom edge, and a side where the piece joins the next row has no edge. Sizes are
 * pixels. @hide
 */
public final class AlphaVariationSurfaces {
    /** A preference group's row, or a card. */
    public static final int CARD = 0;
    /** What an icon sits on. */
    public static final int WELL = 1;
    public static final int FILLED = 2;
    /** Outlined and tonal buttons. */
    public static final int OUTLINED = 3;
    /** The line between rows. */
    public static final int DIVIDER = 4;
    public static final int NOTIFICATION = 5;

    /** The piece lies on its group's top edge. */
    public static final int EDGE_TOP = 1;
    /** The piece lies on its group's bottom edge. */
    public static final int EDGE_BOTTOM = 2;
    /** A whole surface, or a row standing apart from its neighbours. */
    public static final int EDGES = EDGE_TOP | EDGE_BOTTOM;

    private final AlphaVariationDesigns mDesigns;
    private final float[] mUniformRadii = new float[4];

    private AlphaVariationSurfaces(Resources r, Theme theme, int variation) {
        final AlphaQsDesigns roles = new AlphaQsDesigns();
        AlphaQsFaces.loadRoles(roles, r, theme);
        mDesigns = new AlphaVariationDesigns(roles, variation,
                r.getDisplayMetrics().density,
                (r.getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                        == Configuration.UI_MODE_NIGHT_YES);
    }

    /**
     * The variation for a style's {@code choice}: family × 10 + choice, Terrace 10 to Dashboard
     * glass 72; 0 under Stock.
     */
    public static int variation(@Nullable String style, int choice) {
        int family = AlphaSliderDrawable.design(style, 1) / 10;
        return family == 0 ? 0 : family * 10 + Math.max(0, Math.min(2, choice));
    }

    /** Whether {@code variation} has surfaces of its own: every style's choices 1 and 2. */
    public static boolean has(int variation) {
        return AlphaQsDesigns.has(variation);
    }

    /**
     * The theme role {@code variation} labels its enabled {@code surface} with, named as the
     * theme controller names it without its {@code alpha_} prefix ({@code on_control},
     * {@code on_active}, {@code text}, {@code on_mark} or {@code on_glass_mark}); null where the
     * variation keeps the style's own. A View button's label is a resource, which can't pick a
     * role by the variation, so the controller writes that role's colour for it.
     */
    public static @Nullable String inkRole(int variation, int surface) {
        if (!has(variation)) return null;
        // Each role a different marker, so the drawing's own choice of ink names it.
        final AlphaQsDesigns roles = new AlphaQsDesigns();
        roles.onControl = 1;
        roles.onActive = 2;
        roles.text = 3;
        roles.onMark = 4;
        roles.onGlassMark = 5;
        final String[] names = {"on_control", "on_active", "text", "on_mark", "on_glass_mark"};
        final int ink = new AlphaVariationDesigns(roles, variation, 1f, false).ink(surface, true);
        return ink >= 1 && ink <= names.length ? names[ink - 1] : null;
    }

    /** The applied variation's surfaces, or null where the style's own are kept. */
    public static @Nullable AlphaVariationSurfaces create(Resources r, Theme theme) {
        return create(r, theme, r.getInteger(R.integer.alpha_style_variation));
    }

    /** The surfaces of {@code variation}, or null where the style's own are kept. */
    public static @Nullable AlphaVariationSurfaces create(Resources r, Theme theme,
            int variation) {
        return has(variation) ? new AlphaVariationSurfaces(r, theme, variation) : null;
    }

    public int variation() {
        return mDesigns.variation();
    }

    /** Whether this variation draws {@code surface}; where it does not, the style's own stays. */
    public boolean draws(int surface) {
        return mDesigns.has(surface);
    }

    /**
     * Filament's rows stay open on the page: a row is its leading rule, with no body under its
     * content.
     */
    public boolean isOpen(int surface) {
        return mDesigns.isOpen(surface);
    }

    /**
     * Dashboard glass keeps the style's own body under its cards, notifications and outlined
     * buttons, for its blur and its coat; the variation's marks are drawn over it.
     */
    public boolean keepsOwnBody(int surface) {
        return mDesigns.keepsOwnBody(surface);
    }

    /** Dashboard's dividers run the group's full width. */
    public boolean dividerFullWidth() {
        return mDesigns.dividerFullWidth();
    }

    /** The divider's height, in pixels, for the painter that places it. */
    public float dividerHeight() {
        return mDesigns.dividerHeight();
    }

    /**
     * The ledge below a notification's body, in pixels. Its shade falls on whatever lies behind
     * the notification, so the painter keeps its own body above it.
     */
    public float notificationLedge() {
        return mDesigns.notificationLedge();
    }

    /**
     * The pill behind a notification's expand chevron, or 0 where the template's own stays. The
     * accent where the variation's notification wears its lit faces' accent edge.
     */
    public int expandPill() {
        return mDesigns.expandPill();
    }

    /** The chevron and count on {@link #expandPill()}: the accent's own ink. */
    public int onExpandPill() {
        return mDesigns.onExpandPill();
    }

    /**
     * A notification's edge where the variation draws it in the accent, or 0. Shade edges that
     * follow the notifications take it, with {@link #notificationAccentEdgeWidth()} and
     * {@link #notificationAccentEdgeLight()}.
     */
    public int notificationAccentEdge() {
        return mDesigns.accentEdge();
    }

    /** The width of {@link #notificationAccentEdge()}, in pixels. */
    public float notificationAccentEdgeWidth() {
        return mDesigns.accentEdgeWidth() * mDesigns.density();
    }

    /** The light over the top of {@link #notificationAccentEdge()}, or 0. */
    public int notificationAccentEdgeLight() {
        return mDesigns.accentEdgeLight();
    }

    /** The colour text and icons take on {@code surface}. */
    public int ink(int surface, boolean enabled) {
        return mDesigns.ink(surface, enabled);
    }

    /** The body's main colour: the one its ink is read against. */
    public int body(int surface, boolean enabled) {
        return mDesigns.body(surface, enabled);
    }

    /**
     * Draws {@code surface} in a {@code width} × {@code height} box at the canvas origin.
     * {@code radii} are its corners from the top left, clockwise; {@code edges} says which of the
     * group's edges the piece has.
     */
    public void draw(Canvas c, int surface, float width, float height, float[] radii, int edges,
            boolean enabled, boolean rtl) {
        mDesigns.draw(c, surface, width, height, radii, edges, enabled, rtl);
    }

    /** Draws {@code surface} with every corner {@code radius}, as one whole piece. */
    public void draw(Canvas c, int surface, float width, float height, float radius,
            boolean enabled, boolean rtl) {
        mUniformRadii[0] = mUniformRadii[1] = mUniformRadii[2] = mUniformRadii[3] = radius;
        mDesigns.draw(c, surface, width, height, mUniformRadii, EDGES, enabled, rtl);
    }
}
