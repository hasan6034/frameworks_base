package com.android.systemui.axdynamicbar.ui.compose

import com.android.systemui.axdynamicbar.shared.cardEnter
import com.android.systemui.axdynamicbar.shared.callRipples
import com.android.systemui.axdynamicbar.shared.callerNumber
import com.android.systemui.axdynamicbar.shared.IslandCardPadding
import com.android.systemui.axdynamicbar.shared.FromStart
import androidx.compose.ui.res.stringResource
import com.android.systemui.res.R
import com.android.systemui.axdynamicbar.shared.ActionChip
import com.android.systemui.axdynamicbar.shared.CallActions
import com.android.systemui.axdynamicbar.shared.CallButton
import com.android.systemui.axdynamicbar.shared.CardTitle
import com.android.systemui.axdynamicbar.shared.NamedActions
import com.android.systemui.axdynamicbar.shared.OnCardSecondary
import com.android.systemui.axdynamicbar.shared.PrimaryPill
import com.android.systemui.axdynamicbar.shared.RoundAction
import com.android.systemui.axdynamicbar.shared.callButtonOf
import com.android.systemui.axdynamicbar.shared.send
import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.util.Log
import androidx.compose.animation.core.spring
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.compose.animation.scene.ContentScope
import com.android.compose.animation.scene.ElementKey
import com.android.compose.animation.scene.SceneKey
import com.android.compose.animation.scene.SceneTransitionLayout
import com.android.compose.animation.scene.rememberMutableSceneTransitionLayoutState
import com.android.compose.animation.scene.transitions
import com.android.systemui.axdynamicbar.shared.IslandActions
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.shared.AlphaIconBg
import com.android.systemui.axdynamicbar.shared.AlphaSubtle
import com.android.systemui.axdynamicbar.shared.CardBg
import com.android.systemui.axdynamicbar.shared.CardBorderBrush
import com.android.systemui.axdynamicbar.shared.DarkCard
import com.android.systemui.axdynamicbar.shared.ExpressivePillButton
import com.android.systemui.axdynamicbar.shared.GreenAccent
import com.android.systemui.axdynamicbar.shared.OnCardText
import com.android.systemui.axdynamicbar.shared.RedAccent
import com.android.systemui.axdynamicbar.shared.ShapeCard
import com.android.systemui.axdynamicbar.shared.ShapeChip
import com.android.systemui.axdynamicbar.shared.ShapeIconMedium
import com.android.systemui.axdynamicbar.shared.ShapeSm
import com.android.systemui.axdynamicbar.shared.SizeCompactIcon
import com.android.systemui.axdynamicbar.shared.SizeIconSm
import com.android.systemui.axdynamicbar.shared.SpaceLg
import com.android.systemui.axdynamicbar.shared.SpaceMd
import com.android.systemui.axdynamicbar.shared.SpaceSm
import com.android.systemui.axdynamicbar.shared.SpaceXs
import com.android.systemui.axdynamicbar.shared.SpaceXxl
import com.android.systemui.axdynamicbar.shared.SubtleGray
import com.android.systemui.axdynamicbar.shared.chipAccentColorFor
import com.android.systemui.axdynamicbar.shared.chipContentColorOn
import com.android.systemui.axdynamicbar.shared.sendWithBal
import com.android.systemui.axdynamicbar.shared.toScaledBitmap
import com.android.systemui.alpha.theme.AlphaColors

private const val MAX_EXPANDED_ACTIONS = 3
private val ThumbnailSize = 44.dp

private object AlertCardScenes {
    val Compact = SceneKey("AlertCompact")
    val Collapsed = SceneKey("AlertCollapsed")
    val Expanded = SceneKey("AlertExpanded")
}

private object AlertCardElements {
    val AppIcon = ElementKey("AlertAppIcon")
    val CompactLabel = ElementKey("AlertCompactLabel")
    val CompactExpand = ElementKey("AlertCompactExpand")
    val Avatar = ElementKey("AlertAvatar")
    val SenderName = ElementKey("AlertSenderName")
    val CardContent = ElementKey("AlertCardContent")
    val CardExpand = ElementKey("AlertCardExpand")
}

private const val SPRING_STIFFNESS = 500f
private const val SPRING_DAMPING = 0.9f

private val alertCardTransitions = transitions {
    from(AlertCardScenes.Compact, to = AlertCardScenes.Expanded) {
        spec = spring(stiffness = SPRING_STIFFNESS, dampingRatio = SPRING_DAMPING)
        sharedElement(AlertCardElements.AppIcon)
        fade(AlertCardElements.CompactLabel)
        fade(AlertCardElements.CompactExpand)
        fade(AlertCardElements.CardContent)
        fade(AlertCardElements.CardExpand)
    }
    from(AlertCardScenes.Compact, to = AlertCardScenes.Collapsed) {
        spec = spring(stiffness = SPRING_STIFFNESS, dampingRatio = SPRING_DAMPING)
        sharedElement(AlertCardElements.AppIcon)
        fade(AlertCardElements.CompactLabel)
        fade(AlertCardElements.CompactExpand)
        fade(AlertCardElements.CardContent)
        fade(AlertCardElements.CardExpand)
    }
    from(AlertCardScenes.Collapsed, to = AlertCardScenes.Expanded) {
        spec = spring(stiffness = SPRING_STIFFNESS, dampingRatio = SPRING_DAMPING)
        sharedElement(AlertCardElements.AppIcon)
        sharedElement(AlertCardElements.Avatar)
        sharedElement(AlertCardElements.SenderName)
        sharedElement(AlertCardElements.CardExpand)
    }
}

private fun IslandEvent.Notification.open(context: Context) {
    try { sbn.notification?.contentIntent?.sendWithBal(context) }
    catch (_: PendingIntent.CanceledException) {}
}

private suspend fun PointerInputScope.detectInteractionGesture(
    onStart: () -> Unit,
    onEnd: () -> Unit,
) {
    awaitEachGesture {
        var ev: PointerEvent
        do {
            ev = awaitPointerEvent(PointerEventPass.Final)
        } while (!ev.changes.any { it.changedToDownIgnoreConsumed() })
        onStart()
        do {
            ev = awaitPointerEvent(PointerEventPass.Final)
        } while (ev.changes.any { it.pressed })
        onEnd()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NotificationAlertCard(
    notification: IslandEvent.Notification,
    interactor: IslandActions,
    onDismiss: () -> Unit,
    initiallyCompact: Boolean = false,
    /** Room for the camera above the text; as much a part of the card as the rest. */
    cameraRow: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val extras = notification.sbn.notification?.extras
    val isCall = extras?.let {
        it.containsKey(Notification.EXTRA_ANSWER_INTENT) ||
            it.containsKey(Notification.EXTRA_DECLINE_INTENT) ||
            it.containsKey(Notification.EXTRA_HANG_UP_INTENT)
    } ?: false
    val title = notification.title
    val body = notification.text
    val hasTitleAndBody = title != null && title != notification.senderName && !body.isNullOrEmpty()
    val hasExtraActions = notification.actions.size > 2
    val hasExpandableContent = !isCall && (hasTitleAndBody || hasExtraActions)
    val accent = chipAccentColorFor(notification)
    var showReply by remember(notification.sbn.key) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val initialScene = if (initiallyCompact && !isCall) AlertCardScenes.Compact
        else AlertCardScenes.Expanded
    val stlState = rememberMutableSceneTransitionLayoutState(
        initialScene = initialScene,
        transitions = alertCardTransitions,
    )

    DisposableEffect(Unit) {
        onDispose { interactor.onNotificationAlertInteractionEnd() }
    }

    // Typing is interaction, and the IME sends no pointer events to this card. Without this the
    // only thing holding the dismissal timer off is a finger on the card, so the reply field
    // opens, the finger lifts, and the card leaves ~4.5s later with a half-written message in
    // it. Keyed on showReply: the false->true edge pins, true->false releases, and the initial
    // composition does neither, leaving the timer showNotificationAlert() already started.
    DisposableEffect(showReply) {
        if (showReply) interactor.onNotificationAlertInteractionStart()
        onDispose { if (showReply) interactor.onNotificationAlertInteractionEnd() }
    }

    MagneticSwipeToDismiss(
        onDismiss = {
            if (showReply) interactor.onFocusableRequested?.invoke(false)
            onDismiss()
        },
        modifier = modifier,
        allowUpDismiss = true,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .pointerInput(Unit) {
                    detectInteractionGesture(
                        onStart = interactor::onNotificationAlertInteractionStart,
                        onEnd = interactor::onNotificationAlertInteractionEnd,
                    )
                }
                .pointerInput(Unit) { detectTapGestures {} }
                .clip(ShapeCard),
        ) {
            Spacer(
                Modifier.fillMaxWidth().height(cameraRow).pointerInput(notification, isCall) {
                    detectTapGestures {
                        notification.open(context)
                        interactor.onFocusableRequested?.invoke(false)
                        if (!isCall) onDismiss()
                    }
                }
            )
            SceneTransitionLayout(state = stlState) {
                scene(AlertCardScenes.Compact) {
                    CompactScene(
                        notification = notification,
                        accent = accent,
                        onExpand = {
                            stlState.setTargetScene(AlertCardScenes.Expanded, scope)
                        },
                    )
                }
                scene(AlertCardScenes.Collapsed) {
                    CardScene(
                        notification = notification,
                        accent = accent,
                        expanded = false,
                        isCall = isCall,
                        initiallyCompact = initiallyCompact,
                        hasExpandableContent = hasExpandableContent,
                        hasTitleAndBody = hasTitleAndBody,
                        showReply = showReply,
                        interactor = interactor,
                        onDismiss = onDismiss,
                        onExpandToggle = {
                            stlState.setTargetScene(AlertCardScenes.Expanded, scope)
                        },
                        onCollapseToCompact = {
                            stlState.setTargetScene(AlertCardScenes.Compact, scope)
                        },
                        onShowReply = { showReply = true },
                        onSentReply = { showReply = false; onDismiss() },
                    )
                }
                scene(AlertCardScenes.Expanded) {
                    CardScene(
                        notification = notification,
                        accent = accent,
                        expanded = true,
                        isCall = isCall,
                        initiallyCompact = initiallyCompact,
                        hasExpandableContent = hasExpandableContent,
                        hasTitleAndBody = hasTitleAndBody,
                        showReply = showReply,
                        interactor = interactor,
                        onDismiss = onDismiss,
                        onExpandToggle = {
                            val target = if (initiallyCompact) AlertCardScenes.Compact
                                else AlertCardScenes.Collapsed
                            stlState.setTargetScene(target, scope)
                        },
                        onCollapseToCompact = {
                            stlState.setTargetScene(AlertCardScenes.Compact, scope)
                        },
                        onShowReply = { showReply = true },
                        onSentReply = { showReply = false; onDismiss() },
                    )
                }
            }
        }
    }
}

@Composable
private fun ContentScope.CompactScene(
    notification: IslandEvent.Notification,
    accent: Color,
    onExpand: () -> Unit,
) {
    Surface(
        onClick = onExpand,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = SpaceXxl, vertical = SpaceMd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SpaceSm),
        ) {
            notification.appIcon?.let { icon ->
                Image(
                    bitmap = icon.toScaledBitmap(SizeIconSm),
                    contentDescription = null,
                    modifier = Modifier
                        .element(AlertCardElements.AppIcon)
                        .size(SizeIconSm)
                        .clip(ShapeSm),
                )
            }
            Row(
                modifier = Modifier
                    .element(AlertCardElements.CompactLabel)
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(SpaceSm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val label = notification.senderName
                    ?: notification.title
                    ?: notification.appName
                Text(
                    label,
                    color = OnCardText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val preview = notification.text ?: notification.title ?: ""
                if (preview.isNotEmpty() && preview != label) {
                    Text(
                        "· $preview",
                        color = SubtleGray,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }
            ExpandChip(
                Icons.Filled.ExpandMore,
                onExpand,
                Modifier.element(AlertCardElements.CompactExpand),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ContentScope.CardScene(
    notification: IslandEvent.Notification,
    accent: Color,
    expanded: Boolean,
    isCall: Boolean,
    initiallyCompact: Boolean,
    hasExpandableContent: Boolean,
    hasTitleAndBody: Boolean,
    showReply: Boolean,
    interactor: IslandActions,
    onDismiss: () -> Unit,
    onExpandToggle: () -> Unit,
    onCollapseToCompact: () -> Unit,
    onShowReply: () -> Unit,
    onSentReply: () -> Unit,
) {
    val context = LocalContext.current
    val title = notification.title
    // "Incoming call" is what the two buttons say; whose number it is they do not.
    val body = if (isCall) callerNumber(notification.text) else notification.text
    val callActions = if (isCall) notification.actions else emptyList()

    Column(modifier = Modifier.element(AlertCardElements.CardContent).fillMaxWidth()) {
        Surface(
            onClick = {
                notification.open(context)
                if (showReply) interactor.onFocusableRequested?.invoke(false)
                if (!isCall) onDismiss()
            },
            color = Color.Transparent,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(IslandCardPadding),
                verticalArrangement = Arrangement.spacedBy(SpaceLg),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = if (isCall) Alignment.CenterVertically else Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(SpaceLg),
                ) {
                    val still = Modifier.element(AlertCardElements.Avatar).cardEnter(0)
                    NotifAvatar(
                        notification,
                        accent,
                        SizeCompactIcon,
                        if (isCall) still.callRipples(CallRipple) else still,
                    )

                    Column(
                        modifier = Modifier.weight(1f).cardEnter(1, FromStart),
                        verticalArrangement = Arrangement.spacedBy(SpaceXs),
                    ) {
                        val sender = notification.senderName ?: title ?: notification.appName
                        // The picture says which app wrote; of a group one wants to know which.
                        val group =
                            notification.conversationTitle?.takeIf {
                                notification.isGroupConversation && it != sender
                            }
                        Text(
                            listOfNotNull(sender, group).joinToString(" · "),
                            color = OnCardText,
                            style = CardTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.element(AlertCardElements.SenderName),
                        )

                        if (expanded) {
                            if (hasTitleAndBody && !isCall && title != sender) {
                                Text(
                                    title!!,
                                    color = OnCardText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    body!!,
                                    color = OnCardSecondary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 8,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else {
                                val preview = body ?: title?.takeIf { it != sender } ?: ""
                                if (preview.isNotEmpty()) {
                                    Text(
                                        preview,
                                        color = OnCardSecondary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 10,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        } else {
                            val preview = body ?: title?.takeIf { it != sender } ?: ""
                            if (preview.isNotEmpty()) {
                                Text(
                                    preview,
                                    color = OnCardSecondary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    if (isCall) {
                        Box(Modifier.cardEnter(2)) {
                            CallActions(notification.sbn, callActions) { action ->
                                action.send(context)
                                onDismiss()
                            }
                        }
                    }
                    notification.notificationImage?.takeIf { !isCall }?.let { img ->
                        Image(
                            bitmap = img.toScaledBitmap(ThumbnailSize),
                            contentDescription = null,
                            modifier = Modifier.cardEnter(2).size(ThumbnailSize).clip(ShapeSm),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    if (!isCall && !showReply) {
                        val expandMod = Modifier.element(AlertCardElements.CardExpand)
                        if (initiallyCompact) {
                            ExpandChip(Icons.Filled.ExpandLess, onCollapseToCompact, expandMod)
                        } else if (hasExpandableContent) {
                            ExpandChip(
                                if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                onExpandToggle,
                                expandMod,
                            )
                        }
                    }
                }
            }
        }

        if (isCall && callActions.all { callButtonOf(notification.sbn, it) == CallButton.OTHER }) {
            // Nothing says which button ends the call, so they keep their names.
            Box(Modifier.padding(horizontal = IslandCardPadding).padding(bottom = IslandCardPadding)) {
                NamedActions(callActions.take(2)) { action ->
                    action.send(context)
                    onDismiss()
                }
            }
        }

        val hasReply = notification.replyAction != null
        val hasActions = notification.actions.isNotEmpty() || hasReply
        if (!isCall && !showReply && hasActions) {
            Box(
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = IslandCardPadding)
                    .padding(bottom = IslandCardPadding)
                    .cardEnter(3),
            ) {
                val count =
                    when {
                        expanded -> MAX_EXPANDED_ACTIONS
                        hasReply -> 1
                        else -> 2
                    }
                AlertActions(notification, count, onDismiss, onShowReply)
            }
        }

        if (showReply && notification.replyAction != null) {
            ReplyField(
                reply = notification.replyAction!!,
                accent = accent,
                interactor = interactor,
                onSent = onSentReply,
            )
        }
    }
}

@Composable
private fun NotifAvatar(
    notification: IslandEvent.Notification,
    accent: Color,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val icon = notification.senderIcon ?: notification.appIcon
    val isRound = notification.isConversation && notification.senderIcon != null

    if (notification.senderIcon != null && notification.appIcon != null) {
        Box(modifier = modifier) {
            BadgedContactIcon(icon!!, notification.appIcon!!, size, (size.value * 0.44f).dp, isRound)
        }
    } else if (icon != null) {
        Box(
            modifier = modifier.size(size).clip(if (isRound) CircleShape else ShapeIconMedium),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = icon.toScaledBitmap(size),
                contentDescription = null,
                modifier = Modifier.size(size),
                contentScale = ContentScale.Crop,
            )
        }
    } else {
        Box(
            modifier = modifier.size(size).clip(ShapeIconMedium).background(accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Notifications, null, tint = AlphaColors.onAccentColor, modifier = Modifier.size(SizeIconSm))
        }
    }
}

/** The first button is the solid one: a reply where there is one, else the app's first. */
@Composable
private fun AlertActions(
    notification: IslandEvent.Notification,
    count: Int,
    onDismiss: () -> Unit,
    onReplyClick: () -> Unit,
) {
    val context = LocalContext.current
    val reply = notification.replyAction
    val actions = notification.actions.take(count)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SpaceMd),
    ) {
        if (reply != null) {
            PrimaryPill(
                reply.label.toString(),
                Modifier.weight(1f),
                icon = Icons.AutoMirrored.Filled.Reply,
                onClick = onReplyClick,
            )
        }
        actions.forEachIndexed { index, action ->
            val label = action.label.toString()
            val onClick = {
                action.send(context)
                onDismiss()
            }
            if (reply == null && index == 0) {
                PrimaryPill(label, Modifier.weight(1f), onClick = onClick)
            } else {
                ActionChip(label, modifier = Modifier.weight(1f), onClick = onClick)
            }
        }
    }
}

private val CallRipple = Color(0xFF7FA4F7)

@Composable
private fun ExpandChip(icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label =
        stringResource(
            if (icon == Icons.Filled.ExpandMore) R.string.ax_dynamic_bar_show_more
            else R.string.ax_dynamic_bar_show_less
        )
    Box(modifier) {
        RoundAction(
            icon,
            label,
            fill = Color.Transparent,
            tint = SubtleGray,
            size = 40.dp,
            iconSize = 20.dp,
            onClick = onClick,
        )
    }
}

@Composable
private fun ReplyField(
    reply: IslandEvent.ReplyAction,
    accent: Color,
    interactor: IslandActions,
    onSent: () -> Unit,
) {
    var replyText by remember { mutableStateOf("") }
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }

    DisposableEffect(Unit) {
        interactor.onFocusableRequested?.invoke(true)
        onDispose { interactor.onFocusableRequested?.invoke(false) }
    }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = SpaceLg, vertical = SpaceMd)
            .height(40.dp)
            .clip(ShapeChip)
            .background(DarkCard),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = replyText,
            onValueChange = { replyText = it },
            modifier = Modifier.weight(1f)
                .padding(horizontal = SpaceLg)
                .focusRequester(focusRequester),
            textStyle = MaterialTheme.typography.bodySmall.copy(color = OnCardText),
            singleLine = true,
            cursorBrush = SolidColor(accent),
            decorationBox = { inner ->
                if (replyText.isEmpty()) {
                    Text(reply.label.toString(), color = SubtleGray, style = MaterialTheme.typography.bodySmall)
                }
                inner()
            },
        )
        if (replyText.isNotEmpty()) {
            Surface(
                onClick = {
                    val intent = Intent().apply {
                        val results = Bundle().apply {
                            putCharSequence(reply.remoteInput.resultKey, replyText)
                        }
                        RemoteInput.addResultsToIntent(arrayOf(reply.remoteInput), this, results)
                    }
                    try { reply.action.actionIntent?.sendWithBal(context, intent) }
                    catch (e: Exception) { Log.w("NotificationReply", "Failed to send reply", e) }
                    replyText = ""
                    interactor.onFocusableRequested?.invoke(false)
                    onSent()
                },
                shape = CircleShape,
                color = accent,
                modifier = Modifier.size(32.dp).padding(SpaceXs),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.Send, null, tint = chipContentColorOn(accent), modifier = Modifier.size(14.dp))
                }
            }
            Spacer(Modifier.width(SpaceXs))
        }
    }
}
