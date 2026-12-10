/* Copyright (C) 2026 The AlphaDroid Project. SPDX-License-Identifier: Apache-2.0 */
package com.android.systemui.qs.layout

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.animation.scene.ContentScope
import com.android.compose.modifiers.padding
import com.android.internal.R as InternalR
import com.android.systemui.common.ui.compose.PagerDots
import com.android.systemui.lifecycle.rememberViewModel
import com.android.systemui.media.remedia.ui.compose.ControlCentreMedia
import com.android.systemui.media.remedia.ui.compose.Media
import com.android.systemui.media.remedia.ui.viewmodel.MediaViewModel
import com.android.systemui.qs.QSHost
import com.android.systemui.qs.composefragment.rememberQsBrightnessSettings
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
    preview: ControlCentrePreviewState? = null,
) {
    if (qqs && viewModel.isInSplitShade) return
    val selection = viewModel.layoutSelection ?: return
    key(selection.userId, selection.mode) {
        ControlCentreContent(viewModel, selection, qqs, listening, availableHeight, preview)
    }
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
    val lastMediaApp by controller.mediaHistory.lastPackage.collectAsStateWithLifecycle()
    // The native tile inventory and selected user switch asynchronously.
    if (tileUser != selection.userId || inventory?.userId != selection.userId) return
    val validSpecs = remember(inventory) { inventory!!.tiles.map { it.spec }.toSet() }
    val rawSpecs = remember(tiles) { tiles.map { it.spec.spec } }
    val specs = remember(rawSpecs, validSpecs) { rawSpecs.filter(validSpecs::contains) }
    if (rawSpecs.isNotEmpty() && specs.isEmpty()) return
    val context = LocalContext.current
    val defaults = remember(context) { QSHost.getDefaultSpecs(context.resources) }
    val mode = selection.mode
    val classic = mode == QsLayoutMode.CLASSIC
    val snapshot by
        remember(repository, mode) { repository.presentation(mode) }
            .collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(selection, rawSpecs, validSpecs) {
        if (preview == null && specs.isNotEmpty() && specs.size == rawSpecs.size) {
            repository.initialize(selection, specs, defaults)
        }
    }
    val saved = snapshot?.takeIf { it.userId == selection.userId } ?: return
    val presentation =
        preview?.presentation
            ?: remember(repository, saved, specs, defaults) {
                repository.resolve(saved, specs, defaults)
            }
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
        QsLayoutPolicy.columns(presentation, controlGrid, defaultColumns, screenWidth, mode)
    val tileColumns =
        QsLayoutPolicy.columns(presentation, tileGrid, defaultColumns, screenWidth, mode)
    val controlsGrid = presentation.grids[controlGrid] ?: QsSavedGrid()
    val controls =
        remember(mode, controlsGrid, specs, controlColumns) {
            QsLayoutPolicy.items(
                mode,
                QsGridSection.CONTROLS,
                controlsGrid,
                specs,
                controlColumns,
            )
        }
    val tileOrderGrid = presentation.grids[QsLayoutPolicy.tileOrder(mode, tileGrid)] ?: QsSavedGrid()
    val tileItems =
        remember(mode, tileOrderGrid, specs, tileColumns, controls) {
            val controlIds = controls.mapTo(HashSet(controls.size)) { it.id }
            QsLayoutPolicy.items(
                    mode,
                    QsGridSection.TILES,
                    tileOrderGrid,
                    specs,
                    tileColumns,
                )
                .filterNot { it.id in controlIds }
        }
    val mediaViewModel: MediaViewModel? =
        if (preview != null) preview.media
        else if (classic || controls.any { it.id == QsControl.MEDIA.id }) {
            rememberViewModel("ControlCentre.media") {
                viewModel.mediaViewModelFactory.create(
                    context,
                    viewModel.qsMediaUiBehavior.carouselVisibility,
                )
            }
        } else null
    LaunchedEffect(mediaViewModel, listening) { mediaViewModel?.setVisibility(listening) }
    var expandedMedia by remember(host) { mutableStateOf(false) }
    var expandedMediaPx by remember(host) { mutableStateOf(0) }
    // Keep listening() out of ControlCentreContent's composition scope when media isn't expanded
    // so shade open/close and QQS<->QS transitions don't recompose the entire control centre.
    if (expandedMedia) {
        BackHandler(enabled = listening()) { expandedMedia = false }
        LaunchedEffect(mediaViewModel, listening) {
            snapshotFlow { !listening() || mediaViewModel?.cards?.isEmpty() != false }
                .collect { shouldCollapse -> if (shouldCollapse) expandedMedia = false }
        }
    }
    // Classic has no controls area: brightness where Current's settings put it, and the player as
    // a strip below the tiles while there is media.
    val brightness = rememberQsBrightnessSettings(selection.userId)
    val brightnessShown =
        classic &&
            if (host == QsHost.QQS) brightness.showSlider == 2 else brightness.showSlider != 0
    val mediaShown = classic && mediaViewModel?.cards?.isNotEmpty() == true
    val scope = rememberCoroutineScope()
    val tileById = remember(tiles) { tiles.associateBy { it.spec.spec } }
    val activeTileCorner = CommonTileDefaults.ActiveTileCornerRadius
    val activeTileShape = remember(activeTileCorner) { RoundedCornerShape(activeTileCorner) }
    val spacing = ControlCentreSpacing
    val splitShade = viewModel.isInSplitShade
    // Dedicated gap above the page dots, halved in the split shade.
    val dotsGap =
        dimensionResource(R.dimen.qs_pager_dots_margin_top).let { if (splitShade) it / 2 else it }
    // The shade's Control Deck cradles them; AOSP's panel and split shade have no deck.
    val deckDots = !splitShade && !booleanResource(InternalR.bool.alpha_theme_aosp)
    val deckDotsHeight = dimensionResource(R.dimen.alpha_qs_deck_dots_height)
    // In the compact shade the deck ends the panel's bottom padding below the last pager, and
    // that pager's cradle sits across the edge.
    val deckEdgePx = if (qqs && preview == null && deckDots) viewModel.qqsBottomPadding else null
    val labelTopGap = dimensionResource(R.dimen.qs_tile_label_margin_top)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (preview == null && !qqs && availableHeight != Dp.Infinity) {
            val height = with(LocalDensity.current) { availableHeight.roundToPx() }
            SideEffect {
                viewModel.controlCentreViewport =
                    androidx.compose.ui.unit.IntSize(constraints.maxWidth, height)
            }
        }
        val side = maxWidth * QsLayoutPolicy.sideFraction(splitShade)
        val density = LocalDensity.current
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
        val labelHeight = if (labels) labelTopGap + with(density) { 24.sp.toDp() } else 0.dp
        val expandedPlayerPx =
            with(density) {
                val playerHeight =
                    if (expandedMediaPx > 0) expandedMediaPx
                    else (48.dp + Media.DEFAULT_HEIGHT).roundToPx()
                playerHeight + spacing.roundToPx()
            }
        val extraPx =
            with(density) {
                (if (brightnessShown) (ClassicBrightnessHeight + spacing).roundToPx() else 0) +
                    when {
                        expandedMedia -> expandedPlayerPx
                        mediaShown -> (tileHeight + spacing).roundToPx()
                        else -> 0
                    }
            }
        val maxControlRows = qsControlRows(host, tileItems.isNotEmpty())
        val maxTileRows = QsLayoutPolicy.tileRows(presentation, tileGrid, mode)
        val controlRowPx = with(density) { controlHeight.roundToPx() }
        val tileRowPx = with(density) { (tileHeight + labelHeight).roundToPx() }
        val gapPx = with(density) { spacing.roundToPx() }
        val dotsPx = with(density) { (if (deckDots) deckDotsHeight else 6.dp).roundToPx() }
        val availableHeightPx =
            if (availableHeight == Dp.Infinity) Int.MAX_VALUE
            else
                qsViewportHeight(
                    host,
                    with(density) { (availableHeight.roundToPx() - extraPx).coerceAtLeast(0) },
                )
        val sharedRowLimit =
            when {
                host == QsHost.QS -> null
                expandedMedia -> 3
                else -> QS_SHARED_MAX_ROWS
            }
        val dotsGapPx = with(density) { dotsGap.roundToPx() }
        val pages =
            remember(
                controls,
                controlColumns,
                tileItems,
                tileColumns,
                maxControlRows,
                maxTileRows,
                controlRowPx,
                tileRowPx,
                gapPx,
                dotsPx,
                availableHeightPx,
                sharedRowLimit,
                dotsGapPx,
            ) {
                qsViewportPages(
                    controls = controls,
                    controlColumns = controlColumns,
                    tiles = tileItems,
                    tileColumns = tileColumns,
                    maxControlRows = maxControlRows,
                    maxTileRows = maxTileRows,
                    controlRowPx = controlRowPx,
                    tileRowPx = tileRowPx,
                    gapPx = gapPx,
                    dotsPx = dotsPx,
                    availableHeightPx = availableHeightPx,
                    sharedRowLimit = sharedRowLimit,
                    dotsGapPx = dotsGapPx,
                )
            }
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing),
            modifier = Modifier.fillMaxWidth().padding(horizontal = side),
        ) {
            @Composable
            fun ContentScope.LiveItem(item: QsLayoutItem, cellWidth: Dp, cellHeight: Dp) {
                val tile = tileById[item.id]
                if (tile != null) {
                    val bounce =
                        remember(tile.spec) {
                            BounceableInfo(BounceableTileViewModel(), null, null, false)
                        }
                    val itemWidth =
                        cellWidth * item.span.columns + spacing * (item.span.columns - 1)
                    val itemHeight =
                        cellHeight * item.span.rows + spacing * (item.span.rows - 1)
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
                        compactIconSize = controlCentreIconSize(minOf(itemWidth, itemHeight)),
                        tileShapeOverride = activeTileShape,
                        controlCentre = true,
                    )
                } else {
                    val control = QsLayoutPolicy.control(item.id) ?: return
                    val options = presentation.options[item.id] ?: QsControlOptions()
                    if (control == QsControl.MEDIA) {
                        ControlCentreMedia(
                            mediaViewModel ?: return,
                            item.span.rows,
                            expanded = false,
                            showTransport = !expandedMedia,
                            modifier = Modifier.fillMaxSize(),
                            artwork = options.artwork != false,
                            navigation = options.navigation != false,
                            onOpenApp = lastMediaApp?.let { controller.mediaHistory::open },
                            onExpand = { expandedMedia = !expandedMedia },
                        )
                    } else {
                        ControlCentreControl(
                            control,
                            viewModel.containerViewModel.brightnessSliderViewModel,
                            viewModel.controlCentreVolume(options.audioStream),
                            controller,
                            Modifier.fillMaxSize(),
                            selection.userId,
                        )
                    }
                }
            }
            @Composable
            fun ContentScope.Item(item: QsLayoutItem, cellWidth: Dp, cellHeight: Dp) {
                if (preview == null) LiveItem(item, cellWidth, cellHeight)
                else {
                    val control = QsLayoutPolicy.control(item.id)
                    val label =
                        control?.let { controlCentreControlLabel(it) }
                            ?: tileById[item.id]?.currentState?.label?.toString().orEmpty()
                    ControlCentrePreviewItem(label) { LiveItem(item, cellWidth, cellHeight) }
                }
            }
            @Composable
            fun Brightness() {
                Row(
                    Modifier.fillMaxWidth().height(ClassicBrightnessHeight),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOfNotNull(
                            QsControl.BRIGHTNESS_HORIZONTAL,
                            QsControl.AUTO_BRIGHTNESS.takeIf { brightness.showAutoBrightness },
                        )
                        .forEach { control ->
                            ControlCentreControl(
                                control,
                                viewModel.containerViewModel.brightnessSliderViewModel,
                                viewModel.controlCentreVolume(),
                                controller,
                                if (control.isSlider) Modifier.weight(1f).fillMaxHeight()
                                else Modifier.size(ClassicAutoBrightnessSize),
                                selection.userId,
                            )
                        }
                }
            }
            @Composable
            fun ExpandedMedia() {
                ControlCentreMedia(
                    mediaViewModel ?: return,
                    rows = 2,
                    expanded = true,
                    modifier =
                        Modifier.fillMaxWidth().onSizeChanged { expandedMediaPx = it.height },
                    onExpand = { expandedMedia = false },
                )
            }
            @Composable
            fun PreviewBrightness() {
                if (preview == null) Brightness()
                else
                    ControlCentrePreviewItem(
                        controlCentreControlLabel(QsControl.BRIGHTNESS_HORIZONTAL),
                        modifier = Modifier.fillMaxWidth().height(ClassicBrightnessHeight),
                    ) {
                        Brightness()
                    }
            }
            if (brightnessShown && brightness.sliderAtTop) PreviewBrightness()
            // Only the pager with nothing below it reaches the deck's edge.
            val nothingBelowTiles =
                !(brightnessShown && !brightness.sliderAtTop) &&
                    !(expandedMedia && classic) &&
                    !mediaShown
            val tilesEdgePx = deckEdgePx?.takeIf { nothingBelowTiles }
            val controlsEdgePx =
                tilesEdgePx?.takeIf { pages.tiles.isEmpty() && !(expandedMedia && !classic) }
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
                    controlHeight,
                    labelTopGap,
                    0.dp,
                    deckDots = deckDots,
                    dotsEdgePx = controlsEdgePx,
                ) { item ->
                    Item(item, controlCell, controlHeight)
                }
            }
            if (expandedMedia && !classic) ExpandedMedia()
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
                    tileHeight,
                    labelTopGap,
                    labelHeight,
                    labels = labels,
                    deckDots = deckDots,
                    dotsEdgePx = tilesEdgePx,
                ) { item ->
                    Item(item, tileCell, tileHeight)
                }
            }
            if (brightnessShown && !brightness.sliderAtTop) PreviewBrightness()
            // The strip opens into the full player in its place.
            if (expandedMedia && classic) ExpandedMedia()
            else if (mediaShown) {
                val strip: @Composable () -> Unit = {
                    ControlCentreMedia(
                        mediaViewModel,
                        rows = 1,
                        expanded = false,
                        modifier = Modifier.fillMaxWidth().height(tileHeight),
                        onExpand = { expandedMedia = true },
                    )
                }
                if (preview == null) strip()
                else
                    ControlCentrePreviewItem(
                        stringResource(R.string.alpha_qs_media),
                        modifier = Modifier.fillMaxWidth().height(tileHeight),
                        content = strip,
                    )
            }
        }
    }
}

/**
 * Classic's brightness row: the slider, and the automatic brightness button beside it. As tall as
 * the slider's handle, which stands past its track and is cut by whatever clips the row's top.
 */
private val ClassicBrightnessHeight = 52.dp
private val ClassicAutoBrightnessSize = 48.dp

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
    cellHeight: Dp,
    labelTopGap: Dp,
    labelHeight: Dp,
    labels: Boolean = false,
    deckDots: Boolean = false,
    dotsEdgePx: Int? = null,
    content: @Composable (QsLayoutItem) -> Unit,
) {
    val pager = rememberPagerState { pages.size }
    LaunchedEffect(pages.size) {
        if (pager.currentPage >= pages.size) pager.scrollToPage(pages.lastIndex)
    }
    val currentTiles =
        remember(pages, pager.currentPage, tiles) {
            pages.getOrNull(pager.currentPage).orEmpty().mapNotNull { tiles[it.id] }
        }
    TileListener(currentTiles, listening)
    val falsing =
        remember(onSwipe) {
            object : NestedScrollConnection {
                override suspend fun onPreFling(available: Velocity): Velocity {
                    onSwipe()
                    return Velocity.Zero
                }
            }
        }
    val rows = remember(pages, columns, maxRows) { pages.maxOf { qsGridRowCount(it, columns, maxRows) } }
    // A16's pager reaches one gap past the grid, so a page slides out past its edge.
    val pagerPadding = if (pages.size > 1) spacing else 0.dp
    Column(Modifier.fillMaxWidth()) {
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
            // A page it composed before the count fell is recomposed before the pager drops it.
            val items = pages.getOrNull(page) ?: return@HorizontalPager
            ControlGrid(items, columns, maxRows, cellHeight + labelHeight, spacing) { item ->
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
                            Modifier.fillMaxWidth()
                                .height(labelHeight)
                                .padding(top = labelTopGap),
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
            val dotsModifier =
                Modifier.align(Alignment.CenterHorizontally).padding(top = dotsGap)
            if (deckDots && dotsEdgePx != null) {
                // Across the deck's edge, dotsEdgePx below the pager; it takes no room.
                DeckPagerDots(
                    pager,
                    Modifier.align(Alignment.CenterHorizontally).layout { measurable, c ->
                        val cradle = measurable.measure(c.copy(minHeight = 0))
                        layout(cradle.width, 0) {
                            cradle.place(0, dotsEdgePx - cradle.height / 2)
                        }
                    },
                )
            } else if (deckDots) {
                DeckPagerDots(pager, dotsModifier)
            } else {
                PagerDots(
                    pagerState = pager,
                    activeColor = colorResource(InternalR.color.alpha_role_text),
                    nonActiveColor = colorResource(InternalR.color.alpha_role_sub),
                    modifier = dotsModifier,
                    clickToCyclePages = true,
                )
            }
        }
    }
}

/**
 * The page dots on the shade's Control Deck, in a cradle: the palette's inset (the page under
 * Filament's wireframe) rimmed in its boundary, the current page's dot in the accent.
 */
@Composable
private fun DeckPagerDots(pagerState: PagerState, modifier: Modifier) {
    val filament = booleanResource(R.bool.alpha_style_filament)
    val height = dimensionResource(R.dimen.alpha_qs_deck_dots_height)
    val corner = min(dimensionResource(InternalR.dimen.alpha_shape_control), height / 2)
    val shape = RoundedCornerShape(corner)
    val fill =
        colorResource(
            if (filament) InternalR.color.alpha_role_page else InternalR.color.alpha_role_inset
        )
    val rim = colorResource(InternalR.color.alpha_role_boundary)
    Box(
        modifier
            .height(height)
            .background(fill, shape)
            .border(1.1.dp, rim.copy(alpha = if (filament) 0.8f else 0.45f), shape)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        PagerDots(
            pagerState = pagerState,
            activeColor = colorResource(InternalR.color.alpha_role_control),
            nonActiveColor = colorResource(InternalR.color.alpha_role_text).copy(alpha = 0.65f),
            dotSize = 4.6.dp,
            spaceSize = 4.dp,
            clickToCyclePages = true,
        )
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
