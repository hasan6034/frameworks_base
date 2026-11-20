/* Copyright (C) 2026 The AlphaDroid Project. SPDX-License-Identifier: Apache-2.0 */
package com.android.systemui.qs.layout

internal data class QsViewportPages(
    val controls: List<List<QsLayoutItem>>,
    val controlRowLimit: Int,
    val tiles: List<List<QsLayoutItem>>,
    val tileRows: Int,
    val heightPx: Int,
)

internal fun qsGridHeight(rows: Int, rowPx: Int, gapPx: Int): Int =
    rowPx * rows + gapPx * (rows - 1).coerceAtLeast(0)

/** Top and Full have independent grids, but the shade requires a positive expansion range. */
internal fun qsShortPanelHeight(contentPx: Int, footerPx: Int, quickPanelPx: Int): Int =
    if (contentPx > 0 && footerPx > 0) maxOf(contentPx, quickPanelPx) + footerPx else 0

/**
 * Only the expanded portrait panel fits its height, so one swipe collapses it. As in A16, the split
 * shade scrolls its controls and tiles together and pages only the tiles.
 */
internal fun qsViewportHeight(host: QsHost, availableHeightPx: Int): Int =
    if (host == QsHost.QS) availableHeightPx else Int.MAX_VALUE

/** Fit the presentation, not the saved layout. A legal tall control may still need scrolling. */
internal fun qsViewportPages(
    controls: List<QsLayoutItem>,
    controlColumns: Int,
    tiles: List<QsLayoutItem>,
    tileColumns: Int,
    maxControlRows: Int,
    maxTileRows: Int,
    controlRowPx: Int,
    tileRowPx: Int,
    gapPx: Int,
    dotsPx: Int,
    availableHeightPx: Int,
    sharedRowLimit: Int? = null,
    dotsGapPx: Int = gapPx,
): QsViewportPages {
    val minimumControlRows = controls.maxOfOrNull { it.span.rows } ?: 0
    var fallback: QsViewportPages? = null
    for (controlLimit in maxControlRows downTo minimumControlRows) {
        val controlPages = controlCentrePages(controls, controlColumns, controlLimit)
        val controlRows =
            controlPages.maxOfOrNull { qsGridRowCount(it, controlColumns, controlLimit) } ?: 0
        val tileLimit =
            qsVisibleTileRows(tiles.size, tileColumns, maxTileRows)
                .coerceAtMost(sharedRowLimit?.minus(controlRows) ?: maxTileRows)
        if (tiles.isNotEmpty() && tileLimit < 1) continue
        for (tileRows in tileLimit downTo if (tiles.isEmpty()) 0 else 1) {
            val tilePages =
                if (tiles.isEmpty()) emptyList() else tiles.chunked(tileColumns * tileRows)
            val height =
                qsGridHeight(controlRows, controlRowPx, gapPx) +
                    qsGridHeight(tileRows, tileRowPx, gapPx) +
                    (if (controlPages.size > 1) dotsGapPx + dotsPx else 0) +
                    (if (tilePages.size > 1) dotsGapPx + dotsPx else 0) +
                    (if (controls.isNotEmpty() && tiles.isNotEmpty()) gapPx else 0)
            val candidate = QsViewportPages(controlPages, controlLimit, tilePages, tileRows, height)
            if (height <= availableHeightPx) return candidate
            if (fallback == null || height < fallback.heightPx) fallback = candidate
        }
    }
    return checkNotNull(fallback)
}
