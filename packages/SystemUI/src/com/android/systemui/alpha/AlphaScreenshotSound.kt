/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.alpha

/** What a screenshot plays, see [screenshotFeedback]. */
enum class ScreenshotFeedback {
    /** The region requires the camera shutter sound; nothing may silence it. */
    FORCED_SHUTTER,
    SOUND,
    VIBRATE,
    NONE,
}

private const val RINGER_MODE_VIBRATE = 1 // android.media.AudioManager.RINGER_MODE_VIBRATE
private const val RINGER_MODE_NORMAL = 2 // android.media.AudioManager.RINGER_MODE_NORMAL

/**
 * AlphaDroid's screenshot feedback, as in A16: the shutter sound follows the ringer mode and the
 * user's switch (Settings.System.SCREENSHOT_SHUTTER_SOUND); vibrate mode vibrates briefly.
 */
fun screenshotFeedback(forced: Boolean, ringerMode: Int, soundEnabled: Boolean) =
    when {
        forced -> ScreenshotFeedback.FORCED_SHUTTER
        ringerMode == RINGER_MODE_NORMAL ->
            if (soundEnabled) ScreenshotFeedback.SOUND else ScreenshotFeedback.NONE
        ringerMode == RINGER_MODE_VIBRATE -> ScreenshotFeedback.VIBRATE
        else -> ScreenshotFeedback.NONE
    }
