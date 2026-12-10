/*
 * Copyright 2025-2026 AxionOS
 * Copyright (C) 2026 The AlphaDroid Project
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

package com.android.systemui.qs.layout

import android.content.res.Configuration
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.CompoundButton
import androidx.annotation.PluralsRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.android.internal.R as InternalR
import com.android.settingslib.widget.theme.R as SettingsR
import com.android.systemui.common.ui.compose.alphaSystemSlider
import com.android.systemui.common.ui.compose.load
import com.android.systemui.qs.panels.ui.viewmodel.EditTileViewModel
import com.android.systemui.qs.shared.model.TileCategory
import com.android.systemui.qs.shared.model.groupAndSort
import com.android.systemui.res.R
import com.android.systemui.volume.ui.compose.slider.AccessibilityParams
import com.android.systemui.volume.ui.compose.slider.Slider
import kotlin.math.roundToInt

/** Takes pointer input away from what is beneath, without consuming it from what holds it. */
internal fun Modifier.controlCentreInertInput(): Modifier =
    pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }

/** The editor owns input; rendered controls supply only their current appearance. */
internal fun Modifier.controlCentrePreview(): Modifier =
    clearAndSetSemantics {}
        // canFocus reaches only the first focus target below, and a tile or slider has more.
        // Refusing entry turns every one of them down, so the focus search moves on to the next
        // item instead of stopping inside, where this swallows every key.
        .focusProperties {
            canFocus = false
            onEnter = { cancelFocusChange() }
        }
        .focusGroup()
        .onPreviewKeyEvent { true }

@Composable
internal fun controlCentreControlLabel(control: QsControl): String =
    stringResource(
        when (control) {
            QsControl.BRIGHTNESS -> R.string.alpha_qs_brightness_vertical
            QsControl.BRIGHTNESS_HORIZONTAL -> R.string.alpha_qs_brightness_horizontal
            QsControl.VOLUME -> R.string.alpha_qs_volume_vertical
            QsControl.VOLUME_HORIZONTAL -> R.string.alpha_qs_volume_horizontal
            QsControl.AUTO_BRIGHTNESS -> R.string.alpha_qs_auto_brightness
            QsControl.VOLUME_MUTE -> R.string.alpha_qs_volume_mute
            QsControl.RINGER -> R.string.alpha_qs_ringer
            QsControl.MEDIA -> R.string.alpha_qs_media
        }
    )

/** The corner of the editor's larger panels, from the shape layer. */
@Composable
internal fun controlCentrePanelShape(): RoundedCornerShape =
    RoundedCornerShape(controlCentrePanelCorner())

@Composable
@ReadOnlyComposable
internal fun controlCentrePanelCorner(): Dp =
    if (booleanResource(InternalR.bool.alpha_shape_native)) 28.dp
    else dimensionResource(InternalR.dimen.alpha_shape_group)

@Composable
internal fun ControlCentrePicker(
    allTiles: List<EditTileViewModel>,
    rules: QsEditRules,
    addedIds: Set<String>,
    canAdd: (String) -> Boolean,
    onAdd: (String) -> Unit,
    preview: @Composable (String, QsSpan) -> Unit,
) {
    val tileGroups = remember(allTiles) { groupAndSort(allTiles).entries.toList() }
    val last = tileGroups.size - 1 + if (rules.mode == QsLayoutMode.CONTROL_CENTRE) 1 else 0
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val controls = rules.mode == QsLayoutMode.CONTROL_CENTRE
        if (controls) {
            PickerCard(cardShape(0, last), Modifier.padding(16.dp)) {
                PickerHeader(
                    stringResource(R.string.alpha_qs_controls),
                    TileCategory.UTILITIES.iconId,
                )
                PickerGrid(
                    PickerControls.map { it.id },
                    rules.controlColumns,
                    centerRows = true,
                    labelOf = { id -> controlCentreControlLabel(QsLayoutPolicy.control(id)!!) },
                    rules,
                    addedIds,
                    canAdd,
                    onAdd,
                    preview,
                )
            }
        }
        tileGroups.forEachIndexed { index, (category, tiles) ->
            PickerCard(cardShape(index + if (controls) 1 else 0, last), Modifier.padding(16.dp)) {
                PickerHeader(category.label.load().orEmpty(), category.iconId)
                val labels =
                    remember(tiles) { tiles.associate { it.tileSpec.spec to it.label.text } }
                PickerGrid(
                    tiles.map { it.tileSpec.spec },
                    rules.tileColumns,
                    centerRows = false,
                    labelOf = { labels[it].orEmpty() },
                    rules,
                    addedIds,
                    canAdd,
                    onAdd,
                    preview,
                )
            }
        }
    }
}

@Composable
private fun cardShape(index: Int, last: Int): Shape {
    val corner = controlCentrePanelCorner()
    val top = if (index == 0) corner else 0.dp
    val bottom = if (index == last) corner else 0.dp
    return RoundedCornerShape(top, top, bottom, bottom)
}

@Composable
private fun PickerCard(
    shape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    // A wash of the ink, which keeps its contrast with the tiles on any style's shade.
    Column(
        Modifier.fillMaxWidth()
            .background(colorResource(InternalR.color.alpha_role_text).copy(alpha = .08f), shape)
            .then(modifier),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

@Composable
private fun PickerHeader(title: String, iconId: Int) {
    val ink = colorResource(InternalR.color.alpha_role_text)
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(iconId), contentDescription = null, tint = ink)
        Text(title, style = MaterialTheme.typography.titleMedium, color = ink)
    }
}

@Composable
private fun PickerGrid(
    ids: List<String>,
    columns: Int,
    centerRows: Boolean,
    labelOf: @Composable (String) -> String,
    rules: QsEditRules,
    addedIds: Set<String>,
    canAdd: (String) -> Boolean,
    onAdd: (String) -> Unit,
    preview: @Composable (String, QsSpan) -> Unit,
) {
    val rows = remember(ids, columns, rules) { qsPickerRows(ids, columns, rules::pickerSpan) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cellWidth = (maxWidth - EditSpacing * (columns - 1)) / columns
        val rowHeight = controlCentreCellHeight(cellWidth)
        Column(verticalArrangement = Arrangement.spacedBy(EditSpacing)) {
            rows.forEach { row ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement =
                        Arrangement.spacedBy(
                            EditSpacing,
                            if (centerRows) Alignment.CenterHorizontally else Alignment.Start,
                        ),
                ) {
                    row.forEach { id ->
                        val span = rules.pickerSpan(id)
                        PickerCell(
                            id,
                            labelOf(id),
                            span,
                            cellWidth,
                            rowHeight,
                            id in addedIds,
                            canAdd(id),
                            onAdd,
                            preview,
                            Modifier.width(
                                cellWidth * span.columns + EditSpacing * (span.columns - 1)
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerCell(
    id: String,
    label: String,
    span: QsSpan,
    cellWidth: Dp,
    rowHeight: Dp,
    added: Boolean,
    canAdd: Boolean,
    onAdd: (String) -> Unit,
    preview: @Composable (String, QsSpan) -> Unit,
    modifier: Modifier,
) {
    val addedDescription = stringResource(R.string.accessibility_qs_edit_tile_already_added)
    val fullDescription =
        stringResource(
            if (QsLayoutPolicy.control(id) != null) R.string.alpha_qs_control_grid_full
            else R.string.alpha_qs_tile_grid_full
        )
    val clickLabel = stringResource(R.string.accessibility_qs_edit_named_tile_add_action, label)
    Column(
        modifier
            .graphicsLayer { alpha = if (added || !canAdd) .38f else 1f }
            .semantics(mergeDescendants = true) {
                if (added) stateDescription = addedDescription
                else if (!canAdd) stateDescription = fullDescription
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Top),
    ) {
        Box(Modifier.fillMaxWidth().height(rowHeight * span.rows + EditSpacing * (span.rows - 1))) {
            Box(Modifier.fillMaxSize().controlCentrePreview()) { preview(id, span) }
            // A disabled add must not leave the slider beneath it live.
            Spacer(Modifier.matchParentSize().controlCentreInertInput())
            Box(
                Modifier.fillMaxSize()
                    .clip(controlCentreEditorShape(QsLayoutPolicy.control(id), cellWidth))
                    .clickable(
                        enabled = !added && canAdd,
                        onClickLabel = clickLabel,
                        role = Role.Button,
                    ) {
                        onAdd(id)
                    }
            )
            AddBadge()
        }
        Text(
            label,
            color = colorResource(InternalR.color.alpha_role_text),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun BoxScope.AddBadge() {
    Box(
        Modifier.align(Alignment.TopEnd)
            .size(BadgeSize)
            .background(colorResource(InternalR.color.alpha_role_control), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Default.Add,
            contentDescription = null,
            tint = colorResource(InternalR.color.alpha_role_on_control),
            modifier = Modifier.size(BadgeIconSize),
        )
    }
}

/**
 * A16's settings card: how many columns each grid has, and the tiles' rows and labels. Without a
 * [controlGrid], the tiles' alone. The rows offered are those [tileRowLimit] leaves beside the
 * controls.
 */
@Composable
internal fun ControlCentreGridSettings(
    controlGrid: QsGridLayout?,
    tileGrid: QsGridLayout,
    presentation: QsPresentation,
    defaultColumns: Int,
    screenWidthDp: Int,
    mode: QsLayoutMode,
    tileRowLimit: Int,
    onWrite: (Map<QsGridLayout, QsSavedGrid>) -> Unit,
) {
    fun write(grid: QsGridLayout, change: QsSavedGrid.() -> QsSavedGrid) {
        onWrite(mapOf(grid to (presentation.grids[grid] ?: QsSavedGrid()).change()))
    }
    val ink = colorResource(InternalR.color.alpha_role_text)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (tileGrid.supportsTileLabels) {
            val labels = QsLayoutPolicy.showLabels(presentation, tileGrid)
            val onChange: (Boolean) -> Unit = { write(tileGrid) { copy(showLabels = it) } }
            Row(
                Modifier.fillMaxWidth()
                    .toggleable(value = labels, role = Role.Switch, onValueChange = onChange),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.alpha_qs_show_tile_labels),
                    color = ink,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                key(LocalConfiguration.current) {
                    AndroidView(
                        factory = { context ->
                            val themed =
                                ContextThemeWrapper(
                                    context,
                                    SettingsR.style.Theme_SettingsBase_Expressive,
                                )
                            (LayoutInflater.from(themed)
                                    .inflate(
                                        SettingsR.layout.settingslib_expressive_preference_switch,
                                        null,
                                    ) as CompoundButton)
                                .apply {
                                    // The containing row owns the one switch action and focus
                                    // target.
                                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                                    isFocusable = false
                                    isClickable = false
                                }
                        },
                        update = { it.isChecked = labels },
                        modifier = Modifier.height(48.dp),
                    )
                }
            }
        }
        listOfNotNull(
                controlGrid?.let { it to R.string.alpha_qs_control_grid_columns },
                tileGrid to R.string.alpha_qs_tile_grid_columns,
            )
            .forEach { (grid, title) ->
                SizeSetting(
                    stringResource(title),
                    QsLayoutPolicy.columns(presentation, grid, defaultColumns, screenWidthDp, mode),
                    QsLayoutPolicy.columnRange(grid, defaultColumns, screenWidthDp),
                    R.plurals.alpha_qs_column_count,
                ) {
                    write(grid) { copy(columns = it) }
                }
            }
        if (tileRowLimit > 1) {
            SizeSetting(
                stringResource(R.string.alpha_qs_tile_grid_rows),
                QsLayoutPolicy.tileRows(presentation, tileGrid, mode).coerceAtMost(tileRowLimit),
                1..tileRowLimit,
                R.plurals.alpha_qs_row_count,
            ) {
                write(tileGrid) { copy(rows = it) }
            }
        }
    }
}

/**
 * Default's settings card on its Layout tab: the shared columns slider and the active panel's rows
 * slider. Only in portrait outside split shade, where the saved size applies.
 */
@Composable
internal fun DefaultGridSettings(
    presentation: QsPresentation,
    editQqs: Boolean,
    split: Boolean,
    onWrite: (Map<QsGridLayout, QsSavedGrid>) -> Unit,
) {
    val configuration = LocalConfiguration.current
    val portrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    if (split || !portrait) return
    fun write(grid: QsGridLayout, change: QsSavedGrid.() -> QsSavedGrid) {
        onWrite(mapOf(grid to (presentation.grids[grid] ?: QsSavedGrid()).change()))
    }
    val defaultColumns = integerResource(R.integer.quick_settings_infinite_grid_num_columns)
    val rowGrid = if (editQqs) QsDefaultGrid.QUICK else QsDefaultGrid.PAGE
    val defaultRows =
        integerResource(
            if (editQqs) R.integer.quick_qs_paginated_grid_num_rows
            else R.integer.quick_settings_paginated_grid_num_rows
        )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SizeSetting(
            stringResource(R.string.alpha_qs_tile_grid_columns),
            QsDefaultGrid.columns(
                presentation,
                defaultColumns,
                portrait = true,
                configuration.screenWidthDp,
            ),
            QsLayoutPolicy.columnRange(
                QsDefaultGrid.COLUMNS,
                defaultColumns,
                configuration.screenWidthDp,
            ),
            R.plurals.alpha_qs_column_count,
        ) {
            write(QsDefaultGrid.COLUMNS) { copy(columns = it) }
        }
        SizeSetting(
            stringResource(R.string.alpha_qs_tile_grid_rows),
            QsDefaultGrid.rows(presentation, rowGrid, defaultRows, portrait = true),
            QsDefaultGrid.rowRange(rowGrid),
            R.plurals.alpha_qs_row_count,
        ) {
            write(rowGrid) { copy(rows = it) }
        }
    }
}

/** Reset's part in Default: AOSP's grid size back. */
internal fun resetDefaultGrid(selection: QsLayoutSelection, repository: QsLayoutRepository) {
    if (selection.mode != QsLayoutMode.CURRENT) return
    repository.update(
        selection,
        mapOf(QsDefaultGrid.COLUMNS to QsSavedGrid(), QsDefaultGrid.QUICK to QsSavedGrid()),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SizeSetting(
    title: String,
    saved: Int,
    range: IntRange,
    @PluralsRes valueLabel: Int,
    onChange: (Int) -> Unit,
) {
    var value by remember(saved, range) { mutableFloatStateOf(saved.toFloat()) }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                color = colorResource(InternalR.color.alpha_role_text),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Text(
                value.roundToInt().coerceIn(range).let { pluralStringResource(valueLabel, it, it) },
                color = colorResource(InternalR.color.alpha_role_text),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (range.last <= range.first) return@Column
        // A settings slider: the system slider, as the volume sheet's; Material's under Stock.
        val system = alphaSystemSlider()
        val colors = system?.colors ?: SliderDefaults.colors()
        val interactionSource = remember { MutableInteractionSource() }
        // Material's slider state keeps the range it was first composed with; the rows range
        // changes with the tab and the control rows.
        key(range) {
            Slider(
                value = value,
                valueRange = range.first.toFloat()..range.last.toFloat(),
                onValueChanged = { value = it },
                onValueChangeFinished = {
                    val size = it.roundToInt().coerceIn(range)
                    value = size.toFloat()
                    onChange(size)
                },
                isEnabled = true,
                accessibilityParams =
                    AccessibilityParams(
                        contentDescription = title,
                        stateDescription =
                            value.roundToInt().coerceIn(range).let {
                                pluralStringResource(valueLabel, it, it)
                            },
                    ),
                modifier = Modifier.fillMaxWidth().height(52.dp),
                stepDistance = 1f,
                colors = colors,
                interactionSource = interactionSource,
                track = { state ->
                    if (system != null) system.Track(state, true)
                    else SliderDefaults.Track(state, colors = colors)
                },
                thumb = { state, interactions ->
                    if (system != null) system.Thumb(state, interactions, true)
                    else SliderDefaults.Thumb(interactionSource = interactions, colors = colors)
                },
            )
        }
    }
}

// A16's order: the small ones first, then the tall ones that need a row of their own.
private val PickerControls =
    listOf(
        QsControl.BRIGHTNESS_HORIZONTAL,
        QsControl.VOLUME_HORIZONTAL,
        QsControl.AUTO_BRIGHTNESS,
        QsControl.VOLUME_MUTE,
        QsControl.RINGER,
        QsControl.BRIGHTNESS,
        QsControl.VOLUME,
        QsControl.MEDIA,
    )
