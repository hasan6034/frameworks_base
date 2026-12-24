/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
import com.android.systemui.axdynamicbar.shared.CallButton
import com.android.systemui.axdynamicbar.shared.callButton
import com.android.systemui.axdynamicbar.shared.callerNumber
import com.android.systemui.axdynamicbar.shared.clockText
import com.android.systemui.axdynamicbar.shared.enterDelayMs
import com.android.systemui.axdynamicbar.shared.givenName
import com.android.systemui.axdynamicbar.shared.levelAt
import com.android.systemui.axdynamicbar.shared.minutesToFull
import com.android.systemui.axdynamicbar.shared.ringFraction
import com.android.systemui.axdynamicbar.shared.statText
import com.android.systemui.axdynamicbar.shared.splitTenths
import com.android.systemui.axdynamicbar.shared.stopwatchFace
import kotlin.math.abs

fun main() {
    check(clockText(292_000) == "4:52") { clockText(292_000) }
    check(clockText(12_999) == "0:12") { "whole seconds only" }
    check(clockText(3_845_000) == "1:04:05") { "hours, not 64 minutes" }
    check(clockText(-5) == "0:00") { "never negative" }

    check(stopwatchFace(12_400) == "0:12.4") { stopwatchFace(12_400) }
    check(stopwatchFace(3_845_900) == "1:04:05") { "no tenths past an hour" }
    check(stopwatchFace(-1) == "0:00.0") { "never negative" }

    check(splitTenths("0:12.4") == ("0:12" to ".4")) { "tenths apart: ${splitTenths("0:12.4")}" }
    check(splitTenths("1:04:05") == ("1:04:05" to "")) { "no tenths" }
    check(splitTenths("Duraklatıldı") == ("Duraklatıldı" to "")) { "a word is not a time" }

    val clockWords = listOf("Zamanlayıcı", "Duraklatıldı", "5 dk", "5 dakika", "1 saat", "Timer")
    check(givenName("5dk Zamanlayıcı", clockWords) == null) { "Clock's own name says nothing" }
    check(givenName("ZAMANLAYICI", listOf("Zamanlayıcı", "TIMER")) == null) { "whatever the case" }
    check(givenName("1 saat 5 dakika", clockWords) == null) { "a length is not a name" }
    check(givenName("5:00", clockWords) == null) { "only digits" }
    check(givenName("  ", clockWords) == null) { "blank" }
    check(givenName("Makarna", clockWords) == "Makarna") { "the user's name stays" }
    check(givenName(" Makarna 5 dk ", clockWords) == "Makarna 5 dk") { "whole, without its edges" }

    check(enterDelayMs(0) < enterDelayMs(1)) { "one after the other" }
    check(enterDelayMs(40) == enterDelayMs(6)) { "a long card does not keep one waiting" }
    check(enterDelayMs(6) <= 400) { "${enterDelayMs(6)}" }

    check(abs(ringFraction(150_000, 300_000)!! - 0.5f) < 0.001f) { "half left" }
    check(ringFraction(600_000, 300_000) == 1f) { "a minute added: full, not beyond" }
    check(ringFraction(150_000, 0) == null) { "no total, no ring" }
    check(ringFraction(null, 300_000) == null) { "unknown time, no ring" }

    check(callerNumber("Devam eden arama") == null) { "what the card shows already" }
    check(callerNumber("Cep · +90 555 000 00 00") == "Cep · +90 555 000 00 00") { "a number stays" }
    check(callerNumber("112") == "112") { "a short one too" }
    check(callerNumber(null) == null) { "none" }

    check(levelAt(0f, 45) == 1) { "dragged to the end the torch dims, it does not go out" }
    check(levelAt(0.5f, 45) == 23 && levelAt(1f, 45) == 45) { "half, whole" }
    check(levelAt(1.4f, 45) == 45) { "past the end" }

    check(callButton(isAnswer = true, isHangUp = false, label = "Yanıtla") == CallButton.ANSWER)
    check(callButton(isAnswer = false, isHangUp = true, label = "Reddet") == CallButton.HANG_UP)
    check(callButton(isAnswer = false, isHangUp = false, label = "Decline") == CallButton.HANG_UP)
    check(callButton(isAnswer = false, isHangUp = false, label = "Answer") == CallButton.ANSWER)
    check(callButton(isAnswer = false, isHangUp = false, label = "Hoparlör") == CallButton.OTHER) {
        "a button nobody can name keeps its name"
    }

    // 5000 mAh at 2500 mA: 30 % is 36 min, and the last 20 % takes a fifth longer than its share.
    check(minutesToFull(50, 2500f, 5000) == 64) { "${minutesToFull(50, 2500f, 5000)}" }
    check(minutesToFull(90, 2500f, 5000) == 14) { "${minutesToFull(90, 2500f, 5000)}" }
    // What the system itself said on an ishtar: 1 h 8 min.
    check(minutesToFull(83, 900f, 5000) in 67..68) { "${minutesToFull(83, 900f, 5000)}" }
    check(minutesToFull(100, 2500f, 5000) == null) { "full already" }
    check(minutesToFull(50, 0f, 5000) == null) { "no current" }
    check(minutesToFull(1, 50f, 5000) == null) { "over a day says nothing" }

    check(statText("4.5W", ',') == "4,5 W") { "${statText("4.5W", ',')}" }
    check(statText("900mA", ',') == "900 mA") { "whole number" }
    check(statText("31.8°C", '.') == "31.8 °C") { "the locale's own separator" }
    check(statText(null, ',') == null) { "unknown stays unknown" }
    println("IslandFace: times, ring, call buttons, minutes to full, stats passed")
}
