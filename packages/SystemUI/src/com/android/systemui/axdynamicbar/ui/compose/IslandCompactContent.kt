/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.ui.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.shared.PillPrimary
import com.android.systemui.axdynamicbar.shared.chipAccentColorFor
import com.android.systemui.axdynamicbar.shared.displayLevel
import com.android.systemui.axdynamicbar.shared.displayMode
import com.android.systemui.axdynamicbar.shared.displayTimeRemaining
import com.android.systemui.axdynamicbar.shared.iconKeyFor
import com.android.systemui.axdynamicbar.shared.textKeyFor

/** Text and glyphs on the island's black body. */
internal val IslandContent = Color.White

/**
 * The compact pill's insides: the event's icon on the left wing, its short text on the right
 * wing, and nothing over the camera. Both wings have the same [wing] width, so the pill stays
 * centred on the hole; text that does not fit scrolls once instead of widening the pill.
 */
@Composable
internal fun IslandCompactContent(
    event: IslandEvent,
    notificationCount: Int,
    wing: Dp,
    hole: Dp,
    progress: Float?,
    modifier: Modifier = Modifier,
) {
    val accent = chipAccentColorFor(event)
    Row(
        modifier = modifier.fillMaxHeight().islandProgress(progress, accent),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(wing).padding(start = 6.dp), contentAlignment = Alignment.CenterStart) {
            AnimatedContent(
                targetState = event,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                contentKey = { iconKeyFor(it) },
                label = "island_left_wing",
            ) { e ->
                PillEventIcon(e, tint = chipAccentColorFor(e))
            }
        }
        Spacer(Modifier.width(hole))
        Box(Modifier.width(wing).padding(end = 6.dp), contentAlignment = Alignment.CenterEnd) {
            AnimatedContent(
                targetState = event,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                contentKey = { textKeyFor(it) },
                label = "island_right_wing",
            ) { e ->
                IslandWingText(e, notificationCount, maxWidth = wing - 6.dp)
            }
        }
    }
}

@Composable
private fun IslandWingText(event: IslandEvent, notificationCount: Int, maxWidth: Dp) {
    val textModifier = Modifier.width(maxWidth).basicMarquee(iterations = 1)
    when (event) {
        is IslandEvent.Charging ->
            Text(
                text = "${event.displayLevel()} • ${event.displayTimeRemaining() ?: event.displayMode()}",
                style = PillPrimary,
                color = IslandContent,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = textModifier,
            )
        is IslandEvent.Notification ->
            if (notificationCount > 1) {
                Text(
                    text = notificationCount.toString(),
                    style = PillPrimary,
                    color = IslandContent,
                    maxLines = 1,
                )
            } else {
                PillEventText(event, modifier = textModifier, overrideColor = IslandContent)
            }
        else -> PillEventText(event, modifier = textModifier, overrideColor = IslandContent)
    }
}

/** The second event's icon in the side bubble. */
@Composable
internal fun IslandBubbleContent(event: IslandEvent, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        AnimatedContent(
            targetState = event,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            contentKey = { iconKeyFor(it) },
            label = "island_bubble",
        ) { e ->
            PillEventIcon(e, tint = chipAccentColorFor(e))
        }
    }
}

/** A thin progress line along the pill's bottom edge (downloads, timers). */
private fun Modifier.islandProgress(progress: Float?, accent: Color): Modifier =
    if (progress == null) this
    else
        drawWithContent {
            drawContent()
            val barH = 2.dp.toPx()
            val y = size.height - barH
            drawRect(lerp(accent, IslandContent, 0.2f).copy(alpha = 0.4f), Offset(0f, y), Size(size.width, barH))
            drawRect(accent, Offset(0f, y), Size(size.width * progress.coerceIn(0f, 1f), barH))
        }
