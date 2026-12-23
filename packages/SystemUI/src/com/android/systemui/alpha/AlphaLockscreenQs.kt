/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.alpha

import android.content.Context
import android.provider.Settings

/** Settings > Alpha > Quick settings > "On the lock screen", as A16 had it. */
object AlphaLockscreenQs {
    /** Whether pulling down quick settings is forbidden: on the lock screen with the switch off. */
    @JvmStatic
    fun isForbidden(context: Context, keyguardShowing: Boolean): Boolean =
        keyguardShowing &&
            !alphaSwitch(
                context,
                AlphaSettingsTable.SECURE,
                Settings.Secure.ENABLE_LOCKSCREEN_QUICK_SETTINGS,
                default = true,
            )
}
