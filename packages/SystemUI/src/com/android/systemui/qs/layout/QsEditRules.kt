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

/** An item of the editor's list, and the section it is in. */
internal data class QsEditItem(val section: QsGridSection, val item: QsLayoutItem) {
    val id: String
        get() = item.id
}

/**
 * A16's editing rules on plain data, so the host tests exercise what the editor runs. A change
 * returns the new list, or null when the model's spans or the host's budget refuse it.
 */
internal class QsEditRules(
    val host: QsHost,
    val controlColumns: Int,
    val tileColumns: Int,
    val mode: QsLayoutMode = QsLayoutMode.CONTROL_CENTRE,
) {
    /** The grid whose order this host's tiles follow. */
    private val tileOrder =
        QsLayoutPolicy.tileOrder(mode, QsGridLayout.from(host, QsGridSection.TILES))

    fun columns(section: QsGridSection): Int =
        if (section == QsGridSection.CONTROLS) controlColumns else tileColumns

    fun controlRows(items: List<QsEditItem>): Int =
        qsControlRows(host, items.any { it.section == QsGridSection.TILES })

    fun tileRows(items: List<QsEditItem>): Int =
        qsTileRowLimit(
            host,
            items.section(QsGridSection.CONTROLS),
            controlColumns,
            QsLayoutPolicy.maxTileRows(mode, QsGridLayout.from(host, QsGridSection.TILES)),
        )

    /** The list as the panel shows it, of what can be shown now. */
    fun items(presentation: QsPresentation, tiles: List<String>): List<QsEditItem> {
        val controls =
            QsLayoutPolicy.items(
                mode,
                QsGridSection.CONTROLS,
                presentation.grids[QsGridLayout.from(host, QsGridSection.CONTROLS)]
                    ?: QsSavedGrid(),
                tiles,
                controlColumns,
            )
        val controlIds = controls.map { it.id }.toSet()
        val others =
            QsLayoutPolicy.items(
                    mode,
                    QsGridSection.TILES,
                    presentation.grids[tileOrder] ?: QsSavedGrid(),
                    tiles,
                    tileColumns,
                )
                .filterNot { it.id in controlIds }
        return controls.map { QsEditItem(QsGridSection.CONTROLS, it) } +
            others.map { QsEditItem(QsGridSection.TILES, it) }
    }

    /**
     * The grids that hold this host's list, with the list in them. A tile the editor does not know
     * right now, such as one whose app is being updated, keeps its saved entry.
     */
    fun grids(
        presentation: QsPresentation,
        items: List<QsEditItem>,
        known: Set<String>,
    ): Map<QsGridLayout, QsSavedGrid> {
        val controlGrid = QsGridLayout.from(host, QsGridSection.CONTROLS)
        val savedControls = presentation.grids[controlGrid] ?: QsSavedGrid()
        val savedTiles = presentation.grids[tileOrder] ?: QsSavedGrid()
        fun unknown(grid: QsSavedGrid) =
            grid.order.orEmpty().filter { QsLayoutPolicy.control(it) == null && it !in known }
        val pinned = pinned(items)
        val controls = pinned.section(QsGridSection.CONTROLS)
        return mapOf(
            controlGrid to
                savedControls.copy(
                    order = controls.map { it.id } + unknown(savedControls),
                    spans = savedControls.spans + controls.associate { it.id to it.span },
                    positions =
                        controls
                            .mapNotNull { item -> item.position?.let { item.id to it } }
                            .toMap(),
                ),
            tileOrder to
                savedTiles.copy(
                    order = pinned.section(QsGridSection.TILES).map { it.id } + unknown(savedTiles)
                ),
        )
    }

    /** Fixes every control where it is now, so that moving one does not reflow the others. */
    fun pinned(items: List<QsEditItem>): List<QsEditItem> {
        val placements =
            packItems(items.section(QsGridSection.CONTROLS), controlColumns, null).associateBy {
                it.item.id
            }
        return items.map { current ->
            val placement =
                placements[current.id].takeIf { current.section == QsGridSection.CONTROLS }
                    ?: return@map current
            current.at(QsGridPosition(placement.column, placement.row))
        }
    }

    fun spans(item: QsEditItem): QsControlSpans {
        if (item.section == QsGridSection.TILES) {
            return QsControlSpans(QsSpan.TileDefault, QsSpan.TileDefault, QsSpan.TileDefault)
        }
        QsLayoutPolicy.control(item.id)?.let {
            return it.spans(controlColumns)
        }
        return QsControlSpans(
            item.item.span.coerceForControlTile(controlColumns),
            QsSpan.ControlTileMin,
            QsSpan.controlTileMax(controlColumns),
        )
    }

    fun availableSpans(items: List<QsEditItem>, id: String): List<QsSpan> {
        val item = items.firstOrNull { it.id == id } ?: return emptyList()
        val range = spans(item)
        return buildList {
            for (row in range.min.rows..range.max.rows) {
                for (column in range.min.columns..range.max.columns) {
                    val span = QsSpan(column, row)
                    if (span == item.item.span || resize(items, id, span) != null) add(span)
                }
            }
        }
    }

    fun resizable(item: QsEditItem): Boolean =
        item.section == QsGridSection.CONTROLS && spans(item).let { it.min != it.max }

    /** The size a tap on the handle offers: the next one up, and the smallest after the largest. */
    fun nextSpan(item: QsEditItem): QsSpan {
        val span = item.item.span
        QsLayoutPolicy.control(item.id)
            ?.takeIf { it.isSlider }
            ?.let {
                return it.nextSpan(span, controlColumns)
            }
        val range = spans(item)
        return span.copy(
            columns = if (span.columns < range.max.columns) span.columns + 1 else range.min.columns
        )
    }

    /** The size a drag of the handle asks for, [columnDelta] and [rowDelta] cells from [start]. */
    fun draggedSpan(item: QsEditItem, start: QsSpan, columnDelta: Int, rowDelta: Int): QsSpan {
        QsLayoutPolicy.control(item.id)?.let {
            return it.resizeSpan(start, columnDelta, rowDelta, controlColumns)
        }
        val range = spans(item)
        return QsSpan(
            (start.columns + columnDelta).coerceIn(range.min.columns, range.max.columns),
            (start.rows + rowDelta).coerceIn(range.min.rows, range.max.rows),
        )
    }

    fun resize(items: List<QsEditItem>, id: String, span: QsSpan): List<QsEditItem>? {
        val target = items.firstOrNull { it.id == id } ?: return null
        if (
            !QsLayoutPolicy.canResize(
                mode,
                host,
                target.section,
                target.item,
                span,
                items.section(QsGridSection.CONTROLS),
                controlColumns,
                items.count { it.section == QsGridSection.TILES },
                tileColumns,
            )
        ) {
            return null
        }
        val resized =
            items.map { if (it.id == id) it.copy(item = it.item.copy(span = span)) else it }
        return if (fits(resized)) resized else repacked(resized)
    }

    /** Moves the item to [section], where it takes the sizes that section allows. */
    fun moveToSection(
        items: List<QsEditItem>,
        id: String,
        section: QsGridSection,
    ): List<QsEditItem>? {
        val from = items.indexOfFirst { it.id == id }
        if (from < 0) return null
        val current = items[from]
        if (current.section == section) return items
        if (
            !QsLayoutPolicy.canMove(
                mode,
                host,
                section,
                current.item,
                items.section(QsGridSection.CONTROLS),
                items.section(QsGridSection.TILES),
                controlColumns,
                tileColumns,
            )
        ) {
            return null
        }
        val span =
            QsLayoutPolicy.span(mode, section, id, current.item.span, columns(section))
                ?: return null
        val rest = items.filterIndexed { index, _ -> index != from }
        val end = rest.indexOfLast { it.section == section } + 1
        return rest.take(end) +
            QsEditItem(section, current.item.copy(span = span, position = null)) +
            rest.drop(end)
    }

    /**
     * Puts the item in [cell]. Whatever it covers packs into free cells, and if that does not fit,
     * everything else in its section does.
     */
    fun moveToCell(
        items: List<QsEditItem>,
        id: String,
        cell: QsGridPosition,
        rows: Int,
    ): List<QsEditItem>? {
        val dragged = items.firstOrNull { it.id == id } ?: return null
        if (dragged.section != QsGridSection.CONTROLS) return null
        if (dragged.item.position == cell) return items
        val span = dragged.item.span
        fun overlaps(other: QsLayoutItem): Boolean {
            val position = other.position ?: return false
            return position.column < cell.column + span.columns &&
                cell.column < position.column + other.span.columns &&
                position.row < cell.row + span.rows &&
                cell.row < position.row + other.span.rows
        }
        fun fits(candidate: List<QsEditItem>) =
            canFitQsGridItems(candidate.section(dragged.section), columns(dragged.section), rows)
        val moved =
            items.map {
                when {
                    it.id == id -> it.at(cell)
                    it.section == dragged.section && overlaps(it.item) -> it.at(null)
                    else -> it
                }
            }
        if (fits(moved)) return moved
        val packed =
            moved.map { if (it.id != id && it.section == dragged.section) it.at(null) else it }
        return packed.takeIf(::fits)
    }

    /** The drag is over another item: they swap places, or the order moves round it. */
    fun moveOnto(
        items: List<QsEditItem>,
        id: String,
        targetId: String,
        insertAfter: Boolean?,
    ): List<QsEditItem> {
        val from = items.indexOfFirst { it.id == id }
        val to = items.indexOfFirst { it.id == targetId }
        if (from < 0 || to < 0 || from == to) return items
        val source = items[from].item.position
        val target = items[to].item.position
        if (source != null && target != null) {
            return items.mapIndexed { index, item ->
                when (index) {
                    from -> item.at(target)
                    to -> item.at(source)
                    else -> item
                }
            }
        }
        val afterRemoval = if (from < to) to - 1 else to
        val destination = afterRemoval + if (insertAfter ?: (from < to)) 1 else 0
        if (destination == from) return items
        return items.toMutableList().apply {
            val moved = removeAt(from)
            add(destination.coerceIn(0, size), moved)
        }
    }

    /** One step along the section's order, for accessibility. The section then packs anew. */
    fun moveBy(items: List<QsEditItem>, id: String, delta: Int): List<QsEditItem>? {
        val current = items.firstOrNull { it.id == id } ?: return null
        val section = items.filter { it.section == current.section }
        val from = section.indexOfFirst { it.id == id }
        val to = (from + delta).coerceIn(0, section.lastIndex)
        if (from == to) return null
        val sourceIndex = items.indexOfFirst { it.id == id }
        val targetIndex = items.indexOfFirst { it.id == section[to].id }
        val moved = items.toMutableList().apply { add(targetIndex, removeAt(sourceIndex)) }
        return moved.map { if (it.section == current.section) it.at(null) else it }
    }

    /**
     * Adds the item at its default size. A tile and a 1x1 control go to the tiles, anything larger
     * to the controls, which pack anew when that is what it takes to fit.
     */
    fun add(items: List<QsEditItem>, id: String): List<QsEditItem>? {
        if (items.any { it.id == id }) return null
        val control = QsLayoutPolicy.control(id)
        val section =
            if (control != null && !control.canUseTileGrid) QsGridSection.CONTROLS
            else QsGridSection.TILES
        val columns = columns(section)
        val default =
            if (section == QsGridSection.TILES) QsSpan.TileDefault
            else control!!.spans(columns).default
        val span = QsLayoutPolicy.span(mode, section, id, default, columns) ?: return null
        val added = items + QsEditItem(section, QsLayoutItem(id, span))
        return if (fits(added)) added else repacked(added)
    }

    /** The size the picker shows an item at. */
    fun pickerSpan(id: String): QsSpan {
        val span =
            QsLayoutPolicy.control(id)?.spans(controlColumns)?.default ?: return QsSpan.TileDefault
        return span.copy(columns = span.columns.coerceAtMost(controlColumns))
    }

    private fun fits(items: List<QsEditItem>): Boolean =
        QsLayoutPolicy.fits(
            host,
            items.section(QsGridSection.CONTROLS),
            controlColumns,
            items.count { it.section == QsGridSection.TILES },
            tileColumns,
        )

    private fun repacked(items: List<QsEditItem>): List<QsEditItem>? =
        items.map { if (it.section == QsGridSection.CONTROLS) it.at(null) else it }.takeIf(::fits)

    private fun List<QsEditItem>.section(section: QsGridSection): List<QsLayoutItem> =
        filter { it.section == section }.map { it.item }

    private fun QsEditItem.at(position: QsGridPosition?) =
        copy(item = item.copy(position = position))
}

/** Lays the picker's items in rows that hold one height each and fit [columns]. */
internal fun <T> qsPickerRows(items: List<T>, columns: Int, span: (T) -> QsSpan): List<List<T>> =
    buildList {
        var row = mutableListOf<T>()
        var used = 0
        var height = 0
        items.forEach { item ->
            val itemSpan = span(item)
            val full = used + itemSpan.columns > columns
            if (row.isNotEmpty() && (full || height != itemSpan.rows)) {
                add(row)
                row = mutableListOf()
                used = 0
            }
            row.add(item)
            used += itemSpan.columns
            height = itemSpan.rows
        }
        if (row.isNotEmpty()) add(row)
    }
