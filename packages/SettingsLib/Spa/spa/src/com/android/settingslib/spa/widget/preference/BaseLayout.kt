/*
 * Copyright (C) 2022 The Android Open Source Project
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

package com.android.settingslib.spa.widget.preference

import androidx.compose.foundation.background

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import com.android.settingslib.spa.widget.ui.LocalChannelGroup
import com.android.settingslib.spa.widget.ui.LocalChannelLane
import com.android.settingslib.spa.widget.ui.channelRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.roundToInt
import com.android.settingslib.spa.framework.compose.highlightBackground
import com.android.settingslib.spa.framework.compose.thenIf
import com.android.settingslib.spa.framework.theme.LocalSettingsStyle
import com.android.settingslib.spa.framework.theme.alloyRow
import com.android.settingslib.spa.framework.theme.SettingsDimension
import com.android.settingslib.spa.framework.theme.SettingsOpacity.alphaForEnabled
import com.android.settingslib.spa.framework.theme.SettingsSize
import com.android.settingslib.spa.framework.theme.SettingsSpace
import com.android.settingslib.spa.framework.theme.SettingsTheme
import com.android.settingslib.spa.framework.theme.isSpaExpressiveEnabled
import com.android.settingslib.spa.framework.theme.VariationSurface
import com.android.settingslib.spa.framework.theme.hasVariationSurfaces
import com.android.settingslib.spa.framework.theme.rememberSurfaceDrawable
import com.android.settingslib.spa.framework.theme.variationDividerFullWidth
import com.android.settingslib.spa.framework.theme.variationDraws
import com.android.settingslib.spa.framework.theme.variationOverOwnBody
import com.android.settingslib.spa.widget.ui.LocalIsInCategory
import com.android.settingslib.spa.widget.ui.SettingsTitle

@Composable
internal fun BaseLayout(
    title: String,
    subTitle: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    titleContentDescription: String? = null,
    icon: @Composable (() -> Unit)? = null,
    enabled: () -> Boolean = { true },
    paddingStart: Dp = SettingsDimension.itemPaddingStart,
    paddingEnd: Dp = SettingsDimension.itemPaddingEnd,
    paddingVertical: Dp = SettingsDimension.itemPaddingVertical,
    titleEnd: (@Composable () -> Unit)? = null,
    widget: @Composable () -> Unit = {},
) {
    val style = LocalSettingsStyle.current
    val channel = style.channel && LocalIsInCategory.current
    val channelGroup = LocalChannelGroup.current
    val channelLane = LocalChannelLane.current ?: (channelGroup?.hasIcons == true || icon != null)
    val registration = if (channel) channelRow(icon != null) else Modifier
    val fill = style.groupFill.takeOrElse { MaterialTheme.colorScheme.surfaceBright }
    val line = style.groupDividerLine.takeOrElse {
        style.groupLine.takeOrElse { MaterialTheme.colorScheme.outlineVariant }
    }
    val dividerStart = if (icon != null) style.groupDividerInsetIcon else style.groupDividerInset
    // Under a variation the group's card lies under its rows, and the variation may draw the
    // divider; glass keeps its own row faces under the card's marks.
    val clearRows = style.hasVariationSurfaces && !style.variationOverOwnBody
    val divider =
        if (style.variationDraws(VariationSurface.Divider)) {
            rememberSurfaceDrawable(VariationSurface.Divider, style.variation)
        } else null
    Row(
        modifier =
            modifier
                .then(registration)
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {}
                .thenIf(isSpaExpressiveEnabled) {
                    Modifier.heightIn(min = SettingsDimension.preferenceMinHeight)
                }
                .thenIf(isSpaExpressiveEnabled && LocalIsInCategory.current) {
                    if (channel) {
                        // The category owns the opaque face and the filament; keep ripple/search.
                        Modifier.highlightBackground()
                    } else if (style.alloy && !clearRows) {
                        Modifier.alloyRow(style, enabled())
                    } else Modifier.highlightBackground(
                        originalColor = if (clearRows) Color.Transparent else fill,
                        shape = RoundedCornerShape(style.groupJointRadius),
                    ).thenIf(divider != null) {
                        // The variation's divider, just above each row: the group's clip hides
                        // the first one's.
                        Modifier.drawBehind {
                            val d = divider ?: return@drawBehind
                            val full = style.variationDividerFullWidth
                            val start = if (full) 0f else dividerStart.toPx()
                            val end = if (full) 0f else style.groupDividerInset.toPx()
                            val rtl = layoutDirection == LayoutDirection.Rtl
                            val height = 1.dp.toPx().roundToInt().coerceAtLeast(1)
                            translate(left = if (rtl) end else start, top = -height.toFloat()) {
                                d.setBounds(0, 0, (size.width - start - end).roundToInt(), height)
                                d.setState(intArrayOf(android.R.attr.state_enabled))
                                d.draw(drawContext.canvas.nativeCanvas)
                            }
                        }
                    }.thenIf(divider == null && style.groupDivider > 0.dp) {
                        // Each row draws the divider above it; the first one's lies under the
                        // group's border.
                        Modifier.drawBehind {
                            val start = dividerStart.toPx()
                            val end = size.width - style.groupDividerInset.toPx()
                            val rtl = layoutDirection == LayoutDirection.Rtl
                            val y = style.groupDivider.toPx() / 2
                            drawLine(
                                color = line,
                                start = Offset(if (rtl) size.width - start else start, y),
                                end = Offset(if (rtl) size.width - end else end, y),
                                strokeWidth = style.groupDivider.toPx(),
                            )
                        }
                    }
                }
                .padding(end = paddingEnd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val alphaModifier = Modifier.alphaForEnabled(enabled())
        if (channel) {
            if (channelLane) {
                Box(Modifier.width(style.channelLaneWidth), contentAlignment = Alignment.Center) {
                    // The page behind the glyph interrupts the group's filament.
                    if (icon != null) Box(Modifier
                        .background(style.page)
                        .padding(4.dp)
                        .size(style.channelGlyphSize)) {
                        CompositionLocalProvider(LocalContentColor provides style.text) {
                            Box(alphaModifier) { icon() }
                        }
                    }
                }
                Spacer(Modifier.width(style.channelContentGap))
            } else Spacer(Modifier.width(style.channelBandWidth + style.channelContentGap))
        } else BaseIcon(icon, alphaModifier, paddingStart)
        Titles(
            title = title,
            titleContentDescription = titleContentDescription,
            subTitle = subTitle,
            modifier = alphaModifier.weight(1f).padding(vertical = paddingVertical),
            titleEnd = titleEnd,
        )
        widget()
    }
}

@Composable
internal fun BaseIcon(icon: @Composable (() -> Unit)?, modifier: Modifier, paddingStart: Dp) {
    if (isSpaExpressiveEnabled) {
        Spacer(modifier = Modifier.width(width = paddingStart))
        if (icon != null) {
            Box(
                modifier = modifier.size(SettingsSize.medium3),
                contentAlignment = Alignment.Center,
            ) {
                icon()
            }
            Spacer(modifier = Modifier.width(width = SettingsSpace.extraSmall6))
        }
    } else {
        if (icon != null) {
            Box(
                modifier = modifier.size(SettingsDimension.itemIconContainerSize),
                contentAlignment = Alignment.Center,
            ) {
                icon()
            }
        } else {
            Spacer(modifier = Modifier.width(width = paddingStart))
        }
    }
}

// Extracts a scope to avoid frequent recompose outside scope.
@Composable
private fun Titles(
    title: String,
    titleContentDescription: String?,
    subTitle: @Composable () -> Unit,
    modifier: Modifier,
    titleEnd: (@Composable () -> Unit)? = null,
) {
    Column(modifier) {
        if (titleEnd == null) {
            SettingsTitle(title, titleContentDescription)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SettingsTitle(title, titleContentDescription) }
                titleEnd()
            }
        }
        subTitle()
    }
}

@Preview
@Composable
private fun BaseLayoutPreview() {
    SettingsTheme {
        BaseLayout(title = "Title", subTitle = { HorizontalDivider(thickness = 10.dp) })
    }
}
