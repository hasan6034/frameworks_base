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

data class QsLayoutSnapshot(
    val userId: Int,
    val mode: QsLayoutMode,
    val presentation: QsPresentation,
    val revision: String?,
)

/**
 * Current's tiles remain owned by TileSpecRepository and QSPreferencesRepository; its record keeps
 * only [QsDefaultGrid]'s size.
 */
class QsLayoutStore(
    private val read: (Int, String) -> String?,
    private val write: (Int, String, String) -> Boolean,
) {
    fun load(userId: Int, mode: QsLayoutMode): QsLayoutSnapshot {
        val raw = read(userId, key(mode))
        val presentation =
            QsLayoutCodec.decode(raw)
                ?: when (mode) {
                    QsLayoutMode.CONTROL_CENTRE -> QsLegacyLayout.read { read(userId, it) }
                    else -> QsPresentation()
                }
        return QsLayoutSnapshot(userId, mode, validate(mode, presentation), raw)
    }

    /**
     * Called on entry, never while observing an inactive model or projecting a smaller viewport.
     */
    @Synchronized
    fun initialize(
        userId: Int,
        mode: QsLayoutMode,
        tiles: List<String>,
        defaults: List<String>,
    ): Boolean {
        val snapshot = load(userId, mode)
        if (snapshot.revision != null) return true
        return save(snapshot, resolve(snapshot, tiles, defaults))
    }

    /**
     * Recovery is a read projection; an unknown or malformed record is not overwritten on entry.
     */
    fun resolve(
        snapshot: QsLayoutSnapshot,
        tiles: List<String>,
        defaults: List<String>,
    ): QsPresentation =
        validate(snapshot.mode, withDefaults(snapshot.mode, snapshot.presentation, tiles, defaults))

    @Synchronized
    fun reset(snapshot: QsLayoutSnapshot, tiles: List<String>, defaults: List<String>): Boolean =
        save(snapshot, withDefaults(snapshot.mode, QsPresentation(), tiles, defaults))

    private fun withDefaults(
        mode: QsLayoutMode,
        presentation: QsPresentation,
        tiles: List<String>,
        defaults: List<String>,
    ): QsPresentation {
        val available = tiles.toSet()
        val controls =
            if (mode == QsLayoutMode.CONTROL_CENTRE) {
                listOfNotNull(
                    listOf("wifi", "internet").firstOrNull(available::contains),
                    "bt".takeIf(available::contains),
                    QsControl.MEDIA.id,
                    QsControl.BRIGHTNESS.id,
                    QsControl.VOLUME.id,
                )
            } else emptyList()
        val grids = presentation.grids.toMutableMap()
        QsHost.entries.forEach { host ->
            val controlGrid = QsGridLayout.from(host, QsGridSection.CONTROLS)
            val tileGrid = QsGridLayout.from(host, QsGridSection.TILES)
            if (mode == QsLayoutMode.CONTROL_CENTRE) {
                val saved = grids[controlGrid] ?: QsSavedGrid()
                grids[controlGrid] = saved.copy(order = saved.order ?: controls)
            }
            // A panel whose tiles follow another's list has none of its own.
            if (QsLayoutPolicy.tileOrder(mode, tileGrid) != tileGrid) return@forEach
            val saved = grids[tileGrid] ?: QsSavedGrid()
            val controlIds = grids[controlGrid]?.order.orEmpty().toSet()
            val tileOrder = if (mode == QsLayoutMode.CLASSIC) tiles else defaults + tiles
            grids[tileGrid] =
                saved.copy(
                    order =
                        saved.order
                            ?: tileOrder.distinct().filter { it in available && it !in controlIds }
                )
        }
        return presentation.copy(grids = grids)
    }

    /** Over the record as it stands now, so a burst of edits each builds on the one before it. */
    @Synchronized
    fun update(
        userId: Int,
        mode: QsLayoutMode,
        grids: Map<QsGridLayout, QsSavedGrid>,
        options: Map<String, QsControlOptions> = emptyMap(),
    ): Boolean {
        val snapshot = load(userId, mode)
        val saved = snapshot.presentation
        return save(snapshot, QsPresentation(saved.grids + grids, saved.options + options))
    }

    /** Reject stale editor sessions, including an edit begun before a reset. */
    @Synchronized
    fun save(snapshot: QsLayoutSnapshot, presentation: QsPresentation): Boolean {
        val key = key(snapshot.mode)
        if (read(snapshot.userId, key) != snapshot.revision) return false
        return write(
            snapshot.userId,
            key,
            QsLayoutCodec.encode(validate(snapshot.mode, presentation)),
        )
    }

    private fun validate(mode: QsLayoutMode, presentation: QsPresentation): QsPresentation =
        QsPresentation(
            buildMap {
                QsHost.entries.forEach { host ->
                    val seen = mutableSetOf<String>()
                    QsGridSection.entries.forEach section@{ section ->
                        val layout = QsGridLayout.from(host, section)
                        if (
                            mode != QsLayoutMode.CONTROL_CENTRE && section == QsGridSection.CONTROLS
                        )
                            return@section
                        val saved = presentation.grids[layout] ?: return@section
                        if (mode == QsLayoutMode.CURRENT) {
                            if (host != QsHost.SPLIT_SHADE) {
                                put(
                                    layout,
                                    QsSavedGrid(
                                        columns =
                                            saved.columns?.takeIf {
                                                layout == QsDefaultGrid.COLUMNS && it in 2..16
                                            },
                                        rows =
                                            saved.rows?.takeIf {
                                                it in QsDefaultGrid.rowRange(layout)
                                            },
                                    ),
                                )
                            }
                            return@section
                        }
                        val ids =
                            saved.order
                                ?.takeIf { QsLayoutPolicy.tileOrder(mode, layout) == layout }
                                ?.filter {
                                    QsLayoutPolicy.eligible(mode, section, it) && seen.add(it)
                                }
                        val spans =
                            saved.spans
                                .mapNotNull { (id, span) ->
                                    QsLayoutPolicy.span(mode, section, id, span, QsSpan.MAX_COLUMNS)
                                        ?.let { id to it }
                                }
                                .toMap()
                        put(
                            layout,
                            saved.copy(
                                order = ids,
                                spans = spans,
                                positions =
                                    if (section == QsGridSection.CONTROLS)
                                        saved.positions.filterValues {
                                            it.column < 16 && it.row < 6
                                        }
                                    else emptyMap(),
                                columns = saved.columns?.takeIf { it in 2..16 },
                                rows =
                                    saved.rows?.takeIf {
                                        section == QsGridSection.TILES &&
                                            it in 1..QsLayoutPolicy.maxTileRows(mode, layout)
                                    },
                                showLabels = saved.showLabels.takeIf { layout.supportsTileLabels },
                            ),
                        )
                    }
                }
            },
            if (mode != QsLayoutMode.CONTROL_CENTRE) emptyMap()
            else
                presentation.options
                    .mapNotNull { (id, options) ->
                        QsLayoutPolicy.options(id, options)?.let { id to it }
                    }
                    .toMap(),
        )

    companion object {
        fun key(mode: QsLayoutMode): String =
            when (mode) {
                QsLayoutMode.CONTROL_CENTRE -> "alpha_qs_control_centre_v1"
                QsLayoutMode.CLASSIC -> "alpha_qs_classic_v1"
                QsLayoutMode.CURRENT -> "alpha_qs_current_v1"
            }
    }
}
