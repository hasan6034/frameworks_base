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

import android.content.ClipData
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.draganddrop.dragAndDropSource
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal data class QsEditCell(val position: QsGridPosition, val bounds: Rect)

/** The editor's list while it is being worked on, with what a drag needs to know of the screen. */
internal class ControlCentreEditState(val rules: QsEditRules, initialItems: List<QsEditItem>) {
    private val itemBounds = mutableMapOf<String, Pair<QsGridSection, Rect>>()
    private val gridCells = mutableMapOf<QsGridSection, List<QsEditCell>>()
    private val gridOrigins = mutableMapOf<QsGridSection, Offset>()
    private val _items = initialItems.toMutableStateList()
    private var dragSnapshot: List<QsEditItem>? = null
    private var dragAnchor = Offset.Zero

    val items: List<QsEditItem> = _items

    var draggedId by mutableStateOf<String?>(null)
        private set

    var draggedPosition by mutableStateOf(Offset.Unspecified)
        private set

    var resizeInProgress by mutableStateOf(false)
        private set

    val dragInProgress: Boolean
        get() = draggedId != null

    fun shows(items: List<QsEditItem>): Boolean = _items.toList() == items

    fun updateItems(items: List<QsEditItem>) {
        if (shows(items)) return
        _items.clear()
        _items.addAll(items)
        itemBounds.keys.retainAll(items.mapTo(mutableSetOf()) { it.id })
    }

    fun item(id: String): QsEditItem? = _items.firstOrNull { it.id == id }

    fun beginResize() {
        resizeInProgress = true
    }

    fun endResize() {
        resizeInProgress = false
    }

    /**
     * Returns false if [id] has gone, when the caller must not start a transfer. An aborted
     * platform transfer leaves a drag behind with no end event, which is recovered here.
     */
    fun start(id: String, anchor: Offset): Boolean {
        if (dragInProgress) cancel()
        if (item(id) == null) return false
        dragSnapshot = _items.toList()
        updateItems(rules.pinned(_items))
        val bounds = itemBounds[id]?.second
        dragAnchor =
            if (bounds != null) {
                Offset(anchor.x.coerceIn(0f, bounds.width), anchor.y.coerceIn(0f, bounds.height))
            } else {
                anchor
            }
        draggedId = id
        draggedPosition = Offset.Unspecified
        return true
    }

    fun updateItemBounds(id: String, section: QsGridSection, bounds: Rect) {
        itemBounds[id] = section to bounds
    }

    fun updateGridOrigin(section: QsGridSection, origin: Offset) {
        gridOrigins[section] = origin
    }

    fun updateGridCells(section: QsGridSection, cells: List<QsEditCell>) {
        gridCells[section] = cells
    }

    fun onMoved(offset: Offset) {
        draggedPosition = offset
    }

    fun offsetInGrid(offset: Offset, section: QsGridSection): Offset =
        offset - gridOrigins.getOrDefault(section, Offset.Zero)

    fun findItemAt(offset: Offset, section: QsGridSection): Pair<String, Rect>? {
        val local = offsetInGrid(offset, section)
        return itemBounds.entries
            .asSequence()
            .filter {
                it.key != draggedId && it.value.first == section && it.value.second.contains(local)
            }
            .map { it.key to it.value.second }
            .minByOrNull { (_, bounds) -> (bounds.center - local).getDistanceSquared() }
    }

    fun moveToSection(section: QsGridSection): Boolean {
        val id = draggedId ?: return false
        updateItems(rules.moveToSection(_items, id, section) ?: return false)
        return true
    }

    /** Only the controls have cells: the tiles are in order, so they use [moveOnto]. */
    fun moveToCell(
        offset: Offset,
        section: QsGridSection,
        layoutDirection: LayoutDirection,
    ): Boolean {
        val id = draggedId ?: return false
        val span = item(id)?.item?.span ?: return false
        val cells = gridCells[section] ?: return false
        val columns = rules.columns(section)
        val rows = rules.controlRows(_items)
        val rtl = layoutDirection == LayoutDirection.Rtl
        val local = offsetInGrid(offset, section)
        // The item's leading corner, since that is the one in the cell its position names.
        val width = itemBounds[id]?.second?.width ?: 0f
        val corner =
            Offset(
                if (rtl) local.x + width - dragAnchor.x else local.x - dragAnchor.x,
                local.y - dragAnchor.y,
            )
        val cell =
            cells
                .asSequence()
                .filter {
                    it.position.column + span.columns <= columns &&
                        it.position.row + span.rows <= rows
                }
                .minByOrNull {
                    ((if (rtl) it.bounds.topRight else it.bounds.topLeft) - corner)
                        .getDistanceSquared()
                } ?: return false
        updateItems(rules.moveToCell(_items, id, cell.position, rows) ?: return false)
        return true
    }

    fun moveOnto(targetId: String, insertAfter: Boolean?) {
        val id = draggedId ?: return
        updateItems(rules.moveOnto(_items, id, targetId, insertAfter))
    }

    fun cancel() {
        dragSnapshot?.let(::updateItems)
        dragSnapshot = null
        dragAnchor = Offset.Zero
        draggedId = null
        draggedPosition = Offset.Unspecified
    }

    fun finish(onDrop: () -> Unit) {
        if (draggedId == null) return
        dragSnapshot = null
        dragAnchor = Offset.Zero
        draggedId = null
        draggedPosition = Offset.Unspecified
        onDrop()
    }
}

/** A16's grid, reporting where its items and cells are for the drag to read. */
@Composable
internal fun ControlCentreEditGrid(
    items: List<QsLayoutItem>,
    columns: Int,
    rowHeight: Dp,
    spacing: Dp,
    minimumRows: Int,
    animateItemBounds: Boolean,
    staticItemId: String?,
    raisedItemId: String?,
    onItemBounds: (String, Rect) -> Unit,
    onCells: (List<QsEditCell>) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (QsLayoutItem) -> Unit,
) {
    val placements = remember(items, columns) { packItems(items, columns, null) }
    val scope = rememberCoroutineScope()
    val motions = remember { mutableMapOf<String, ItemMotion>() }
    Layout(
        content = {
            placements.forEach { placement ->
                key(placement.item.id) {
                    Box(
                        // The selected item's handle overhangs the items after it.
                        Modifier.zIndex(if (placement.item.id == raisedItemId) 1f else 0f)
                            .fillMaxSize()
                    ) {
                        content(placement.item)
                    }
                }
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val gap = spacing.roundToPx()
        val row = rowHeight.roundToPx()
        val available = (width - gap * (columns - 1)).coerceAtLeast(0)
        fun start(column: Int) = available * column / columns + gap * column
        fun rect(column: Int, rowIndex: Int, columnSpan: Int, rowSpan: Int): Rect {
            val left = start(column)
            val right = start(column + columnSpan) - gap
            val top = rowIndex * (row + gap)
            val bottom = top + row * rowSpan + gap * (rowSpan - 1)
            return if (layoutDirection == LayoutDirection.Rtl) {
                Rect(
                    (width - right).toFloat(),
                    top.toFloat(),
                    (width - left).toFloat(),
                    bottom.toFloat(),
                )
            } else {
                Rect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
            }
        }
        motions.keys.retainAll(placements.mapTo(mutableSetOf()) { it.item.id })
        val placed =
            measurables.mapIndexed { index, measurable ->
                val placement = placements[index]
                val id = placement.item.id
                val span = placement.item.span
                val bounds = rect(placement.column, placement.row, span.columns, span.rows)
                onItemBounds(id, bounds)
                val target =
                    Rect(Offset(start(placement.column).toFloat(), bounds.top), bounds.size)
                val now =
                    motions
                        .getOrPut(id) { ItemMotion(scope, target) }
                        .towards(target, animateItemBounds && id != staticItemId)
                val placeable =
                    measurable.measure(
                        Constraints.fixed(
                            now.width.roundToInt().coerceAtLeast(0),
                            now.height.roundToInt().coerceAtLeast(0),
                        )
                    )
                placeable to now
            }
        val rows = maxOf(placements.maxOfOrNull { it.row + it.item.span.rows } ?: 0, minimumRows)
        onCells(
            buildList {
                repeat(rows) { rowIndex ->
                    repeat(columns) { column ->
                        add(
                            QsEditCell(
                                QsGridPosition(column, rowIndex),
                                rect(column, rowIndex, 1, 1),
                            )
                        )
                    }
                }
            }
        )
        val height =
            (row * rows + gap * (rows - 1).coerceAtLeast(0)).coerceIn(
                constraints.minHeight,
                constraints.maxHeight,
            )
        layout(width, height) {
            placed.forEach { (placeable, now) ->
                placeable.placeRelative(now.left.roundToInt(), now.top.roundToInt())
            }
        }
    }
}

/**
 * An item on its way to its place in the grid. Not `animateBounds`, under whose lookahead what an
 * item composes after its first layout, such as a slider's icon, stays off the screen until the
 * item next lays out.
 */
private class ItemMotion(private val scope: CoroutineScope, private var target: Rect) {
    private val bounds = Animatable(target, Rect.VectorConverter, Rect.VisibilityThreshold)

    fun towards(target: Rect, animate: Boolean): Rect {
        if (target != this.target) {
            this.target = target
            scope.launch {
                if (animate) {
                    bounds.animateTo(
                        target,
                        spring(
                            stiffness = Spring.StiffnessMediumLow,
                            visibilityThreshold = Rect.VisibilityThreshold,
                        ),
                    )
                } else {
                    bounds.snapTo(target)
                }
            }
        }
        return if (animate) bounds.value else target
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.controlCentreDragSource(
    id: String,
    state: ControlCentreEditState,
    onDragStart: () -> Unit,
): Modifier {
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    @Suppress("DEPRECATION") // b/368361871
    return dragAndDropSource(
        block = {
            detectDragGesturesAfterLongPress(
                onDrag = { _, _ -> },
                onDragStart = start@{ anchor ->
                        // Not onDragCancel = cancel: a successful transfer cancels the pointer into
                        // the platform drag, and the drag must carry on. onDragEnd only runs when
                        // the gesture ends before a session starts.
                        if (!state.start(id, anchor)) return@start
                        currentOnDragStart()
                        startTransfer(
                            DragAndDropTransferData(
                                ClipData(DRAG_LABEL, arrayOf(DRAG_MIME_TYPE), ClipData.Item(id)),
                                flags = View.DRAG_FLAG_OPAQUE,
                            )
                        )
                    },
                onDragEnd = state::cancel,
            )
        }
    )
}

@Composable
internal fun Modifier.controlCentreDropTarget(
    state: ControlCentreEditState,
    section: QsGridSection,
    onDrop: () -> Unit,
): Modifier {
    val currentOnDrop by rememberUpdatedState(onDrop)
    val layoutDirection = LocalLayoutDirection.current
    val target =
        remember(state, section, layoutDirection) {
            object : DragAndDropTarget {
                override fun onMoved(event: DragAndDropEvent) {
                    val dragEvent = event.toAndroidDragEvent()
                    val offset = Offset(dragEvent.x, dragEvent.y)
                    state.onMoved(offset)
                    if (!state.moveToSection(section)) return
                    if (state.moveToCell(offset, section, layoutDirection)) return
                    val (id, bounds) = state.findItemAt(offset, section) ?: return
                    state.moveOnto(
                        id,
                        insertAfter(
                            bounds,
                            state.item(id)?.item?.span,
                            state.offsetInGrid(offset, section),
                            layoutDirection,
                        ),
                    )
                }

                override fun onDrop(event: DragAndDropEvent): Boolean {
                    state.finish(currentOnDrop)
                    return true
                }

                override fun onEnded(event: DragAndDropEvent) {
                    state.finish(currentOnDrop)
                }
            }
        }
    return dragAndDropTarget(
        shouldStartDragAndDrop = { DRAG_MIME_TYPE in it.mimeTypes() },
        target = target,
    )
}

@Composable
internal fun ControlCentreDragAutoScroll(
    state: ControlCentreEditState,
    scrollState: ScrollState,
    viewportBounds: Rect,
) {
    val scrollTarget by
        remember(state, scrollState, viewportBounds) {
            derivedStateOf {
                val position = state.draggedPosition
                when {
                    !state.dragInProgress || !position.isSpecified || viewportBounds.isEmpty -> null
                    position.y < viewportBounds.top + AUTO_SCROLL_DISTANCE &&
                        scrollState.value > 0 -> 0
                    position.y > viewportBounds.bottom - AUTO_SCROLL_DISTANCE &&
                        scrollState.value < scrollState.maxValue -> scrollState.maxValue
                    else -> null
                }
            }
        }
    LaunchedEffect(scrollTarget) {
        scrollTarget?.let { target ->
            val duration = (abs(target - scrollState.value) * AUTO_SCROLL_SPEED).coerceAtLeast(1)
            scrollState.animateScrollTo(
                target,
                animationSpec = tween(durationMillis = duration, easing = LinearEasing),
            )
        }
    }
}

private fun insertAfter(
    bounds: Rect,
    span: QsSpan?,
    offset: Offset,
    layoutDirection: LayoutDirection,
): Boolean? {
    span ?: return null
    return when {
        span.rows > 1 -> offset.y > bounds.center.y
        span.columns > 1 ->
            if (layoutDirection == LayoutDirection.Ltr) {
                offset.x > bounds.center.x
            } else {
                offset.x < bounds.center.x
            }
        else -> null
    }
}

private const val DRAG_LABEL = "qs_layout_item"
private const val DRAG_MIME_TYPE = "qslayout/item"
private const val AUTO_SCROLL_DISTANCE = 100
private const val AUTO_SCROLL_SPEED = 2
