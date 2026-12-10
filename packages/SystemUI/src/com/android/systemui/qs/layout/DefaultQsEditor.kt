/*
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastMap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.animation.scene.ContentScope
import com.android.compose.modifiers.padding
import com.android.internal.R as InternalR
import com.android.systemui.Flags.notificationShadeBlur
import com.android.systemui.brightness.ui.compose.BrightnessSliderContainer
import com.android.systemui.brightness.ui.compose.ContainerColors
import com.android.systemui.brightness.ui.viewmodel.BrightnessSliderViewModel
import com.android.systemui.common.ui.compose.PagerDots
import com.android.systemui.grid.ui.compose.VerticalSpannedGrid
import com.android.systemui.lifecycle.rememberViewModel
import com.android.systemui.media.remedia.ui.compose.ControlCentreMedia
import com.android.systemui.media.remedia.ui.compose.Media
import com.android.systemui.media.remedia.ui.viewmodel.MediaViewModel
import com.android.systemui.qs.composefragment.QuickQuickSettingsLayout
import com.android.systemui.qs.composefragment.QuickSettingsLayout
import com.android.systemui.qs.composefragment.viewmodel.QSFragmentComposeViewModel
import com.android.systemui.qs.panels.shared.model.SizedTile
import com.android.systemui.qs.panels.shared.model.SizedTileImpl
import com.android.systemui.qs.panels.shared.model.splitInRowsSequence
import com.android.systemui.qs.panels.ui.compose.EditMode
import com.android.systemui.qs.panels.ui.compose.TileListener
import com.android.systemui.qs.panels.ui.compose.bounceableInfo
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults
import com.android.systemui.qs.panels.ui.compose.infinitegrid.LocalEditModeEmbedded
import com.android.systemui.qs.panels.ui.compose.infinitegrid.Tile
import com.android.systemui.qs.panels.ui.viewmodel.BounceableTileViewModel
import com.android.systemui.qs.panels.ui.viewmodel.PaginatableViewModel.Companion.splitInRows
import com.android.systemui.qs.panels.ui.viewmodel.TileViewModel
import com.android.systemui.qs.ui.composable.QuickSettingsShade
import com.android.systemui.res.R
import com.android.systemui.statusbar.phone.SystemUIDialog

/**
 * Default's editor, laid out as Dashboard's and Compact's: Layout previews the panel and sizes its
 * grid; Arrange is AOSP's own tile editor, under this editor's top row.
 */
@Composable
fun ContentScope.DefaultQsEditor(
    viewModel: QSFragmentComposeViewModel,
    modifier: Modifier = Modifier,
) {
    val selection = viewModel.layoutSelection ?: return
    key(selection.userId) { DefaultQsEditorContent(viewModel, selection, modifier) }
}

@Composable
private fun ContentScope.DefaultQsEditorContent(
    viewModel: QSFragmentComposeViewModel,
    selection: QsLayoutSelection,
    modifier: Modifier,
) {
    val editMode = viewModel.containerViewModel.editModeViewModel
    val controller = viewModel.controlCentre
    val repository = controller.repository
    val context = LocalContext.current
    val snapshot by
        remember(repository) { repository.presentation(QsLayoutMode.CURRENT) }
            .collectAsStateWithLifecycle(initialValue = null)
    val saved = snapshot?.takeIf { it.userId == selection.userId } ?: return
    // Edits apply here immediately so the preview updates without waiting on Settings.Secure.
    var presentation by remember(selection) { mutableStateOf(saved.presentation) }
    val write: (Map<QsGridLayout, QsSavedGrid>) -> Unit = { grids ->
        presentation = presentation.copy(grids = presentation.grids + grids)
        repository.update(selection, grids)
    }

    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val split = viewModel.isInSplitShade
    val showTabs = !landscape && !split
    var showPreview by remember { mutableStateOf(true) }
    var editQqs by remember { mutableStateOf(false) }
    LaunchedEffect(showTabs) { if (!showTabs) editQqs = false }

    var resetCount by remember { mutableIntStateOf(0) }
    var resetDialog by remember { mutableStateOf<SystemUIDialog?>(null) }
    DisposableEffect(Unit) { onDispose { resetDialog?.dismiss() } }

    val media =
        rememberViewModel("DefaultQsEditor.media") {
            viewModel.mediaViewModelFactory.create(
                context,
                viewModel.qsMediaUiBehavior.carouselVisibility,
            )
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
                                R.string.qs_edit_mode_reset_dialog_title,
                                R.string.qs_edit_mode_reset_dialog_content,
                            ) {
                                presentation = QsPresentation()
                                resetDefaultGrid(selection, repository)
                                controller.defaultReset.reset()
                                resetCount++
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
        Row(
            Modifier.fillMaxWidth()
                .padding(top = 8.dp, bottom = if (showPreview && showTabs) 0.dp else 8.dp),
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
        if (showPreview) {
            if (showTabs) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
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
            QsPreviewPage(
                viewport = viewModel.controlCentreViewport,
                modifier = Modifier.weight(1f),
                panel = {
                    CompositionLocalProvider(LocalControlCentrePreview provides true) {
                        Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                            DefaultQsPreview(viewModel, editQqs, presentation, media)
                        }
                    }
                },
            ) {
                DefaultGridSettings(presentation, editQqs, split, write)
            }
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.systemBars))
        } else {
            key(resetCount) {
                CompositionLocalProvider(LocalEditModeEmbedded provides true) {
                    EditMode(
                        viewModel = editMode,
                        modifier = Modifier.weight(1f),
                        stopOnDispose = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun ContentScope.DefaultQsPreview(
    viewModel: QSFragmentComposeViewModel,
    qqs: Boolean,
    presentation: QsPresentation,
    media: MediaViewModel,
) {
    LaunchedEffect(media) { media.setVisibility { true } }
    val controller = viewModel.controlCentre
    val configuration = LocalConfiguration.current
    val portrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val baseColumns =
        if (viewModel.isInSplitShade) {
            integerResource(R.integer.quick_settings_split_shade_num_columns)
        } else {
            QsDefaultGrid.columns(
                presentation,
                integerResource(R.integer.quick_settings_infinite_grid_num_columns),
                portrait,
                configuration.screenWidthDp,
            )
        }
    val mediaInRow = if (qqs) viewModel.qqsMediaInRow else viewModel.qsMediaInRow
    val columns = (if (mediaInRow) baseColumns / 2 else baseColumns).coerceAtLeast(1)
    val maxSpan by
        controller.largeTileSpan.tileMaxWidth.collectAsStateWithLifecycle(
            initialValue = controller.largeTileSpan.defaultTileMaxWidth
        )
    val useExtraLargeTiles by
        controller.largeTileSpan.useExtraLargeTiles.collectAsStateWithLifecycle(
            initialValue = false
        )
    val largeSpan =
        (if (useExtraLargeTiles) {
                if (columns > maxSpan) columns / 2 else columns
            } else {
                controller.largeTileSpan.defaultTileMaxWidth
            })
            .coerceIn(1, columns)

    val tiles = viewModel.containerViewModel.tileGridViewModel.tileViewModels
    val largeTiles by controller.iconTiles.largeTiles.collectAsStateWithLifecycle()
    val sizedTiles =
        remember(tiles, largeTiles, largeSpan) {
            tiles.map { SizedTileImpl(it, if (it.spec in largeTiles) largeSpan else 1) }
        }

    val brightness: @Composable () -> Unit = {
        ControlCentrePreviewItem(
            stringResource(R.string.accessibility_brightness),
            modifier = Modifier.fillMaxWidth(),
        ) {
            DefaultPreviewBrightness(viewModel.containerViewModel.brightnessSliderViewModel)
        }
    }
    val mediaVisible = (if (qqs) viewModel.qqsMediaVisible else viewModel.qsMediaVisible) &&
        media.cards.isNotEmpty()
    val previewMedia: @Composable () -> Unit = {
        if (mediaVisible) {
            val mediaHeight =
                if (qqs && viewModel.qqsMediaInRow) Media.COMPRESSED_HEIGHT
                else Media.DEFAULT_HEIGHT
            ControlCentrePreviewItem(
                stringResource(R.string.alpha_qs_media),
                modifier = Modifier.fillMaxWidth().height(mediaHeight),
            ) {
                ControlCentreMedia(
                    media,
                    rows = 2,
                    expanded = false,
                    showTransport = false,
                    modifier = Modifier.fillMaxSize(),
                    onExpand = {},
                )
            }
        }
    }

    val horizontalMargin = dimensionResource(R.dimen.qs_horizontal_margin)
    if (qqs) {
        val defaultRows = integerResource(R.integer.quick_qs_paginated_grid_num_rows)
        val rows = QsDefaultGrid.rows(presentation, QsDefaultGrid.QUICK, defaultRows, portrait)
        val effectiveRows = if (viewModel.qqsMediaInRow) rows * 2 else rows
        val qqsTiles =
            remember(sizedTiles, columns, effectiveRows) {
                splitInRowsSequence(sizedTiles, columns).take(effectiveRows).toList().flatten()
            }
        TileListener(qqsTiles.map { it.tile }, { true })
        Box(Modifier.fillMaxWidth().padding(horizontal = horizontalMargin)) {
            QuickQuickSettingsLayout(
                brightness = brightness,
                tiles = { DefaultPreviewTileGrid(qqsTiles, columns, viewModel) },
                media = previewMedia,
                mediaInRow = viewModel.qqsMediaInRow,
            )
        }
    } else {
        val defaultRows = integerResource(R.integer.quick_settings_paginated_grid_num_rows)
        val rows = QsDefaultGrid.rows(presentation, QsDefaultGrid.PAGE, defaultRows, portrait)
        val pages =
            remember(sizedTiles, columns, rows) { splitInRows(sizedTiles, columns).chunked(rows) }
        val pageCount = pages.size.coerceAtLeast(1)
        val pagerState = rememberPagerState(0) { pageCount }
        LaunchedEffect(pageCount) {
            if (pagerState.currentPage >= pageCount) pagerState.scrollToPage(pageCount - 1)
        }
        val currentTiles =
            pages.getOrNull(pagerState.currentPage).orEmpty().flatten().map { it.tile }
        TileListener(currentTiles, { true })
        val maxRows = pages.maxOfOrNull { it.size } ?: 0
        val rowSpacing = dimensionResource(R.dimen.qs_tile_margin_vertical)
        val minPagerHeight =
            CommonTileDefaults.TileHeight * maxRows +
                rowSpacing * (maxRows - 1).coerceAtLeast(0)
        val interPageSpacing = 16.dp
        val contentPaddingValue = if (pages.size > 1) interPageSpacing else 0.dp
        val dotsGap =
            dimensionResource(R.dimen.qs_pager_dots_margin_top).let {
                if (viewModel.isInSplitShade) it / 2 else it
            }
        Box(
            Modifier.fillMaxWidth()
                .padding(
                    top = QuickSettingsShade.Dimensions.VerticalPadding,
                    start = horizontalMargin,
                    end = horizontalMargin,
                )
        ) {
            QuickSettingsLayout(
                brightness = { if (viewModel.isBrightnessSliderVisible) brightness() },
                tiles = {
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            modifier =
                                Modifier.fillMaxWidth()
                                    .heightIn(min = minPagerHeight)
                                    .padding(horizontal = { -contentPaddingValue.roundToPx() }),
                            contentPadding = PaddingValues(horizontal = contentPaddingValue),
                            pageSpacing = if (pages.size > 1) interPageSpacing else 0.dp,
                            beyondViewportPageCount = 1,
                            verticalAlignment = Alignment.Top,
                            overscrollEffect = null,
                        ) { page ->
                            val pageTiles = pages.getOrNull(page).orEmpty().flatten()
                            DefaultPreviewTileGrid(pageTiles, columns, viewModel)
                        }
                        if (pages.size > 1) {
                            PagerDots(
                                pagerState = pagerState,
                                activeColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                nonActiveColor =
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .5f),
                                modifier = Modifier.padding(top = dotsGap).wrapContentWidth(),
                                clickToCyclePages = true,
                            )
                        }
                    }
                },
                media = previewMedia,
                mediaInRow = viewModel.qsMediaInRow,
            )
        }
    }
}

@Composable
private fun ContentScope.DefaultPreviewTileGrid(
    sizedTiles: List<SizedTile<TileViewModel>>,
    columns: Int,
    viewModel: QSFragmentComposeViewModel,
) {
    val scope = rememberCoroutineScope()
    val bounceables = remember(sizedTiles) { List(sizedTiles.size) { BounceableTileViewModel() } }
    val spans by remember(sizedTiles) { derivedStateOf { sizedTiles.fastMap { it.width } } }
    VerticalSpannedGrid(
        columns = columns,
        columnSpacing = dimensionResource(R.dimen.qs_tile_margin_horizontal),
        rowSpacing = dimensionResource(R.dimen.qs_tile_margin_vertical),
        spans = spans,
        keys = { sizedTiles[it].tile.spec },
        modifier = Modifier.fillMaxWidth(),
    ) { spanIndex, column, isFirstInColumn, isLastInColumn ->
        val item = sizedTiles[spanIndex]
        ControlCentrePreviewItem(
            item.tile.currentState.label?.toString().orEmpty(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Tile(
                tile = item.tile,
                iconOnly = item.isIcon,
                squishiness = { 1f },
                coroutineScope = scope,
                bounceableInfo =
                    bounceables.bounceableInfo(
                        item,
                        index = spanIndex,
                        column = column,
                        columns = columns,
                        isFirstInRow = isFirstInColumn,
                        isLastInRow = isLastInColumn,
                    ),
                tileHapticsViewModelFactory =
                    viewModel.quickQuickSettingsViewModel.tileHapticsViewModelFactory,
                detailsViewModel = null,
                isVisible = { true },
            )
        }
    }
}

@Composable
private fun DefaultPreviewBrightness(viewModel: BrightnessSliderViewModel) {
    val content: @Composable () -> Unit = {
        BrightnessSliderContainer(
            viewModel = viewModel,
            containerColors =
                ContainerColors(Color.Transparent, ContainerColors.defaultContainerColor),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (notificationShadeBlur()) {
        content()
    } else {
        val currentConfig = LocalConfiguration.current
        val darkConfig =
            Configuration(currentConfig).apply {
                uiMode =
                    (uiMode and (Configuration.UI_MODE_NIGHT_MASK.inv())) or
                        Configuration.UI_MODE_NIGHT_YES
            }
        val newContext = LocalContext.current.createConfigurationContext(darkConfig)
        CompositionLocalProvider(
            LocalConfiguration provides darkConfig,
            LocalContext provides newContext,
            content = content,
        )
    }
}
