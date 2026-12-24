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

import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalConfiguration
import android.icu.util.MeasureUnit
import android.icu.util.Measure
import android.icu.text.MeasureFormat.FormatWidth
import android.icu.text.MeasureFormat
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.ui.graphics.Color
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

/** The name someone gave this timer or stopwatch; null for Clock's own ("5dk Zamanlayıcı"). */
@Composable
internal fun chosenName(label: String): String? {
    val locale = LocalConfiguration.current.locales[0]
    val words =
        listOf(
            stringResource(R.string.ax_dynamic_bar_timer),
            stringResource(R.string.ax_dynamic_bar_stopwatch),
            stringResource(R.string.ax_dynamic_bar_paused),
            stringResource(R.string.ax_dynamic_bar_running),
        )
    return remember(label, locale, words) { givenName(label, words + durationWords(locale)) }
}

/** How [locale] writes hours, minutes and seconds, short and long. */
private fun durationWords(locale: java.util.Locale): List<String> =
    listOf(FormatWidth.WIDE, FormatWidth.SHORT, FormatWidth.NARROW).flatMap { width ->
        val format = MeasureFormat.getInstance(locale, width)
        listOf(MeasureUnit.HOUR, MeasureUnit.MINUTE, MeasureUnit.SECOND).flatMap { unit ->
            listOf(1, 5).map { format.formatMeasures(Measure(it, unit)) }
        }
    }

/**
 * Clock's buttons, the one that starts and pauses last, at the thumb. A lone button resets every
 * timer there is, so it says so in words below instead: see [clockButton].
 */
@Composable
private fun RowScope.ClockActions(
    actions: List<IslandEvent.NotificationAction>,
    isPaused: Boolean,
    isTimer: Boolean,
    accent: Color,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    if (actions.isEmpty()) {
        RoundAction(Icons.Filled.Close, stringResource(R.string.ax_dynamic_bar_dismiss), onClick = onDismiss)
    }
    if (actions.size < 2) return
    actions.indices.reversed().forEach { index ->
        val action = actions[index]
        val label = action.label.toString()
        val kind = clockButton(index, actions.size, isPaused, isTimer)
        val runs = kind == ClockButton.PAUSE
        // One button, whichever of the two it is now: it turns from one into the other.
        key(if (runs || kind == ClockButton.RESUME) ClockButton.PAUSE else kind) {
            when (kind) {
                ClockButton.PAUSE,
                ClockButton.RESUME ->
                    RoundAction(null, label, fill = accent, playing = runs) { action.send(context) }
                ClockButton.RESET ->
                    RoundAction(Icons.Filled.RestartAlt, label) { action.send(context) }
                ClockButton.LAP -> RoundAction(Icons.Filled.Flag, label) { action.send(context) }
                ClockButton.ADD_MINUTE ->
                    RoundAction(null, label, text = "+1") { action.send(context) }
            }
        }
    }
}

@Composable
internal fun TimerExpanded(event: IslandEvent.Timer, interactor: IslandActions) {
    val context = LocalContext.current
    val style = eventStyleFor(event)
    val count = timerCount(event)
    val hasTime = event.endTimeMs > 0L || event.pausedMs != null

    HeroCard(
        label = chosenName(event.label),
        accent = style.accent,
        value =
            when {
                hasTime -> timerText(count)
                event.isPaused -> stringResource(R.string.ax_dynamic_bar_paused)
                else -> stringResource(R.string.ax_dynamic_bar_running)
            },
        counts = hasTime && count != null,
        dimmed = event.isPaused,
        actions = {
            ClockActions(event.actions, event.isPaused, isTimer = true, style.accent) {
                interactor.dismissEvent(event)
            }
        },
        footer =
            if (event.actions.size != 1) null
            else ({ NamedActions(event.actions) { it.send(context) } }),
    )
}

@Composable
internal fun StopwatchExpanded(event: IslandEvent.Stopwatch, interactor: IslandActions) {
    val context = LocalContext.current
    val style = eventStyleFor(event)
    val count = stopwatchCount(event, tickMs = 100L)
    // Clock names a running stopwatch after its lap, which belongs beside the time.
    val name = chosenName(event.label)
    val lapWord = stringResource(R.string.ax_dynamic_bar_lap, event.lapNumber ?: 1)
    val isLap = name != null && givenName(name, listOf(lapWord)) == null
    HeroCard(
        label = name.takeUnless { isLap },
        accent = style.accent,
        value = stopwatchText(count),
        counts = count != null,
        aside = lapWord.takeIf { event.lapNumber != null } ?: name.takeIf { isLap },
        dimmed = !event.isRunning,
        actions = {
            ClockActions(event.actions, !event.isRunning, isTimer = false, style.accent) {
                interactor.dismissEvent(event)
            }
        },
        footer =
            if (event.actions.size != 1) null
            else ({ NamedActions(event.actions) { it.send(context) } }),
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
