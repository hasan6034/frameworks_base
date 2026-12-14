/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.graphics.drawable;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.content.res.Resources;
import android.content.res.Resources.Theme;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.util.AttributeSet;
import android.view.View;

import com.android.internal.R;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;

/**
 * One of the applied variation's surfaces ({@link AlphaVariationSurfaces}), for resources. XML
 * names the surface in android:tag and gives the style's own drawable for it in android:drawable
 * or as the element's child:
 *
 * <pre>
 * &lt;drawable class="com.android.internal.graphics.drawable.AlphaSurfaceDrawable"
 *     android:tag="card_top" android:drawable="@drawable/own_row_top" /&gt;
 * </pre>
 *
 * <p>Tags: {@code card}, {@code card_top}, {@code card_center}, {@code card_bottom}, {@code well},
 * {@code filled}, {@code outlined}, {@code divider} and {@code notification}. A card's place in
 * its group comes from its tag or from the drawable state ({@code state_first},
 * {@code state_middle}, {@code state_last}, {@code state_single}), which Settings' stateful rows
 * set. {@code _tab} marks the first row joined to its category's tab
 * ({@code alpha_style_category_tab}): under a flowing tab its top is open, under a folder tab
 * its leading top corner is the tab's joint.
 *
 * <p>A well, button or notification is one shape. Its corner is the drawable's level, in pixels,
 * where the caller sets one; otherwise the own drawable's outline corner; otherwise the shape's
 * (the tile's for a well, the button's for a button, the group's for a notification). A card's
 * group corner is the level where the caller sets one, else the group's.
 * android:insetTop and android:insetBottom place the surface inside the bounds, where the bounds
 * are larger than what is drawn: a Material button's 40dp face in its 48dp touch target. The own
 * drawable keeps the whole bounds.
 *
 * <p>Where the applied variation has no such surface, this is the own drawable and nothing else:
 * every call goes to it. Otherwise this draws the variation's surface over the drawable's bounds,
 * and the own drawable still gives the padding and the outline. An activated row (the selected
 * row of a list) keeps the own drawable's selected fill. The variation is the framework's
 * {@code alpha_style_variation}, read when this is inflated; a change of it reloads every
 * resource.
 * @hide
 */
public class AlphaSurfaceDrawable extends DrawableWrapper {
    // obtainAttributes requires ascending resource IDs.
    private static final int[] ATTRS = {android.R.attr.tag, android.R.attr.drawable,
            android.R.attr.insetTop, android.R.attr.insetBottom};

    private static final int SINGLE = 0;
    private static final int TOP = 1;
    private static final int CENTER = 2;
    private static final int BOTTOM = 3;

    private AlphaVariationSurfaces mSurfaces;
    private int mSurface = AlphaVariationSurfaces.CARD;
    private int mPlace = SINGLE;
    /** Whether the place came from the tag; the drawable state only fills one in. */
    private boolean mPlaceFixed;
    private float mGroupRadius;
    private float mJointRadius;
    private float mButtonRadius;
    private float mTileRadius;
    private boolean mRowsApart;
    /** The category tab this row's top joins: 0 for none, else alpha_style_category_tab. */
    private int mTab;
    private float mTabJoint;
    private int mInsetTop;
    private int mInsetBottom;
    private boolean mEnabled = true;
    private boolean mActivated;
    private final float[] mRadii = new float[4];
    private final Outline mOutline = new Outline();

    public AlphaSurfaceDrawable() {
        super(null);
    }

    @Override
    public void inflate(@NonNull Resources r, @NonNull XmlPullParser parser,
            @NonNull AttributeSet attrs, @Nullable Theme theme)
            throws XmlPullParserException, IOException {
        super.inflate(r, parser, attrs, theme);
        final TypedArray a = obtainAttributes(r, theme, attrs, ATTRS);
        final String tag = a.getString(0);
        final Drawable own = a.getDrawable(1);
        mInsetTop = a.getDimensionPixelOffset(2, 0);
        mInsetBottom = a.getDimensionPixelOffset(3, 0);
        a.recycle();
        setDrawable(own != null ? own : inflateChild(r, parser, attrs, theme));
        parseTag(tag == null ? "" : tag);
        final AlphaVariationSurfaces surfaces = AlphaVariationSurfaces.create(r, theme);
        mSurfaces = surfaces != null && surfaces.draws(mSurface) ? surfaces : null;
        if (mSurfaces == null) return;
        mGroupRadius = r.getDimension(R.dimen.alpha_style_group_radius);
        mJointRadius = r.getDimension(R.dimen.alpha_style_group_joint_radius);
        mRowsApart = r.getDimension(R.dimen.alpha_style_group_gap) > 0f;
        mButtonRadius = r.getDimension(R.dimen.alpha_shape_button);
        mTileRadius = r.getDimension(R.dimen.alpha_shape_tile);
        if (mTab != 0) {
            mTab = r.getInteger(R.integer.alpha_style_category_tab);
            mTabJoint = r.getDimension(R.dimen.alpha_style_category_tab_joint);
        }
    }

    private static @Nullable Drawable inflateChild(Resources r, XmlPullParser parser,
            AttributeSet attrs, @Nullable Theme theme)
            throws XmlPullParserException, IOException {
        Drawable child = null;
        final int depth = parser.getDepth();
        int type;
        while ((type = parser.next()) != XmlPullParser.END_DOCUMENT
                && (type != XmlPullParser.END_TAG || parser.getDepth() > depth)) {
            if (type == XmlPullParser.START_TAG && child == null) {
                child = Drawable.createFromXmlInner(r, parser, attrs, theme);
            }
        }
        return child;
    }

    private void parseTag(String tag) {
        final String[] parts = tag.split("_");
        switch (parts[0]) {
            case "well":
                mSurface = AlphaVariationSurfaces.WELL;
                break;
            case "filled":
                mSurface = AlphaVariationSurfaces.FILLED;
                break;
            case "outlined":
                mSurface = AlphaVariationSurfaces.OUTLINED;
                break;
            case "divider":
                mSurface = AlphaVariationSurfaces.DIVIDER;
                break;
            case "notification":
                mSurface = AlphaVariationSurfaces.NOTIFICATION;
                break;
            default:
                mSurface = AlphaVariationSurfaces.CARD;
                break;
        }
        for (int i = 1; i < parts.length; i++) {
            switch (parts[i]) {
                case "tab":
                    mTab = 1;
                    break;
                case "top":
                    mPlaceFixed = true;
                    mPlace = TOP;
                    break;
                case "center":
                    mPlaceFixed = true;
                    mPlace = CENTER;
                    break;
                case "bottom":
                    mPlaceFixed = true;
                    mPlace = BOTTOM;
                    break;
                default:
                    mPlaceFixed = true;
                    mPlace = SINGLE;
                    break;
            }
        }
    }

    /** Whether this row's top joins its category's tab. */
    private boolean joinsTab() {
        return mTab != 0 && (mPlace == SINGLE || mPlace == TOP);
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        if (mSurfaces == null || mActivated) {
            super.draw(canvas);
            return;
        }
        // The style's coat is the body in every state; the variation draws its edge.
        if (mSurfaces.keepsOwnBody(mSurface)) {
            PaneEdgeDrawable.drawWithoutEdges(getDrawable(), canvas);
        }
        final Rect b = getBounds();
        final int height = b.height() - mInsetTop - mInsetBottom;
        if (b.isEmpty() || height <= 0) return;
        final int save = canvas.save();
        canvas.translate(b.left, b.top + mInsetTop);
        mSurfaces.draw(canvas, mSurface, b.width(), height, radii(b), edges(),
                mEnabled, getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
        canvas.restoreToCount(save);
    }

    private float[] radii(Rect b) {
        if (mSurface == AlphaVariationSurfaces.CARD) {
            final float g = getLevel() > 0 ? getLevel() : mGroupRadius;
            final float j = mRowsApart ? mJointRadius : 0f;
            final boolean top = mPlace == SINGLE || mPlace == TOP;
            final boolean bottom = mPlace == SINGLE || mPlace == BOTTOM;
            mRadii[0] = top ? g : j;
            mRadii[1] = top ? g : j;
            mRadii[2] = bottom ? g : j;
            mRadii[3] = bottom ? g : j;
            if (joinsTab()) {
                // A flowing tab continues into the row; a folder tab meets it at its joint.
                mRadii[0] = mTab == 1 ? mJointRadius : mTabJoint;
                if (mTab == 1) mRadii[1] = mJointRadius;
            }
            return mRadii;
        }
        float radius = getLevel();
        final Drawable own = getDrawable();
        if (radius <= 0f && own != null) {
            mOutline.setEmpty();
            own.getOutline(mOutline);
            if (mOutline.getRadius() >= 0f && mOutline.getRect(new Rect())) {
                radius = mOutline.getRadius();
            }
        }
        if (radius <= 0f) {
            radius = mSurface == AlphaVariationSurfaces.WELL ? mTileRadius
                    : mSurface == AlphaVariationSurfaces.NOTIFICATION ? mGroupRadius
                    : mButtonRadius;
        }
        mRadii[0] = mRadii[1] = mRadii[2] = mRadii[3] = radius;
        return mRadii;
    }

    private int edges() {
        if (mSurface != AlphaVariationSurfaces.CARD) return AlphaVariationSurfaces.EDGES;
        // A flowing tab's row is open at the top: the tab continues into it.
        final int open = joinsTab() && mTab == 1 ? AlphaVariationSurfaces.EDGE_TOP : 0;
        if (mRowsApart) return AlphaVariationSurfaces.EDGES & ~open;
        switch (mPlace) {
            case TOP:
                return AlphaVariationSurfaces.EDGE_TOP & ~open;
            case CENTER:
                return 0;
            case BOTTOM:
                return AlphaVariationSurfaces.EDGE_BOTTOM;
            default:
                return AlphaVariationSurfaces.EDGES & ~open;
        }
    }

    @Override
    public boolean isStateful() {
        return mSurfaces != null || super.isStateful();
    }

    @Override
    protected boolean onStateChange(@NonNull int[] state) {
        final boolean changed = super.onStateChange(state);
        if (mSurfaces == null) return changed;
        boolean enabled = false;
        boolean activated = false;
        int place = -1;
        for (int s : state) {
            if (s == android.R.attr.state_enabled) enabled = true;
            else if (s == android.R.attr.state_activated) activated = true;
            else if (s == android.R.attr.state_first) place = TOP;
            else if (s == android.R.attr.state_middle) place = CENTER;
            else if (s == android.R.attr.state_last) place = BOTTOM;
            else if (s == android.R.attr.state_single) place = SINGLE;
        }
        if (mPlaceFixed || place < 0) place = mPlace;
        if (enabled == mEnabled && activated == mActivated && place == mPlace) return changed;
        mEnabled = enabled;
        mActivated = activated;
        mPlace = place;
        invalidateSelf();
        return true;
    }

    @Override
    protected boolean onLevelChange(int level) {
        final boolean changed = super.onLevelChange(level);
        if (mSurfaces == null) return changed;
        invalidateSelf();
        return true;
    }

    @Override
    public boolean onLayoutDirectionChanged(int layoutDirection) {
        final boolean changed = super.onLayoutDirectionChanged(layoutDirection);
        if (mSurfaces == null) return changed;
        invalidateSelf();
        return true;
    }

    @Override
    public int getOpacity() {
        return mSurfaces == null ? super.getOpacity() : PixelFormat.TRANSLUCENT;
    }

    /**
     * Resources cache a row's ripple and Settings mutates it to tint it; both need every layer to
     * copy. The copy shares the surfaces, which hold only resolved colours and sizes.
     */
    @Override
    public @Nullable ConstantState getConstantState() {
        final Drawable own = getDrawable();
        final ConstantState ownState = own != null ? own.getConstantState() : null;
        if (own != null && ownState == null) return null;
        return new SurfaceState(this, ownState);
    }

    private static final class SurfaceState extends ConstantState {
        private final AlphaSurfaceDrawable mSource;
        private final @Nullable ConstantState mOwn;

        SurfaceState(AlphaSurfaceDrawable source, @Nullable ConstantState own) {
            mSource = source;
            mOwn = own;
        }

        @Override
        public @NonNull Drawable newDrawable() {
            return newDrawable(null, null);
        }

        @Override
        public @NonNull Drawable newDrawable(@Nullable Resources res) {
            return newDrawable(res, null);
        }

        @Override
        public @NonNull Drawable newDrawable(@Nullable Resources res, @Nullable Theme theme) {
            final AlphaSurfaceDrawable d = new AlphaSurfaceDrawable();
            final AlphaSurfaceDrawable s = mSource;
            d.mSurfaces = s.mSurfaces;
            d.mSurface = s.mSurface;
            d.mPlace = s.mPlace;
            d.mPlaceFixed = s.mPlaceFixed;
            d.mGroupRadius = s.mGroupRadius;
            d.mJointRadius = s.mJointRadius;
            d.mButtonRadius = s.mButtonRadius;
            d.mTileRadius = s.mTileRadius;
            d.mRowsApart = s.mRowsApart;
            d.mTab = s.mTab;
            d.mTabJoint = s.mTabJoint;
            d.mInsetTop = s.mInsetTop;
            d.mInsetBottom = s.mInsetBottom;
            if (mOwn != null) d.setDrawable(mOwn.newDrawable(res, theme));
            return d;
        }

        @Override
        public boolean canApplyTheme() {
            return mOwn != null && mOwn.canApplyTheme();
        }

        @Override
        public int getChangingConfigurations() {
            return mOwn != null ? mOwn.getChangingConfigurations() : 0;
        }
    }
}
