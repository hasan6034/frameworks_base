/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.shared

/**
 * Which two events the island shows, and in which state it is. Pure logic, host tested.
 *
 * The island shows a main event in the pill and a second one in the side bubble. `ordered` is
 * every event id in priority order, with all notifications folded into [NOTIFICATION_GROUP_ID].
 */
const val NOTIFICATION_GROUP_ID = "notification"

/** [manualMainId] is set when the user picked the main event (swap or swipe). */
data class IslandSelection(
    val mainId: String? = null,
    val secondId: String? = null,
    val manualMainId: String? = null,
)

private fun withMain(ordered: List<String>, main: String?, second: String?, manual: String?) =
    IslandSelection(main, second ?: ordered.firstOrNull { it != main }, manual)

/**
 * Rebuilds the selection after the events changed from [previous] to [ordered].
 *
 * Without a manual pick the two highest-priority events show. A manual pick is kept while its
 * event lasts, unless a new event arrives ahead of it: that one takes the pill and the picked
 * event moves to the bubble.
 */
fun reselect(ordered: List<String>, previous: List<String>, sel: IslandSelection): IslandSelection {
    if (ordered.isEmpty()) return IslandSelection()
    val manual = sel.manualMainId?.takeIf { it in ordered }
        ?: return withMain(ordered, ordered[0], null, null)
    val manualIndex = ordered.indexOf(manual)
    val newcomer = ordered.take(manualIndex).firstOrNull { it !in previous }
    if (newcomer != null) return withMain(ordered, newcomer, manual, null)
    return withMain(ordered, manual, null, manual)
}

/** Tapping the bubble: the two events trade places. */
/** [main] in the pill, as if picked by hand. */
fun pinned(ordered: List<String>, main: String): IslandSelection =
    withMain(ordered, main, null, main)

fun swap(ordered: List<String>, sel: IslandSelection): IslandSelection {
    val second = sel.secondId?.takeIf { it in ordered } ?: return sel
    return IslandSelection(second, sel.mainId?.takeIf { it in ordered }, second)
}

/** Swiping the pill: the main event moves [step] places along the priority order, wrapping. */
fun cycle(ordered: List<String>, sel: IslandSelection, step: Int): IslandSelection {
    if (ordered.isEmpty()) return IslandSelection()
    val index = ordered.indexOf(sel.mainId).coerceAtLeast(0)
    val size = ordered.size
    val main = ordered[((index + step) % size + size) % size]
    return withMain(ordered, main, null, main)
}

enum class IslandMode {
    HIDDEN,
    /** The pill (and bubble) around the camera. */
    COMPACT,
    /** The pill grown to show an incoming notification, for a few seconds. */
    ALERT,
    /** The open card. */
    EXPANDED,
}

sealed interface IslandInput {
    data object Tap : IslandInput
    data object AlertArrived : IslandInput
    data object AlertTimeout : IslandInput
    data object Collapse : IslandInput
    data class EventsChanged(val count: Int) : IslandInput
}

/** The next mode, and whether the alert's auto-hide timer starts again. */
data class ModeStep(val mode: IslandMode, val restartAlertTimer: Boolean = false)

fun nextMode(current: IslandMode, input: IslandInput): ModeStep =
    when (input) {
        IslandInput.Tap ->
            ModeStep(
                when (current) {
                    IslandMode.COMPACT, IslandMode.ALERT -> IslandMode.EXPANDED
                    IslandMode.EXPANDED -> IslandMode.COMPACT
                    IslandMode.HIDDEN -> IslandMode.HIDDEN
                }
            )
        IslandInput.Collapse ->
            ModeStep(if (current == IslandMode.EXPANDED) IslandMode.COMPACT else current)
        // An open card is not interrupted (A16: no alert while the panel is open).
        IslandInput.AlertArrived ->
            if (current == IslandMode.EXPANDED) ModeStep(current) else ModeStep(IslandMode.ALERT, true)
        IslandInput.AlertTimeout ->
            ModeStep(if (current == IslandMode.ALERT) IslandMode.COMPACT else current)
        is IslandInput.EventsChanged ->
            ModeStep(
                when {
                    input.count == 0 && current == IslandMode.ALERT -> current
                    input.count == 0 -> IslandMode.HIDDEN
                    current == IslandMode.HIDDEN -> IslandMode.COMPACT
                    else -> current
                }
            )
    }
