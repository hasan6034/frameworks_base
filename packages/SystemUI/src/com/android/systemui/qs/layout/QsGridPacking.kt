/*
 * Copyright 2025-2026 AxionOS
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

data class QsPlacement(val item: QsLayoutItem, val column: Int, val row: Int)

internal fun packItems(items: List<QsLayoutItem>, columns: Int, maxRows: Int?): List<QsPlacement> {
    require(columns in 1..QsSpan.MAX_COLUMNS)
    require(maxRows == null || maxRows in 0..QS_CONTROL_MAX_ROWS)
    require(items.map { it.id }.distinct().size == items.size)
    val occupied = mutableListOf<BooleanArray>()
    val placements = mutableMapOf<String, QsPlacement>()

    fun place(item: QsLayoutItem, column: Int, row: Int): QsPlacement? {
        val width = item.span.columns.coerceAtMost(columns)
        val height = item.span.rows
        if (column < 0 || column > columns - width || row < 0) return null
        if (maxRows != null && (row > maxRows || height > maxRows - row)) return null
        if (maxRows == null && row > items.size * QsSpan.MAX_ROWS) return null
        val fits =
            (row until row + height).all { candidateRow ->
                (column until column + width).all { candidateColumn ->
                    occupied.getOrNull(candidateRow)?.get(candidateColumn) != true
                }
            }
        if (!fits) return null
        while (occupied.size < row + height) {
            occupied.add(BooleanArray(columns))
        }
        for (occupiedRow in row until row + height) {
            for (occupiedColumn in column until column + width) {
                occupied[occupiedRow][occupiedColumn] = true
            }
        }
        return QsPlacement(
            item = item.copy(span = QsSpan(width, height)),
            column = column,
            row = row,
        )
    }

    items.forEach { item ->
        item.position?.let { position ->
            place(item, position.column, position.row)?.let { placements[item.id] = it }
        }
    }
    items.forEach { item ->
        if (item.id in placements) return@forEach
        val width = item.span.columns.coerceAtMost(columns)
        var row = 0
        while (maxRows == null || row + item.span.rows <= maxRows) {
            val placement =
                (0..columns - width).firstNotNullOfOrNull { column -> place(item, column, row) }
            if (placement != null) {
                placements[item.id] = placement
                break
            }
            row++
        }
    }
    return items.mapNotNull { placements[it.id] }
}

internal fun fitQsGridItems(
    items: List<QsLayoutItem>,
    columns: Int,
    maxRows: Int,
): List<QsLayoutItem> = packItems(items, columns, maxRows).map { it.item }

internal fun canFitQsGridItems(items: List<QsLayoutItem>, columns: Int, maxRows: Int): Boolean =
    packItems(items, columns, maxRows).size == items.size

internal fun qsGridRowCount(items: List<QsLayoutItem>, columns: Int, maxRows: Int?): Int =
    packItems(items, columns, maxRows).maxOfOrNull { it.row + it.item.span.rows } ?: 0

internal data class QsGridRows(val controls: Int, val tiles: Int)

internal fun qsSharedGridRows(
    controlItems: List<QsLayoutItem>,
    controlColumns: Int,
    tileItemCount: Int,
    tileColumns: Int,
    maxTileRows: Int = QS_TILE_MAX_ROWS,
): QsGridRows {
    val controlLimit = if (tileItemCount == 0) QS_SHARED_MAX_ROWS else QS_SHARED_MAX_ROWS - 1
    val controlRows = qsGridRowCount(controlItems, controlColumns, null).coerceAtMost(controlLimit)
    val tileRows =
        if (tileItemCount == 0) {
            0
        } else {
            qsVisibleTileRows(tileItemCount, tileColumns, maxTileRows)
                .coerceAtMost(QS_SHARED_MAX_ROWS - controlRows)
        }
    return QsGridRows(controls = controlRows, tiles = tileRows)
}

internal fun canFitQsSharedGrid(
    controlItems: List<QsLayoutItem>,
    controlColumns: Int,
    tileItemCount: Int,
    tileColumns: Int,
): Boolean {
    val rows = qsSharedGridRows(controlItems, controlColumns, tileItemCount, tileColumns)
    return canFitQsGridItems(controlItems, controlColumns, rows.controls) &&
        (tileItemCount == 0 || rows.tiles > 0)
}

internal fun qsVisibleTileRows(itemCount: Int, columns: Int, maxRows: Int = QS_TILE_MAX_ROWS): Int {
    if (itemCount == 0) return 0
    return ((itemCount + columns - 1) / columns).coerceAtMost(maxRows.coerceAtLeast(1))
}

/** Expanded portrait has its own budget. A shared one keeps a row for the tiles. */
internal fun qsControlRows(host: QsHost, hasTiles: Boolean): Int =
    if (host == QsHost.QS || !hasTiles) QS_CONTROL_MAX_ROWS else QS_SHARED_MAX_ROWS - 1

/**
 * The most tile rows [host] shows, up to [maxRows], beside [controls]: what a shared budget leaves
 * the tiles.
 */
internal fun qsTileRowLimit(
    host: QsHost,
    controls: List<QsLayoutItem>,
    controlColumns: Int,
    maxRows: Int = QS_TILE_MAX_ROWS,
): Int {
    if (host == QsHost.QS) return maxRows
    val limit = qsControlRows(host, hasTiles = true)
    val controlRows =
        controlCentrePages(controls, controlColumns, limit).maxOfOrNull {
            qsGridRowCount(it, controlColumns, limit)
        } ?: 0
    return (QS_SHARED_MAX_ROWS - controlRows).coerceIn(1, maxRows)
}

internal const val QS_CONTROL_MAX_ROWS = 6
internal const val QS_TILE_MAX_ROWS = 3
internal const val QS_SHARED_MAX_ROWS = 6

/** Keep overflow accessible when a stored layout is projected onto a narrower host. */
internal fun controlCentrePages(
    items: List<QsLayoutItem>,
    columns: Int,
    rows: Int,
): List<List<QsLayoutItem>> {
    val pages = mutableListOf<List<QsLayoutItem>>()
    var remaining = items
    while (remaining.isNotEmpty()) {
        val fitted = fitQsGridItems(remaining, columns, rows)
        check(fitted.isNotEmpty()) { "A validated control must fit an empty page" }
        pages += fitted
        val placed = fitted.map { it.id }.toSet()
        remaining = remaining.filterNot { it.id in placed }
    }
    return pages
}
