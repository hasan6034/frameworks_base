/*
 * Copyright (C) 2024 The Android Open Source Project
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

package com.android.systemui.qs.panels.ui.compose.infinitegrid

import android.content.Context
import android.graphics.drawable.Animatable
import android.graphics.drawable.AnimatedVectorDrawable
import android.graphics.drawable.Drawable
import android.text.TextUtils
import androidx.annotation.VisibleForTesting
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.Image
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.DefaultAlpha
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import com.android.compose.modifiers.size
import com.android.compose.modifiers.thenIf
import com.android.compose.ui.graphics.painter.rememberDrawablePainter
import com.android.internal.R as InternalR
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.common.ui.compose.AlphaQsPackage
import com.android.systemui.common.ui.compose.AlphaQsPart
import com.android.systemui.common.ui.compose.Icon
import com.android.systemui.common.ui.compose.LocalAlphaQsPackage
import com.android.systemui.common.ui.compose.alphaStyleSurface
import com.android.systemui.common.ui.compose.alphaSurfaceColor
import com.android.systemui.common.ui.compose.load
import com.android.systemui.compose.modifiers.sysuiResTag
import com.android.systemui.flags.DesktopSizing
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults.SideIconHeight
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults.SideIconWidth
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults.TILE_INITIAL_DELAY_MILLIS
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults.TILE_MARQUEE_ITERATIONS
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults.TileArrangementPadding
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults.TileEndPadding
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults.TileLabelBlurWidth
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults.longPressLabelSettings
import com.android.systemui.qs.panels.ui.viewmodel.AccessibilityUiState
import com.android.systemui.qs.ui.compose.borderOnFocus
import com.android.systemui.res.R
import kotlin.math.abs
import platform.test.motion.compose.values.MotionTestValueKey
import platform.test.motion.compose.values.motionTestValues

private const val TEST_TAG_TILE_ICON = "qs_tile_icon"
private const val TEST_TAG_TOGGLE = "qs_tile_toggle_target"
private const val TEST_TAG_SMALL = "qs_tile_small"
private const val TEST_TAG_LARGE = "qs_tile_large"

@Composable
fun LargeTileContent(
    label: String,
    secondaryLabel: String?,
    iconProvider: Context.() -> Icon,
    sideDrawable: Drawable?,
    colors: TileColors,
    squishiness: () -> Float,
    modifier: Modifier = Modifier,
    isVisible: () -> Boolean = { true },
    accessibilityUiState: AccessibilityUiState? = null,
    iconShape: RoundedCornerShape = RoundedCornerShape(CommonTileDefaults.InactiveIconCornerRadius),
    textScale: () -> Float = { 1f },
    toggleClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val isDualTarget = toggleClick != null
    val pack = LocalAlphaQsPackage.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = tileHorizontalArrangement(),
        modifier = modifier,
    ) {
        // Icon
        val longPressLabel = longPressLabelSettings().takeIf { onLongClick != null }
        val animatedBackgroundColor by
            animateColorAsState(colors.iconBackground, label = "QSTileDualTargetBackgroundColor")
        val plainBackground = alphaSurfaceColor(animatedBackgroundColor)
        val focusBorderColor = MaterialTheme.colorScheme.secondary
        // A QS package has no chip: the tile's face shows its state. Where its icon has no key
        // either, a line parts the icon that toggles from the labels, as Control centre's.
        val chip =
            when {
                pack == null ->
                    Modifier.clip(iconShape)
                        .drawBehind { drawRect(plainBackground) }
                        .alphaStyleSurface(
                            iconShape,
                            animatedBackgroundColor,
                            colors.icon,
                            active = colors.iconBackground == MaterialTheme.colorScheme.primary,
                        )
                pack.hasIconKey || pack.hasSplitTile -> Modifier.clip(iconShape)
                else -> Modifier.toggleDivider(colors.label.copy(alpha = .2f)).clip(iconShape)
            }
        Box(
            modifier =
                Modifier.size(CommonTileDefaults.ToggleTargetSize).thenIf(isDualTarget) {
                    Modifier.borderOnFocus(color = focusBorderColor, iconShape.topEnd)
                        .then(chip)
                        // apply the squish effect after the bg is drawn
                        .verticalSquish(squishiness)
                        .combinedClickable(
                            onClick = toggleClick!!,
                            onLongClick = onLongClick,
                            onLongClickLabel = longPressLabel,
                            hapticFeedbackEnabled = false, // Haptics handled separately
                        )
                        .thenIf(accessibilityUiState != null) {
                            Modifier.semantics {
                                    accessibilityUiState as AccessibilityUiState
                                    contentDescription = accessibilityUiState.contentDescription
                                    stateDescription = accessibilityUiState.stateDescription
                                    accessibilityUiState.toggleableState?.let {
                                        toggleableState = it
                                    }
                                    role = Role.Switch
                                }
                                .sysuiResTag(TEST_TAG_TOGGLE)
                        }
                }
        ) {
            SmallTileContent(
                iconProvider = iconProvider,
                color = colors.icon,
                size = { CommonTileDefaults.LargeTileIconSize },
                modifier = Modifier.align(Alignment.Center),
                keyLit = colors.key,
            )
        }

        // Labels
        LargeTileLabels(
            label = label,
            secondaryLabel = secondaryLabel,
            colors = colors,
            accessibilityUiState = accessibilityUiState,
            isVisible = isVisible,
            modifier =
                Modifier.weight(1f)
                    .padding(start = CommonTileDefaults.LargeTileLabelPadding)
                    .bounceScale(TransformOrigin(0f, .5f), textScale),
        )

        if (sideDrawable != null) {
            Image(
                painter = rememberDrawablePainter(sideDrawable),
                contentDescription = null,
                modifier = Modifier.width(SideIconWidth).height(SideIconHeight),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LargeTileLabels(
    label: String,
    secondaryLabel: String?,
    colors: TileColors,
    modifier: Modifier = Modifier,
    isVisible: () -> Boolean = { true },
    accessibilityUiState: AccessibilityUiState? = null,
) {
    val animatedLabelColor by animateColorAsState(colors.label, label = "QSTileLabelColor")
    val animatedSecondaryLabelColor by
        animateColorAsState(colors.secondaryLabel, label = "QSTileSecondaryLabelColor")
    Column(verticalArrangement = Arrangement.Center, modifier = modifier.fillMaxHeight()) {
        TileLabel(
            text = label,
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = { animatedLabelColor },
            isVisible = isVisible,
        )
        if (!TextUtils.isEmpty(secondaryLabel)) {
            TileLabel(
                secondaryLabel ?: "",
                color = { animatedSecondaryLabelColor },
                style = MaterialTheme.typography.labelMedium,
                isVisible = isVisible,
                modifier =
                    Modifier.thenIf(
                        accessibilityUiState?.stateDescription?.contains(secondaryLabel ?: "") ==
                            true
                    ) {
                        Modifier.clearAndSetSemantics {}
                    },
            )
        }
    }
}

/**
 * @param keyLit whether the icon sits on a QS package's key, lit or not; null for no key
 * @param tileCorner the corner of the tile the key is on, where the tile's state does not set it
 */
@Composable
fun SmallTileContent(
    iconProvider: Context.() -> Icon,
    color: Color,
    modifier: Modifier = Modifier,
    size: @Composable () -> Dp = { CommonTileDefaults.SmallTileIconSize },
    animateToEnd: Boolean = false,
    keyLit: Boolean? = null,
    tileCorner: Dp = Dp.Unspecified,
) {
    val context = LocalContext.current
    val icon = iconProvider(context)
    val animatedColor by animateColorAsState(color, label = "QSTileIconColor")
    val sizeValue = size()
    val pack = LocalAlphaQsPackage.current
    val iconModifier =
        modifier
            .size({ sizeValue.roundToPx() }, { sizeValue.roundToPx() })
            .then(
                if (keyLit != null && pack?.hasIconKey == true) {
                    Modifier.iconKey(pack, keyLit, sizeValue + IconKeyMargin * 2, tileCorner)
                } else {
                    Modifier
                }
            )
            .sysuiResTag(TEST_TAG_TILE_ICON)

    val loadedDrawable =
        remember(icon, context) {
            when (icon) {
                is Icon.Loaded -> icon.drawable
                is Icon.Resource -> context.getDrawable(icon.resId)
            }
        }

    // Skip initial animation, icons should animate only as the state change
    // and not when first composed
    var shouldSkipInitialAnimation by remember { mutableStateOf(true) }
    if (loadedDrawable is Animatable) {
        LaunchedEffect(Unit) { shouldSkipInitialAnimation = animateToEnd }

        val painter =
            when (icon) {
                is Icon.Resource -> {
                    val image = AnimatedImageVector.animatedVectorResource(id = icon.resId)
                    key(icon) {
                        var atEnd by remember(icon) { mutableStateOf(shouldSkipInitialAnimation) }
                        LaunchedEffect(key1 = icon.resId) { atEnd = true }

                        rememberAnimatedVectorPainter(animatedImageVector = image, atEnd = atEnd)
                    }
                }

                is Icon.Loaded -> {
                    val painter = rememberDrawablePainter(loadedDrawable)

                    // rememberDrawablePainter automatically starts the animation. Using
                    // SideEffect here to immediately stop it if needed
                    DisposableEffect(painter) {
                        if (loadedDrawable is AnimatedVectorDrawable) {
                            loadedDrawable.forceAnimationOnUI()
                        }
                        if (shouldSkipInitialAnimation) {
                            loadedDrawable.stop()
                        }
                        onDispose {}
                    }

                    painter
                }
            }

        NonClippedImage(
            painter = painter,
            contentDescription = icon.contentDescription?.load(),
            colorFilter = ColorFilter.tint(color = animatedColor),
            modifier = iconModifier,
            contentScale = ContentScale.Crop,
        )
    } else {
        Icon(icon = icon, tint = animatedColor, modifier = iconModifier)
    }
}

@Composable
private fun TileLabel(
    text: String,
    color: ColorProducer,
    style: TextStyle,
    modifier: Modifier = Modifier,
    isVisible: () -> Boolean = { true },
) {
    var textSize by remember { mutableIntStateOf(0) }

    val iterations = if (isVisible()) TILE_MARQUEE_ITERATIONS else 0

    BasicText(
        text = text,
        color = color,
        style = style,
        maxLines = 1,
        onTextLayout = { textSize = it.size.width },
        modifier =
            modifier
                .fillMaxWidth()
                .graphicsLayer {
                    if (textSize > size.width) {
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                }
                .drawWithContent {
                    drawContent()
                    if (textSize > size.width) {
                        // Draw a blur over the end of the text
                        val edgeWidthPx = TileLabelBlurWidth.toPx()
                        if (layoutDirection == LayoutDirection.Rtl) {
                            drawFadedEdge(
                                startX = 0f,
                                endX = edgeWidthPx,
                                colors = listOf(Color.Transparent, Color.Black),
                            )
                        } else {
                            drawFadedEdge(
                                startX = size.width - edgeWidthPx,
                                endX = size.width,
                                colors = listOf(Color.Black, Color.Transparent),
                            )
                        }
                    }
                }
                .basicMarquee(
                    iterations = iterations,
                    initialDelayMillis = TILE_INITIAL_DELAY_MILLIS,
                ),
    )
}

internal val IconKeyMargin = 8.dp

/** A QS package's key, [side] wide around the icon and as round as its tile. */
@Composable
private fun Modifier.iconKey(
    pack: AlphaQsPackage,
    lit: Boolean,
    side: Dp,
    tileCorner: Dp,
): Modifier {
    val tile =
        when {
            tileCorner.isSpecified -> tileCorner
            lit -> CommonTileDefaults.ActiveTileCornerRadius
            else -> CommonTileDefaults.InactiveTileCornerRadius
        }
    val corner by
        animateDpAsState(
            CommonTileDefaults.iconCornerRadius(side, tile),
            label = "QSTileIconKeyCornerRadius",
        )
    return drawBehind {
        val px = side.toPx()
        translate((size.width - px) / 2f, (size.height - px) / 2f) {
            pack.draw(this, AlphaQsPart.Key, px, px, corner.toPx(), lit, enabled = true)
        }
    }
}

private fun Modifier.toggleDivider(color: Color): Modifier = drawBehind {
    val x = TileArrangementPadding.toPx() / 2f
    val half = 8.dp.toPx()
    val at = if (layoutDirection == LayoutDirection.Rtl) -x else size.width + x
    drawLine(color, Offset(at, center.y - half), Offset(at, center.y + half), 1.dp.toPx())
}

fun Modifier.tileTestTag(iconOnly: Boolean): Modifier {
    return sysuiResTag(if (iconOnly) TEST_TAG_SMALL else TEST_TAG_LARGE)
}

/**
 * Apply the correct padding for large tiles
 *
 * Large tiles have a different end padding based on the content, such as if it's a dual target tile
 * or if it has a side drawable.
 */
@Composable
fun Modifier.largeTilePadding(isDualTarget: Boolean = false): Modifier {
    return padding(
        start = CommonTileDefaults.LargeTileStartPadding,
        end = if (isDualTarget) CommonTileDefaults.DualTargetEndPadding else TileEndPadding,
    )
}

private fun DrawScope.drawFadedEdge(startX: Float, endX: Float, colors: List<Color>) {
    drawRect(
        topLeft = Offset(startX, 0f),
        size = Size(abs(endX - startX), size.height),
        brush = Brush.horizontalGradient(colors = colors, startX = startX, endX = endX),
        blendMode = BlendMode.DstIn,
    )
}

fun Modifier.bounceScale(
    transformOrigin: TransformOrigin = TransformOrigin.Center,
    scale: () -> Float,
): Modifier {
    return motionTestValues { scale() exportAs TileBounceMotionTestKeys.BounceScale }
        .graphicsLayer {
            scale().let {
                scaleY = it
                scaleX = it
                this.transformOrigin = transformOrigin
            }
        }
}

@VisibleForTesting
object TileBounceMotionTestKeys {
    val BounceScale = MotionTestValueKey<Float>("bounceScale")
}

object CommonTileDefaults {
    val ActiveIconCornerRadius: Dp
        @Composable
        @ReadOnlyComposable
        get() =
            if (booleanResource(InternalR.bool.alpha_shape_native)) {
                dimensionResource(id = R.dimen.common_tile_default_active_icon_corner_radius)
            } else {
                iconCornerRadius(ToggleTargetSize)
            }

    val ActiveTileCornerRadius: Dp
        @Composable
        @ReadOnlyComposable
        get() =
            if (booleanResource(InternalR.bool.alpha_shape_native)) {
                dimensionResource(id = R.dimen.common_tile_default_active_tile_corner_radius)
            } else {
                dimensionResource(InternalR.dimen.alpha_shape_tile)
            }

    val DualTargetEndPadding: Dp
        @Composable
        @ReadOnlyComposable
        get() = dimensionResource(id = R.dimen.common_tile_default_dual_target_end_padding)

    val InactiveIconCornerRadius: Dp
        @Composable
        @ReadOnlyComposable
        get() =
            if (booleanResource(InternalR.bool.alpha_shape_native)) {
                dimensionResource(id = R.dimen.common_tile_default_inactive_icon_corner_radius)
            } else {
                iconCornerRadius(ToggleTargetSize)
            }

    val InactiveTileCornerRadius: Dp
        @Composable
        @ReadOnlyComposable
        get() =
            if (booleanResource(InternalR.bool.alpha_shape_native)) {
                dimensionResource(id = R.dimen.common_tile_default_inactive_tile_corner_radius)
            } else {
                dimensionResource(InternalR.dimen.alpha_shape_tile)
            }

    /**
     * What lies under a tile's icon, [box] wide and centred across the tile, is never squarer than
     * the [tile]'s corner carried in to it, as AOSP's 16dp inside 24dp: a pill holds a circle.
     */
    @Composable
    @ReadOnlyComposable
    internal fun iconCornerRadius(
        box: Dp,
        tile: Dp = dimensionResource(InternalR.dimen.alpha_shape_tile),
    ): Dp {
        val inset = (TileHeight - box) / 2
        return max(
            dimensionResource(InternalR.dimen.alpha_shape_control),
            min(tile, TileHeight / 2) - inset,
        )
    }

    /** Dimensions for focus rings with wide corners */
    val TileDetailsEntryWideCornerRadius: Dp
        @Composable
        @ReadOnlyComposable
        get() = dimensionResource(id = R.dimen.focus_ring_wide_corner_radius)

    /** Dimensions for focus rings with tight corners */
    val TileDetailsEntryTightCornerRadius: Dp
        @Composable
        @ReadOnlyComposable
        get() = dimensionResource(id = R.dimen.focus_ring_tight_corner_radius)

    // The size of the icon in the tile with an icon and a label.
    val LargeTileIconSize: Dp
        @Composable
        @ReadOnlyComposable
        get() =
            if (DesktopSizing.isEnabled) {
                smallIconSize
            } else {
                largeIconSize
            }

    // The size of the icon in the tile with an icon only.
    val SmallTileIconSize: Dp
        @Composable
        @ReadOnlyComposable
        get() =
            if (DesktopSizing.isEnabled) {
                largeIconSize
            } else {
                smallIconSize
            }

    val StartPadding: Dp
        @Composable
        @ReadOnlyComposable
        get() = dimensionResource(id = R.dimen.common_tile_default_start_padding)

    // A split package cuts a large tile in two, 3dp apart: a block that holds the icon, 2dp clear
    // of its toggle target on each side, and one that holds the labels, 10dp past the gap.
    private val SplitIconMargin = 2.dp
    private val SplitLabelInset = 3.dp + 10.dp

    private val isSplit: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalAlphaQsPackage.current?.hasSplitTile == true

    /** Where a large tile's toggle target starts. */
    val LargeTileStartPadding: Dp
        @Composable
        @ReadOnlyComposable
        get() = if (isSplit) SplitIconMargin else StartPadding

    /** Extra start padding before a large tile's labels to clear a split block or icon well. */
    val LargeTileLabelPadding: Dp
        @Composable
        @ReadOnlyComposable
        get() =
            when {
                isSplit -> SplitIconMargin + SplitLabelInset - TileArrangementPadding
                LocalAlphaQsPackage.current?.hasIconKey == true ->
                    dimensionResource(R.dimen.qs_tile_icon_key_label_padding)
                else -> 0.dp
            }

    /** Where a split package cuts a large tile: the end of its icon's block. */
    @Composable
    @ReadOnlyComposable
    fun splitPosition(): DrawScope.() -> Float {
        val block = ToggleTargetSize + SplitIconMargin * 2
        return { block.toPx() }
    }

    val TileHeight: Dp
        @Composable
        @ReadOnlyComposable
        get() = dimensionResource(id = R.dimen.common_tile_default_tile_height)

    val ToggleTargetSize: Dp
        @Composable
        @ReadOnlyComposable
        get() = dimensionResource(id = R.dimen.common_tile_default_toggle_target_size)

    val SideIconWidth = 32.dp
    val SideIconHeight = 20.dp
    val ChevronSize = 14.dp
    val TileEndPadding = 12.dp
    val TileArrangementPadding = 6.dp
    val TileLabelBlurWidth = 32.dp
    const val TILE_MARQUEE_ITERATIONS = 1
    const val TILE_INITIAL_DELAY_MILLIS = 2000

    @Composable
    fun longPressLabelSettings() = stringResource(id = R.string.accessibility_long_click_tile)

    @Composable
    fun longPressLabelMoreDetails() =
        stringResource(id = R.string.accessibility_long_click_tile_details)

    private val largeIconSize: Dp
        @Composable
        @ReadOnlyComposable
        get() = dimensionResource(id = R.dimen.common_tile_default_large_tile_icon_size)

    private val smallIconSize: Dp
        @Composable
        @ReadOnlyComposable
        get() = dimensionResource(id = R.dimen.common_tile_default_icon_size)
}

/** Same as Image, but it doesn't clip its content. */
@Composable
private fun NonClippedImage(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
    contentScale: ContentScale = ContentScale.Fit,
    alpha: Float = DefaultAlpha,
    colorFilter: ColorFilter,
) {
    val semantics =
        if (contentDescription != null) {
            Modifier.semantics {
                this.contentDescription = contentDescription
                this.role = Role.Image
            }
        } else {
            Modifier
        }

    // Explicitly use a simple Layout implementation here as Spacer squashes any non fixed
    // constraint with zero
    Layout(
        modifier
            .then(semantics)
            .paint(
                painter,
                alignment = alignment,
                contentScale = contentScale,
                alpha = alpha,
                colorFilter = colorFilter,
            )
    ) { _, constraints ->
        layout(constraints.minWidth, constraints.minHeight) {}
    }
}
