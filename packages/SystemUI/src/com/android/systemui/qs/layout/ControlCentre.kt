/* Copyright (C) 2026 The AlphaDroid Project. SPDX-License-Identifier: Apache-2.0 */
package com.android.systemui.qs.layout

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.animation.scene.ContentScope
import com.android.compose.modifiers.padding
import com.android.internal.R as InternalR
import com.android.systemui.common.ui.compose.PagerDots
import com.android.systemui.lifecycle.rememberViewModel
import com.android.systemui.media.remedia.ui.compose.ControlCentreMedia
import com.android.systemui.media.remedia.ui.viewmodel.MediaViewModel
import com.android.systemui.qs.QSHost
import com.android.systemui.qs.composefragment.viewmodel.QSFragmentComposeViewModel
import com.android.systemui.qs.panels.ui.compose.BounceableInfo
import com.android.systemui.qs.panels.ui.compose.TileListener
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults
import com.android.systemui.qs.panels.ui.compose.infinitegrid.Tile
import com.android.systemui.qs.panels.ui.viewmodel.BounceableTileViewModel
import com.android.systemui.qs.panels.ui.viewmodel.TileViewModel
import com.android.systemui.res.R

@Composable
fun ContentScope.ControlCentre(
    viewModel: QSFragmentComposeViewModel,
    qqs: Boolean,
    listening: () -> Boolean,
    availableHeight: Dp = Dp.Infinity,
) {
    if (qqs && viewModel.isInSplitShade) return
    val selection = viewModel.layoutSelection ?: return
    key(selection.userId, selection.mode) {
        ControlCentreContent(viewModel, selection, qqs, listening, availableHeight)
    }
}

@Composable
internal fun ContentScope.ControlCentrePreview(
    viewModel: QSFragmentComposeViewModel,
    qqs: Boolean,
    availableHeight: Dp,
    preview: ControlCentrePreviewState,
) {
    val selection = viewModel.layoutSelection ?: return
    ControlCentreContent(viewModel, selection, qqs, { false }, availableHeight, preview)
}

@Composable
private fun ContentScope.ControlCentreContent(
    viewModel: QSFragmentComposeViewModel,
    selection: QsLayoutSelection,
    qqs: Boolean,
    listening: () -> Boolean,
    availableHeight: Dp = Dp.Infinity,
    preview: ControlCentrePreviewState? = null,
) {
    val controller = viewModel.controlCentre
    val repository = controller.repository
    val tiles = viewModel.containerViewModel.tileGridViewModel.tileViewModels
    val tileUser by controller.tiles.userId.collectAsStateWithLifecycle()
    val inventory by controller.tiles.userAndTiles.collectAsStateWithLifecycle(initialValue = null)
    // The native tile inventory and selected user switch asynchronously.
    if (tileUser != selection.userId || inventory?.userId != selection.userId) return
    val specs = tiles.map { it.spec.spec }
    if (!inventory!!.tiles.map { it.spec }.containsAll(specs)) return
    val context = LocalContext.current
    val defaults = remember(context) { QSHost.getDefaultSpecs(context.resources) }
    val snapshot by
        remember(repository) { repository.presentation(QsLayoutMode.CONTROL_CENTRE) }
            .collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(selection, specs) {
        if (preview == null && specs.isNotEmpty()) repository.initialize(selection, specs, defaults)
    }
    val saved = snapshot?.takeIf { it.userId == selection.userId } ?: return
    val presentation = preview?.presentation ?: repository.resolve(saved, specs, defaults)
    val host =
        when {
            viewModel.isInSplitShade -> QsHost.SPLIT_SHADE
            qqs -> QsHost.QQS
            else -> QsHost.QS
        }
    val controlGrid = QsGridLayout.from(host, QsGridSection.CONTROLS)
    val tileGrid = QsGridLayout.from(host, QsGridSection.TILES)
    val defaultColumns =
        integerResource(
            if (viewModel.isInSplitShade) R.integer.quick_settings_split_shade_num_columns
            else R.integer.quick_settings_infinite_grid_num_columns
        )
    val screenWidth = LocalConfiguration.current.screenWidthDp
    val controlColumns =
        QsLayoutPolicy.columns(presentation, controlGrid, defaultColumns, screenWidth)
    val tileColumns = QsLayoutPolicy.columns(presentation, tileGrid, defaultColumns, screenWidth)
    val controls =
        QsLayoutPolicy.items(
            QsLayoutMode.CONTROL_CENTRE,
            QsGridSection.CONTROLS,
            presentation.grids[controlGrid] ?: QsSavedGrid(),
            specs,
            controlColumns,
        )
    val controlIds = controls.map { it.id }.toSet()
    val tileItems =
        QsLayoutPolicy.items(
                QsLayoutMode.CONTROL_CENTRE,
                QsGridSection.TILES,
                presentation.grids[tileGrid] ?: QsSavedGrid(),
                specs,
                tileColumns,
            )
            .filterNot { it.id in controlIds }
    val mediaViewModel: MediaViewModel? =
        if (preview != null) preview.media
        else if (controls.any { it.id == QsControl.MEDIA.id }) {
            rememberViewModel("ControlCentre.media") {
                viewModel.mediaViewModelFactory.create(
                    context,
                    viewModel.qsMediaUiBehavior.carouselVisibility,
                )
            }
        } else null
    LaunchedEffect(mediaViewModel, listening) {
        if (preview == null) mediaViewModel?.setVisibility(listening)
    }
    var expandedMedia by remember(host) { mutableStateOf(false) }
    BackHandler(enabled = expandedMedia && listening()) { expandedMedia = false }
    LaunchedEffect(listening(), mediaViewModel?.cards?.isEmpty()) {
        if (!listening() || mediaViewModel?.cards?.isEmpty() != false) expandedMedia = false
    }
    val scope = rememberCoroutineScope()
    val tileById = tiles.associateBy { it.spec.spec }
    val spacing = ControlCentreSpacing
    val splitShade = viewModel.isInSplitShade
    // A16 halves the gap above the dots in the split shade.
    val dotsGap = if (splitShade) spacing / 2 else spacing
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val side = maxWidth * QsLayoutPolicy.sideFraction(splitShade)
        val density = LocalDensity.current
        if (preview == null && !qqs && availableHeight != Dp.Infinity) {
            val viewport =
                IntSize(constraints.maxWidth, with(density) { availableHeight.roundToPx() })
            SideEffect { viewModel.controlCentreViewport = viewport }
        }
        val contentWidth =
            with(density) { (constraints.maxWidth - 2 * side.roundToPx()).coerceAtLeast(0).toDp() }
        val tileCell = (contentWidth - spacing * (tileColumns - 1)) / tileColumns
        // One rule for both grids, from the tiles' cell, as A16.
        val squareCells =
            controlColumns >= defaultColumns &&
                (splitShade || tileColumns >= defaultColumns) &&
                tileCell <= MaxSquareCell
        val controlCell = (contentWidth - spacing * (controlColumns - 1)) / controlColumns
        val controlHeight = controlCentreCellHeight(controlCell, squareCells)
        val tileHeight = controlCentreCellHeight(tileCell, squareCells)
        val labels = QsLayoutPolicy.showLabels(presentation, tileGrid)
        val labelHeight = if (labels) with(density) { 24.sp.toDp() } else 0.dp
        val pages =
            qsViewportPages(
                controls = controls,
                controlColumns = controlColumns,
                tiles = tileItems,
                tileColumns = tileColumns,
                maxControlRows = qsControlRows(host, tileItems.isNotEmpty()),
                maxTileRows = QsLayoutPolicy.tileRows(presentation, tileGrid),
                controlRowPx = with(density) { controlHeight.roundToPx() },
                tileRowPx = with(density) { (tileHeight + labelHeight).roundToPx() },
                gapPx = with(density) { spacing.roundToPx() },
                dotsPx = with(density) { 6.dp.roundToPx() },
                availableHeightPx =
                    if (availableHeight == Dp.Infinity) Int.MAX_VALUE
                    else
                        qsViewportHeight(
                            host,
                            with(density) { availableHeight.roundToPx().coerceAtLeast(0) },
                        ),
                sharedRowLimit = if (host == QsHost.QS) null else 6,
            )
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing),
            modifier = Modifier.fillMaxWidth().padding(horizontal = side),
        ) {
            @Composable
            fun ContentScope.LiveItem(item: QsLayoutItem) {
                val tile = tileById[item.id]
                if (tile != null) {
                    val bounce =
                        remember(tile.spec) {
                            BounceableInfo(BounceableTileViewModel(), null, null, false)
                        }
                    BoxWithConstraints(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Tile(
                            tile = tile,
                            iconOnly = item.span.columns == 1,
                            squishiness = { 1f },
                            coroutineScope = scope,
                            bounceableInfo = bounce,
                            tileHapticsViewModelFactory =
                                viewModel.quickQuickSettingsViewModel.tileHapticsViewModelFactory,
                            detailsViewModel = null,
                            isVisible = listening,
                            modifier = Modifier.fillMaxSize(),
                            fillHeight = true,
                            compactIconSize = controlCentreIconSize(minOf(maxWidth, maxHeight)),
                            tileShapeOverride =
                                RoundedCornerShape(CommonTileDefaults.ActiveTileCornerRadius),
                            controlCentre = true,
                        )
                    }
                } else {
                    val control = QsLayoutPolicy.control(item.id) ?: return
                    if (control == QsControl.MEDIA) {
                        ControlCentreMedia(
                            mediaViewModel ?: return,
                            item.span.rows,
                            expanded = false,
                            showTransport = !expandedMedia,
                            modifier = Modifier.fillMaxSize(),
                            onExpand = { expandedMedia = !expandedMedia },
                        )
                    } else {
                        ControlCentreControl(
                            control,
                            viewModel.containerViewModel.brightnessSliderViewModel,
                            viewModel.controlCentreVolume,
                            controller,
                            Modifier.fillMaxSize(),
                            selection.userId,
                        )
                    }
                }
            }
            @Composable
            fun ContentScope.Item(item: QsLayoutItem) {
                if (preview == null) {
                    LiveItem(item)
                } else {
                    val control = QsLayoutPolicy.control(item.id)
                    val label =
                        control?.let { controlCentreControlLabel(it) }
                            ?: tileById[item.id]?.currentState?.label?.toString().orEmpty()
                    ControlCentrePreviewItem(item.id, control, label, preview) { LiveItem(item) }
                }
            }
            if (pages.controls.isNotEmpty()) {
                ControlPages(
                    pages.controls,
                    controlColumns,
                    pages.controlRowLimit,
                    listening,
                    tileById,
                    if (preview == null) viewModel::emitMotionEventForFalsingSwipeNested else ({}),
                    spacing,
                    dotsGap,
                    squareCells,
                    preview = preview != null,
                ) { item ->
                    Item(item)
                }
            }
            if (expandedMedia && mediaViewModel != null) {
                ControlCentreMedia(
                    mediaViewModel,
                    rows = 2,
                    expanded = true,
                    modifier = Modifier.fillMaxWidth(),
                    onExpand = { expandedMedia = false },
                )
            }
            if (pages.tiles.isNotEmpty()) {
                ControlPages(
                    pages.tiles,
                    tileColumns,
                    pages.tileRows,
                    listening,
                    tileById,
                    if (preview == null) viewModel::emitMotionEventForFalsingSwipeNested else ({}),
                    spacing,
                    dotsGap,
                    squareCells,
                    labels = labels,
                    preview = preview != null,
                ) { item ->
                    Item(item)
                }
            }
        }
    }
}

@Composable
private fun ControlPages(
    pages: List<List<QsLayoutItem>>,
    columns: Int,
    maxRows: Int,
    listening: () -> Boolean,
    tiles: Map<String, TileViewModel>,
    onSwipe: () -> Unit,
    spacing: Dp,
    dotsGap: Dp,
    squareCells: Boolean,
    labels: Boolean = false,
    preview: Boolean = false,
    content: @Composable (QsLayoutItem) -> Unit,
) {
    val pager = rememberPagerState { pages.size }
    LaunchedEffect(pages.size) {
        if (pager.currentPage >= pages.size) pager.scrollToPage(pages.lastIndex)
    }
    val currentTiles = pages.getOrNull(pager.currentPage).orEmpty().mapNotNull { tiles[it.id] }
    if (!preview) TileListener(currentTiles, listening)
    val falsing =
        remember(onSwipe) {
            object : NestedScrollConnection {
                override suspend fun onPreFling(available: Velocity): Velocity {
                    onSwipe()
                    return Velocity.Zero
                }
            }
        }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cellWidth = (maxWidth - spacing * (columns - 1)) / columns
        val cellHeight = controlCentreCellHeight(cellWidth, squareCells)
        val labelHeight =
            if (labels) with(androidx.compose.ui.platform.LocalDensity.current) { 24.sp.toDp() }
            else 0.dp
        val rows = pages.maxOf { qsGridRowCount(it, columns, maxRows) }
        // A16's pager reaches one gap past the grid, so a page slides out past its edge.
        val pagerPadding = if (pages.size > 1) spacing else 0.dp
        Column {
            HorizontalPager(
                state = pager,
                modifier =
                    Modifier.fillMaxWidth()
                        .height(
                            with(LocalDensity.current) {
                                qsGridHeight(
                                        rows,
                                        (cellHeight + labelHeight).roundToPx(),
                                        spacing.roundToPx(),
                                    )
                                    .toDp()
                            }
                        )
                        .nestedScroll(falsing)
                        .padding(horizontal = { -pagerPadding.roundToPx() }),
                contentPadding = PaddingValues(horizontal = pagerPadding),
                pageSpacing = pagerPadding,
                verticalAlignment = Alignment.Top,
                overscrollEffect = null,
            ) { page ->
                ControlGrid(pages[page], columns, maxRows, cellHeight + labelHeight, spacing) { item
                    ->
                    Column {
                        Box(Modifier.fillMaxWidth().weight(1f), propagateMinConstraints = true) {
                            content(item)
                        }
                        if (labels) {
                            val tile = tiles[item.id]
                            val state =
                                tile
                                    ?.state
                                    ?.collectAsStateWithLifecycle(initialValue = tile.currentState)
                                    ?.value
                            val label =
                                state?.label?.toString()
                                    ?: when (QsLayoutPolicy.control(item.id)) {
                                        QsControl.AUTO_BRIGHTNESS ->
                                            stringResource(R.string.alpha_qs_auto_brightness)
                                        QsControl.VOLUME_MUTE ->
                                            stringResource(R.string.alpha_qs_volume_mute)
                                        else -> ""
                                    }
                            Box(
                                Modifier.fillMaxWidth().height(labelHeight),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    label,
                                    color = colorResource(InternalR.color.alpha_role_text),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
            }
            if (pages.size > 1) {
                PagerDots(
                    pagerState = pager,
                    activeColor = colorResource(InternalR.color.alpha_role_text),
                    nonActiveColor = colorResource(InternalR.color.alpha_role_sub),
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = dotsGap),
                    clickToCyclePages = true,
                )
            }
        }
    }
}

/**
 * Square cells, so a tile keeps its shape, until they are too wide for a tile to fill. Then A16's
 * 72dp row.
 */
@Composable
@ReadOnlyComposable
internal fun controlCentreCellHeight(
    cellWidth: Dp,
    square: Boolean = cellWidth <= MaxSquareCell,
): Dp = if (square) cellWidth else CommonTileDefaults.TileHeight * controlCentreTileScale()

internal val MaxSquareCell = 96.dp

@Composable
private fun ControlGrid(
    items: List<QsLayoutItem>,
    columns: Int,
    maxRows: Int,
    rowHeight: Dp,
    spacing: Dp,
    content: @Composable (QsLayoutItem) -> Unit,
) {
    val placements = remember(items, columns, maxRows) { packItems(items, columns, maxRows) }
    Layout(
        content = { placements.forEach { item -> key(item.item.id) { content(item.item) } } },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val gap = spacing.roundToPx()
        val available = (constraints.maxWidth - gap * (columns - 1)).coerceAtLeast(0)
        fun x(column: Int) = available * column / columns + gap * column
        val row = rowHeight.roundToPx()
        val children =
            measurables.mapIndexed { index, measurable ->
                val p = placements[index]
                measurable.measure(
                    Constraints.fixed(
                        (x(p.column + p.item.span.columns) - gap - x(p.column)).coerceAtLeast(0),
                        row * p.item.span.rows + gap * (p.item.span.rows - 1),
                    )
                )
            }
        val rows = placements.maxOfOrNull { it.row + it.item.span.rows } ?: 0
        layout(
            constraints.maxWidth,
            constraints.constrainHeight(row * rows + gap * (rows - 1).coerceAtLeast(0)),
        ) {
            children.forEachIndexed { index, child ->
                val p = placements[index]
                child.placeRelative(x(p.column), p.row * (row + gap))
            }
        }
    }
}
