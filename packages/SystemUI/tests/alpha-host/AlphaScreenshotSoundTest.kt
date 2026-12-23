/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
import com.android.systemui.alpha.ScreenshotFeedback
import com.android.systemui.alpha.screenshotFeedback

/** Ringer modes as android.media.AudioManager numbers them. */
private const val SILENT = 0
private const val VIBRATE = 1
private const val NORMAL = 2

fun main() {
    check(screenshotFeedback(forced = true, ringerMode = SILENT, soundEnabled = false) ==
        ScreenshotFeedback.FORCED_SHUTTER) { "a forced shutter sound always plays" }
    check(screenshotFeedback(false, NORMAL, true) == ScreenshotFeedback.SOUND) { "normal + on" }
    check(screenshotFeedback(false, NORMAL, false) == ScreenshotFeedback.NONE) { "normal + off" }
    check(screenshotFeedback(false, VIBRATE, true) == ScreenshotFeedback.VIBRATE) { "vibrate mode" }
    check(screenshotFeedback(false, VIBRATE, false) == ScreenshotFeedback.VIBRATE) {
        "vibrate mode vibrates whatever the sound switch says, as in A16"
    }
    check(screenshotFeedback(false, SILENT, true) == ScreenshotFeedback.NONE) { "silent" }
    check(screenshotFeedback(false, 42, true) == ScreenshotFeedback.NONE) { "unknown mode" }
    println("AlphaScreenshotSound: forced, normal on/off, vibrate, silent, unknown passed")
}
