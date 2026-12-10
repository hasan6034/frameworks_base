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

/**
 * Default's grid is AOSP's, and its tiles are TileSpecRepository's. Its record keeps only the size
 * chosen in its editor: one column count, which both panels share as AOSP's do, and each panel's
 * rows. The size applies in portrait; landscape and the split shade keep AOSP's.
 */
object QsDefaultGrid {
    val COLUMNS = QsGridLayout.PORTRAIT_QS_TILES
    val QUICK = QsGridLayout.PORTRAIT_QQS_TILES
    val PAGE = QsGridLayout.PORTRAIT_QS_TILES

    /** crDroid's ranges: up to three rows on top, two to five on each page below. */
    fun rowRange(grid: QsGridLayout): IntRange = if (grid.layout == QsHost.QQS) 1..3 else 2..5

    fun columns(saved: QsPresentation?, base: Int, portrait: Boolean, screenWidthDp: Int): Int {
        if (saved?.grids?.get(COLUMNS)?.columns == null || !portrait) return base
        return QsLayoutPolicy.columns(saved, COLUMNS, base, screenWidthDp, QsLayoutMode.CURRENT)
    }

    fun rows(saved: QsPresentation?, grid: QsGridLayout, base: Int, portrait: Boolean): Int {
        val rows = saved?.grids?.get(grid)?.rows
        return if (rows == null || !portrait) base else rows.coerceIn(rowRange(grid))
    }
}
