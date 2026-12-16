/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.pipeline.shared.ui

import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import com.android.settingslib.graph.AlphaStatusBarIcons
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared reactive observer for standalone status bar signal and Wi-Fi icon styles.
 *
 * Uses one process-wide [ContentObserver] and user-switch receiver so every status bar surface
 * (home bar, shade header, lock screen, dual-SIM stacked, and Compose icons) stays in sync
 * immediately without restarting SystemUI or changing Dagger constructor signatures.
 */
object AlphaStatusBarIconStyles {
    const val SETTING_SIGNAL_STYLE = AlphaStatusBarIcons.SETTING_SIGNAL_STYLE
    const val SETTING_WIFI_STYLE = AlphaStatusBarIcons.SETTING_WIFI_STYLE

    fun isCustomSignalStyle(style: Int): Boolean = AlphaStatusBarIcons.isCustomSignalStyle(style)

    fun isCustomWifiStyle(style: Int): Boolean = AlphaStatusBarIcons.isCustomWifiStyle(style)

    private val _signalStyle = MutableStateFlow(AlphaStatusBarIcons.SIGNAL_STYLE_DEFAULT)
    private val _wifiStyle = MutableStateFlow(AlphaStatusBarIcons.WIFI_STYLE_DEFAULT)

    @Volatile private var registered = false

    fun signalStyle(context: Context): StateFlow<Int> {
        ensureRegistered(context)
        return _signalStyle.asStateFlow()
    }

    fun wifiStyle(context: Context): StateFlow<Int> {
        ensureRegistered(context)
        return _wifiStyle.asStateFlow()
    }

    private fun ensureRegistered(context: Context) {
        if (registered) return
        synchronized(this) {
            if (registered) return
            val app = context.applicationContext ?: context
            val resolver = app.contentResolver
            val handler = Handler(Looper.getMainLooper())

            fun refresh() {
                _signalStyle.value = readSetting(resolver, SETTING_SIGNAL_STYLE)
                _wifiStyle.value = readSetting(resolver, SETTING_WIFI_STYLE)
            }

            val observer =
                object : ContentObserver(handler) {
                    override fun onChange(selfChange: Boolean) {
                        refresh()
                    }
                }
            resolver.registerContentObserver(
                Settings.System.getUriFor(SETTING_SIGNAL_STYLE),
                false,
                observer,
                UserHandle.USER_ALL,
            )
            resolver.registerContentObserver(
                Settings.System.getUriFor(SETTING_WIFI_STYLE),
                false,
                observer,
                UserHandle.USER_ALL,
            )
            runCatching {
                app.registerReceiver(
                    object : BroadcastReceiver() {
                        override fun onReceive(c: Context?, intent: Intent?) {
                            refresh()
                        }
                    },
                    IntentFilter(Intent.ACTION_USER_SWITCHED),
                    Context.RECEIVER_NOT_EXPORTED,
                )
            }
            refresh()
            registered = true
        }
    }

    private fun readSetting(resolver: ContentResolver, key: String): Int =
        runCatching {
                Settings.System.getIntForUser(resolver, key, 0, UserHandle.USER_CURRENT)
            }
            .getOrDefault(0)
}
