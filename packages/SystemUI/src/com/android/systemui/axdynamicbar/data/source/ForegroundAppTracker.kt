/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.data.source

import android.app.ActivityManager
import android.app.ActivityTaskManager
import android.util.Log
import android.view.Display
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.shared.system.TaskStackChangeListener
import com.android.systemui.shared.system.TaskStackChangeListeners
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The package of the app on top of the default display. As on HyperOS and iPhone, an island
 * activity steps aside while its own app is on screen: the music island while the player is
 * open, the timer while the clock is, navigation while maps is.
 */
@SysUISingleton
class ForegroundAppTracker @Inject constructor() {

    private val _packageName = MutableStateFlow<String?>(null)
    val packageName: StateFlow<String?> = _packageName.asStateFlow()

    private var listening = false

    private val listener =
        object : TaskStackChangeListener {
            override fun onTaskMovedToFront(taskInfo: ActivityManager.RunningTaskInfo) {
                if (taskInfo.displayId != Display.DEFAULT_DISPLAY) return
                _packageName.value =
                    (taskInfo.topActivity ?: taskInfo.baseActivity)?.packageName
            }
        }

    fun startListening() {
        if (listening) return
        listening = true
        _packageName.value =
            try {
                ActivityTaskManager.getInstance().getTasks(1).firstOrNull()?.let {
                    (it.topActivity ?: it.baseActivity)?.packageName
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not read the top task", e)
                null
            }
        TaskStackChangeListeners.getInstance().registerTaskStackListener(listener)
    }

    fun stopListening() {
        if (!listening) return
        listening = false
        TaskStackChangeListeners.getInstance().unregisterTaskStackListener(listener)
        _packageName.value = null
    }

    private companion object {
        const val TAG = "AxForegroundApp"
    }
}
