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

import androidx.compose.material.icons.filled.Call
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.shared.*
import com.android.systemui.animation.ActivityTransitionAnimator
import com.android.systemui.animation.DialogCuj
import com.android.systemui.animation.DialogTransitionAnimator
import com.android.systemui.animation.Expandable
import com.android.systemui.animation.TransitionSource
import com.android.systemui.res.R
import com.android.systemui.statusbar.chips.ui.model.OngoingActivityChipModel
import kotlinx.coroutines.delay

/**
 * No view to animate from. A17's Expandable needs a source (it throws without one while dynamic
 * target resolution is off), so give it one that offers no transition: the action runs plainly.
 */
private val NoOpExpandable =
    Expandable(
        object : TransitionSource {
            override var isSourceVisible: Boolean = true
            override var onSourceVisibilityChanged: (Boolean) -> Unit = {}

            override fun dialogTransitionController(
                cuj: DialogCuj?
            ): DialogTransitionAnimator.Controller? = null

            override fun activityTransitionController(
                launchCujType: Int?,
                cookie: ActivityTransitionAnimator.TransitionCookie?,
                component: android.content.ComponentName?,
                returnCujType: Int?,
                isEphemeral: Boolean,
            ): ActivityTransitionAnimator.Controller? = null
        }
    )

@Composable
internal fun AospChipExpanded(
    event: IslandEvent.AospChip,
    interactor: IslandActions,
) {
    when (event.active.key) {
        "ScreenRecord" -> ScreenRecordChipExpanded(event, interactor)
        "CastToOtherDevice" ->
            ProjectionChipExpanded(event, Icons.Filled.Cast, BlueAccent, interactor)
        "ShareToApp" ->
            ProjectionChipExpanded(event, Icons.Filled.ScreenShare, OrangeAccent, interactor)
        else -> {
            if (event.active.key.startsWith("callChip-")) {
                CallChipExpanded(event, interactor)
            }
        }
    }
}

@Composable
private fun ScreenRecordChipExpanded(
    event: IslandEvent.AospChip,
    interactor: IslandActions,
) {
    val accent = RedAccent
    val content = event.active.content
    val isCountdown = content is OngoingActivityChipModel.Content.Countdown

    // Timer for active recording
    val timerContent = content as? OngoingActivityChipModel.Content.Timer
    var elapsedMs by remember(timerContent?.startTimeMs) {
        val start = timerContent?.startTimeMs ?: 0L
        mutableLongStateOf(
            if (start > 0L) (SystemClock.elapsedRealtime() - start).coerceAtLeast(0L) else 0L
        )
    }
    LaunchedEffect(timerContent?.startTimeMs) {
        if (timerContent != null) {
            while (true) {
                delay(1000)
                elapsedMs = (SystemClock.elapsedRealtime() - timerContent.startTimeMs)
                    .coerceAtLeast(0L)
            }
        }
    }

    HeroCard(
        accent = accent,
        value =
            if (content is OngoingActivityChipModel.Content.Countdown) "${content.secondsUntilStarted}"
            else formatElapsedTime(elapsedMs),
        counts = true,
        leading = if (isCountdown) null else ({ LiveDot(accent, animated = true, size = 22.dp) }),
        actions = {
            if (!isCountdown) {
                RoundAction(
                    Icons.Filled.Stop,
                    stringResource(R.string.screenrecord_stop_label),
                    fill = accent,
                    iconSize = 26.dp,
                ) {
                    interactor.stopScreenRecording()
                    interactor.collapseIsland()
                }
            }
        },
    )
}

/** The screen going somewhere else: to another device, or into an app. */
@Composable
private fun ProjectionChipExpanded(
    event: IslandEvent.AospChip,
    icon: ImageVector,
    accent: Color,
    interactor: IslandActions,
) {
    val text = (event.active.content as? OngoingActivityChipModel.Content.Text)?.text ?: ""
    ExpandedCardLayout(
        accentColor = accent,
        icon = { glyph -> Icon(icon, null, tint = glyph, modifier = Modifier.size(22.dp)) },
        title = {
            Text(
                stringResource(R.string.quick_settings_cast_title),
                color = OnCardText,
                style = CardTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (text.isNotEmpty()) StatusChip(text)
        },
        trailing = {
            RoundAction(
                Icons.Filled.Stop,
                stringResource(R.string.screenrecord_stop_label),
                fill = RedAccent,
            ) {
                val behavior = event.active.clickBehavior
                if (behavior is OngoingActivityChipModel.ClickBehavior.ExpandAction) {
                    behavior.onClick(NoOpExpandable)
                }
                interactor.collapseIsland()
            }
        },
    )
}

@Composable
private fun CallChipExpanded(
    event: IslandEvent.AospChip,
    interactor: IslandActions,
) {
    val accent = GreenAccent
    val content = event.active.content

    val timerContent = content as? OngoingActivityChipModel.Content.Timer
    var elapsedMs by remember(timerContent?.startTimeMs) {
        val start = timerContent?.startTimeMs ?: 0L
        mutableLongStateOf(
            if (start > 0L) (SystemClock.elapsedRealtime() - start).coerceAtLeast(0L) else 0L
        )
    }
    LaunchedEffect(timerContent?.startTimeMs) {
        if (timerContent != null) {
            while (true) {
                delay(1000)
                elapsedMs = (SystemClock.elapsedRealtime() - timerContent.startTimeMs)
                    .coerceAtLeast(0L)
            }
        }
    }

    val text = (content as? OngoingActivityChipModel.Content.Text)?.text ?: ""
    val call = stringResource(R.string.ax_dynamic_bar_call)

    if (timerContent != null) {
        HeroCard(
            accent = accent,
            value = formatElapsedTime(elapsedMs),
            counts = true,
            leading = { HeroIcon(Icons.Filled.Call, accent) },
        )
    } else {
        ExpandedCardLayout(
            accentColor = accent,
            icon = { glyph ->
                Icon(Icons.Filled.Call, null, tint = glyph, modifier = Modifier.size(22.dp))
            },
            title = {
                Text(call, color = OnCardText, style = CardTitle, maxLines = 1)
                if (text.isNotEmpty()) StatusChip(text)
            },
        )
    }
}
