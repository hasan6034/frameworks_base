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

/** Model policy applies to both decoded state and editor proposals. */
object QsLayoutPolicy {
    fun control(id: String): QsControl? = QsControl.entries.firstOrNull { it.id == id }

    fun eligible(mode: QsLayoutMode, section: QsGridSection, id: String): Boolean {
        if (id.isBlank()) return false
        val control = control(id)
        if (id.startsWith("control:") && control == null) return false
        return when (mode) {
            QsLayoutMode.CURRENT,
            QsLayoutMode.CLASSIC -> section == QsGridSection.TILES && control == null
            QsLayoutMode.CONTROL_CENTRE ->
                section == QsGridSection.CONTROLS || control == null || control.canUseTileGrid
        }
    }

    fun span(
        mode: QsLayoutMode,
        section: QsGridSection,
        id: String,
        requested: QsSpan,
        columns: Int,
    ): QsSpan? {
        require(columns in 1..QsSpan.MAX_COLUMNS)
        if (!eligible(mode, section, id)) return null
        val resolved =
            when {
                mode == QsLayoutMode.CLASSIC -> QsSpan.TileDefault
                mode == QsLayoutMode.CURRENT -> requested.coerceForControlTile(columns)
                section == QsGridSection.TILES -> QsSpan.TileDefault
                control(id) != null -> control(id)!!.coerceSpan(requested, columns)
                else -> requested.coerceForControlTile(columns)
            }
        // A narrow host cannot compress a two-column control below its legal minimum.
        return resolved.takeIf { it.columns <= columns }
    }

    fun defaultSpan(id: String): QsSpan =
        control(id)?.defaultSpan
            ?: when (id) {
                "wifi",
                "internet",
                "bt" -> QsSpan.TileWideDefault
                else -> QsSpan.TileDefault
            }

    /** Resolve a view without rewriting saved spans or temporarily unavailable tile IDs. */
    /**
     * The grid whose order [grid]'s tiles follow. Compact's panels all show its full panel's list,
     * as Default's show AOSP's one list; Dashboard's each keep their own.
     */
    fun tileOrder(mode: QsLayoutMode, grid: QsGridLayout): QsGridLayout =
        if (mode == QsLayoutMode.CLASSIC && grid.section == QsGridSection.TILES) {
            QsGridLayout.PORTRAIT_QS_TILES
        } else grid

    fun items(
        mode: QsLayoutMode,
        section: QsGridSection,
        grid: QsSavedGrid,
        availableTiles: List<String>,
        columns: Int,
    ): List<QsLayoutItem> {
        val available = availableTiles.toSet()
        return grid.order.orEmpty().distinct().mapNotNull { id ->
            if (control(id) == null && id !in available) return@mapNotNull null
            val span =
                span(mode, section, id, grid.spans[id] ?: defaultSpan(id), columns)
                    ?: return@mapNotNull null
            QsLayoutItem(id, span, grid.positions[id].takeIf { section == QsGridSection.CONTROLS })
        }
    }

    fun fits(
        host: QsHost,
        controls: List<QsLayoutItem>,
        controlColumns: Int,
        tileCount: Int,
        tileColumns: Int,
    ): Boolean =
        if (host == QsHost.QS) {
            canFitQsGridItems(controls, controlColumns, QS_CONTROL_MAX_ROWS)
        } else {
            canFitQsSharedGrid(controls, controlColumns, tileCount, tileColumns)
        }

    /** The editor must not accept a coerced size as a successful resize. */
    fun canResize(
        mode: QsLayoutMode,
        host: QsHost,
        section: QsGridSection,
        item: QsLayoutItem,
        requested: QsSpan,
        controls: List<QsLayoutItem>,
        controlColumns: Int,
        tileCount: Int,
        tileColumns: Int,
    ): Boolean {
        val columns = if (section == QsGridSection.CONTROLS) controlColumns else tileColumns
        if (span(mode, section, item.id, requested, columns) != requested) return false
        if (section == QsGridSection.TILES) return true
        val candidates = controls.map { if (it.id == item.id) it.copy(span = requested) else it }
        return controls.any { it.id == item.id } &&
            (fits(host, candidates, controlColumns, tileCount, tileColumns) ||
                fits(
                    host,
                    candidates.map { it.copy(position = null) },
                    controlColumns,
                    tileCount,
                    tileColumns,
                ))
    }

    fun canMove(
        mode: QsLayoutMode,
        host: QsHost,
        destination: QsGridSection,
        item: QsLayoutItem,
        controls: List<QsLayoutItem>,
        tiles: List<QsLayoutItem>,
        controlColumns: Int,
        tileColumns: Int,
    ): Boolean {
        if ((controls + tiles).none { it.id == item.id }) return false
        val columns = if (destination == QsGridSection.CONTROLS) controlColumns else tileColumns
        val targetSpan = span(mode, destination, item.id, item.span, columns) ?: return false
        val moved = item.copy(span = targetSpan, position = null)
        val candidates =
            controls.filterNot { it.id == item.id } +
                if (destination == QsGridSection.CONTROLS) listOf(moved) else emptyList()
        val tileCount =
            tiles.count { it.id != item.id } + if (destination == QsGridSection.TILES) 1 else 0
        return fits(host, candidates, controlColumns, tileCount, tileColumns) ||
            fits(
                host,
                candidates.map { it.copy(position = null) },
                controlColumns,
                tileCount,
                tileColumns,
            )
    }

    fun columns(
        presentation: QsPresentation,
        grid: QsGridLayout,
        defaultColumns: Int,
        screenWidthDp: Int,
        mode: QsLayoutMode = QsLayoutMode.CONTROL_CENTRE,
    ): Int {
        val range = columnRange(grid, defaultColumns, screenWidthDp)
        // Classic stays compact in the split shade, whose default would make its tiles the largest.
        val preferred =
            if (mode == QsLayoutMode.CLASSIC && grid.isSplitShade) range.last else defaultColumns
        return (presentation.grids[grid]?.columns ?: preferred).coerceIn(range)
    }

    /** The most tile rows [grid] shows on a page: Compact's full panel as many as Default's. */
    fun maxTileRows(mode: QsLayoutMode, grid: QsGridLayout): Int =
        if (mode == QsLayoutMode.CLASSIC && grid == QsGridLayout.PORTRAIT_QS_TILES) {
            QsDefaultGrid.rowRange(QsDefaultGrid.PAGE).last
        } else QS_TILE_MAX_ROWS

    fun tileRows(
        presentation: QsPresentation,
        grid: QsGridLayout,
        mode: QsLayoutMode = QsLayoutMode.CONTROL_CENTRE,
    ): Int =
        (presentation.grids[grid]?.rows ?: if (grid.layout == QsHost.QQS) 2 else 3).coerceIn(
            1,
            maxTileRows(mode, grid),
        )

    fun showLabels(presentation: QsPresentation, grid: QsGridLayout): Boolean =
        presentation.grids[grid]?.showLabels ?: grid.showTileLabelsByDefault

    /** What applies to [id] of [options]: a volume control's sound, the player's look. */
    fun options(id: String, options: QsControlOptions): QsControlOptions? {
        val kept =
            when (control(id)) {
                QsControl.VOLUME,
                QsControl.VOLUME_HORIZONTAL -> QsControlOptions(stream = options.stream)
                QsControl.MEDIA ->
                    QsControlOptions(artwork = options.artwork, navigation = options.navigation)
                else -> return null
            }
        return kept.takeIf { it != QsControlOptions() }
    }

    /** A16's side padding, a share of the panel's width, so a tile's size holds on any density. */
    fun sideFraction(splitShade: Boolean): Float = if (splitShade) 0.07f else 0.0637f

    /** A16's default ±1 range, with its minimum-width and split-pane safeguards. */
    fun columnRange(grid: QsGridLayout, defaultColumns: Int, screenWidthDp: Int): IntRange {
        require(defaultColumns in 2 until QsSpan.MAX_COLUMNS)
        val fraction = sideFraction(grid.isSplitShade)
        val contentWidth = screenWidthDp * (1f - fraction * 2f)
        val width = if (grid.isSplitShade) (contentWidth - 28f) / 2f else contentWidth
        val safeMax = ((width + 16f) / (56f + 16f)).toInt().coerceAtLeast(1)
        val configured = grid.columnRange(defaultColumns)
        return configured.first..minOf(configured.last, safeMax).coerceAtLeast(configured.first)
    }
}
