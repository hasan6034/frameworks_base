package com.android.systemui.axdynamicbar.ui.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.systemui.axdynamicbar.shared.IslandActions
import com.android.systemui.haptics.slider.compose.ui.SliderHapticsViewModel
import kotlinx.coroutines.delay
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.shared.*
import com.android.systemui.res.R
import com.android.systemui.alpha.theme.AlphaColors


/**
 * The open island card's body for one event (A17: the card shows a single event; the A16
 * stacked list of every event is gone — other events stay reachable from the side bubble and
 * by swiping).
 */
@Composable
fun IslandEventCard(
    event: IslandEvent,
    interactor: IslandActions,
    /**
     * Whether the media card offers swipe-to-dismiss. Off while Settings' "Pin media player" is
     * on — a pinned card is one the user asked to keep.
     */
    mediaDismissable: Boolean = false,
    hapticsViewModelFactory: SliderHapticsViewModel.Factory,
    modifier: Modifier = Modifier,
) {
    val notifId = (event as? IslandEvent.Notification)?.id
    LaunchedEffect(notifId) { notifId?.let(interactor::onNotificationInteraction) }
    DisposableEffect(notifId) { onDispose { notifId?.let(interactor::onNotificationInteractionEnd) } }

    Box(modifier = modifier.widthIn(max = ExpandedMaxWidth).padding(horizontal = SpaceLg)) {
        if (event is IslandEvent.Media) {
            MediaCard(event, interactor, mediaDismissable)
        } else {
            MagneticSwipeToDismiss(onDismiss = { interactor.dismissEvent(event) }) {
                PrimaryCard {
                    AnimatedContent(
                        targetState = event,
                        transitionSpec = {
                            ((fadeIn(tween(180)) +
                                scaleIn(initialScale = 0.95f, animationSpec = tween(250))) togetherWith
                                (fadeOut(tween(120)) +
                                    scaleOut(targetScale = 0.95f, animationSpec = tween(200))))
                                .using(SizeTransform(clip = false, sizeAnimationSpec = { _, _ -> tween(250) }))
                        },
                        contentKey = { it::class.simpleName + it.id },
                        label = "expanded_card",
                    ) { animatedEvent ->
                        ExpandedEventContent(animatedEvent, interactor, hapticsViewModelFactory)
                    }
                }
            }
        }
    }
}

/**
 * Every notification the island holds, grouped by app, as A16 showed them when its notification
 * pill was tapped. In A17 this is the open card's body when the main entry is the notification
 * group.
 */
@Composable
fun NotificationGroupList(
    events: List<IslandEvent.Notification>,
    interactor: IslandActions,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val notifIds = remember(events) { events.map { it.id } }
    LaunchedEffect(notifIds) { notifIds.forEach { interactor.onNotificationInteraction(it) } }
    DisposableEffect(notifIds) {
        onDispose { notifIds.forEach { interactor.onNotificationInteractionEnd(it) } }
    }
    LaunchedEffect(events.isEmpty()) {
        if (events.isEmpty()) {
            delay(200)
            onCollapse()
        }
    }
    if (events.isEmpty()) return

    val notifGroups = remember(events) { events.groupBy { it.sbn.packageName }.values.toList() }
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }

    LazyColumn(
        modifier = modifier.widthIn(max = ExpandedMaxWidth),
        verticalArrangement = Arrangement.spacedBy(SpaceMd),
        contentPadding = PaddingValues(start = SpaceLg, end = SpaceLg, top = SpaceXxs, bottom = SpaceLg),
    ) {
        notifGroups.forEach { group ->
            if (group.size == 1) {
                val event = group.first()
                item(key = event.id) {
                    MagneticSwipeToDismiss(
                        onDismiss = { interactor.dismissEvent(event) },
                        modifier = Modifier.animateItem(),
                    ) {
                        PrimaryCard { NotificationExpanded(event, interactor) }
                    }
                }
            } else {
                val pkg = group.first().sbn.packageName
                val isExpanded = expandedGroups[pkg] == true
                item(key = "group_$pkg") {
                    MagneticSwipeToDismiss(
                        onDismiss = { group.forEach { interactor.dismissEvent(it) } },
                        modifier = Modifier.animateItem(),
                    ) {
                        PrimaryCard {
                            NotificationGroupCard(
                                notifications = group,
                                isExpanded = isExpanded,
                                onToggleExpand = { expandedGroups[pkg] = !isExpanded },
                                interactor = interactor,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ExpandedEventContent(
    event: IslandEvent,
    interactor: IslandActions,
    hapticsViewModelFactory: SliderHapticsViewModel.Factory,
) {
    when (event) {
        is IslandEvent.AudioRecording -> AudioRecordingExpanded(event, interactor)
        is IslandEvent.PromotedOngoing -> PromotedOngoingExpanded(event, interactor)
        is IslandEvent.Sports -> SportsExpanded(event, interactor)
        is IslandEvent.NowPlaying -> NowPlayingExpanded(event, interactor)
        is IslandEvent.Media -> MediaExpanded(event, interactor)
        is IslandEvent.Bluetooth -> BluetoothExpanded(event, interactor)
        is IslandEvent.Hotspot -> HotspotExpanded(event)
        is IslandEvent.Charging -> ChargingExpanded(event, interactor)
        is IslandEvent.Alarm -> AlarmExpanded(event, interactor)
        is IslandEvent.Timer -> TimerExpanded(event, interactor)
        is IslandEvent.Stopwatch -> StopwatchExpanded(event, interactor)
        is IslandEvent.RingerMode -> RingerModeExpanded(event, interactor)
        is IslandEvent.Vpn -> VpnExpanded(event)
        is IslandEvent.Clipboard -> ClipboardExpanded(event, interactor)
        is IslandEvent.Call -> CallExpanded(event, interactor)
        is IslandEvent.Notification -> NotificationExpanded(event, interactor)
        is IslandEvent.AppSwitch -> AppHistoryExpanded(event, interactor)
        is IslandEvent.Torch -> TorchExpanded(event, interactor, hapticsViewModelFactory)
        is IslandEvent.BiometricUnlock -> BiometricUnlockExpanded(event)
        // Indications are lane state, not stack events. Kept for sealed exhaustiveness.
        is IslandEvent.KeyguardIndication -> {}
        is IslandEvent.AospChip -> AospChipExpanded(event, interactor)
    }
}

@Composable
internal fun BiometricUnlockExpanded(event: IslandEvent.BiometricUnlock) {
    ExpandedCardLayout(
        accentColor = GreenAccent,
        icon = { glyph -> Icon(Icons.Filled.Check, null, tint = glyph, modifier = Modifier.size(26.dp)) },
        title = {
            Text(stringResource(R.string.ax_dynamic_bar_device_unlocked), color = OnCardText, style = MaterialTheme.typography.titleMedium)
            Text(event.sourceName, color = SubtleGray, style = MaterialTheme.typography.labelMedium)
        },
    )
}

@Composable
internal fun CallExpanded(event: IslandEvent.Call, interactor: IslandActions) {
    val context = LocalContext.current
    val isIncoming = event.callType.contains("incoming", ignoreCase = true)
    val accent = if (isIncoming) GreenAccent else BlueAccent

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                try { event.sbn.notification?.contentIntent?.sendWithBal(context) }
                catch (_: Exception) {}
                interactor.collapseIsland()
            },
        verticalArrangement = Arrangement.spacedBy(SpaceLg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ShapeLg)
                .background(AlphaColors.DbStackCard.sectionSurface(accent))
                .padding(SpaceLg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SpaceLg),
        ) {
            // Caller photo or app icon
            val photo = event.callerPhoto ?: event.appIcon
            if (photo != null) {
                Image(
                    bitmap = photo.toScaledBitmap(SizeCompactIcon),
                    contentDescription = null,
                    modifier = Modifier
                        .size(SizeCompactIcon)
                        .clip(CircleShape),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(SpaceXxs),
            ) {
                Text(
                    if (isIncoming) stringResource(R.string.ax_dynamic_bar_incoming_call)
                    else stringResource(R.string.ax_dynamic_bar_call),
                    color = SubtleGray,
                    style = MaterialTheme.typography.labelSmall,
                )
                Text(
                    event.callerName ?: event.number ?: "",
                    color = OnCardText,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Call timer for active calls
            if (!isIncoming && event.callStartTimeMs > 0L) {
                CallElapsedTimer(event.callStartTimeMs, accent)
            }
        }

        // Number subtitle if caller name is present
        if (event.callerName != null && event.number != null) {
            Text(
                event.number,
                color = SubtleGray,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        // Action buttons
        if (event.actions.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SpaceLg),
            ) {
                event.actions.forEach { action ->
                    val isDestructive = action.label.toString().lowercase().let {
                        it.contains("decline") || it.contains("reject") || it.contains("hang up")
                    }
                    val isAnswer = action.label.toString().lowercase().let {
                        it.contains("answer") || it.contains("accept")
                    }
                    ExpressivePillButton(
                        label = action.label.toString(),
                        contentColor = AlphaColors.onAccentColor,
                        backgroundColor = if (isDestructive) RedAccent
                            else if (isAnswer) GreenAccent
                            else accent,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            try { action.action.actionIntent?.sendWithBal(context) }
                            catch (_: Exception) {}
                            interactor.collapseIsland()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CallElapsedTimer(startTimeMs: Long, color: Color) {
    var elapsedMs by remember(startTimeMs) {
        mutableLongStateOf((System.currentTimeMillis() - startTimeMs).coerceAtLeast(0L))
    }
    LaunchedEffect(startTimeMs) {
        while (true) {
            delay(1000)
            elapsedMs = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(0L)
        }
    }
    Text(
        formatElapsedTime(elapsedMs),
        color = color,
        style = MaterialTheme.typography.labelMedium,
    )
}

@Composable
internal fun PrimaryCard(content: @Composable () -> Unit) {
    val chrome = islandCardChrome()
    Box(
        modifier =
            Modifier.fillMaxWidth()
                .clip(ShapeCard)
                .background(chrome.body)
                .border(1.dp, chrome.border, ShapeCard)
                .pointerInput(Unit) { detectTapGestures {} }
                .padding(SpaceXxl)
    ) {
        content()
    }
}

