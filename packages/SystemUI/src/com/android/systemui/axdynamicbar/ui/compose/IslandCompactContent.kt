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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.shared.InitialAvatar
import com.android.systemui.axdynamicbar.shared.IslandDimens
import com.android.systemui.axdynamicbar.shared.IslandRing
import com.android.systemui.axdynamicbar.shared.LiveDot
import com.android.systemui.axdynamicbar.shared.PillDigits
import com.android.systemui.axdynamicbar.shared.PillPrimary
import com.android.systemui.axdynamicbar.shared.SpaceXs
import com.android.systemui.axdynamicbar.shared.TsBadge
import com.android.systemui.axdynamicbar.shared.batteryLevelColor
import com.android.systemui.axdynamicbar.shared.chipAccentColorFor
import com.android.systemui.axdynamicbar.shared.chipProgressFor
import com.android.systemui.axdynamicbar.shared.iconKeyFor
import com.android.systemui.axdynamicbar.shared.ringFraction
import com.android.systemui.axdynamicbar.shared.textKeyFor
import com.android.systemui.axdynamicbar.shared.toScaledBitmap
import com.android.systemui.media.ax.ui.compose.MediaChrome
import com.android.systemui.res.R
import com.android.systemui.statusbar.chips.ui.model.OngoingActivityChipModel
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

/** Text and glyphs on the island's black body. */
internal val IslandContent = Color.White

private val IslandIconSize = 24.dp
private val IslandGlyphSize = 18.dp
private val IslandRingSize = 20.dp
/** Album art and app icons: soft squares. */
private val IslandArtShape = RoundedCornerShape(8.dp)
/** Between a side's content and the pill's rounded end. */
private val IslandSidePadding = 8.dp
private val IslandBars = Color(0xFFB9BEC6)
private const val ALBUM_BAR_LUMINANCE = 0.42f
/** A count that stands still. */
private val IslandDim = Color.White.copy(alpha = 0.6f)
private const val CALL_ACTIVE = "Phone:active"
private const val AOSP_CALL_PREFIX = "callChip-"
private const val AOSP_SCREEN_RECORD_KEY = "ScreenRecord"
private val IslandRinging = Color(0xFF34C759)
private val IslandCountdown = Color(0xFFFFC107)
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
    onSideWidth: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val widths = remember { FloatArray(2) }
    fun report(index: Int, px: Int) {
        widths[index] = with(density) { px.toDp().value } + IslandSidePadding.value
        onSideWidth(max(widths[0], widths[1]))
    }
    val sideMax = (IslandDimens.SIDE_MAX.dp - IslandSidePadding)
    Row(
        modifier = modifier.fillMaxHeight(),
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
            event.albumArt?.let { IslandArt(it, IslandArtShape) }
                ?: IslandGlyph(Icons.Filled.MusicNote, accent)
        event is IslandEvent.Call ->
            event.callerPhoto?.let { IslandArt(it, CircleShape) }
                ?: InitialAvatar(event.callerName, IslandIconSize)
        event is IslandEvent.Notification && event.appIcon != null ->
            IslandArt(event.appIcon, IslandArtShape)
        event is IslandEvent.Sports && event.team2Name.isNotEmpty() ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                IslandTeamBadge(event.team1Name, event.team1Icon)
                if (event.score1.isNotEmpty()) {
                    Spacer(Modifier.width(SpaceXs))
                    IslandNumber(event.score1)
                }
            }
        event is IslandEvent.Charging -> ChargingBoltIcon(chargeColor(event))
        event is IslandEvent.Timer -> {
            val left = ringFraction(timerCount(event), event.originalDurationMs)
            if (left == null) IslandGlyph(Icons.Filled.Timer, accent)
            else IslandRing(left, if (event.isPaused) IslandDim else accent, IslandRingSize)
        }
        event is IslandEvent.AospChip && event.active.key == AOSP_SCREEN_RECORD_KEY ->
            LiveDot(if (event.isCountdown) IslandCountdown else IslandRecording, animated = false)
        else -> PillEventIcon(event, tint = accent, animated = false, size = IslandGlyphSize)
    }
}

@Composable
private fun IslandTrailing(event: IslandEvent, notificationCount: Int, accent: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val label = Modifier.weight(1f, fill = false)
        when {
            event is IslandEvent.Notification ->
                when {
                    notificationCount > 1 -> IslandNumber("$notificationCount")
                    event.progress >= 0 -> IslandProgress(chipProgressFor(event) ?: 0f, accent)
                    else ->
                        IslandLabel(event.title?.takeIf { it.isNotBlank() } ?: event.appName, label)
                }
            // How far a transfer is; a route or a ride says something better in its short text.
            event is IslandEvent.PromotedOngoing &&
                event.progress >= 0f &&
                (event.isTransfer || event.shortText.isEmpty()) ->
                IslandProgress(event.progress, accent)
            event is IslandEvent.Media ->
                if (event.isPlaying) PlaybackBars(color = albumAccent(event))
            event is IslandEvent.Sports && event.team2Name.isNotEmpty() -> {
                if (event.score2.isNotEmpty()) {
                    IslandNumber(event.score2)
                    Spacer(Modifier.width(SpaceXs))
                }
                IslandTeamBadge(event.team2Name, event.team2Icon)
            }
            event is IslandEvent.AppSwitch -> {
                IslandGlyph(Icons.Filled.Layers, accent)
                if (event.recentApps.isNotEmpty()) {
                    Spacer(Modifier.width(SpaceXs))
                    IslandNumber("${event.recentApps.size}")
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
                    overrideColor = if (event.isCountdown) IslandCountdown else IslandContent,
                )
            event is IslandEvent.NowPlaying -> IslandLabel(event.songTitle, label)
            event is IslandEvent.Bluetooth ->
                if (event.batteryLevel >= 0) {
                    IslandProgress(event.batteryLevel / 100f, batteryLevelColor(event.batteryLevel))
                }
            event is IslandEvent.Hotspot ->
                if (event.numDevices > 0) IslandNumber("${event.numDevices}")
            event is IslandEvent.Clipboard ->
                IslandLabel(stringResource(R.string.ax_dynamic_bar_copied), label)
            event is IslandEvent.Torch && event.supportsLevel ->
                IslandProgress(event.level.toFloat() / event.maxLevel, accent)
            event is IslandEvent.Vpn -> Unit
            event is IslandEvent.BiometricUnlock -> UnlockingIcon()
            event is IslandEvent.Charging ->
                IslandProgress(event.level / 100f, chargeColor(event))
            event is IslandEvent.Alarm && event.label.isNotEmpty() -> IslandLabel(event.label, label)
            event is IslandEvent.Timer ->
                PillEventText(
                    event,
                    label,
                    overrideColor = if (event.isPaused) IslandDim else accent,
                )
            event is IslandEvent.Stopwatch ->
                PillEventText(
                    event,
                    label,
                    overrideColor = if (event.isRunning) accent else IslandDim,
                )
            else -> PillEventText(event, label, overrideColor = IslandContent)
        }
    }
}

private val IslandEvent.AospChip.isCountdown: Boolean
    get() = active.content is OngoingActivityChipModel.Content.Countdown

@Composable
private fun chargeColor(event: IslandEvent.Charging): Color =
    if (event.isPowerSave) IslandCountdown else batteryLevelColor(event.level)

/** The album's colour, bright enough for thin bars on black; grey for a grey cover. */
@Composable
private fun albumAccent(event: IslandEvent.Media): Color =
    remember(event.mediaColor) { barColor(event.mediaColor) }

private fun barColor(mediaColor: Int): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(mediaColor, hsl)
    return if (mediaColor == 0 || hsl[1] < 0.1f) IslandBars
    else MediaChrome.accentTint(Color(mediaColor), ALBUM_BAR_LUMINANCE)
}

@Composable
private fun IslandArt(art: android.graphics.drawable.Drawable, shape: Shape) {
    Image(
        bitmap = art.toScaledBitmap(IslandIconSize),
        contentDescription = null,
        modifier = Modifier.size(IslandIconSize).clip(shape),
        contentScale = ContentScale.Crop,
    )
}

@Composable
private fun IslandGlyph(icon: ImageVector, tint: Color) {
    Icon(icon, null, tint = tint, modifier = Modifier.size(IslandGlyphSize))
}

@Composable
private fun IslandNumber(text: String) {
    Text(text, style = PillDigits, color = IslandContent, maxLines = 1)
}

/** A percentage, said by the number and by the ring beside it. */
@Composable
private fun IslandProgress(progress: Float, color: Color) {
    IslandNumber("${(progress * 100).roundToInt()}")
    Spacer(Modifier.width(5.dp))
    IslandRing(progress, color, 16.dp)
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
    Box(
        Modifier.size(IslandIconSize).clip(CircleShape).background(IslandRinging),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.Call,
            null,
            tint = IslandContent,
            modifier = Modifier.size(15.dp).graphicsLayer { rotationZ = angle.value },
        )
    }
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
private fun ChargingBoltIcon(color: Color) {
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
        tint = color,
        modifier =
            Modifier.size(20.dp).graphicsLayer {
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
