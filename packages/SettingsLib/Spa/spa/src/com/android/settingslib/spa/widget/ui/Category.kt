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

package com.android.settingslib.spa.widget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.settingslib.spa.framework.compose.thenIf
import com.android.settingslib.spa.framework.theme.AlloyBevel
import com.android.settingslib.spa.framework.theme.LocalSettingsStyle
import com.android.settingslib.spa.framework.theme.SettingsDimension
import com.android.settingslib.spa.framework.theme.drawGradientRim
import com.android.settingslib.spa.framework.theme.groupLedge
import com.android.settingslib.spa.framework.theme.SettingsSpace
import com.android.settingslib.spa.framework.theme.SettingsTheme
import com.android.settingslib.spa.framework.theme.isSpaExpressiveEnabled
import com.android.settingslib.spa.framework.theme.VariationSurface
import com.android.settingslib.spa.framework.theme.hasVariationSurfaces
import com.android.settingslib.spa.framework.theme.variationSurface
import com.android.settingslib.spa.widget.preference.Preference
import com.android.settingslib.spa.widget.preference.PreferenceModel

/** A category title that is placed before a group of similar items. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CategoryTitle(title: String) {
    val style = LocalSettingsStyle.current
    if (style.filament) {
        Row(Modifier.padding(start = SettingsSpace.extraSmall4, end = SettingsSpace.extraSmall4,
                top = SettingsSpace.small3, bottom = SettingsSpace.extraSmall4),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(20.dp, 2.dp).background(style.control))
            Text(title, modifier = Modifier.padding(start = 16.dp), color = style.summary,
                style = MaterialTheme.typography.labelLarge)
        }
        return
    }
    Text(
        text = title,
        modifier =
            Modifier.padding(
                start =
                    if (isSpaExpressiveEnabled) SettingsSpace.extraSmall4
                    else SettingsDimension.itemPaddingStart,
                top = SettingsSpace.small3,
                end =
                    if (isSpaExpressiveEnabled) SettingsSpace.extraSmall4
                    else SettingsDimension.itemPaddingEnd,
                bottom = SettingsSpace.extraSmall4,
            ),
        color = LocalSettingsStyle.current.categoryTitle.takeOrElse {
            MaterialTheme.colorScheme.onSurface
        },
        style =
            if (isSpaExpressiveEnabled) MaterialTheme.typography.labelLargeEmphasized
            else MaterialTheme.typography.labelMedium,
    )
}

/**
 * A container that is used to group similar items. A [Category] displays a [CategoryTitle] and
 * visually separates groups of items.
 *
 * @param content The content of the category.
 */
@Composable
fun Category(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalSettingsStyle.current.channel) {
        ChannelCategory(title, modifier, content)
        return
    }
    var displayTitle by remember { mutableStateOf(false) }
    val style = LocalSettingsStyle.current
    if (isSpaExpressiveEnabled && style.categoryTab != 0 && !title.isNullOrEmpty()) {
        Column(Modifier.padding(horizontal = SettingsSpace.small1,
            vertical = SettingsSpace.extraSmall4)) {
            if (displayTitle) CategoryTab(title)
            CategoryPanel(first = true, last = true, hasTitle = displayTitle) {
                Column(modifier.onGloballyPositioned { displayTitle = it.size.height > 0 },
                    verticalArrangement = Arrangement.spacedBy(style.groupGap)) {
                    CompositionLocalProvider(LocalIsInCategory provides true) { content() }
                }
            }
        }
        return
    }
    val groupShape = RoundedCornerShape(style.groupRadius)
    val groupLine = style.groupLine.takeOrElse { MaterialTheme.colorScheme.outlineVariant }
    // A variation's card replaces the style's tray, border and row faces; glass keeps its own.
    val variation = style.hasVariationSurfaces
    val alloyRows = style.alloy && !variation
    val card = Modifier.variationSurface(VariationSurface.Card)
    Column(
        modifier =
            Modifier.thenIf(isSpaExpressiveEnabled && displayTitle) {
                Modifier.padding(
                    horizontal = SettingsSpace.small1,
                    vertical = SettingsSpace.extraSmall4,
                )
            }
    ) {
        if (title != null && displayTitle) CategoryTitle(title = title)
        Column(
            modifier =
                modifier
                    .onGloballyPositioned { coordinates ->
                        displayTitle = coordinates.size.height > 0
                    }
                    .thenIf(isSpaExpressiveEnabled) {
                        Modifier.fillMaxWidth()
                            .groupLedge(style, style.groupLedge > 0.dp, style.groupRadius)
                            .padding(bottom = style.groupLedge)
                            .clip(groupShape)
                            .thenIf(alloyRows) { Modifier.background(style.alloyTray) }
                            .thenIf(style.groupBorder > 0.dp && !variation) {
                                val edge =
                                    if (style.alloy) style.alloyTrayEdge
                                    else style.groupEdge.takeOrElse { groupLine }
                                if (style.glass && style.groupHighlight.isSpecified) {
                                    Modifier.drawWithContent {
                                        drawContent()
                                        drawGradientRim(
                                            radius = style.groupRadius.toPx(),
                                            edge = edge,
                                            topLight = style.groupHighlight,
                                            width = style.groupBorder.toPx(),
                                        )
                                    }
                                } else {
                                    Modifier.border(style.groupBorder, edge, groupShape)
                                }
                            }.thenIf(style.glass) {
                                Modifier.glassPane(style, cut = true, lit = false,
                                    style.groupRadius, style.groupRadius)
                            }.then(card)
                            .thenIf(alloyRows) {
                                Modifier.padding(AlloyBevel.RowInset)
                            }
                    },
            verticalArrangement =
                if (alloyRows) Arrangement.spacedBy(AlloyBevel.RowInset)
                else if (isSpaExpressiveEnabled) Arrangement.spacedBy(style.groupGap)
                else Arrangement.Top,
            content = { CompositionLocalProvider(LocalIsInCategory provides true) { content() } },
        )
    }
}

/** LocalIsInCategory containing the if the current composable is in a category. */
internal val LocalIsInCategory = staticCompositionLocalOf { false }

@Preview
@Composable
private fun CategoryPreview() {
    SettingsTheme {
        Category(title = "Appearance") {
            Preference(
                object : PreferenceModel {
                    override val title = "Title"
                    override val summary = { "Summary" }
                }
            )
            Preference(
                object : PreferenceModel {
                    override val title = "Title"
                    override val summary = { "Summary" }
                    override val icon =
                        @Composable { SettingsIcon(imageVector = Icons.Outlined.TouchApp) }
                }
            )
        }
    }
}
