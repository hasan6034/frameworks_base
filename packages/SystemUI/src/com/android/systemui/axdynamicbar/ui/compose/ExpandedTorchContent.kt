package com.android.systemui.axdynamicbar.ui.compose

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.platform.LocalView
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.foundation.layout.height
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.systemui.axdynamicbar.shared.IslandActions
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.shared.*
import com.android.systemui.res.R

@Composable
internal fun RowScope.TorchPill(event: IslandEvent.Torch) {
    val style = eventStyleFor(event)
    style.icon?.let { Icon(it, null, tint = style.accent, modifier = Modifier.size(15.dp)) }
    Spacer(Modifier.width(SpaceSm))
    Text(stringResource(style.labelRes), color = OnCardText, style = PillPrimary)
    if (event.supportsLevel) {
        Spacer(Modifier.width(SpaceSm))
        val pct = (event.level.toFloat() / event.maxLevel * 100).toInt()
        Text("$pct%", color = style.accent, style = PillAccent)
    }
}

private val TorchBarHeight = 16.dp
private val TorchBarTouchHeight = 40.dp

/** How bright the torch is, a bar to change that, and a button that turns it off. */
@Composable
internal fun TorchExpanded(event: IslandEvent.Torch, interactor: IslandActions) {
    var dragged by remember { mutableStateOf<Int?>(null) }
    var isDragging by remember { mutableStateOf(false) }
    // What was dragged to stands until the torch says the same.
    LaunchedEffect(event.level) { if (!isDragging) dragged = null }
    val level = dragged ?: event.level
    val accent = eventStyleFor(event).accent
    val name = stringResource(R.string.ax_dynamic_bar_flashlight)
    val view = LocalView.current
    // Held while the bar is dragged, or the card would be swiped away and the torch with it.
    val swipeLock = LocalDismissSwipeLock.current
    DisposableEffect(swipeLock) { onDispose { swipeLock.value = false } }
    HeroCard(
        accent = accent,
        value =
            if (event.supportsLevel) "${level * 100 / event.maxLevel}"
            else stringResource(R.string.ax_dynamic_bar_on),
        unit = "%".takeIf { event.supportsLevel },
        leading = { HeroIcon(Icons.Filled.FlashlightOn, accent) },
        actions = {
            RoundAction(Icons.Filled.PowerSettingsNew, stringResource(R.string.ax_dynamic_bar_turn_off)) {
                interactor.toggleTorch()
            }
        },
        footer =
            if (!event.supportsLevel) null
            else ({
                val fill by rememberCardFill()
                Box(
                    Modifier.fillMaxWidth()
                        .height(TorchBarTouchHeight)
                        .mediaScrubGesture(
                            // The gesture works in fractions; it only needs to know there is a range.
                            durationMs = event.maxLevel.toLong(),
                            inset = 0.dp,
                            onScrub = {
                                isDragging = true
                                swipeLock.value = true
                                val to = levelAt(it, event.maxLevel)
                                if (to != dragged) {
                                    dragged = to
                                    interactor.setTorchLevelTemporary(to)
                                    view.performHapticFeedback(
                                        HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
                                    )
                                }
                            },
                            onFinished = {
                                isDragging = false
                                swipeLock.value = false
                                interactor.setTorchLevel(levelAt(it, event.maxLevel))
                            },
                            onCancel = {
                                isDragging = false
                                swipeLock.value = false
                                dragged?.let(interactor::setTorchLevel)
                            },
                        )
                        .semantics {
                            contentDescription = name
                            progressBarRangeInfo =
                                ProgressBarRangeInfo(level.toFloat(), 1f..event.maxLevel.toFloat())
                            setProgress {
                                interactor.setTorchLevel(it.roundToInt().coerceIn(1, event.maxLevel))
                                true
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    FillBar(level.toFloat() / event.maxLevel * fill, accent, height = TorchBarHeight)
                }
            }),
    )
}

@Composable
internal fun RowScope.CompactTorchRow(event: IslandEvent.Torch) {
    val style = eventStyleFor(event)
    style.icon?.let { Icon(it, null, tint = style.accent, modifier = Modifier.size(SpaceXxl)) }
    Spacer(Modifier.width(SpaceSm))
    Text(
        stringResource(style.labelRes),
        color = SubtleGray,
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1,
        modifier = Modifier.weight(1f),
    )
    if (event.supportsLevel) {
        val pct = (event.level.toFloat() / event.maxLevel * 100).toInt()
        Text("$pct%", color = style.accent, style = PillAccent)
    } else {
        Text(stringResource(R.string.ax_dynamic_bar_on), color = style.accent, style = PillAccent)
    }
}

