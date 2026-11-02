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

data class QsSpan(val columns: Int, val rows: Int) {
    init {
        require(columns in MIN_COLUMNS..MAX_COLUMNS)
        require(rows in MIN_ROWS..MAX_ROWS)
    }

    fun coerceIn(min: QsSpan, max: QsSpan): QsSpan {
        return QsSpan(
            columns = columns.coerceIn(min.columns, max.columns),
            rows = rows.coerceIn(min.rows, max.rows),
        )
    }

    fun coerceForControlTile(columns: Int): QsSpan {
        return coerceIn(ControlTileMin, controlTileMax(columns))
    }

    override fun toString(): String = "${columns}x$rows"

    companion object {
        const val MIN_COLUMNS = 1
        const val MAX_COLUMNS = 16
        const val MIN_ROWS = 1
        const val MAX_ROWS = 4

        val TileDefault = QsSpan(1, 1)
        val TileWideDefault = QsSpan(2, 1)
        // Min size for QS tiles living in the controls zone (default placement is still
        // TileWideDefault). Must stay ≤ TileDefault so 1x1 resize is allowed; do not use this
        // as the default span when adding/moving a tile into controls.
        val ControlTileMin = TileDefault
        val MediaDefault = QsSpan(2, 2)
        val MediaMin = QsSpan(2, 1)
        val Max = QsSpan(4, 4)

        /**
         * A tile has two layouts, compact and wide, selected by `span.columns == 1`. Anything past
         * 2x1 just stretches the wide one.
         */
        fun controlTileMax(columns: Int): QsSpan {
            return QsSpan(
                columns.coerceIn(ControlTileMin.columns, TileWideDefault.columns),
                TileWideDefault.rows,
            )
        }

        fun parse(value: String): QsSpan? {
            val parts = value.split('x', limit = 2)
            if (parts.size != 2) return null
            val columns = parts[0].toIntOrNull() ?: return null
            val rows = parts[1].toIntOrNull() ?: return null
            if (columns !in MIN_COLUMNS..MAX_COLUMNS || rows !in MIN_ROWS..MAX_ROWS) return null
            return QsSpan(columns, rows)
        }
    }
}

enum class QsControl(
    val id: String,
    val defaultSpan: QsSpan,
    val minSpan: QsSpan,
    val maxSpan: QsSpan,
) {
    BRIGHTNESS(
        id = "control:brightness",
        defaultSpan = QsSpan(1, 2),
        minSpan = QsSpan(1, 2),
        maxSpan = QsSpan(1, QsSpan.MAX_ROWS),
    ),
    BRIGHTNESS_HORIZONTAL(
        id = "control:brightness_horizontal",
        defaultSpan = QsSpan.TileWideDefault,
        minSpan = QsSpan.TileWideDefault,
        maxSpan = QsSpan(QsSpan.MAX_COLUMNS, 1),
    ),
    VOLUME(
        id = "control:volume",
        defaultSpan = QsSpan(1, 2),
        minSpan = QsSpan(1, 2),
        maxSpan = QsSpan(1, QsSpan.MAX_ROWS),
    ),
    VOLUME_HORIZONTAL(
        id = "control:volume_horizontal",
        defaultSpan = QsSpan.TileWideDefault,
        minSpan = QsSpan.TileWideDefault,
        maxSpan = QsSpan(QsSpan.MAX_COLUMNS, 1),
    ),
    AUTO_BRIGHTNESS(
        id = "control:auto_brightness",
        defaultSpan = QsSpan.TileDefault,
        minSpan = QsSpan.TileDefault,
        maxSpan = QsSpan.TileDefault,
    ),
    VOLUME_MUTE(
        id = "control:volume_mute",
        defaultSpan = QsSpan.TileDefault,
        minSpan = QsSpan.TileDefault,
        maxSpan = QsSpan.TileDefault,
    ),
    RINGER(
        id = "control:ringer",
        defaultSpan = QsSpan.TileWideDefault,
        minSpan = QsSpan.TileWideDefault,
        maxSpan = QsSpan.TileWideDefault,
    ),
    MEDIA(
        id = "control:media",
        defaultSpan = QsSpan.MediaDefault,
        minSpan = QsSpan.MediaMin,
        maxSpan = QsSpan(4, 2),
    );

    fun spans(columns: Int): QsControlSpans {
        val resolvedMax =
            if (this == MEDIA || isHorizontalSlider) {
                maxSpan.copy(columns = columns.coerceIn(minSpan.columns, QsSpan.MAX_COLUMNS))
            } else {
                maxSpan
            }
        return QsControlSpans(defaultSpan.coerceIn(minSpan, resolvedMax), minSpan, resolvedMax)
    }

    fun isSpanAllowed(span: QsSpan, columns: Int): Boolean {
        val spans = spans(columns)
        return span == span.coerceIn(spans.min, spans.max)
    }

    fun coerceSpan(span: QsSpan, columns: Int): QsSpan {
        val spans = spans(columns)
        return when {
            isVerticalSlider -> QsSpan(1, span.rows.coerceIn(spans.min.rows, spans.max.rows))
            isHorizontalSlider ->
                QsSpan(span.columns.coerceIn(spans.min.columns, spans.max.columns), 1)
            else -> span.coerceIn(spans.min, spans.max)
        }
    }

    fun nextSpan(span: QsSpan, columns: Int): QsSpan {
        if (!isSlider) return span
        val spans = spans(columns)
        return if (isVerticalSlider) {
            val rows = if (span.rows < spans.max.rows) span.rows + 1 else spans.min.rows
            QsSpan(1, rows)
        } else {
            val width =
                if (span.columns < spans.max.columns) span.columns + 1 else spans.min.columns
            QsSpan(width, 1)
        }
    }

    fun resizeSpan(startSpan: QsSpan, columnDelta: Int, rowDelta: Int, columns: Int): QsSpan {
        if (!isSlider) {
            return QsSpan(
                columns =
                    (startSpan.columns + columnDelta).coerceIn(
                        QsSpan.MIN_COLUMNS,
                        QsSpan.MAX_COLUMNS,
                    ),
                rows = (startSpan.rows + rowDelta).coerceIn(QsSpan.MIN_ROWS, QsSpan.MAX_ROWS),
            )
        }
        val spans = spans(columns)
        return if (isVerticalSlider) {
            QsSpan(1, (startSpan.rows + rowDelta).coerceIn(spans.min.rows, spans.max.rows))
        } else {
            QsSpan(
                (startSpan.columns + columnDelta).coerceIn(spans.min.columns, spans.max.columns),
                1,
            )
        }
    }

    val isVerticalSlider: Boolean
        get() = this == BRIGHTNESS || this == VOLUME

    val isHorizontalSlider: Boolean
        get() = this == BRIGHTNESS_HORIZONTAL || this == VOLUME_HORIZONTAL

    val isSlider: Boolean
        get() = isVerticalSlider || isHorizontalSlider

    val canUseTileGrid: Boolean
        get() =
            defaultSpan == QsSpan.TileDefault &&
                minSpan == QsSpan.TileDefault &&
                maxSpan == QsSpan.TileDefault
}

data class QsControlSpans(val default: QsSpan, val min: QsSpan, val max: QsSpan)

data class QsGridPosition(val column: Int, val row: Int) {
    init {
        require(column >= 0)
        require(row >= 0)
    }

    override fun toString(): String = "$column:$row"

    companion object {
        fun parse(value: String): QsGridPosition? {
            val parts = value.split(':', limit = 2)
            if (parts.size != 2) return null
            val column = parts[0].toIntOrNull() ?: return null
            val row = parts[1].toIntOrNull() ?: return null
            if (column < 0 || row < 0) return null
            return QsGridPosition(column, row)
        }
    }
}

enum class QsGridSection {
    CONTROLS,
    TILES,
}

enum class QsGridLayout(val layout: QsHost, val section: QsGridSection) {
    PORTRAIT_QQS_CONTROLS(QsHost.QQS, QsGridSection.CONTROLS),
    PORTRAIT_QQS_TILES(QsHost.QQS, QsGridSection.TILES),
    PORTRAIT_QS_CONTROLS(QsHost.QS, QsGridSection.CONTROLS),
    PORTRAIT_QS_TILES(QsHost.QS, QsGridSection.TILES),
    SPLIT_SHADE_CONTROLS(QsHost.SPLIT_SHADE, QsGridSection.CONTROLS),
    SPLIT_SHADE_TILES(QsHost.SPLIT_SHADE, QsGridSection.TILES);

    val isSplitShade: Boolean
        get() = layout == QsHost.SPLIT_SHADE

    val supportsTileLabels: Boolean
        get() = section == QsGridSection.TILES && layout != QsHost.QQS

    val showTileLabelsByDefault: Boolean
        get() = supportsTileLabels

    fun columnRange(defaultColumns: Int): IntRange {
        return (defaultColumns - 1).coerceAtLeast(MIN_COLUMNS)..(defaultColumns + 1)
    }

    companion object {
        fun from(layout: QsHost, section: QsGridSection): QsGridLayout {
            return entries.first { it.layout == layout && it.section == section }
        }

        private const val MIN_COLUMNS = 2
    }
}

enum class QsHost {
    QQS,
    QS,
    SPLIT_SHADE,
}

/** Stable stored values; unknown values never select an alternate renderer. */
enum class QsLayoutMode(val settingValue: Int) {
    CURRENT(0),
    CONTROL_CENTRE(1),
    CLASSIC(2);

    companion object {
        const val SETTING = "alpha_qs_layout_mode"

        fun fromSetting(value: Int): QsLayoutMode =
            entries.firstOrNull { it.settingValue == value } ?: CURRENT
    }
}

data class QsLayoutItem(
    val id: String,
    val span: QsSpan = QsSpan.TileDefault,
    val position: QsGridPosition? = null,
)

/** Null order means uninitialised; an empty order means deliberately empty. */
data class QsSavedGrid(
    val order: List<String>? = null,
    val spans: Map<String, QsSpan> = emptyMap(),
    val positions: Map<String, QsGridPosition> = emptyMap(),
    val columns: Int? = null,
    val rows: Int? = null,
    val showLabels: Boolean? = null,
)

/** The sound a volume control adjusts. */
enum class QsVolumeStream(val setting: String) {
    MEDIA("media"),
    RING("ring"),
    ALARM("alarm");

    companion object {
        fun fromSetting(value: String?): QsVolumeStream? =
            entries.firstOrNull { it.setting == value }
    }
}

/** An item's own choices, apart from its place in the grids. Null keeps the default. */
data class QsControlOptions(
    val stream: QsVolumeStream? = null,
    val artwork: Boolean? = null,
    val navigation: Boolean? = null,
)

data class QsPresentation(
    val grids: Map<QsGridLayout, QsSavedGrid> = emptyMap(),
    val options: Map<String, QsControlOptions> = emptyMap(),
)
