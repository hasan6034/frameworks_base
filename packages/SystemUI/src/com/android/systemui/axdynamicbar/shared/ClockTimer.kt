/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.shared

import kotlin.math.abs

val CLOCK_PACKAGES = setOf("com.google.android.deskclock", "com.android.deskclock")

/** What to do with the timer shown while Clock is on screen; see [heldTimer]. */
enum class HeldTimer {
    KEEP,
    DROP,
    SHOW,
}

private val ALARM_LINE = Regex("""Alarm\{\S+ type \d+ origWhen \d+ whenElapsed (\d+) (\S+)\}""")
private const val TIMER_TAG_END = ".TIMER_EXPIRED"

/**
 * When the first of Clock's running timers ends, in elapsed realtime, out of the alarm service's
 * [dump]; null if none runs. Only pending alarms are written as "Alarm{", the history is not.
 */
fun timerEndElapsed(dump: String, packages: Set<String>, nowElapsed: Long): Long? =
    dump
        .lineSequence()
        .zipWithNext()
        .mapNotNull { (line, next) ->
            val (time, owner) = ALARM_LINE.find(line)?.destructured ?: return@mapNotNull null
            val isTimer =
                owner in packages &&
                    next.trimStart().startsWith("tag=") &&
                    next.trimEnd().endsWith(TIMER_TAG_END)
            time.toLongOrNull()?.takeIf { isTimer && it > nowElapsed }
        }
        .minOrNull()

/** The same timer measured twice differs by less than this. */
private const val SAME_TIMER_MS = 1_500L

fun isSameTimer(endMs: Long, otherEndMs: Long): Boolean = abs(endMs - otherEndMs) < SAME_TIMER_MS

/**
 * Compares the timer shown with the one Clock has running ([runningEndMs], null for none). A
 * paused timer has no alarm, so nothing can be said against one.
 */
fun heldTimer(shownEndMs: Long?, shownPaused: Boolean, runningEndMs: Long?): HeldTimer =
    when {
        runningEndMs == null ->
            if (shownEndMs == null || shownPaused) HeldTimer.KEEP else HeldTimer.DROP
        shownEndMs == null || shownPaused || !isSameTimer(shownEndMs, runningEndMs) ->
            HeldTimer.SHOW
        else -> HeldTimer.KEEP
    }

/**
 * The time a paused timer or stopwatch stands at: as its notification says ([postedMs]), else as
 * already shown ([shownMs]), else [measuredMs], what was on it when it paused. Null if unknown.
 */
fun pausedCount(postedMs: Long?, shownMs: Long?, measuredMs: Long): Long? =
    postedMs ?: shownMs ?: measuredMs.takeIf { it > 0L }

/** Whether Clock's own [label] ("Timer paused") already has the word [paused] in it. */
fun saysPaused(label: String, paused: String): Boolean = label.contains(paused, ignoreCase = true)
