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

/** Read-only A16 migration. Old effect, slider-paint and shade-gesture settings stay retired. */
object QsLegacyLayout {
    fun read(read: (String) -> String?): QsPresentation =
        QsPresentation(
            buildMap {
                QsHost.entries.forEach { host ->
                    val prefix =
                        when (host) {
                            QsHost.QQS -> "ax_qqs"
                            QsHost.QS -> "ax_qs"
                            QsHost.SPLIT_SHADE -> "ax_qs_split_shade"
                        }
                    val split = host == QsHost.SPLIT_SHADE
                    val oldPrefix = if (split) "ax_qs_landscape" else prefix
                    val oldOrder = order(read("${oldPrefix}_order"))
                    val oldSpans = pairs(read("${oldPrefix}_spans"), QsSpan::parse)
                    val spans =
                        if (split) oldSpans + pairs(read("${prefix}_spans"), QsSpan::parse)
                        else oldSpans
                    val hasSplitOrder =
                        split &&
                            (read("${prefix}_control_order") != null ||
                                read("${prefix}_tile_order") != null)
                    val positionsPrefix = if (split && !hasSplitOrder) oldPrefix else prefix
                    val positions =
                        pairs(read("${positionsPrefix}_control_positions"), QsGridPosition::parse)
                    QsGridSection.entries.forEach { section ->
                        val sectionName =
                            if (section == QsGridSection.CONTROLS) "control" else "tile"
                        val sectionOrder =
                            order(read("${prefix}_${sectionName}_order"))
                                ?: if (split) order(read("${oldPrefix}_${sectionName}_order"))
                                else null
                        val resolvedOrder =
                            sectionOrder
                                ?: oldOrder?.filter { id ->
                                    val control = QsLayoutPolicy.control(id)
                                    val legacySection =
                                        if (control != null) {
                                            if (control.canUseTileGrid) QsGridSection.TILES
                                            else QsGridSection.CONTROLS
                                        } else if (
                                            (spans[id] ?: QsSpan.TileDefault) == QsSpan.TileDefault
                                        ) {
                                            QsGridSection.TILES
                                        } else QsGridSection.CONTROLS
                                    legacySection == section
                                }
                        val grid = QsGridLayout.from(host, section)
                        put(
                            grid,
                            QsSavedGrid(
                                order = resolvedOrder,
                                spans = spans,
                                positions =
                                    if (section == QsGridSection.CONTROLS) positions
                                    else emptyMap(),
                                columns =
                                    read("${prefix}_${sectionName}_columns")
                                        ?.toIntOrNull()
                                        ?.takeIf { it in 2..16 },
                                rows =
                                    if (section == QsGridSection.TILES)
                                        read("${prefix}_tile_rows")?.toIntOrNull()?.takeIf {
                                            it in 1..3
                                        }
                                    else null,
                                showLabels =
                                    if (grid.supportsTileLabels)
                                        read("${prefix}_show_tile_labels")?.toIntOrNull()?.let {
                                            it != 0
                                        }
                                    else null,
                            ),
                        )
                    }
                }
            }
        )

    private fun normalize(id: String): String =
        when (id) {
            "control:brightness_vertical" -> QsControl.BRIGHTNESS.id
            "control:volume_vertical" -> QsControl.VOLUME.id
            "sound" -> QsControl.RINGER.id
            else -> id
        }

    private fun order(value: String?): List<String>? =
        value
            ?.split(',')
            ?.map(String::trim)
            ?.filter(String::isNotEmpty)
            ?.map(::normalize)
            ?.distinct()

    private fun <T> pairs(value: String?, parse: (String) -> T?): Map<String, T> = buildMap {
        value?.split(',')?.forEach { entry ->
            val separator = entry.lastIndexOf('=')
            if (separator <= 0 || separator == entry.lastIndex) return@forEach
            val savedId = entry.substring(0, separator).trim()
            val id = normalize(savedId)
            val parsed = parse(entry.substring(separator + 1).trim())
            if (id.isNotEmpty() && parsed != null && (savedId == id || !containsKey(id))) {
                put(id, parsed)
            }
        }
    }
}
