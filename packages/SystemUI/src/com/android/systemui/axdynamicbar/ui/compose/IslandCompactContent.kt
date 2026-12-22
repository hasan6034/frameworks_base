/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-FileCopyrightText: crDroid Android Project (the leading and trailing contents, from
 *     Evolution X's AxDynamicBarIsland.kt)
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.ui.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.shared.IslandDimens
import com.android.systemui.axdynamicbar.shared.PillPrimary
import com.android.systemui.axdynamicbar.shared.ShapeXs
import com.android.systemui.axdynamicbar.shared.SpaceXs
import com.android.systemui.axdynamicbar.shared.SpaceXxs
import com.android.systemui.axdynamicbar.shared.TsBadge
import com.android.systemui.axdynamicbar.shared.chipAccentColorFor
import com.android.systemui.axdynamicbar.shared.iconKeyFor
import com.android.systemui.axdynamicbar.shared.textKeyFor
import com.android.systemui.axdynamicbar.shared.toScaledBitmap
import com.android.systemui.res.R
import com.android.systemui.statusbar.chips.ui.model.OngoingActivityChipModel
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.launch

/** Text and glyphs on the island's black body. */
internal val IslandContent = Color.White

private val IslandIconSize = 22.dp
/** Album art and photos: rounded squares, as on HyperOS. */
private val IslandArtShape = RoundedCornerShape(5.dp)
/** Between a side's content and the pill's rounded end. */
private val IslandSidePadding = 9.dp
private val IslandBars = Color(0xFFB9BEC6)
private const val CALL_ACTIVE = "Phone:active"
private const val AOSP_CALL_PREFIX = "callChip-"
private const val AOSP_SCREEN_RECORD_KEY = "ScreenRecord"
private val IslandRinging = Color(0xFF34C759)
private val IslandCountdown = Color(0xFFFFC107)
private val IslandCharging = Color(0xFFFFD60A)
private val IslandRecording = Color(0xFFFF5252)

/**
 * The compact pill's insides, in Evolution X's style: the leading content left of the lens, the
 * trailing content right of it. Both sides are laid out [wing] wide so the pill stays centred
 * on the camera; [onSideWidth] reports the wider side's natural width (with its padding, in dp)
 * so the island can size [wing] to it.
 */
@Composable
internal fun IslandCompactContent(
    event: IslandEvent,
    notificationCount: Int,
    wing: Dp,
    gap: Dp,
    progress: Float?,
    onSideWidth: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = chipAccentColorFor(event)
    val density = LocalDensity.current
    val widths = remember { FloatArray(2) }
    fun report(index: Int, px: Int) {
        widths[index] = with(density) { px.toDp().value } + IslandSidePadding.value
        onSideWidth(max(widths[0], widths[1]))
    }
    val sideMax = (IslandDimens.SIDE_MAX.dp - IslandSidePadding)
    Row(
        modifier = modifier.fillMaxHeight().islandProgress(progress, accent),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(wing).padding(start = IslandSidePadding),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier.wrapContentWidth(Alignment.Start, unbounded = true)
                    .widthIn(max = sideMax)
                    .onSizeChanged { report(0, it.width) }
            ) {
                AnimatedContent(
                    targetState = event,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    contentKey = { iconKeyFor(it) },
                    label = "island_leading",
                ) { e ->
                    IslandLeading(e, chipAccentColorFor(e))
                }
            }
        }
        Spacer(Modifier.width(gap))
        Box(
            Modifier.width(wing).padding(end = IslandSidePadding),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Box(
                Modifier.wrapContentWidth(Alignment.End, unbounded = true)
                    .widthIn(max = sideMax)
                    .onSizeChanged { report(1, it.width) }
            ) {
                AnimatedContent(
                    targetState = event,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    contentKey = { textKeyFor(it) },
                    label = "island_trailing",
                ) { e ->
                    IslandTrailing(e, notificationCount, chipAccentColorFor(e))
                }
            }
        }
    }
}

@Composable
private fun IslandLeading(event: IslandEvent, accent: Color) {
    when {
        event is IslandEvent.Media ->
            event.albumArt?.let {
                Image(
                    bitmap = it.toScaledBitmap(IslandIconSize),
                    contentDescription = null,
                    modifier = Modifier.size(IslandIconSize).clip(IslandArtShape),
                    contentScale = ContentScale.Crop,
                )
            } ?: Icon(Icons.Filled.MusicNote, null, tint = accent, modifier = Modifier.size(16.dp))
        event is IslandEvent.Call && event.callerPhoto != null ->
            Image(
                bitmap = event.callerPhoto.toScaledBitmap(IslandIconSize),
                contentDescription = null,
                modifier = Modifier.size(IslandIconSize).clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        event is IslandEvent.Notification && event.appIcon != null ->
            Image(
                bitmap = event.appIcon.toScaledBitmap(IslandIconSize),
                contentDescription = null,
                modifier = Modifier.size(IslandIconSize).clip(ShapeXs),
                contentScale = ContentScale.Crop,
            )
        event is IslandEvent.Sports && event.team2Name.isNotEmpty() ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                IslandTeamBadge(event.team1Name, event.team1Icon)
                if (event.score1.isNotEmpty()) {
                    Spacer(Modifier.width(SpaceXs))
                    Text(event.score1, style = PillPrimary, color = IslandContent, maxLines = 1)
                }
            }
        event is IslandEvent.Charging ->
            IslandBatteryIcon(
                level = event.level,
                fill = if (event.isPowerSave) IslandCountdown else IslandRinging,
            )
        else -> PillEventIcon(event, tint = accent, animated = false)
    }
}

@Composable
private fun IslandTrailing(event: IslandEvent, notificationCount: Int, accent: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val label = Modifier.weight(1f, fill = false)
        when {
            event is IslandEvent.Notification ->
                if (notificationCount > 1) {
                    IslandLabel("$notificationCount", label)
                } else {
                    IslandLabel(event.title?.takeIf { it.isNotBlank() } ?: event.appName, label)
                }
            event is IslandEvent.Media ->
                if (event.isPlaying) PlaybackBars(color = IslandBars)
            event is IslandEvent.Sports && event.team2Name.isNotEmpty() -> {
                if (event.score2.isNotEmpty()) {
                    Text(event.score2, style = PillPrimary, color = IslandContent, maxLines = 1)
                    Spacer(Modifier.width(SpaceXs))
                }
                IslandTeamBadge(event.team2Name, event.team2Icon)
            }
            event is IslandEvent.AppSwitch -> {
                Icon(Icons.Filled.Layers, null, tint = accent, modifier = Modifier.size(14.dp))
                if (event.recentApps.isNotEmpty()) {
                    Spacer(Modifier.width(SpaceXxs))
                    Text(
                        "${event.recentApps.size}",
                        style = PillPrimary,
                        color = IslandContent,
                        maxLines = 1,
                    )
                }
            }
            event is IslandEvent.Call && event.callType != CALL_ACTIVE -> RingingCallIcon()
            event is IslandEvent.AospChip &&
                event.active.key.startsWith(AOSP_CALL_PREFIX) &&
                event.active.content is OngoingActivityChipModel.Content.IconOnly -> RingingCallIcon()
            event is IslandEvent.AospChip && event.active.key == AOSP_SCREEN_RECORD_KEY ->
                PillEventText(
                    event,
                    label,
                    overrideColor =
                        if (event.active.content is OngoingActivityChipModel.Content.Countdown) {
                            IslandCountdown
                        } else {
                            IslandRecording
                        },
                )
            event is IslandEvent.NowPlaying -> IslandLabel(event.songTitle, label)
            event is IslandEvent.Bluetooth ->
                if (event.batteryLevel >= 0) IslandLabel("${event.batteryLevel}%", label)
            event is IslandEvent.Hotspot ->
                if (event.numDevices > 0) IslandLabel("${event.numDevices}", label)
            event is IslandEvent.Clipboard ->
                IslandLabel(stringResource(R.string.ax_dynamic_bar_copied), label)
            event is IslandEvent.Vpn -> Unit
            event is IslandEvent.BiometricUnlock -> UnlockingIcon()
            event is IslandEvent.Charging -> {
                ChargingBoltIcon()
                Spacer(Modifier.width(SpaceXxs))
                IslandLabel("${event.level}%", label)
            }
            event is IslandEvent.Alarm && event.label.isNotEmpty() -> IslandLabel(event.label, label)
            else -> PillEventText(event, label, overrideColor = IslandContent)
        }
    }
}

/** A thick landscape battery: a filled body over a faint track, with the terminal on the right. */
@Composable
private fun IslandBatteryIcon(level: Int, fill: Color) {
    val fraction = level.coerceIn(0, 100) / 100f
    Canvas(Modifier.size(width = 24.dp, height = 13.dp)) {
        val nubWidth = size.width * 0.08f
        val gap = size.width * 0.04f
        val bodyWidth = size.width - nubWidth - gap
        val radius = CornerRadius(size.height * 0.32f)
        val track = IslandContent.copy(alpha = 0.3f)
        drawRoundRect(track, size = Size(bodyWidth, size.height), cornerRadius = radius)
        clipRect(right = bodyWidth * fraction) {
            drawRoundRect(fill, size = Size(bodyWidth, size.height), cornerRadius = radius)
        }
        val nubHeight = size.height * 0.42f
        drawRoundRect(
            if (fraction >= 1f) fill else track,
            topLeft = Offset(bodyWidth + gap, (size.height - nubHeight) / 2f),
            size = Size(nubWidth, nubHeight),
            cornerRadius = CornerRadius(nubWidth / 2f),
        )
    }
}

@Composable
private fun RingingCallIcon() {
    val transition = rememberInfiniteTransition(label = "island_ring")
    val angle =
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec =
                infiniteRepeatable(
                    keyframes {
                        durationMillis = 1400
                        -15f at 70
                        15f at 140
                        -15f at 210
                        15f at 280
                        -10f at 350
                        0f at 420
                    }
                ),
            label = "island_ring_angle",
        )
    Icon(
        Icons.Filled.Call,
        null,
        tint = IslandRinging,
        modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = angle.value },
    )
}

@Composable
private fun UnlockingIcon() {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(400, delayMillis = 150)) }
    Box(contentAlignment = Alignment.Center) {
        Icon(
            Icons.Filled.Lock,
            null,
            tint = IslandRinging,
            modifier = Modifier.size(16.dp).graphicsLayer { alpha = 1f - progress.value },
        )
        Icon(
            Icons.Filled.LockOpen,
            null,
            tint = IslandRinging,
            modifier =
                Modifier.size(16.dp).graphicsLayer {
                    alpha = progress.value
                    val bounce = 1f + 0.15f * sin(progress.value * PI.toFloat())
                    scaleX = bounce
                    scaleY = bounce
                },
        )
    }
}

/** Strikes in with a bounce and a short flicker, then holds. */
@Composable
private fun ChargingBoltIcon() {
    val strike = remember { Animatable(0f) }
    val flicker = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { strike.animateTo(1f, tween(420, delayMillis = 150)) }
        flicker.animateTo(
            1f,
            keyframes {
                durationMillis = 570
                0f at 150
                1f at 270
                0.35f at 340
                1f at 410
                0.6f at 470
                1f at 570
            },
        )
    }
    Icon(
        Icons.Filled.Bolt,
        null,
        tint = IslandCharging,
        modifier =
            Modifier.size(16.dp).graphicsLayer {
                val p = strike.value
                val scale = 0.6f + 0.4f * p + 0.2f * sin(p * PI.toFloat())
                scaleX = scale
                scaleY = scale
                alpha = flicker.value
            },
    )
}

@Composable
private fun IslandLabel(text: String, modifier: Modifier) {
    Text(
        text,
        style = PillPrimary,
        color = IslandContent,
        maxLines = 1,
        overflow = TextOverflow.Clip,
        modifier = modifier.basicMarquee(iterations = 1),
    )
}

@Composable
private fun IslandTeamBadge(name: String, icon: android.graphics.drawable.Drawable?) {
    if (icon != null) {
        Image(
            bitmap = icon.toScaledBitmap(16.dp),
            contentDescription = name,
            modifier = Modifier.size(16.dp).clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
    } else {
        Text(name.take(3).uppercase(), style = TsBadge, color = IslandContent, maxLines = 1)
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
            IslandLeading(e, chipAccentColorFor(e))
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
            drawRect(accent.copy(alpha = 0.25f), Offset(0f, y), Size(size.width, barH))
            drawRect(accent, Offset(0f, y), Size(size.width * progress.coerceIn(0f, 1f), barH))
        }
