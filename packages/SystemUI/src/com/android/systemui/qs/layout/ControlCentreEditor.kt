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
import android.service.quicksettings.Tile.STATE_INACTIVE
import androidx.annotation.StringRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.PlatformButton
import com.android.compose.PlatformTextButton
import com.android.compose.animation.scene.ContentScope
import com.android.compose.dialog.AlertDialogContent
import com.android.internal.R as InternalR
import com.android.systemui.common.ui.compose.AlphaQsPart
import com.android.systemui.common.ui.compose.alphaButtonShape
import com.android.systemui.common.ui.compose.alphaQsInk
import com.android.systemui.common.ui.compose.alphaSliderStyle
import com.android.systemui.common.ui.compose.alphaStyleSurface
import com.android.systemui.common.ui.compose.alphaSurfaceColor
import com.android.systemui.lifecycle.rememberViewModel
import com.android.systemui.media.remedia.ui.compose.ControlCentreMedia
import com.android.systemui.media.remedia.ui.compose.alphaMediaShape
import com.android.systemui.qs.QSHost
import com.android.systemui.qs.composefragment.viewmodel.QSFragmentComposeViewModel
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults
import com.android.systemui.qs.panels.ui.compose.infinitegrid.SmallTileContent
import com.android.systemui.qs.panels.ui.compose.infinitegrid.inactiveStaticTileColors
import com.android.systemui.qs.panels.ui.viewmodel.EditModeViewModel
import com.android.systemui.qs.panels.ui.viewmodel.EditTileViewModel
import com.android.systemui.res.R
import com.android.systemui.statusbar.phone.SystemUIDialog
import com.android.systemui.statusbar.phone.create

/** Shared with Current so every layout can be selected without leaving the editor. */
@Composable
fun QsLayoutSelector(viewModel: QSFragmentComposeViewModel, modifier: Modifier = Modifier) {
    val selection = viewModel.layoutSelection ?: return
    var picker by remember { mutableStateOf<SystemUIDialog?>(null) }
    DisposableEffect(selection.userId) { onDispose { picker?.dismiss() } }
    EditorButton(
        stringResource(
            R.string.alpha_qs_layout_choice,
            stringResource(layoutLabel(selection.mode)),
        ),
        false,
        {
            picker?.dismiss()
            val controller = viewModel.controlCentre
            picker =
                controller.dialogs
                    .create(context = controller.dialogContext.context) { dialog ->
                        AlertDialogContent(
                            title = { Text(stringResource(R.string.alpha_qs_layout)) },
                            content = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    QsLayoutMode.entries.forEach { mode ->
                                        EditorButton(
                                            stringResource(layoutLabel(mode)),
                                            selection.mode == mode,
                                            {
                                                controller.repository.select(selection, mode)
                                                dialog.dismiss()
                                            },
                                            Modifier.fillMaxWidth(),
                                            Role.RadioButton,
                                        )
                                    }
                                }
                            },
                            positiveButton = {
                                PlatformTextButton(onClick = { dialog.dismiss() }) {
                                    Text(stringResource(android.R.string.cancel))
                                }
                            },
                        )
                    }
                    .also { it.show() }
        },
        modifier,
    )
}

private fun layoutLabel(mode: QsLayoutMode): Int =
    when (mode) {
        QsLayoutMode.CURRENT -> R.string.alpha_qs_layout_current
        QsLayoutMode.CONTROL_CENTRE -> R.string.alpha_qs_layout_control_centre
        QsLayoutMode.CLASSIC -> R.string.alpha_qs_layout_classic
    }

/** A16's editor, in place of the native one while Control centre or Classic is the layout. */
@Composable
fun ContentScope.ControlCentreEditor(
    viewModel: QSFragmentComposeViewModel,
    animateItemBounds: Boolean,
    modifier: Modifier = Modifier,
) {
    val selection = viewModel.layoutSelection ?: return
    key(selection.userId, selection.mode) {
        EditorContent(viewModel, selection, animateItemBounds, modifier)
    }
}

@Composable
private fun ContentScope.EditorContent(
    viewModel: QSFragmentComposeViewModel,
    selection: QsLayoutSelection,
    animateItemBounds: Boolean,
    modifier: Modifier,
) {
    val container = viewModel.containerViewModel
    val editMode = container.editModeViewModel
    val controller = viewModel.controlCentre
    val repository = controller.repository
    val context = LocalContext.current
    val defaults = remember(context) { QSHost.getDefaultSpecs(context.resources) }
    val specs = container.tileGridViewModel.tileViewModels.map { it.spec.spec }
    val mode = selection.mode
    val snapshot by
        remember(repository, mode) { repository.presentation(mode) }
            .collectAsStateWithLifecycle(initialValue = null)
    val tiles by editMode.tiles.collectAsStateWithLifecycle(initialValue = null)
    val saved = snapshot?.takeIf { it.userId == selection.userId } ?: return
    val allTiles = tiles ?: return
    // Edits land here at once and reach the record behind them, so nothing the record's observer
    // delivers while a burst of them is being written can undo the newer ones on screen.
    var presentation by remember(selection) {
        mutableStateOf(repository.resolve(saved, specs, defaults))
    }
    LaunchedEffect(specs) {
        presentation = repository.resolve(saved.copy(presentation = presentation), specs, defaults)
    }
    val write: (Map<QsGridLayout, QsSavedGrid>) -> Unit = { grids ->
        presentation = presentation.copy(grids = presentation.grids + grids)
        repository.update(selection, grids)
    }
    val writeOptions: (String, QsControlOptions) -> Unit = { id, options ->
        presentation = presentation.copy(options = presentation.options + (id to options))
        repository.update(selection, emptyMap(), mapOf(id to options))
    }

    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val split = viewModel.isInSplitShade
    val showTabs = !landscape && !split
    var showPreview by remember { mutableStateOf(true) }
    var editQqs by remember { mutableStateOf(false) }
    LaunchedEffect(showTabs) { if (!showTabs) editQqs = false }
    // Compact's panels share one list, which its Arrange lays out as its full panel does.
    val host =
        when {
            split -> QsHost.SPLIT_SHADE
            editQqs && (showPreview || mode == QsLayoutMode.CONTROL_CENTRE) -> QsHost.QQS
            else -> QsHost.QS
        }
    val controlGrid = QsGridLayout.from(host, QsGridSection.CONTROLS)
    val tileGrid = QsGridLayout.from(host, QsGridSection.TILES)
    val defaultColumns =
        integerResource(
            if (split) R.integer.quick_settings_split_shade_num_columns
            else R.integer.quick_settings_infinite_grid_num_columns
        )
    val screenWidth = LocalConfiguration.current.screenWidthDp
    val controlColumns =
        QsLayoutPolicy.columns(presentation, controlGrid, defaultColumns, screenWidth, mode)
    val tileColumns =
        QsLayoutPolicy.columns(presentation, tileGrid, defaultColumns, screenWidth, mode)

    var resetDialog by remember { mutableStateOf<SystemUIDialog?>(null) }
    DisposableEffect(Unit) { onDispose { resetDialog?.dismiss() } }

    val media =
        rememberViewModel("ControlCentreEditor.media") {
            viewModel.mediaViewModelFactory.create(
                context,
                viewModel.qsMediaUiBehavior.carouselVisibility,
            )
        }
    val tileById = remember(allTiles) { allTiles.associateBy { it.tileSpec.spec } }
    val preview: @Composable (String, QsSpan) -> Unit = { id, span ->
        val control = QsLayoutPolicy.control(id)
        val options = presentation.options[id] ?: QsControlOptions()
        when {
            control == null -> tileById[id]?.let { EditorTile(it, span, Modifier.fillMaxSize()) }
            // Without its buttons: they are scene elements, and the grid and the picker can both
            // be showing this card.
            control == QsControl.MEDIA ->
                ControlCentreMedia(
                    media,
                    span.rows,
                    expanded = false,
                    showTransport = false,
                    modifier = Modifier.fillMaxSize(),
                    artwork = options.artwork != false,
                    onExpand = {},
                )
            else ->
                CompositionLocalProvider(LocalControlCentrePreview provides true) {
                    ControlCentreControl(
                        control,
                        container.brightnessSliderViewModel,
                        viewModel.controlCentreVolume(options.audioStream),
                        controller,
                        Modifier.fillMaxSize(),
                        selection.userId,
                    )
                }
        }
    }

    // A tile added here takes a moment to reach the tile list, and must not blink out until then.
    var added by remember { mutableStateOf(emptySet<String>()) }
    val scrollState = rememberScrollState()
    var viewportBounds by remember { mutableStateOf(Rect.Zero) }
    val controlLabels = QsControl.entries.associateWith { controlCentreControlLabel(it) }
    val labelOf: (String) -> String = { id ->
        QsLayoutPolicy.control(id)?.let(controlLabels::getValue)
            ?: tileById[id]?.label?.text.orEmpty()
    }
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QsLayoutSelector(viewModel, Modifier.weight(1f))
            EditorButton(
                stringResource(InternalR.string.reset),
                active = false,
                onClick = {
                    resetDialog?.dismiss()
                    resetDialog =
                        controller
                            .resetDialog(
                                if (mode == QsLayoutMode.CLASSIC) {
                                    R.string.alpha_qs_reset_title_compact
                                } else R.string.alpha_qs_reset_title,
                                if (mode == QsLayoutMode.CLASSIC) {
                                    R.string.alpha_qs_reset_message_compact
                                } else R.string.alpha_qs_reset_message,
                            ) {
                                presentation =
                                    repository.resolve(
                                        saved.copy(presentation = QsPresentation()),
                                        specs,
                                        defaults,
                                    )
                                repository.reset(selection, specs, defaults)
                            }
                            .also { it.show() }
                },
            )
            EditorButton(
                stringResource(R.string.quick_settings_done),
                active = true,
                editMode::stopEditing,
            )
        }
        // Dashboard's panels each have their own items, so its panel tabs head both pages.
        // Compact's share one list, so as in Default they only pick what Layout previews and sizes.
        val dashboard = mode == QsLayoutMode.CONTROL_CENTRE
        @Composable
        fun PanelTabs(modifier: Modifier) {
            Row(
                modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EditorButton(
                    stringResource(R.string.alpha_qs_top_quick_settings),
                    active = editQqs,
                    { editQqs = true },
                    Modifier.weight(1f),
                    Role.Tab,
                )
                EditorButton(
                    stringResource(R.string.alpha_qs_full_quick_settings),
                    active = !editQqs,
                    { editQqs = false },
                    Modifier.weight(1f),
                    Role.Tab,
                )
            }
        }
        if (dashboard && showTabs) PanelTabs(Modifier.padding(top = 8.dp))
        Row(
            Modifier.fillMaxWidth()
                .padding(
                    top = 8.dp,
                    bottom = if (!dashboard && showPreview && showTabs) 0.dp else 8.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EditorButton(
                stringResource(R.string.alpha_qs_preview),
                showPreview,
                { showPreview = true },
                Modifier.weight(1f),
                Role.Tab,
            )
            EditorButton(
                stringResource(R.string.alpha_qs_arrange),
                !showPreview,
                { showPreview = false },
                Modifier.weight(1f),
                Role.Tab,
            )
        }
        if (!dashboard && showPreview && showTabs) PanelTabs(Modifier.padding(vertical = 8.dp))
        key(host, controlColumns, tileColumns) {
            val rules = remember { QsEditRules(host, controlColumns, tileColumns, mode) }
            val current = allTiles.filter { it.isCurrent }.map { it.tileSpec.spec }
            val source =
                remember(rules, presentation, current, added) {
                    rules.items(presentation, (current + added).distinct())
                }
            val state = remember { ControlCentreEditState(rules, source) }
            var selectedId by remember { mutableStateOf<String?>(null) }
            val known = remember(allTiles) { allTiles.mapTo(mutableSetOf()) { it.tileSpec.spec } }
            val onSave = { write(rules.grids(presentation, state.items, known)) }
            LaunchedEffect(source, state.draggedId, state.resizeInProgress) {
                if (!state.dragInProgress && !state.resizeInProgress && !state.shows(source)) {
                    state.updateItems(source)
                    selectedId = selectedId?.takeIf { id -> source.any { it.id == id } }
                }
            }
            @Composable
            fun ItemSettings() {
                selectedId?.let(state::item)?.let { item ->
                    ControlCentreItemSheet(
                        item,
                        labelOf(item.id),
                        state,
                        onSave,
                        options = presentation.options[item.id] ?: QsControlOptions(),
                        onOptions = { writeOptions(item.id, it) },
                        onClose = { selectedId = null },
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            if (showPreview) {
                ControlCentrePreviewPage(
                    viewModel,
                    editQqs,
                    ControlCentrePreviewState(presentation, media),
                    Modifier.weight(1f),
                ) {
                    ControlCentreGridSettings(
                        controlGrid.takeIf { mode == QsLayoutMode.CONTROL_CENTRE },
                        tileGrid,
                        presentation,
                        defaultColumns,
                        screenWidth,
                        mode,
                        rules.tileRows(state.items),
                        write,
                    )
                }
            } else {
                Column(
                    Modifier.weight(1f)
                        .fillMaxWidth()
                        .onGloballyPositioned { viewportBounds = it.boundsInRoot() }
                        .verticalScroll(scrollState)
                ) {
                    Text(
                        stringResource(R.string.alpha_qs_reorder_education),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorResource(InternalR.color.alpha_role_sub),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    )
                    EditableGrid(
                        state = state,
                        selectedId = selectedId,
                        onSelected = { selectedId = it },
                        onSave = onSave,
                        labelOf = labelOf,
                        allTiles = allTiles,
                        onAdded = { added = added + it },
                        editMode = editMode,
                        scrollState = scrollState,
                        viewportBounds = viewportBounds,
                        animateItemBounds = animateItemBounds,
                        sideBySide = landscape && !split,
                        preview = preview,
                    )
                    Spacer(Modifier.height(32.dp))
                }
            }
            if (!showPreview) ItemSettings()
        }
        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.systemBars))
    }
}

@Composable
private fun EditableGrid(
    state: ControlCentreEditState,
    selectedId: String?,
    onSelected: (String?) -> Unit,
    onSave: () -> Unit,
    labelOf: (String) -> String,
    allTiles: List<EditTileViewModel>,
    onAdded: (String) -> Unit,
    editMode: EditModeViewModel,
    scrollState: ScrollState,
    viewportBounds: Rect,
    animateItemBounds: Boolean,
    sideBySide: Boolean,
    preview: @Composable (String, QsSpan) -> Unit,
) {
    val rules = state.rules
    val tileById = remember(allTiles) { allTiles.associateBy { it.tileSpec.spec } }

    ControlCentreDragAutoScroll(state, scrollState, viewportBounds)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val section: @Composable (QsGridSection, String) -> Unit = { section, title ->
            EditableSection(
                section,
                title,
                state,
                animateItemBounds,
                selectedId,
                onSelected,
                onSave,
                labelOf,
                preview,
            )
        }
        val controlTitle = stringResource(R.string.alpha_qs_controls)
        val tileTitle = stringResource(R.string.qs_edit_tiles)
        // Classic has no controls area.
        if (rules.mode != QsLayoutMode.CONTROL_CENTRE) {
            section(QsGridSection.TILES, tileTitle)
        } else if (sideBySide) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(Modifier.weight(1f)) { section(QsGridSection.CONTROLS, controlTitle) }
                Box(Modifier.weight(1f)) { section(QsGridSection.TILES, tileTitle) }
            }
        } else {
            section(QsGridSection.CONTROLS, controlTitle)
            section(QsGridSection.TILES, tileTitle)
        }
        ControlCentrePicker(
            allTiles = allTiles,
            rules = rules,
            addedIds = state.items.mapTo(mutableSetOf()) { it.id },
            canAdd = { rules.add(state.items, it) != null },
            onAdd = { id ->
                rules.add(state.items, id)?.let { items ->
                    onSelected(null)
                    val tile = tileById[id]
                    if (tile != null && !tile.isCurrent) {
                        onAdded(id)
                        editMode.addTile(tile.tileSpec)
                    }
                    state.updateItems(items)
                    onSave()
                }
            },
            preview = preview,
        )
    }
}

@Composable
private fun EditableSection(
    section: QsGridSection,
    title: String,
    state: ControlCentreEditState,
    animateItemBounds: Boolean,
    selectedId: String?,
    onSelected: (String?) -> Unit,
    onSave: () -> Unit,
    labelOf: (String) -> String,
    preview: @Composable (String, QsSpan) -> Unit,
) {
    val controls = section == QsGridSection.CONTROLS
    val rules = state.rules
    val columns = rules.columns(section)
    val items = state.items.filter { it.section == section }.map { it.item }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = colorResource(InternalR.color.alpha_role_text),
            modifier = Modifier.fillMaxWidth(),
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val padding = if (controls) EditGridPadding else 0.dp
            val cellWidth =
                ((maxWidth - padding * 2).coerceAtLeast(0.dp) - EditSpacing * (columns - 1)) /
                    columns
            val rowHeight = controlCentreCellHeight(cellWidth)
            val contentRows = qsGridRowCount(items, columns, null)
            // A drag or a resize can go to any cell of the grid, so all of them have to be there.
            // Not before the item is in it, or the tiles below would move out from under a finger
            // that is dragging one of them, which would then be over the controls.
            val dragged = state.draggedId?.let(state::item)
            val minimumRows =
                if (
                    controls &&
                        (state.resizeInProgress || dragged?.section == QsGridSection.CONTROLS)
                ) {
                    rules.controlRows(state.items)
                } else {
                    1
                }
            Column(
                Modifier.fillMaxWidth()
                    .then(
                        if (controls) {
                            Modifier.border(
                                2.dp,
                                colorResource(InternalR.color.alpha_role_control),
                                controlCentrePanelShape(),
                            )
                        } else {
                            Modifier
                        }
                    )
                    .pointerInput(selectedId) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            if (waitForUpOrCancellation() != null) onSelected(null)
                        }
                    }
                    .controlCentreDropTarget(state, section, onSave)
                    .padding(padding)
            ) {
                ControlCentreEditGrid(
                    items = items,
                    columns = columns,
                    rowHeight = rowHeight,
                    spacing = EditSpacing,
                    minimumRows = maxOf(contentRows, minimumRows),
                    animateItemBounds = animateItemBounds,
                    staticItemId = state.draggedId,
                    raisedItemId = selectedId,
                    onItemBounds = { id, bounds -> state.updateItemBounds(id, section, bounds) },
                    onCells = { if (controls) state.updateGridCells(section, it) },
                    modifier =
                        Modifier.fillMaxWidth().onGloballyPositioned {
                            state.updateGridOrigin(section, it.positionInRoot())
                        },
                ) { placed ->
                    EditorItem(
                        placed,
                        section,
                        state,
                        cellWidth,
                        rowHeight,
                        selectedId,
                        onSelected,
                        onSave,
                        labelOf(placed.id),
                        preview,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorItem(
    placed: QsLayoutItem,
    section: QsGridSection,
    state: ControlCentreEditState,
    cellWidth: Dp,
    rowHeight: Dp,
    selectedId: String?,
    onSelected: (String?) -> Unit,
    onSave: () -> Unit,
    label: String,
    preview: @Composable (String, QsSpan) -> Unit,
) {
    val id = placed.id
    val rules = state.rules
    val control = QsLayoutPolicy.control(id)
    val slider = control?.takeIf { it.isSlider }
    val shape = controlCentreEditorShape(control, cellWidth)
    // A slider's fill is the accent, so its outline needs something else to show against it.
    val selectionColor =
        colorResource(
            if (slider != null) InternalR.color.alpha_role_text
            else InternalR.color.alpha_role_control
        )
    val sliderPadding =
        slider?.let {
            val across = if (it.isVerticalSlider) cellWidth else rowHeight
            val track = controlCentreSliderThickness(cellWidth, it.isVerticalSlider)
            ((across - track) / 2 - SliderSelectionGap).coerceAtLeast(0.dp)
        } ?: 0.dp
    val horizontalPadding = if (slider?.isVerticalSlider == true) sliderPadding else 0.dp
    val verticalPadding = if (slider?.isHorizontalSlider == true) sliderPadding else 0.dp
    var itemSize by remember(id) { mutableStateOf(IntSize.Zero) }
    val bringIntoView = remember { BringIntoViewRequester() }
    val isSelected = selectedId == id
    LaunchedEffect(isSelected) {
        // A drag selects the item it starts on, and scrolls for itself.
        if (isSelected && !state.dragInProgress) {
            // Once the item's sheet has taken its space.
            withFrameNanos {}
            bringIntoView.bringIntoView()
        }
    }
    val haptics = LocalHapticFeedback.current
    val moveEarlier = stringResource(R.string.alpha_qs_move_earlier)
    val moveLater = stringResource(R.string.alpha_qs_move_later)
    val moveItem: (Int) -> Boolean = { delta ->
        rules.moveBy(state.items, id, delta)?.let {
            state.updateItems(it)
            onSave()
            true
        } ?: false
    }
    val canResize: (QsSpan) -> Boolean = { rules.resize(state.items, id, it) != null }
    val resizeItem: (QsSpan) -> Unit = { span ->
        rules.resize(state.items, id, span)?.let(state::updateItems)
    }
    val finishResize: (QsSpan) -> Unit = { span ->
        rules.resize(state.items, id, span)?.let {
            state.updateItems(it)
            onSave()
        }
    }
    val resizable = state.item(id)?.let(rules::resizable) == true
    val resizeHandle =
        if (resizable) {
            Modifier.controlCentreResizeHandle(
                id = id,
                span = { state.item(id)?.item?.span ?: placed.span },
                itemSize = { itemSize },
                spacing = EditSpacing,
                resolveSpan = { start, columnDelta, rowDelta ->
                    state.item(id)?.let { rules.draggedSpan(it, start, columnDelta, rowDelta) }
                        ?: start
                },
                canResize = canResize,
                onResizeStarted = state::beginResize,
                onResizeStopped = state::endResize,
                onResize = resizeItem,
                onResizeFinished = finishResize,
            )
        } else {
            Modifier
        }
    Box(
        Modifier.fillMaxSize()
            .bringIntoViewRequester(bringIntoView)
            .pointerInput(selectedId, id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (selectedId != null && selectedId != id) onSelected(null)
                }
            }
            .onSizeChanged { itemSize = it }
    ) {
        if (state.draggedId == id) {
            Box(
                Modifier.fillMaxSize()
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding)
                    .border(3.dp, selectionColor, shape)
            )
        } else {
            ControlCentreEditContainer(
                selected = selectedId == id && resizable,
                selectionColor = selectionColor,
                selectionShape = shape,
                selectionHorizontalPadding = horizontalPadding,
                selectionVerticalPadding = verticalPadding,
                resizeHandleModifier = resizeHandle,
                removeDescription =
                    stringResource(R.string.accessibility_qs_edit_remove_tile_action),
                resizeDescription =
                    stringResource(R.string.accessibility_qs_edit_toggle_tile_size_action),
                onRemoveClick = {
                    state.updateItems(state.items.filterNot { it.id == id })
                    onSave()
                    onSelected(null)
                },
                onResizeClick = { state.item(id)?.let { finishResize(rules.nextSpan(it)) } },
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    Modifier.fillMaxSize()
                        .then(if (slider != null) Modifier else Modifier.clip(shape))
                        .controlCentreDragSource(id, state) {
                            onSelected(id)
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        .clickable { onSelected(id) }
                        .semantics {
                            contentDescription = label
                            customActions =
                                listOf(
                                    CustomAccessibilityAction(moveEarlier) { moveItem(-1) },
                                    CustomAccessibilityAction(moveLater) { moveItem(1) },
                                )
                        }
                ) {
                    Box(Modifier.fillMaxSize().controlCentrePreview()) { preview(id, placed.span) }
                    // Keeps the item's own input out of the touch path. Unlike disabling gestures,
                    // this consumes nothing, which would cancel the long press and the tap above.
                    Spacer(Modifier.matchParentSize().controlCentreInertInput())
                }
            }
        }
    }
}

@Composable
private fun EditorTile(tile: EditTileViewModel, span: QsSpan, modifier: Modifier) {
    val colors = inactiveStaticTileColors()
    val shape = RoundedCornerShape(CommonTileDefaults.ActiveTileCornerRadius)
    BoxWithConstraints(
        modifier
            .clip(shape)
            .background(alphaSurfaceColor(colors.background))
            .alphaStyleSurface(
                shape,
                colors.background,
                colors.label,
                iconTile = span.columns == 1,
                splitAt = controlCentreSplitPosition(),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (span.columns == 1) {
            val iconSize = controlCentreIconSize(minOf(maxWidth, maxHeight))
            SmallTileContent(
                iconProvider = { tile.icon },
                color = colors.icon,
                size = { iconSize },
                keyLit = colors.key,
                tileCorner = CommonTileDefaults.ActiveTileCornerRadius,
            )
        } else {
            ControlCentreWideTileContent(
                label = tile.label.text,
                secondaryLabel = tile.appName?.text,
                iconProvider = { tile.icon },
                colors = colors,
                state = STATE_INACTIVE,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
internal fun EditorButton(
    text: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.Button,
) {
    val shape = alphaButtonShape(RoundedCornerShape(28.dp))
    val face =
        colorResource(
            if (active) InternalR.color.alpha_role_control else InternalR.color.alpha_role_panel
        )
    val ink =
        alphaQsInk(
            colorResource(
                if (active) InternalR.color.alpha_role_on_control
                else InternalR.color.alpha_role_text
            ),
            active,
        )
    Box(
        modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(alphaSurfaceColor(face))
            .alphaStyleSurface(shape, face, ink, active, part = AlphaQsPart.Button)
            .semantics { if (role == Role.Tab || role == Role.RadioButton) selected = active }
            .clickable(role = role, onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = ink,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The shape an item has in the panel, for what is drawn around it here. */
@Composable
internal fun controlCentreEditorShape(control: QsControl?, cellWidth: Dp): Shape =
    when {
        control == QsControl.MEDIA -> alphaMediaShape(RoundedCornerShape(32.dp))
        control?.isSlider == true ->
            RoundedCornerShape(
                alphaSliderStyle()
                    .trackCorner(controlCentreSliderThickness(cellWidth, control.isVerticalSlider))
            )
        else -> controlCentreCellShape()
    }

/** Each layout's Reset asks first, in its own words. */
internal fun ControlCentreController.resetDialog(
    @StringRes title: Int,
    @StringRes message: Int,
    onReset: () -> Unit,
): SystemUIDialog =
    dialogs.create(context = dialogContext.context) { dialog ->
        AlertDialogContent(
            title = { Text(stringResource(title)) },
            content = { Text(stringResource(message)) },
            positiveButton = {
                PlatformButton(
                    onClick = {
                        dialog.dismiss()
                        onReset()
                    }
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            negativeButton = {
                PlatformTextButton(onClick = { dialog.dismiss() }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

private val EditGridPadding = 10.dp
private val SliderSelectionGap = 4.dp
internal val EditSpacing: Dp
    @Composable @ReadOnlyComposable get() = ControlCentreSpacing
