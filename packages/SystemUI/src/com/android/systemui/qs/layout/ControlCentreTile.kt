/* Copyright (C) 2026 The AlphaDroid Project. SPDX-License-Identifier: Apache-2.0 */
package com.android.systemui.qs.layout

import android.content.Context
import android.service.quicksettings.Tile.STATE_ACTIVE
import android.service.quicksettings.Tile.STATE_INACTIVE
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.compose.modifiers.thenIf
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.common.ui.compose.LocalAlphaQsPackage
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults
import com.android.systemui.qs.panels.ui.compose.infinitegrid.IconKeyMargin
import com.android.systemui.qs.panels.ui.compose.infinitegrid.LargeTileLabels
import com.android.systemui.qs.panels.ui.compose.infinitegrid.SmallTileContent
import com.android.systemui.qs.panels.ui.compose.infinitegrid.TileColors
import com.android.systemui.qs.panels.ui.compose.infinitegrid.bounceScale
import com.android.systemui.qs.panels.ui.viewmodel.AccessibilityUiState
import com.android.systemui.qs.ui.compose.borderOnFocus
import com.android.systemui.res.R

/** A16's tile scale: tiles and the gaps between them only shrink, on screens under 411dp. */
@Composable
@ReadOnlyComposable
internal fun controlCentreTileScale(): Float =
    (LocalConfiguration.current.smallestScreenWidthDp / 411f).coerceAtMost(1f)

internal val ControlCentreSpacing: Dp
    @Composable @ReadOnlyComposable get() = 16.dp * controlCentreTileScale()

/** A16's small tile icon: 24dp in a 72dp tile, growing with the tile. */
@Composable
@ReadOnlyComposable
internal fun controlCentreIconSize(tileSize: Dp): Dp =
    24.dp * (tileSize / CommonTileDefaults.TileHeight).coerceAtLeast(1f)

/** A16's spacing around a toggling wide tile's icon and divider: start, icon, divider, end. */
private val WideTileSpacing = 24.dp + 12.dp + 16.dp + 16.dp

/** The room A16's default four columns leave a toggling wide tile's labels on a 411dp screen. */
private val WideTileLabelRoom = 78.dp

/**
 * The share of A16's spacing a wide tile [width] wide keeps. A16 drew it for its default columns;
 * with more, the tile narrows and the spacing gives way, down to half, before the labels do.
 */
internal fun controlCentreWideSpacing(width: Dp, scale: Float): Float {
    val room = width - 24.dp * scale - 1.dp - WideTileLabelRoom
    return (room / (WideTileSpacing * scale)).coerceIn(.5f, 1f)
}

/** Where a wide tile's icon starts: clear of the tile's edge by its key's margin where it has one. */
private fun controlCentreIconStart(spacing: Float, keyed: Boolean): Dp =
    (24.dp * spacing).let { if (keyed) maxOf(it, IconKeyMargin + 8.dp) else it }

/**
 * Where a split package cuts a wide tile: past the icon's key by as much as the key lies in from
 * the start, so it sits centred in its piece.
 */
@Composable
internal fun controlCentreSplitPosition(): DrawScope.() -> Float {
    val scale = controlCentreTileScale()
    return {
        val spacing = scale * controlCentreWideSpacing(size.width.toDp(), scale)
        (controlCentreIconStart(spacing, keyed = true) * 2 + 24.dp * scale).toPx()
    }
}

/**
 * A16's wide tile: the icon, a divider when the icon toggles, then the labels. There is no chip, so
 * the tile's own face shows its state, as a small tile's does. A split package's labels lie in from
 * its cut as far as they end from the tile's end.
 */
@Composable
fun ControlCentreWideTileContent(
    label: String,
    secondaryLabel: String?,
    iconProvider: Context.() -> Icon,
    colors: TileColors,
    state: Int,
    modifier: Modifier = Modifier,
    focusCorner: CornerSize = CornerSize(percent = 50),
    isVisible: () -> Boolean = { true },
    accessibilityUiState: AccessibilityUiState? = null,
    textScale: () -> Float = { 1f },
    toggleClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val scale = controlCentreTileScale()
    val pack = LocalAlphaQsPackage.current
    val hasIconKey = colors.key != null && pack?.hasIconKey == true
    val split = pack?.hasSplitTile == true
    val splitGap = with(LocalDensity.current) { (pack?.splitGap ?: 0f).toDp() }
    val iconKeyLabelGap = dimensionResource(R.dimen.qs_tile_icon_key_label_gap)
    val longPressLabel = CommonTileDefaults.longPressLabelSettings().takeIf { onLongClick != null }
    val focusColor = MaterialTheme.colorScheme.secondary
    BoxWithConstraints(modifier) {
        val spacing = scale * controlCentreWideSpacing(maxWidth, scale)
        val iconStart = controlCentreIconStart(spacing, keyed = hasIconKey || split)
        val iconEnd =
            if (toggleClick != null) 12.dp * spacing else 0.dp
        val endPadding = 16.dp * spacing
        val baseLabelGap = 16.dp * spacing
        val labelGap =
            when {
                // The cut lies as far past the icon as the icon lies in from the start.
                split -> iconStart + splitGap + endPadding - iconEnd
                hasIconKey -> maxOf(baseLabelGap, IconKeyMargin + iconKeyLabelGap - iconEnd)
                else -> baseLabelGap
            }
        Row(
            Modifier.fillMaxSize().padding(end = endPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // A16 only toggles on the icon itself. With the padding inside, the whole start does.
            Box(
                Modifier.fillMaxHeight()
                    .thenIf(toggleClick != null) {
                        Modifier.borderOnFocus(focusColor, focusCorner)
                            .combinedClickable(
                                onClick = toggleClick!!,
                                onLongClick = onLongClick,
                                onLongClickLabel = longPressLabel,
                                hapticFeedbackEnabled = false,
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
                            }
                    }
                    .padding(start = iconStart, end = iconEnd),
                contentAlignment = Alignment.Center,
            ) {
                SmallTileContent(
                    iconProvider = iconProvider,
                    color = colors.icon,
                    size = { 24.dp * scale },
                    keyLit = colors.key,
                    tileCorner = CommonTileDefaults.ActiveTileCornerRadius,
                )
            }
            // A key under the icon parts it from the labels by itself.
            if (toggleClick != null && colors.key == null) {
                Box(
                    Modifier.width(1.dp)
                        .height(16.dp * scale)
                        .background(
                            colors.label.copy(
                                alpha =
                                    when (state) {
                                        STATE_ACTIVE -> .2f
                                        STATE_INACTIVE -> .15f
                                        else -> .1f
                                    }
                            )
                        )
                )
            }
            Spacer(Modifier.width(labelGap))
            LargeTileLabels(
                label = label,
                secondaryLabel = secondaryLabel,
                colors = colors,
                accessibilityUiState = accessibilityUiState,
                isVisible = isVisible,
                modifier = Modifier.weight(1f).bounceScale(TransformOrigin(0f, .5f), textScale),
            )
        }
    }
}
