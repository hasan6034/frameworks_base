package com.android.systemui.axdynamicbar.ui.compose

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

private val AlbumArtSize = 56.dp
private val AlbumArtShape = RoundedCornerShape(10.dp)
private val PlayPauseSize = 44.dp
private val ControlButtonSize = 36.dp
private val ControlIconSize = 20.dp

// The island's own card, measured from HyperOS's.
private val CardControlSize = 48.dp
private val CardControlIcon = 40.dp
private val CardControlSpacing = 26.dp
private val CardOutputSize = 44.dp
private val CardOutputIcon = 26.dp
private val CardTimelineInset = 8.dp

/** Relative luminance of the card's lower edge: vivid, and white text on it still reads. */
private const val CARD_TINT_LUMINANCE = 0.2f
private val NeutralCardTint = Color(0xFF3A3D44)

/**
 * The colour the open card fades to at its bottom: the shown session's album colour, black for
 * everything that is not music. Drawn by the island's surface, so it reaches the card's edges.
 */
@Composable
internal fun openCardTint(event: IslandEvent?, interactor: IslandActions): Color {
    if (event !is IslandEvent.Media) return Color.Black
    val sessions by interactor.mediaSessions.collectAsStateWithLifecycle()
    val selectedKey by interactor.selectedMediaSessionKey.collectAsStateWithLifecycle()
    val color = (sessions.firstOrNull { it.sessionKey == selectedKey } ?: event).mediaColor
    return remember(color) {
        if (color == 0) NeutralCardTint
        else MediaChrome.accentTint(Color(color), CARD_TINT_LUMINANCE)
    }
}

/**
 * The island's open music card, laid out as on HyperOS: art, title and output switcher, three
 * bare transport buttons, and the timeline at the bottom. The surface behind it, with the album
 * colour, is the island's own ([openCardTint]).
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
        modifier =
            Modifier.fillMaxWidth()
                .padding(start = SpaceXxl, end = SpaceSm, top = SpaceXxl, bottom = SpaceLg),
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
            MediaArtThumbnail(event, AlbumArtSize)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(SpaceXxs),
            ) {
                Text(
                    event.track.ifEmpty { stringResource(R.string.ax_dynamic_bar_now_playing) },
                    color = OnCardText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (event.artist.isNotEmpty()) {
                    Text(
                        event.artist,
                        color = SubtleGray,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            BareControlButton(
                onClick = {
                    interactor.openMediaOutputSwitcher()
                    interactor.collapseIsland()
                },
                size = CardOutputSize,
            ) {
                Icon(
                    Icons.Rounded.Cast,
                    stringResource(R.string.ax_dynamic_bar_output),
                    tint = OnCardText,
                    modifier = Modifier.size(CardOutputIcon),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = SpaceLg, end = SpaceMd),
            horizontalArrangement =
                Arrangement.spacedBy(CardControlSpacing, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CardControl(Icons.Rounded.SkipPrevious, R.string.ax_dynamic_bar_previous) {
                interactor.skipPrev()
            }
            CardControl(
                if (event.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                if (event.isPlaying) R.string.ax_dynamic_bar_pause else R.string.ax_dynamic_bar_play,
            ) {
                interactor.togglePlayPause()
            }
            CardControl(Icons.Rounded.SkipNext, R.string.ax_dynamic_bar_next) {
                interactor.skipNext()
            }
        }

        if (event.duration > 0L) {
            // The body's end padding is narrower, for the output button's own inset.
            Box(Modifier.padding(start = CardTimelineInset, end = CardTimelineInset + SpaceMd)) {
                MediaTimeline(event, interactor, onAlbumColour = true)
            }
        }
    }
}

@Composable
private fun CardControl(icon: ImageVector, description: Int, onClick: () -> Unit) {
    BareControlButton(onClick = onClick, size = CardControlSize) {
        Icon(
            icon,
            stringResource(description),
            tint = OnCardText,
            modifier = Modifier.size(CardControlIcon),
        )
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
    /** On the open card's album colour: solid white, where a fading trail and grey would drown. */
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
    // Captured in composition — the Canvas draw scope is not @Composable.
    val trackColor =
        if (onAlbumColour) Color.White.copy(alpha = 0.25f) else AlphaColors.DbStackCard.progressTrack
    val thumbColor = if (onAlbumColour) Color.White else AlphaColors.DbStackCard.progressThumb
    val timeColor =
        if (onAlbumColour) Color.White.copy(alpha = 0.8f) else AlphaColors.DbStackCard.textHint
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
                    .mediaScrubGesture(
                        durationMs = durationMs,
                        inset = thumbRadiusDp,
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
                    ),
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
                            if (onAlbumColour) SolidColor(thumbColor)
                            else MediaChrome.lockscreenProgressTrail(playedX, progressTip),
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
