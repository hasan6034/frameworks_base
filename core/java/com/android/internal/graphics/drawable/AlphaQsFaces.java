/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.internal.graphics.drawable;

import android.content.res.Resources;
import android.content.res.Resources.Theme;
import android.graphics.Canvas;
import android.graphics.Color;

import com.android.internal.R;
import com.android.internal.graphics.ColorUtils;
import com.android.internal.graphics.alpha.AlphaPalette;

/**
 * A QS package: the faces of the tiles, buttons, media card and sound control that go with a QS
 * slider design, in the palette's roles. Sizes are pixels. @hide
 */
public final class AlphaQsFaces {
    public static final int TILE = AlphaQsDesigns.TILE;
    public static final int BUTTON = AlphaQsDesigns.BUTTON;
    public static final int MEDIA = AlphaQsDesigns.MEDIA;
    /** The sound control's bar. */
    public static final int BAR = AlphaQsDesigns.BAR;
    /** The selected sound mode. */
    public static final int KNOB = AlphaQsDesigns.KNOB;
    /** What a tile's icon sits on. */
    public static final int KEY = AlphaQsDesigns.KEY;
    /** The media card's edge, over its artwork. */
    public static final int RIM = AlphaQsDesigns.RIM;
    /** A tile with labels; a split package gives the icon and label separate faces. */
    public static final int WIDE_TILE = AlphaQsDesigns.WIDE_TILE;

    private final AlphaQsDesigns mFaces = new AlphaQsDesigns();
    private final int mDesign;
    private final float mDensity;
    private AlphaOwnLooks mOwn;
    private final float[] mRadii = new float[4];

    private AlphaQsFaces(Resources r, Theme theme, int design) {
        mDesign = design;
        mDensity = r.getDisplayMetrics().density;
        loadRoles(mFaces, r, theme);
    }

    /** Reads the palette's roles, as resolved for {@code theme}. */
    static void loadRoles(AlphaQsDesigns f, Resources r, Theme theme) {
        f.mark = r.getColor(R.color.alpha_role_mark, theme);
        f.control = r.getColor(R.color.alpha_role_control, theme);
        f.onControl = r.getColor(R.color.alpha_role_on_control, theme);
        f.panel = r.getColor(R.color.alpha_role_panel, theme);
        f.page = r.getColor(R.color.alpha_role_page, theme);
        f.inset = r.getColor(R.color.alpha_role_inset, theme);
        f.active = r.getColor(R.color.alpha_role_active, theme);
        f.onActive = r.getColor(R.color.alpha_role_on_active, theme);
        f.track = r.getColor(R.color.alpha_role_track, theme);
        f.boundary = r.getColor(R.color.alpha_role_boundary, theme);
        f.text = r.getColor(R.color.alpha_role_text, theme);
        f.disabled = r.getColor(R.color.alpha_role_disabled, theme);
        f.disabledTrack = r.getColor(R.color.alpha_role_disabled_track, theme);
        f.onDisabledTrack = r.getColor(R.color.alpha_role_on_disabled_track, theme);
        f.disabledControl = r.getColor(R.color.alpha_role_disabled_control, theme);
        f.glassMark = r.getColor(R.color.alpha_role_glass_mark, theme);
        f.onGlassMark = r.getColor(R.color.alpha_role_on_glass_mark, theme);
        f.onMark = r.getColor(R.color.alpha_role_on_mark, theme);
        f.accent = r.getColor(R.color.alpha_role_accent, theme);
        f.line = r.getColor(R.color.alpha_role_line, theme);
        f.chip = r.getColor(R.color.alpha_role_chip, theme);
        f.edge = r.getColor(R.color.alpha_role_edge, theme);
        f.tintedSurfaces = r.getBoolean(R.bool.alpha_background_tinted);
    }

    /**
     * Gives the accent's parts of {@code f} the palette's companion, as resolved for
     * {@code theme}: its fill, marks and selected tint, with their inks.
     */
    static void useCompanion(AlphaQsDesigns f, Resources r, Theme theme) {
        useAccent(f, r.getColor(R.color.alpha_role_companion, theme),
                r.getColor(R.color.alpha_role_on_companion, theme));
    }

    /** Gives the accent's parts of {@code f} {@code accent} and {@code onAccent}, its ink. */
    private static void useAccent(AlphaQsDesigns f, int accent, int onAccent) {
        f.active = AlphaPalette.selectedTint(f.panel, accent, f.onActive, f.active);
        f.control = accent;
        f.mark = accent;
        f.glassMark = accent;
        f.accent = accent;
        f.onControl = onAccent;
        f.onMark = onAccent;
        f.onGlassMark = onAccent;
    }

    /**
     * Draws the accent's parts in the palette's companion instead, for the one item picked among
     * several of a kind.
     */
    public void useCompanion(Resources r, Theme theme) {
        useCompanion(mFaces, r, theme);
    }

    /**
     * Draws the accent's parts in the palette's red instead, as resolved for {@code theme}, for
     * an action that stands for an emergency: the accent itself when it is red, otherwise the
     * palette's error red.
     */
    public void useRed(Resources r, Theme theme) {
        if (AlphaPalette.isRed(mFaces.control)) return;
        useAccent(mFaces, r.getColor(R.color.alpha_role_error, theme),
                r.getColor(R.color.alpha_role_on_error, theme));
    }

    /** The accent these faces draw in. */
    public int accent() {
        return mFaces.control;
    }

    /** The ink on {@link #accent()}. */
    public int onAccent() {
        return mFaces.onControl;
    }

    /**
     * Draws every face as the shape its box holds, rounded at the corner it is given, or as the
     * box's rounded rectangle where {@code shape} is null.
     */
    public void setOutline(AlphaOutline shape) {
        mFaces.contour = shape;
    }

    /** Draws the faces as the notification shade's buttons, which follow its notifications. */
    public void setNotificationButtons(boolean notification) {
        mFaces.notification = notification;
    }

    /** The faces of QS design {@code design}, or null where the style's own are kept. */
    public static AlphaQsFaces create(Resources r, Theme theme, int design) {
        return AlphaQsDesigns.has(design) ? new AlphaQsFaces(r, theme, design) : null;
    }

    /**
     * The own look of style {@code family} (Terrace 1 … Dashboard glass 7), which draws a surface
     * in its caller's colors where no QS package does, or null under Stock.
     */
    public static AlphaQsFaces createOwn(Resources r, Theme theme, int family) {
        if (!AlphaOwnLooks.has(family)) return null;
        AlphaQsFaces faces = new AlphaQsFaces(r, theme, family * 10);
        faces.mOwn = new AlphaOwnLooks(faces.mFaces,
                r.getDimension(R.dimen.alpha_shape_control) / faces.mDensity);
        return faces;
    }

    /**
     * The edge of a white thumb on a slider: {@code boundary} darkened until it reads 3:1 against
     * the white.
     */
    public static int thumbEdge(int boundary) {
        boundary = ColorUtils.setAlphaComponent(boundary, 255);
        if (darkOnWhite(boundary)) return boundary;
        int low = 0;
        int high = 255;
        while (low < high) {
            int step = (low + high) / 2;
            if (darkOnWhite(ColorUtils.blendARGB(boundary, Color.BLACK, step / 255f))) {
                high = step;
            } else {
                low = step + 1;
            }
        }
        return ColorUtils.blendARGB(boundary, Color.BLACK, high / 255f);
    }

    private static boolean darkOnWhite(int color) {
        return ColorUtils.calculateContrast(color, Color.WHITE) >= 3.0;
    }

    /** The selected QS package, also available to surfaces outside the Compose QS root. */
    public static AlphaQsFaces create(Resources r, Theme theme) {
        return create(r, theme, r.getInteger(R.integer.alpha_style_qs));
    }

    /** Whether a tile's icon sits on a {@link #KEY}. */
    public boolean hasIconKey() {
        return AlphaQsDesigns.iconKey(mDesign);
    }

    /** Whether a large tile is cut in two, its icon's piece and its labels'. */
    public boolean hasSplitTile() {
        return AlphaQsDesigns.splitTile(mDesign);
    }

    /** The gap between a split tile's pieces, in pixels. */
    public float splitGap() {
        return AlphaQsDesigns.splitGap(mDesign) * mDensity;
    }

    public boolean isGlass() {
        return AlphaQsDesigns.glass(mDesign);
    }

    /** The consumer owns the live coat and blur/high-contrast fallback. */
    public void setGlass(float coat, boolean solid, float reflection, float glint) {
        mFaces.coat = coat;
        mFaces.solid = solid;
        mFaces.reflection = reflection;
        mFaces.glint = glint;
    }

    /**
     * As {@link #setGlass(float, boolean, float, float)}, for Dashboard glass's own look, whose
     * wells keep only {@code wellShare} of the coat's transparency.
     */
    public void setGlass(float coat, boolean solid, float reflection, float glint,
            float wellShare) {
        setGlass(coat, solid, reflection, glint);
        mOwn.setWellShare(wellShare);
    }

    /** Every QS package replaces the style's own decoration on the volume panel's View buttons. */
    public boolean hasViewMaterial() {
        return AlphaQsDesigns.has(mDesign);
    }

    public void drawSurface(Canvas c, int part, float width, float height, float radius,
            boolean on, int color) {
        int save = c.save();
        c.scale(mDensity, mDensity);
        mFaces.drawSurface(c, mDesign, part, width / mDensity, height / mDensity,
                radius / mDensity, on, color);
        c.restoreToCount(save);
    }

    public void draw(
            Canvas c,
            int part,
            float width,
            float height,
            float radius,
            boolean on,
            boolean enabled) {
        draw(c, part, width, height, radius, on, enabled, 0f);
    }

    /**
     * As {@link #draw(Canvas, int, float, float, float, boolean, boolean)}; a {@link #WIDE_TILE}
     * of a {@link #hasSplitTile} package is cut {@code splitAt} pixels from its start, or drawn
     * whole where it is 0.
     */
    public void draw(Canvas c, int part, float width, float height, float radius, boolean on,
            boolean enabled, float splitAt) {
        int save = c.save();
        c.scale(mDensity, mDensity);
        mFaces.draw(
                c,
                mDesign,
                part,
                width / mDensity,
                height / mDensity,
                radius / mDensity,
                on,
                enabled,
                splitAt / mDensity);
        c.restoreToCount(save);
    }

    /**
     * Alloy's material, which its consumer's overlay holds: the light and shade of an active and
     * an inactive face, their outlines, and how far its satin may wash a face.
     */
    public void setAlloyMaterial(int activeLight, int activeShade, int inactiveLight,
            int inactiveShade, int activeOutline, int inactiveOutline, float satin) {
        mOwn.setAlloyMaterial(activeLight, activeShade, inactiveLight, inactiveShade,
                activeOutline, inactiveOutline, satin);
    }

    /**
     * Draws a View panel's edge over its native fill of {@code base}, at the drawable's
     * {@code alpha}; {@code radii} in pixels, from the top left, clockwise.
     */
    public void drawOwnPanel(Canvas c, float width, float height, float[] radii, int base,
            int alpha) {
        float w = width / mDensity;
        float h = height / mDensity;
        for (int i = 0; i < 4; i++) mRadii[i] = Math.min(radii[i] / mDensity, Math.min(w, h) / 2f);
        int save = c.save();
        c.scale(mDensity, mDensity);
        mOwn.drawPanel(c, mDesign, w, h, mRadii, base, alpha);
        c.restoreToCount(save);
    }

    /**
     * The fill of a notification card where no package is chosen: the own look's, as its unlit
     * tiles wear it.
     */
    public int ownCardFace() {
        return mOwn.cardFace(mDesign);
    }

    /**
     * Draws a notification card's edge over its fill of {@code base}, {@link #ownCardFace()}, at
     * the drawable's {@code alpha}; {@code radii} in pixels, from the top left, clockwise.
     */
    public void drawOwnCard(Canvas c, float width, float height, float[] radii, int base,
            int alpha) {
        float w = width / mDensity;
        float h = height / mDensity;
        for (int i = 0; i < 4; i++) mRadii[i] = Math.min(radii[i] / mDensity, Math.min(w, h) / 2f);
        int save = c.save();
        c.scale(mDensity, mDensity);
        mOwn.drawCard(c, mDesign, w, h, mRadii, base, alpha);
        c.restoreToCount(save);
    }

    /**
     * Draws the own look's {@code part} in {@code face} and {@code ink}. {@code radii} are the
     * outline's corners in pixels, from the top left, clockwise. {@code iconTile} is a tile
     * without labels.
     */
    public void drawOwn(Canvas c, int part, float width, float height, float[] radii, int face,
            int ink, boolean on, boolean enabled, boolean iconTile) {
        float w = width / mDensity;
        float h = height / mDensity;
        for (int i = 0; i < 4; i++) mRadii[i] = Math.min(radii[i] / mDensity, Math.min(w, h) / 2f);
        int save = c.save();
        c.scale(mDensity, mDensity);
        mOwn.draw(c, mDesign, part, w, h, mRadii, face, ink, on, enabled, iconTile);
        c.restoreToCount(save);
    }

    /**
     * Draws the own look's QS slider track at {@code fraction}, sizes in pixels, with
     * {@code outer} corners. A split track is cut at {@code split} along it into two segments that
     * keep {@code cut} from it, with {@code inside} corners at the cut; a segment shorter than
     * {@code minSegment} isn't drawn. {@code activeInk} is what reads on the value's part.
     */
    public void drawOwnTrack(Canvas c, float width, float height, boolean vertical, boolean rtl,
            float fraction, float split, float cut, float outer, float inside, float minSegment,
            int activeFace, int inactiveFace, int activeInk, boolean enabled) {
        drawOwnTrack(c, width, height, vertical, rtl, fraction, split, cut, outer, inside,
                minSegment, activeFace, inactiveFace, activeInk, enabled, false);
    }

    /**
     * As above, for a slider with no thumb when {@code thumbless}: the lit part's outline then
     * closes its end, which a thumb would cover.
     */
    public void drawOwnTrack(Canvas c, float width, float height, boolean vertical, boolean rtl,
            float fraction, float split, float cut, float outer, float inside, float minSegment,
            int activeFace, int inactiveFace, int activeInk, boolean enabled, boolean thumbless) {
        int save = c.save();
        c.scale(mDensity, mDensity);
        mOwn.drawTrack(c, mDesign, width / mDensity, height / mDensity, vertical, rtl, fraction,
                split / mDensity, cut / mDensity, outer / mDensity, inside / mDensity,
                minSegment / mDensity, activeFace, inactiveFace, activeInk, enabled, thumbless);
        c.restoreToCount(save);
    }

    /**
     * Draws the own look's QS slider thumb, sizes in pixels. Alloy's knob takes {@code edge} as its
     * outline and turns its light over while {@code held}; Dashboard glass's key takes it as its
     * edge while enabled.
     */
    public void drawOwnThumb(Canvas c, float width, float height, float radius, int disabledFace,
            int edge, boolean enabled, boolean held) {
        int save = c.save();
        c.scale(mDensity, mDensity);
        mOwn.drawThumb(c, mDesign, width / mDensity, height / mDensity, radius / mDensity,
                disabledFace, edge, enabled, held);
        c.restoreToCount(save);
    }

    /** The color of a face, for a fill drawn under it or a transition that starts from it. */
    public int face(int part, boolean on, boolean enabled) {
        return mFaces.face(mDesign, part, on, enabled);
    }

    /** The color of icons and text on a face. */
    public int ink(int part, boolean on, boolean enabled) {
        return mFaces.ink(mDesign, part, on, enabled);
    }
}
