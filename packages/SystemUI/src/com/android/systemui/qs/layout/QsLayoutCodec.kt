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

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** One record per model keeps an editor save atomic across sections and hosts. */
object QsLayoutCodec {
    fun encode(presentation: QsPresentation): String {
        val grids = JSONObject()
        QsGridLayout.entries.forEach { layout ->
            presentation.grids[layout]?.let { grid ->
                grids.put(
                    layout.name,
                    JSONObject().apply {
                        grid.order?.let { put("order", JSONArray(it.distinct())) }
                        put("spans", stringMap(grid.spans.mapValues { it.value.toString() }))
                        put(
                            "positions",
                            stringMap(grid.positions.mapValues { it.value.toString() }),
                        )
                        grid.columns?.let { put("columns", it) }
                        grid.rows?.let { put("rows", it) }
                        grid.showLabels?.let { put("labels", it) }
                    },
                )
            }
        }
        val options = JSONObject()
        presentation.options.toSortedMap().forEach { (id, option) ->
            options.put(
                id,
                JSONObject().apply {
                    option.stream?.let { put("stream", it.setting) }
                    option.artwork?.let { put("artwork", it) }
                    option.navigation?.let { put("navigation", it) }
                },
            )
        }
        return JSONObject()
            .put("version", 1)
            .put("grids", grids)
            .apply { if (options.length() > 0) put("options", options) }
            .toString()
    }

    fun decode(value: String?): QsPresentation? {
        if (value == null) return null
        return try {
            val root = JSONObject(value)
            if (root.optInt("version") != 1) return null
            val grids = root.optJSONObject("grids") ?: return null
            QsPresentation(
                buildMap {
                    QsGridLayout.entries.forEach { layout ->
                        val grid = grids.optJSONObject(layout.name) ?: return@forEach
                        val order =
                            grid.optJSONArray("order")?.let { array ->
                                (0 until array.length())
                                    .mapNotNull { array.opt(it) as? String }
                                    .map(String::trim)
                                    .filter(String::isNotEmpty)
                                    .distinct()
                            }
                        put(
                            layout,
                            QsSavedGrid(
                                order = order,
                                spans = readMap(grid.optJSONObject("spans"), QsSpan::parse),
                                positions =
                                    readMap(grid.optJSONObject("positions"), QsGridPosition::parse),
                                columns = (grid.opt("columns") as? Int)?.takeIf { it in 2..16 },
                                rows = (grid.opt("rows") as? Int)?.takeIf { it in 1..3 },
                                showLabels = grid.opt("labels") as? Boolean,
                            ),
                        )
                    }
                },
                buildMap {
                    val options = root.optJSONObject("options") ?: return@buildMap
                    options.keys().forEach { rawKey ->
                        val id = rawKey.toString()
                        val option = options.optJSONObject(id) ?: return@forEach
                        put(
                            id,
                            QsControlOptions(
                                stream =
                                    QsVolumeStream.fromSetting(option.opt("stream") as? String),
                                artwork = option.opt("artwork") as? Boolean,
                                navigation = option.opt("navigation") as? Boolean,
                            ),
                        )
                    }
                },
            )
        } catch (_: JSONException) {
            null
        }
    }

    private fun stringMap(values: Map<String, String>): JSONObject =
        JSONObject().apply { values.toSortedMap().forEach { (key, value) -> put(key, value) } }

    private fun <T> readMap(values: JSONObject?, parse: (String) -> T?): Map<String, T> {
        if (values == null) return emptyMap()
        return buildMap {
            values.keys().forEach { rawKey ->
                val key = rawKey.toString()
                val value = values.opt(key) as? String
                if (key.isNotBlank() && value != null) parse(value)?.let { put(key, it) }
            }
        }
    }
}
