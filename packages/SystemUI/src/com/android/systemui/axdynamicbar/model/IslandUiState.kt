package com.android.systemui.axdynamicbar.model

import android.app.Notification
import android.app.PendingIntent
import android.service.notification.StatusBarNotification
import com.android.systemui.axdynamicbar.shared.CLOCK_PACKAGES
import com.android.systemui.axdynamicbar.shared.IslandSelection
import com.android.systemui.axdynamicbar.shared.NOTIFICATION_GROUP_ID

data class IslandUiState(
    val events: List<IslandEvent> = emptyList(),
    val islandState: IslandState = IslandState.HIDDEN,
    /** Main (pill) and second (bubble) event ids; see IslandSelection.kt. */
    val selection: IslandSelection = IslandSelection(),
    val manuallyHidden: Boolean = false,
    val forceVisible: Boolean = false,
    val notificationAlert: IslandEvent.Notification? = null,
) {

    val shouldShow: Boolean
        get() = islandState == IslandState.CHIP || notificationAlert != null

    val isChip: Boolean
        get() = islandState == IslandState.CHIP

    /** Priority order, every notification folded into one [NOTIFICATION_GROUP_ID] entry. */
    val orderedIds: List<String>
        get() = events.map { it.islandKey }.distinct()

    val notificationEvents: List<IslandEvent.Notification>
        get() = events.filterIsInstance<IslandEvent.Notification>()

    val notificationCount: Int
        get() = notificationEvents.size

    /** The event behind an id of [orderedIds]; the notification group shows its newest one. */
    fun eventFor(id: String?): IslandEvent? =
        when (id) {
            null -> null
            NOTIFICATION_GROUP_ID -> notificationEvents.maxByOrNull { it.sbn.postTime }
            else -> events.firstOrNull { it.id == id }
        }

    /** What the pill shows. */
    val mainEvent: IslandEvent?
        get() = eventFor(selection.mainId) ?: events.firstOrNull()

    /** What the side bubble shows, if anything. */
    val secondEvent: IslandEvent?
        get() = eventFor(selection.secondId)?.takeIf { it.islandKey != mainEvent?.islandKey }

    val topEvent: IslandEvent?
        get() = mainEvent

    /** The events the island draws: the pill's and the bubble's. */
    val shownEvents: List<IslandEvent>
        get() = listOfNotNull(mainEvent, secondEvent)

    val activeEvents: List<IslandEvent>
        get() = events.filter { it !is IslandEvent.Notification }
}

/**
 * Status bar notification keys that are already represented in the Dynamic Bar chip / alert card.
 * Used to suppress duplicate tray icons and a second heads-up for a key the island is already
 * showing. First-post routing lives in HeadsUpCoordinator, not here.
 */
fun IslandUiState.mirroredStatusBarNotificationKeys(): Set<String> {
    if (!shouldShow) return emptySet()
    val keys = LinkedHashSet<String>()
    topEvent?.let { ev ->
        when (ev) {
            is IslandEvent.PromotedOngoing -> keys.add(ev.sbn.key)
            is IslandEvent.Notification -> keys.add(ev.sbn.key)
            is IslandEvent.Sports -> ev.sbn?.let { keys.add(it.key) }
            is IslandEvent.NowPlaying -> ev.sbn?.let { keys.add(it.key) }
            else -> {}
        }
    }
    notificationAlert?.let { keys.add(it.sbn.key) }
    return keys
}

/** The event's entry in [IslandUiState.orderedIds]: all notifications share one. */
val IslandEvent.islandKey: String
    get() = if (this is IslandEvent.Notification) NOTIFICATION_GROUP_ID else id

/**
 * The apps the event speaks for. While one of them is on screen the island leaves the event
 * out, as HyperOS and iPhone do: the player shows the music itself.
 */
val IslandEvent.ownerPackages: Set<String>
    get() =
        when (this) {
            is IslandEvent.Media -> setOfNotNull(packageName.takeIf { it.isNotEmpty() })
            is IslandEvent.Notification -> setOf(sbn.packageName)
            is IslandEvent.PromotedOngoing -> setOf(sbn.packageName)
            is IslandEvent.Call -> setOf(sbn.packageName)
            is IslandEvent.Sports -> setOfNotNull(sbn?.packageName)
            is IslandEvent.Timer, is IslandEvent.Stopwatch, is IslandEvent.Alarm -> CLOCK_PACKAGES
            is IslandEvent.AudioRecording -> setOfNotNull(contentIntent?.creatorPackage)
            else -> emptySet()
        }

/**
 * What a window opened from the event's card shows: [intent], or else the first installed app of
 * [packages] as it was left. [userId] is negative for the current user.
 */
data class WindowTarget(
    val packages: List<String>,
    val userId: Int = -1,
    val intent: PendingIntent? = null,
)

/** Null for an event that is not some app's, e.g. the torch. */
val IslandEvent.windowTarget: WindowTarget?
    get() =
        when (this) {
            is IslandEvent.Media ->
                packageName.takeIf { it.isNotEmpty() }?.let { WindowTarget(listOf(it)) }
            is IslandEvent.Notification -> sbn.windowTarget()
            is IslandEvent.PromotedOngoing -> sbn.windowTarget()
            is IslandEvent.Call -> sbn.windowTarget()
            is IslandEvent.Sports -> sbn?.windowTarget()
            is IslandEvent.Timer -> clockTarget(contentIntent)
            is IslandEvent.Stopwatch -> clockTarget(contentIntent)
            is IslandEvent.Alarm -> clockTarget(null)
            is IslandEvent.AudioRecording ->
                contentIntent?.creatorPackage?.let { WindowTarget(listOf(it), intent = contentIntent.ifActivity()) }
            else -> null
        }

private fun StatusBarNotification.windowTarget() =
    WindowTarget(listOf(packageName), user.identifier, notification?.contentIntent.ifActivity())

private fun clockTarget(intent: PendingIntent?): WindowTarget {
    val opens = intent.ifActivity()
    return WindowTarget(listOfNotNull(opens?.creatorPackage) + CLOCK_PACKAGES, intent = opens)
}

/** Only an activity can be told which display to open on. */
private fun PendingIntent?.ifActivity(): PendingIntent? = this?.takeIf { it.isActivity }

/**
 * Whether the event's app closes into the island even where it would shrink into a
 * picture-in-picture window. Only turn-by-turn directions: the island says the same thing, while
 * a video or a video call has nowhere else to go.
 */
val IslandEvent.replacesPip: Boolean
    get() =
        this is IslandEvent.PromotedOngoing &&
            sbn.notification?.category == Notification.CATEGORY_NAVIGATION
