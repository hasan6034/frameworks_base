package com.android.systemui.axdynamicbar.ui.compose

import kotlinx.coroutines.launch
import com.android.systemui.axdynamicbar.model.RecordingState
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.unit.sp
import com.android.systemui.axdynamicbar.shared.CardSubtitle
import com.android.systemui.axdynamicbar.shared.CardTitle
import com.android.systemui.axdynamicbar.shared.FillBar
import com.android.systemui.axdynamicbar.shared.IslandCardPadding
import com.android.systemui.axdynamicbar.shared.OnCardSecondary
import com.android.systemui.axdynamicbar.shared.OrangeAccent
import com.android.systemui.axdynamicbar.shared.PillDigits
import com.android.systemui.axdynamicbar.shared.RoundAction
import com.android.systemui.axdynamicbar.shared.auroraTint
import com.android.systemui.axdynamicbar.shared.batteryLevelColor
import com.android.systemui.axdynamicbar.shared.chipAccentColorFor
import com.android.systemui.axdynamicbar.shared.SpaceSm
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.systemui.axdynamicbar.shared.IslandActions
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.shared.*
import com.android.systemui.res.R
import kotlinx.coroutines.delay
import com.android.systemui.alpha.theme.AlphaColors
import com.android.systemui.alpha.theme.AlphaMetrics
import com.android.systemui.media.ax.ui.compose.MediaChrome

private val AlbumArtSize = 48.dp
private val AlbumArtShape = RoundedCornerShape(13.dp)
private val PlayPauseSize = 44.dp
private val ControlButtonSize = 36.dp
private val ControlIconSize = 20.dp

private val CardSkipSize = 44.dp
private val CardSkipIcon = 26.dp
private val CardPlaySize = 50.dp
private val CardPlayIcon = 26.dp
private val CardControlSpacing = 24.dp
private val CardOutputSize = 40.dp
private val CardOutputIcon = 18.dp
private val CardTrackHeight = 5.dp
private val CardTrackScrubbedHeight = 9.dp
private val CardTrackTouchHeight = 24.dp

/**
 * The colour glowing at the open card's bottom: the event's own, for music the shown session's
 * album colour. Drawn by the island's surface, so it reaches the card's edges.
 */
@Composable
internal fun openCardTint(event: IslandEvent?, interactor: IslandActions): Color {
    if (event == null) return Color.Black
    var isResting =
        when (event) {
            is IslandEvent.Timer -> event.isPaused
            is IslandEvent.Stopwatch -> !event.isRunning
            is IslandEvent.AudioRecording -> event.state == RecordingState.PAUSED
            else -> false
        }
    val accent =
        when (event) {
            is IslandEvent.Media -> {
                val sessions by interactor.mediaSessions.collectAsStateWithLifecycle()
                val selectedKey by interactor.selectedMediaSessionKey.collectAsStateWithLifecycle()
                val session = sessions.firstOrNull { it.sessionKey == selectedKey } ?: event
                isResting = !session.isPlaying
                Color(session.mediaColor)
            }
            is IslandEvent.Charging ->
                if (event.isPowerSave) OrangeAccent else batteryLevelColor(event.level)
            else -> chipAccentColorFor(event)
        }
    return remember(accent, isResting) {
        val tint = auroraTint(accent)
        if (isResting) lerp(Color.Black, tint, RESTING_GLOW) else tint
    }
}

/** What is paused still has its colour, but it no longer glows with it. */
private const val RESTING_GLOW = 0.4f

/**
 * The island's open music card: art, title and output switcher, the timeline, and one white play
 * button between two bare skips. The surface behind it, with the album colour, is the island's own
 * ([openCardTint]).
 */
@Composable
internal fun MediaCard(
    event: IslandEvent.Media,
    interactor: IslandActions,
    dismissable: Boolean = false,
) {
    val sessions by interactor.mediaSessions.collectAsStateWithLifecycle()
    val selectedKey by interactor.selectedMediaSessionKey.collectAsStateWithLifecycle()
    val pages = sessions.ifEmpty { listOf(event) }
    val key = selectedKey ?: event.sessionKey

    MediaSessionPager(
        sessions = pages,
        selectedKey = key,
        onSelect = interactor::selectMediaSession,
        onRelease = interactor::releaseMediaCardTransport,
        // Overscroll past an end dismisses the island's media card only; remedia keeps the
        // session, so QS and the lockscreen player are untouched.
        onEdgeDismiss = if (dismissable) ({ interactor.dismissEvent(event) }) else null,
        dotActive = AlphaColors.DbStackCard.text,
        dotInactive = AlphaColors.DbStackCard.textHint,
    ) { page ->
        MediaCardBody(page, interactor)
    }
}

@Composable
private fun MediaCardBody(event: IslandEvent.Media, interactor: IslandActions) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(IslandCardPadding),
        verticalArrangement = Arrangement.spacedBy(SpaceSm),
    ) {
        Row(
            modifier =
                Modifier.fillMaxWidth().clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    interactor.openMediaApp()
                    interactor.collapseIsland()
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SpaceLg),
        ) {
            val artScale by
                animateFloatAsState(
                    if (event.isPlaying) 1f else 0.9f,
                    spring(dampingRatio = 0.6f, stiffness = 300f),
                    label = "card_art",
                )
            Box(
                Modifier.cardEnter(0).graphicsLayer {
                    scaleX = artScale
                    scaleY = artScale
                }
            ) {
                MediaArtThumbnail(event, AlbumArtSize)
            }

            Column(
                modifier = Modifier.weight(1f).cardEnter(1, FromStart),
                verticalArrangement = Arrangement.spacedBy(SpaceXxs),
            ) {
                Text(
                    event.track.ifEmpty { stringResource(R.string.ax_dynamic_bar_now_playing) },
                    color = OnCardText,
                    style = CardTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (event.artist.isNotEmpty()) {
                    Text(
                        event.artist,
                        color = OnCardSecondary,
                        style = CardSubtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(Modifier.cardEnter(2)) {
                RoundAction(
                    Icons.Rounded.Cast,
                    stringResource(R.string.ax_dynamic_bar_output),
                    fill = Color.Transparent,
                    tint = OnCardSecondary,
                    size = CardOutputSize,
                    iconSize = CardOutputIcon,
                ) {
                    interactor.openMediaOutputSwitcher()
                    interactor.collapseIsland()
                }
            }
        }

        if (event.duration > 0L) {
            Box(Modifier.cardEnter(2)) { MediaTimeline(event, interactor, onAlbumColour = true) }
        }

        Row(
            modifier = Modifier.fillMaxWidth().cardEnter(3),
            horizontalArrangement =
                Arrangement.spacedBy(CardControlSpacing, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CardSkip(Icons.Rounded.SkipPrevious, R.string.ax_dynamic_bar_previous, -1) {
                interactor.skipPrev()
            }
            RoundAction(
                null,
                stringResource(
                    if (event.isPlaying) R.string.ax_dynamic_bar_pause
                    else R.string.ax_dynamic_bar_play
                ),
                fill = Color.White,
                size = CardPlaySize,
                iconSize = CardPlayIcon,
                playing = event.isPlaying,
            ) {
                interactor.togglePlayPause()
            }
            CardSkip(Icons.Rounded.SkipNext, R.string.ax_dynamic_bar_next, 1) { interactor.skipNext() }
        }
    }
}

/** A skip gives a little to its side ([towards] -1 or 1) when pressed. */
@Composable
private fun CardSkip(icon: ImageVector, description: Int, towards: Int, onClick: () -> Unit) {
    val nudge = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Box(Modifier.graphicsLayer { translationX = nudge.value * towards * SkipNudge.toPx() }) {
        RoundAction(
            icon,
            stringResource(description),
            fill = Color.Transparent,
            tint = OnCardText,
            size = CardSkipSize,
            iconSize = CardSkipIcon,
        ) {
            scope.launch {
                nudge.animateTo(1f, tween(90))
                nudge.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 500f))
            }
            onClick()
        }
    }
}

private val SkipNudge = 8.dp

/**
 * The open card's timeline: a thick bar that grows under the finger, what has played and what is
 * left below it.
 */
@Composable
private fun CardTimeline(
    fraction: Float,
    durationMs: Long,
    isScrubbing: Boolean,
    gesture: Modifier,
) {
    val height by
        animateDpAsState(
            if (isScrubbing) CardTrackScrubbedHeight else CardTrackHeight,
            label = "card_track",
        )
    val fill by rememberCardFill()
    val playedMs = (fraction * durationMs).toLong()
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().height(CardTrackTouchHeight).then(gesture),
            contentAlignment = Alignment.Center,
        ) {
            FillBar(if (isScrubbing) fraction else fraction * fill, Color.White, height = height)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val style = PillDigits.copy(fontSize = 11.5.sp, lineHeight = 14.sp)
            Text(formatElapsedTime(playedMs), color = OnCardSecondary, style = style)
            Text(
                "\u2212" + formatElapsedTime(durationMs - playedMs),
                color = OnCardSecondary,
                style = style,
            )
        }
    }
}

/** Album art, or a neutral plate carrying the note glyph — the same pair [MediaArtPane] draws. */
@Composable
private fun MediaArtThumbnail(event: IslandEvent.Media, size: Dp) {
    val art = event.albumArt
    if (art != null) {
        Image(
            bitmap = art.toScaledBitmap(size),
            contentDescription = null,
            modifier = Modifier.size(size).clip(AlbumArtShape),
            contentScale = ContentScale.Crop,
        )
        return
    }
    Box(
        modifier = Modifier.size(size).clip(AlbumArtShape).background(AlphaColors.DbStackCard.artPlate),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.MusicNote,
            null,
            tint = AlphaColors.DbStackCard.artGlyph,
            modifier = Modifier.size(size / 2),
        )
    }
}

@Composable
internal fun MediaExpanded(
    event: IslandEvent.Media,
    interactor: IslandActions,
    modifier: Modifier = Modifier,
) {
    val colors = rememberMediaColors(event)
    val accent = colors.accent

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(SpaceXxl)) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable {
                interactor.openMediaApp()
                interactor.collapseIsland()
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SpaceXxl),
        ) {
            MediaArtThumbnail(event, SizeAlbumSm)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(SpaceXs),
            ) {
                Text(
                    event.track.ifEmpty { stringResource(R.string.ax_dynamic_bar_now_playing) },
                    color = OnCardText,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (event.artist.isNotEmpty()) {
                    Text(
                        event.artist,
                        color = SubtleGray,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            event.appIcon?.let { icon ->
                Image(
                    bitmap = icon.toScaledBitmap(SizeIconSm),
                    contentDescription = null,
                    modifier = Modifier.size(SizeIconSm).clip(ShapeXs),
                    colorFilter = ColorFilter.tint(OnCardText),
                )
            }
        }

        MediaControls(event, interactor, accent)
        if (event.duration > 0L) {
            MediaTimeline(event, interactor)
        }
    }
}

/**
 * Transport, in the lockscreen grammar: everything bare except play, which is the card's one
 * accented control. The plates the skips used to carry were `accent.copy(alpha = 0.15f)` — over a
 * light body that is a pastel wash with a pastel glyph on it.
 */
@Composable
private fun MediaControls(
    event: IslandEvent.Media,
    interactor: IslandActions,
    accent: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MediaCustomActionButton(event, interactor)

        BareControlButton(onClick = { interactor.skipPrev() }) {
            Icon(
                Icons.Filled.SkipPrevious, null,
                tint = AlphaColors.DbStackCard.skipGlyph,
                modifier = Modifier.size(ControlIconSize),
            )
        }

        Surface(
            onClick = { interactor.togglePlayPause() },
            shape = CircleShape,
            color = MediaChrome.accentFill(accent),
            modifier = Modifier.size(PlayPauseSize),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    if (event.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    if (event.isPlaying)
                        stringResource(R.string.ax_dynamic_bar_pause)
                    else
                        stringResource(R.string.ax_dynamic_bar_play),
                    tint = AlphaColors.DbStackCard.playGlyph,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        BareControlButton(onClick = { interactor.skipNext() }) {
            Icon(
                Icons.Filled.SkipNext, null,
                tint = AlphaColors.DbStackCard.skipGlyph,
                modifier = Modifier.size(ControlIconSize),
            )
        }

        MediaEndActionButton(event, interactor)
    }
}

/** Secondary transport slot: hit target and ripple, no plate. */
@Composable
private fun BareControlButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    size: Dp = ControlButtonSize,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Transparent,
        enabled = enabled,
        modifier = Modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) { content() }
    }
}

/**
 * The stack card's timeline — elapsed, bar, total on one row, drawn with the same track / trail /
 * thumb the lockscreen styles use. It replaces an accent-tinted platform `SeekBar` whose squiggle
 * matched no style we ship and whose colour came from the artwork, so on a light card the played
 * portion read as unfilled.
 *
 * Gestures were already Compose (the old `SeekBar` was `isEnabled = false` and painted only), so
 * only the renderer changed.
 */
@Composable
private fun MediaTimeline(
    event: IslandEvent.Media,
    interactor: IslandActions,
    /** The open card's own, on the album colour: see [CardTimeline]. */
    onAlbumColour: Boolean = false,
) {
    val mediaProgress = rememberMediaProgress(event)
    val isPlaying = event.isPlaying
    val durationMs = event.duration
    val positionMs = mediaProgress.positionMs
    val serverFraction = mediaProgress.progress

    var isScrubbing by remember { mutableStateOf(false) }
    var displayFraction by remember { mutableStateOf(serverFraction) }

    val interactorRef = rememberUpdatedState(interactor)

    // Smooth frame-interpolated progress when playing, snaps when paused or scrubbing
    LaunchedEffect(positionMs, durationMs, isPlaying) {
        if (isScrubbing) return@LaunchedEffect

        displayFraction = serverFraction

        if (!isPlaying || durationMs <= 0L) return@LaunchedEffect

        val startWallMs = System.currentTimeMillis()
        val startProgressMs = positionMs
        while (true) {
            delay(16L) // ~60 fps
            if (isScrubbing) break
            val elapsed = System.currentTimeMillis() - startWallMs
            val interpolated = ((startProgressMs + elapsed).toFloat() / durationMs).coerceIn(0f, 1f)
            displayFraction = interpolated
            if (interpolated >= 1f) break
        }
    }

    val displayMs = (displayFraction * durationMs).toLong()
    val scrub: @Composable (Dp) -> Modifier = { inset ->
        Modifier.mediaScrubGesture(
            durationMs = durationMs,
            inset = inset,
            onScrub = { fraction ->
                isScrubbing = true
                displayFraction = fraction
            },
            onFinished = { fraction ->
                displayFraction = fraction
                interactorRef.value.seekTo((fraction * durationMs).toLong())
                isScrubbing = false
            },
            onCancel = { isScrubbing = false },
        )
    }
    if (onAlbumColour) {
        CardTimeline(displayFraction, durationMs, isScrubbing, scrub(0.dp))
        return
    }
    // Captured in composition — the Canvas draw scope is not @Composable.
    val trackColor = AlphaColors.DbStackCard.progressTrack
    val thumbColor = AlphaColors.DbStackCard.progressThumb
    val timeColor = AlphaColors.DbStackCard.textHint
    val progressTip = AlphaColors.DbStackCard.progressTrail
    val thumbRadiusDp = AlphaMetrics.mediaTimelineThumbRadius
    val trackWidthDp = AlphaMetrics.mediaTimelineTrackWidth

    Row(
        modifier = Modifier.fillMaxWidth().height(AlphaMetrics.mediaTimelineHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            formatElapsedTime(displayMs),
            color = timeColor,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            modifier = Modifier.padding(end = SpaceMd),
        )

        Box(
            modifier =
                Modifier.weight(1f)
                    .fillMaxHeight()
                    .then(scrub(thumbRadiusDp)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val centreY = size.height / 2f
                val stroke = trackWidthDp.toPx()
                val thumbRadius = thumbRadiusDp.toPx()
                // Keep the thumb fully inside the bar at either extreme — the same inset the
                // gesture mapping takes, so it tracks the finger all the way to both ends.
                val usable = (size.width - thumbRadius * 2f).coerceAtLeast(0f)
                val playedX = thumbRadius + usable * displayFraction.coerceIn(0f, 1f)
                drawLine(
                    color = trackColor,
                    start = Offset(thumbRadius, centreY),
                    end = Offset(size.width - thumbRadius, centreY),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                if (playedX > thumbRadius) {
                    drawLine(
                        brush =
                            MediaChrome.lockscreenProgressTrail(playedX, progressTip),
                        start = Offset(thumbRadius, centreY),
                        end = Offset(playedX, centreY),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
                drawCircle(color = thumbColor, radius = thumbRadius, center = Offset(playedX, centreY))
            }
        }

        Text(
            formatElapsedTime(durationMs),
            color = timeColor,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            modifier = Modifier.padding(start = SpaceMd),
        )
    }
}

@Composable
private fun MediaCustomActionButton(event: IslandEvent.Media, interactor: IslandActions) {
    val ca = event.customActions.firstOrNull()
    if (ca != null) {
        BareControlButton(onClick = { interactor.sendCustomAction(ca.action) }) {
            CustomActionIcon(ca, tint = AlphaColors.DbStackCard.extraGlyph, modifier = Modifier.size(ControlIconSize))
        }
    } else {
        BareControlButton(onClick = { }, enabled = false) {
            Icon(
                Icons.Filled.Shuffle, null,
                tint = AlphaColors.DbStackCard.text.copy(alpha = AlphaColors.DbStackCard.disabledGlyphAlpha),
                modifier = Modifier.size(ControlIconSize),
            )
        }
    }
}

@Composable
private fun MediaEndActionButton(event: IslandEvent.Media, interactor: IslandActions) {
    val ca = event.customActions.getOrNull(1)
    if (ca != null) {
        BareControlButton(onClick = { interactor.sendCustomAction(ca.action) }) {
            CustomActionIcon(ca, tint = AlphaColors.DbStackCard.extraGlyph, modifier = Modifier.size(ControlIconSize))
        }
    } else {
        BareControlButton(
            onClick = {
                interactor.openMediaOutputSwitcher()
                interactor.collapseIsland()
            }
        ) {
            Icon(
                Icons.Filled.VolumeUp, null,
                tint = AlphaColors.DbStackCard.skipGlyph,
                modifier = Modifier.size(ControlIconSize),
            )
        }
    }
}

@Composable
internal fun RowScope.CompactMediaRow(
    event: IslandEvent.Media,
    interactor: IslandActions,
) {
    event.albumArt?.let {
        Image(
            bitmap = it.toScaledBitmap(SizeCompactIcon),
            null,
            modifier = Modifier.size(SizeCompactIcon).clip(ShapeCompact),
            contentScale = ContentScale.Crop,
        )
    } ?: run {
        val accent = rememberMediaColors(event).accent
        Box(
            modifier = Modifier.size(SizeCompactIcon)
                .clip(ShapeCompact)
                .background(accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.MusicNote, null, tint = AlphaColors.DbStackCard.playGlyph, modifier = Modifier.size(20.dp))
        }
    }
    Spacer(Modifier.width(SpaceLg))
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SpaceXxs)) {
        Text(
            event.track.ifEmpty { stringResource(R.string.ax_dynamic_bar_music) },
            color = OnCardText,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (event.artist.isNotEmpty())
            Text(
                event.artist,
                color = SubtleGray,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
    }
    Spacer(Modifier.width(SpaceMd))
    Surface(
        onClick = { interactor.togglePlayPause() },
        shape = CircleShape,
        color = ActionBg,
        modifier = Modifier.size(36.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                if (event.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                null,
                tint = OnActionText,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
