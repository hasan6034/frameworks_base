/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.settingslib.spa.widget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.unit.dp
import com.android.settingslib.spa.framework.compose.thenIf
import com.android.settingslib.spa.framework.theme.AlloyBevel
import com.android.settingslib.spa.framework.theme.LocalSettingsStyle
import com.android.settingslib.spa.framework.theme.alloyRow
import com.android.settingslib.spa.framework.theme.groupLedge
import com.android.settingslib.spa.framework.theme.VariationSurface
import com.android.settingslib.spa.framework.theme.hasVariationSurfaces
import com.android.settingslib.spa.framework.theme.variationOverOwnBody
import com.android.settingslib.spa.framework.theme.variationSurface

/**
 * A group's face around free content: what [Category] draws for a group of one row, for apps
 * that lay out their own cards. Channel's band and Filament's line take the content's start.
 */
@Composable
fun SettingsGroupPanel(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val style = LocalSettingsStyle.current
    val shape = RoundedCornerShape(style.groupRadius)
    // A variation's card replaces the style's tray, border, lane and row faces; glass keeps its
    // own under the card's marks.
    val variation = style.hasVariationSurfaces
    val card = Modifier.variationSurface(VariationSurface.Card)
    if (style.channel) {
        Column(
            modifier
                .fillMaxWidth()
                .thenIf(!style.filament) { Modifier.clip(shape) }
                .thenIf(!variation) {
                    Modifier.background(style.groupFill).drawBehind {
                        if (style.filament) drawFilament(style, icons = false, 0f, size.height)
                        else drawLane(style, icons = false)
                    }
                }
                .then(card)
                .padding(start = style.channelBandWidth),
            content = content,
        )
        return
    }
    val line = style.groupLine.takeOrElse { MaterialTheme.colorScheme.outlineVariant }
    Column(
        modifier
            .fillMaxWidth()
            .groupLedge(style, style.groupLedge > 0.dp, style.groupRadius)
            .padding(bottom = style.groupLedge)
            .clip(shape)
            .thenIf(style.alloy && !variation) { Modifier.background(style.alloyTray) }
            .thenIf(style.groupBorder > 0.dp && !variation) {
                Modifier.border(
                    style.groupBorder,
                    if (style.alloy) style.alloyTrayEdge else style.groupEdge.takeOrElse { line },
                    shape,
                )
            }
            .thenIf(style.glass) {
                Modifier.glassPane(style, cut = false, lit = true, style.groupRadius,
                    style.groupRadius)
            }
            .then(card)
            .thenIf(style.alloy && !variation) { Modifier.padding(AlloyBevel.RowInset) }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(
                    if (variation && !style.variationOverOwnBody) Modifier
                    else if (style.alloy) Modifier.alloyRow(style, enabled)
                    else Modifier.background(
                        style.groupFill.takeOrElse { MaterialTheme.colorScheme.surfaceBright },
                        RoundedCornerShape(style.groupJointRadius),
                    )
                ),
            content = content,
        )
    }
}
