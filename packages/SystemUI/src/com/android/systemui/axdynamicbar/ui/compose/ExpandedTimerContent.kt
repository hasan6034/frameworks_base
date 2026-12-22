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

package com.android.systemui.axdynamicbar.ui.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.shared.IslandActions
import com.android.systemui.axdynamicbar.shared.*
import com.android.systemui.res.R
import kotlinx.coroutines.delay
import com.android.systemui.alpha.theme.AlphaColors

/** What is left on [event], ticking; a paused timer stands still, null if at an unknown time. */
@Composable
internal fun timerCount(event: IslandEvent.Timer): Long? {
    if (event.isPaused) return event.pausedMs
    fun left() = (event.endTimeMs - System.currentTimeMillis()).coerceAtLeast(0L)
    var remainingMs by remember(event.endTimeMs) { mutableLongStateOf(left()) }
    LaunchedEffect(event.endTimeMs) {
        while (remainingMs > 0L) {
            delay(500)
            remainingMs = left()
        }
    }
    return remainingMs
}

/** The time on [event], ticking; a paused stopwatch stands still, null if at an unknown time. */
@Composable
internal fun stopwatchCount(event: IslandEvent.Stopwatch, tickMs: Long = 200L): Long? {
    if (!event.isRunning) return event.pausedMs
    fun elapsed() = (System.currentTimeMillis() - event.startTimeMs).coerceAtLeast(0L)
    var elapsedMs by remember(event.startTimeMs) { mutableLongStateOf(elapsed()) }
    LaunchedEffect(event.startTimeMs) {
        while (true) {
            delay(tickMs)
            elapsedMs = elapsed()
        }
    }
    return elapsedMs
}

/** The word "Paused" stands in only for a paused time nobody told us. */
@Composable
internal fun timerText(count: Long?): String =
    count?.let { formatCountdownLong(it) } ?: stringResource(R.string.ax_dynamic_bar_paused)

@Composable
internal fun stopwatchText(count: Long?): String =
    count?.let { formatStopwatch(it) } ?: stringResource(R.string.ax_dynamic_bar_paused)

/** Marks a paused count, unless Clock's own [label] above it already says so. */
@Composable
private fun PausedChip(label: String) {
    val paused = stringResource(R.string.ax_dynamic_bar_paused)
    if (!saysPaused(label, paused)) StatusChip(paused, SubtleGray)
}

@Composable
internal fun TimerExpanded(event: IslandEvent.Timer, interactor: IslandActions) {
    val context = LocalContext.current
    val style = eventStyleFor(event)
    val totalMs = event.originalDurationMs.takeIf { it > 0L } ?: 1L
    val count = timerCount(event)
    val progress = (count ?: 0L).toFloat() / totalMs

    ExpandedCardLayout(
        accentColor = style.accent,
        icon = { glyph ->
            // Ring and glyph both ride the plate, so they take its content colour: the accent that
            // used to draw them is now the fill underneath and would be invisible against itself.
            Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(44.dp)) {
                    drawArc(
                        color = glyph.copy(alpha = AlphaTrack),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                        topLeft = Offset.Zero,
                        size = Size(size.width, size.height),
                    )
                    drawArc(
                        color = glyph,
                        startAngle = -90f,
                        sweepAngle = 360f * progress.coerceIn(0f, 1f),
                        useCenter = false,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                        topLeft = Offset.Zero,
                        size = Size(size.width, size.height),
                    )
                }
                style.icon?.let { Icon(it, null, tint = glyph, modifier = Modifier.size(22.dp)) }
            }
        },
        title = {
            Text(event.label.ifEmpty { stringResource(style.labelRes) }, color = SubtleGray, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (event.endTimeMs > 0L || event.pausedMs != null) {
                Text(
                    timerText(count),
                    color = if (event.isPaused) SubtleGray else style.accent,
                    style = MaterialTheme.typography.headlineMedium,
                )
            } else {
                Text(
                    stringResource(if (event.isPaused) R.string.ax_dynamic_bar_paused else R.string.ax_dynamic_bar_running),
                    color = if (event.isPaused) SubtleGray else style.accent,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        },
        trailing = { if (event.isPaused && count != null) PausedChip(event.label) },
        actions = {
            if (event.actions.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SpaceMd),
                ) {
                    event.actions.forEach { notifAction ->
                        ActionChip(
                            label = notifAction.label.toString(),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                try {
                                    notifAction.action.actionIntent?.sendWithBal(context)
                                } catch (_: Exception) {}
                            },
                        )
                    }
                }
            } else {
                ActionChip(
                    label = stringResource(R.string.ax_dynamic_bar_dismiss),
                    icon = Icons.Filled.Close,
                    color = AlphaColors.onAccentColor,
                    bg = style.accent,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { interactor.dismissEvent(event) },
                )
            }
        },
    )
}

@Composable
internal fun StopwatchExpanded(event: IslandEvent.Stopwatch, interactor: IslandActions) {
    val context = LocalContext.current
    val style = eventStyleFor(event)
    val count = stopwatchCount(event, tickMs = 100L)

    ExpandedCardLayout(
        accentColor = style.accent,
        icon = { glyph ->
            if (event.isRunning) {
                PulsingDot(
                    color = glyph,
                    size = 28.dp,
                    minAlpha = AlphaColors.DbStackCard.pulseMinAlpha,
                )
            } else {
                style.icon?.let { Icon(it, null, tint = glyph, modifier = Modifier.size(22.dp)) }
            }
        },
        title = {
            Text(event.label.ifEmpty { stringResource(style.labelRes) }, color = SubtleGray, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stopwatchText(count),
                color = if (event.isRunning) style.accent else SubtleGray,
                style = MaterialTheme.typography.headlineMedium,
            )
        },
        trailing = { if (!event.isRunning && count != null) PausedChip(event.label) },
        actions = {
            if (event.actions.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SpaceMd),
                ) {
                    event.actions.forEach { notifAction ->
                        ActionChip(
                            label = notifAction.label.toString(),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                try {
                                    notifAction.action.actionIntent?.sendWithBal(context)
                                } catch (_: Exception) {}
                            },
                        )
                    }
                }
            } else {
                ActionChip(
                    label = stringResource(R.string.ax_dynamic_bar_dismiss),
                    icon = Icons.Filled.Close,
                    color = AlphaColors.onAccentColor,
                    bg = style.accent,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { interactor.dismissEvent(event) },
                )
            }
        },
    )
}

@Composable
internal fun RowScope.CompactTimerRow(event: IslandEvent.Timer) {
    val count = timerCount(event)
    val style = eventStyleFor(event)
    Box(
        modifier =
            Modifier.size(SizeCompactIcon).clip(ShapeCompact).background(style.accent),
        contentAlignment = Alignment.Center,
    ) {
        style.icon?.let { Icon(it, null, tint = AlphaColors.onAccentColor, modifier = Modifier.size(18.dp)) }
    }
    Spacer(Modifier.width(SpaceLg))
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SpaceXxs)) {
        if (event.label.isNotEmpty())
            Text(
                event.label,
                color = SubtleGray,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        if (event.endTimeMs > 0L || event.pausedMs != null) {
            Text(
                timerText(count),
                color = if (event.isPaused) SubtleGray else style.accent,
                style = TsMono.copy(fontSize = 13.sp),
            )
        } else {
            Text(stringResource(if (event.isPaused) R.string.ax_dynamic_bar_paused else R.string.ax_dynamic_bar_running), color = style.accent, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
internal fun RowScope.CompactStopwatchRow(event: IslandEvent.Stopwatch) {
    val count = stopwatchCount(event)
    val style = eventStyleFor(event)
    Box(
        modifier =
            Modifier.size(SizeCompactIcon).clip(ShapeCompact).background(style.accent),
        contentAlignment = Alignment.Center,
    ) {
        if (event.isRunning) PulsingDot(color = style.accent, size = 18.dp)
        else style.icon?.let { Icon(it, null, tint = AlphaColors.onAccentColor, modifier = Modifier.size(18.dp)) }
    }
    Spacer(Modifier.width(SpaceLg))
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SpaceXxs)) {
        Text(
            event.label.ifEmpty { stringResource(style.labelRes) },
            color = SubtleGray,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            stopwatchText(count),
            color = if (event.isRunning) style.accent else SubtleGray,
            style = TsMono.copy(fontSize = 13.sp),
        )
    }
}
