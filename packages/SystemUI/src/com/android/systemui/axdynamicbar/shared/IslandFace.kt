/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.axdynamicbar.shared

import kotlin.math.roundToInt

/**
 * What the island's face says: times, rings and buttons. Pure, so the host tests can check it.
 */

/** "4:52", "0:12", and past an hour "1:04:05". */
fun clockText(ms: Long): String {
    val secs = (ms / 1000).coerceAtLeast(0)
    val hours = secs / 3600
    return if (hours > 0) "%d:%02d:%02d".format(hours, secs / 60 % 60, secs % 60)
    else "%d:%02d".format(secs / 60, secs % 60)
}

/** A stopwatch: [clockText] with tenths, which past an hour nobody reads any more. */
fun stopwatchFace(ms: Long): String {
    val time = ms.coerceAtLeast(0)
    return if (time >= 3_600_000) clockText(time)
    else "%s.%d".format(clockText(time), time % 1000 / 100)
}

/** "0:12.4" as what counts calmly and what races; the second is empty where there are no tenths. */
fun splitTenths(face: String): Pair<String, String> {
    val at = face.length - 2
    return if (at > 0 && face[at] == '.' && face[at + 1].isDigit() && face[at - 1].isDigit())
        face.substring(0, at) to face.substring(at)
    else face to ""
}

private val WORD = Regex("""[\p{L}\p{M}]+""")

// Upper case first: a dotless i and a dotted one then compare as equal in every language.
private fun words(text: String): List<String> =
    WORD.findAll(text).map { it.value.uppercase().replace('\u0130', 'I') }.toList()

/**
 * The name someone gave a timer, or null for what Clock wrote itself ("5dk Zamanlayıcı"): digits
 * and [generic] words only.
 */
fun givenName(label: String, generic: Collection<String>): String? {
    val known = generic.flatMapTo(HashSet()) { words(it) }
    return label.trim().takeIf { words(it).any { word -> word !in known } }
}

private const val ENTER_FIRST_MS = 90
private const val ENTER_STEP_MS = 45
private const val ENTER_LAST = 6

/** When the [index]th thing on an opening card comes in, counted from the card's own start. */
fun enterDelayMs(index: Int): Int = ENTER_FIRST_MS + index.coerceIn(0, ENTER_LAST) * ENTER_STEP_MS

/** How much of a timer's ring is left; null when either time is unknown. */
fun ringFraction(leftMs: Long?, totalMs: Long): Float? =
    if (leftMs == null || totalMs <= 0) null
    else (leftMs.toFloat() / totalMs).coerceIn(0f, 1f)

private const val SHORTEST_NUMBER = 3

/** The number in a call notification's [text]; null for "Ongoing call" and the like. */
fun callerNumber(text: String?): String? =
    text?.takeIf { it.count(Char::isDigit) >= SHORTEST_NUMBER }

/** The torch level for [fraction] of its bar; the bar never turns it off. */
fun levelAt(fraction: Float, max: Int): Int = (fraction * max).roundToInt().coerceIn(1, max)

/** What a button on a call does. */
enum class CallButton {
    ANSWER,
    HANG_UP,
    OTHER,
}

private val HANG_UP_WORDS = listOf("decline", "reject", "hang up", "end call")
private val ANSWER_WORDS = listOf("answer", "accept")

/**
 * [isAnswer] and [isHangUp] say whether the button carries the intent the call notification names
 * for it, which holds in every language; the English [label] only helps apps that name none.
 */
fun callButton(isAnswer: Boolean, isHangUp: Boolean, label: String): CallButton {
    val name = label.lowercase()
    return when {
        isAnswer -> CallButton.ANSWER
        isHangUp -> CallButton.HANG_UP
        HANG_UP_WORDS.any { it in name } -> CallButton.HANG_UP
        ANSWER_WORDS.any { it in name } -> CallButton.ANSWER
        else -> CallButton.OTHER
    }
}

private const val FAST_UNTIL = 80
private const val FAST_SHARE = 1f
private const val SLOW_SHARE = 1.2f
private const val DAY_MINUTES = 24 * 60

/**
 * A guess at the minutes until the battery is full, for when the system has none: quick up to
 * [FAST_UNTIL] percent, slow above it. Null if full, not charging, or more than a day away.
 */
fun minutesToFull(level: Int, currentMa: Float, capacityMah: Int): Int? {
    if (level >= 100 || currentMa <= 0f || capacityMah <= 0) return null
    val fast = (FAST_UNTIL - level).coerceAtLeast(0) * FAST_SHARE
    val slow = (100 - maxOf(level, FAST_UNTIL)) * SLOW_SHARE
    val minutes = ((fast + slow) / 100f * capacityMah / currentMa * 60f).toInt()
    return minutes.takeIf { it in 1..DAY_MINUTES }
}

/** "4.5W" as people write it: "4,5 W", with the language's own decimal [separator]. */
fun statText(raw: String?, separator: Char): String? {
    val unitAt = raw?.indexOfFirst { !it.isDigit() && it != '.' } ?: return null
    if (unitAt <= 0) return raw
    return raw.substring(0, unitAt).replace('.', separator) + " " + raw.substring(unitAt)
}
