/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.settingslib.spa.widget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.settingslib.spa.framework.theme.LocalSettingsStyle
import com.android.settingslib.spa.framework.theme.SettingsSpace
import com.android.settingslib.spa.framework.theme.SettingsStyle
import com.android.settingslib.spa.framework.theme.channelLane
import com.android.settingslib.spa.framework.theme.VariationSurface
import com.android.settingslib.spa.framework.theme.drawSurface
import com.android.settingslib.spa.framework.theme.hasVariationSurfaces
import com.android.settingslib.spa.framework.theme.rememberSurfaceDrawable
import com.android.settingslib.spa.framework.theme.variationDraws
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.roundToInt

/** Eager categories observe every composed row, including mixed and dynamically hidden rows. */
internal class ChannelGroup {
    val icons = mutableStateMapOf<Any, Boolean>()
    val bounds = mutableStateMapOf<Any, Rect>()
    private val rows = mutableMapOf<Any, LayoutCoordinates>()
    var coordinates: LayoutCoordinates? = null

    fun position(token: Any, row: LayoutCoordinates) {
        rows[token] = row
        updateBounds()
    }

    fun remove(token: Any) {
        rows.remove(token)
        icons.remove(token)
        bounds.remove(token)
    }

    fun updateBounds() {
        val parent = coordinates ?: return
        if (!parent.isAttached) return
        for ((token, row) in rows) if (row.isAttached) {
            val rect = parent.localBoundingBoxOf(row, clipBounds = false)
            if (bounds[token] != rect) bounds[token] = rect
        }
    }

    val hasIcons: Boolean
        get() = icons.values.any { it }
}

internal val LocalChannelGroup = staticCompositionLocalOf<ChannelGroup?> { null }
internal val LocalChannelLane = staticCompositionLocalOf<Boolean?> { null }

/**
 * A preference in a native row of a native Channel group: its row takes the group's icon
 * [lane], as in a [ChannelCategory], and leaves the face and the line to the native row.
 */
@Composable
fun ChannelHostedRow(lane: Boolean, content: @Composable () -> Unit) {
    if (!LocalSettingsStyle.current.channel) return content()
    CompositionLocalProvider(
        LocalIsInCategory provides true,
        LocalChannelLane provides lane,
        content = content,
    )
}

/** Register only real row changes; equal reports cannot cause a recompose or idle redraw loop. */
@Composable
internal fun channelRow(icon: Boolean): Modifier {
    val group = LocalChannelGroup.current ?: return Modifier
    val token = remember { Any() }
    SideEffect { if (group.icons[token] != icon) group.icons[token] = icon }
    DisposableEffect(group, token) { onDispose { group.remove(token) } }
    return Modifier.onGloballyPositioned { row -> group.position(token, row) }
}

@Composable
internal fun ChannelCategory(
    title: String?,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val group = remember { ChannelGroup() }
    val style = LocalSettingsStyle.current
    val card = variationCard(style)
    val divider = variationDivider(style)
    var hasContent by remember { mutableStateOf(false) }
    Column(
        Modifier.padding(horizontal = SettingsSpace.small1, vertical = SettingsSpace.extraSmall4)
    ) {
        if (!title.isNullOrEmpty() && hasContent) CategoryTitle(title)
        Column(
            modifier
                .fillMaxWidth()
                .onGloballyPositioned {
                    group.coordinates = it
                    group.updateBounds()
                    hasContent = it.size.height > 0
                }
                .then(if (style.filament) Modifier else Modifier.clip(RoundedCornerShape(style.groupRadius)))
                .then(
                    if (card != null) Modifier.drawBehind { drawSurface(card, true, null) }
                    else Modifier.background(style.groupFill).drawBehind {
                        if (style.filament) {
                            val rows = group.bounds.values.filter { it.height > 0 }.sortedBy { it.top }
                            val top = if (group.hasIcons) rows.firstOrNull()?.center?.y ?: 0f else 0f
                            val bottom = if (group.hasIcons) rows.lastOrNull()?.center?.y ?: size.height else size.height
                            drawFilament(style, group.hasIcons, top, bottom)
                        } else drawLane(style, group.hasIcons)
                    }
                )
                .drawWithContent {
                    drawContent()
                    // The group owns all dividers. No first-row line or rule through the icon lane.
                    val rows = group.bounds.values.filter { it.height > 0 }.sortedBy { it.top }
                    for (row in rows.dropLast(1)) {
                        if (divider != null) drawVariationDivider(style, divider, group.hasIcons, row.bottom)
                        else drawDivider(style, group.hasIcons, row.bottom)
                    }
                }
        ) {
            CompositionLocalProvider(
                LocalIsInCategory provides true,
                LocalChannelGroup provides group,
                LocalChannelLane provides null,
            ) {
                content()
            }
        }
    }
}

/** Lazy metadata comes from the complete data set, never from the visible/recycled rows. */
@Composable
internal fun ChannelCategorySegment(
    first: Boolean,
    last: Boolean,
    hasIcons: Boolean,
    content: @Composable BoxScope.() -> Unit,
) {
    val style = LocalSettingsStyle.current
    val top = if (first) style.groupRadius else 0.dp
    val bottom = if (last) style.groupRadius else 0.dp
    val card = variationCard(style)
    val divider = variationDivider(style)
    val place = when {
        first && last -> android.R.attr.state_single
        first -> android.R.attr.state_first
        last -> android.R.attr.state_last
        else -> android.R.attr.state_middle
    }
    Box(
        Modifier.fillMaxWidth()
            .then(if (style.filament) Modifier else Modifier.clip(RoundedCornerShape(top, top, bottom, bottom)))
            .then(
                if (card != null) {
                    Modifier.drawBehind { drawSurface(card, true, null, place = place) }
                } else Modifier.background(style.groupFill).drawBehind {
                    if (style.filament) drawFilament(style, hasIcons,
                        if (first && hasIcons) size.height / 2 else 0f,
                        if (last && hasIcons) size.height / 2 else size.height)
                    else drawLane(style, hasIcons)
                }
            )
            .drawWithContent {
                drawContent()
                if (!last) {
                    if (divider != null) drawVariationDivider(style, divider, hasIcons, size.height)
                    else drawDivider(style, hasIcons, size.height)
                }
            }
    ) {
        CompositionLocalProvider(
            LocalIsInCategory provides true,
            LocalChannelGroup provides null,
            LocalChannelLane provides hasIcons,
        ) {
            content()
        }
    }
}

internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLane(
    style: SettingsStyle,
    icons: Boolean,
) {
    val width =
        (if (icons) style.channelLaneWidth else style.channelBandWidth)
            .toPx()
            .coerceAtMost(size.width)
    val color =
        channelLane(style.groupFill, style.accent, style.summary, style.channelContrastFloor)
    drawRect(
        color,
        Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f, 0f),
        Size(width, size.height),
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDivider(
    style: SettingsStyle,
    icons: Boolean,
    bottom: Float,
) {
    val start =
        (if (icons) style.channelLaneWidth else style.channelBandWidth).toPx() +
            style.channelContentGap.toPx()
    val end = size.width - style.channelContentGap.toPx()
    if (end <= start) return
    val rtl = layoutDirection == LayoutDirection.Rtl
    val y = bottom - 0.5.dp.toPx()
    drawLine(
        style.groupLine,
        Offset(if (rtl) size.width - start else start, y),
        Offset(if (rtl) size.width - end else end, y),
        strokeWidth = 1.dp.toPx(),
    )
}

/** The variation's card: it replaces the group's face, its lane and its filament. */
@Composable
private fun variationCard(style: SettingsStyle): Drawable? =
    if (style.hasVariationSurfaces) rememberSurfaceDrawable(VariationSurface.Card, style.variation)
    else null

@Composable
private fun variationDivider(style: SettingsStyle): Drawable? =
    if (style.variationDraws(VariationSurface.Divider)) {
        rememberSurfaceDrawable(VariationSurface.Divider, style.variation)
    } else null

/** The variation's divider where [drawDivider] would draw the style's: Lit well's is 3dp. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawVariationDivider(
    style: SettingsStyle,
    divider: Drawable,
    icons: Boolean,
    bottom: Float,
) {
    val start =
        (if (icons) style.channelLaneWidth else style.channelBandWidth).toPx() +
            style.channelContentGap.toPx()
    val end = size.width - style.channelContentGap.toPx()
    if (end <= start) return
    val height = (if (style.variation == 51) 3.dp else 1.dp).toPx().roundToInt()
    val rtl = layoutDirection == LayoutDirection.Rtl
    translate(left = if (rtl) size.width - end else start, top = bottom - height) {
        divider.setBounds(0, 0, (end - start).roundToInt(), height)
        divider.setState(intArrayOf(android.R.attr.state_enabled))
        divider.draw(drawContext.canvas.nativeCanvas)
    }
}

/** One shared line; each real icon slot paints its page-colored interruption above it. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFilament(
    style: SettingsStyle, icons: Boolean, top: Float, bottom: Float,
) {
    val lane = (if (icons) style.channelLaneWidth else style.channelBandWidth).toPx()
    val x = if (layoutDirection == LayoutDirection.Rtl) size.width - lane / 2 else lane / 2
    drawLine(style.groupLine, Offset(x, top), Offset(x, bottom), strokeWidth = 1.dp.toPx())
}
