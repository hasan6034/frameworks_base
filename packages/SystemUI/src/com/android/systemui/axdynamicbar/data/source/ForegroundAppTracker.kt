/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.data.source

import android.app.ActivityManager
import android.app.ActivityTaskManager
import android.app.WindowConfiguration.ACTIVITY_TYPE_HOME
import android.app.WindowConfiguration.ACTIVITY_TYPE_RECENTS
import android.app.WindowConfiguration.WINDOWING_MODE_PINNED
import android.os.Handler
import android.util.Log
import android.view.Display
import com.android.systemui.axdynamicbar.shared.ForegroundApp
import com.android.systemui.axdynamicbar.shared.leaving
import com.android.systemui.axdynamicbar.shared.movedToFront
import com.android.systemui.axdynamicbar.shared.released
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.shared.system.TaskStackChangeListener
import com.android.systemui.shared.system.TaskStackChangeListeners
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The package on screen on the main display, so an event can step aside while its own app is
 * open. An app being swiped away still counts until it closes; see [ForegroundApp].
 */
@SysUISingleton
class ForegroundAppTracker @Inject constructor(@Main private val mainHandler: Handler) {

    private var app = ForegroundApp()

    private val _packageName = MutableStateFlow<String?>(null)
    val packageName: StateFlow<String?> = _packageName.asStateFlow()

    private val _isLeaving = MutableStateFlow(false)
    /** A swipe up has started: [packageName] may be about to close. */
    val isLeaving: StateFlow<Boolean> = _isLeaving.asStateFlow()

    private var listening = false

    private val listener =
        object : TaskStackChangeListener {
            override fun onTaskMovedToFront(taskInfo: ActivityManager.RunningTaskInfo) {
                if (taskInfo.displayId != Display.DEFAULT_DISPLAY || taskInfo.isPip()) return
                update(app.movedToFront(taskInfo.packageOnTop(), taskInfo.isHome()))
            }

            // An app that closes itself (Clock, after setting a timer for another app) uncovers
            // what is below it without that being moved to the front.
            override fun onTaskRemoved(taskId: Int) = readTopTask()
        }

    private val release = Runnable { update(app.released()) }

    fun startListening() {
        if (listening) return
        listening = true
        readTopTask()
        TaskStackChangeListeners.getInstance().registerTaskStackListener(listener)
    }

    fun stopListening() {
        if (!listening) return
        listening = false
        TaskStackChangeListeners.getInstance().unregisterTaskStackListener(listener)
        onMain { update(ForegroundApp()) }
    }

    /** [packageName]'s window has started closing. */
    fun onAppClosing(packageName: String) = onMain { update(app.leaving(packageName)) }

    /** Recents is on screen: the swipe did not go back to the app. */
    fun onOverviewShown() = onMain { update(app.released()) }

    /** Reads the app on screen afresh, whatever was assumed about a closing one. */
    fun readTopTask() {
        val top =
            try {
                ActivityTaskManager.getInstance()
                    .getTasks(MAX_TASKS)
                    .firstOrNull { it.displayId == Display.DEFAULT_DISPLAY && !it.isPip() }
                    ?.packageOnTop()
            } catch (e: Exception) {
                Log.w(TAG, "Could not read the top task", e)
                return
            }
        onMain { if (listening) update(ForegroundApp(top)) }
    }

    private fun update(next: ForegroundApp) {
        val wasHolding = app.isHolding
        app = next
        _packageName.value = next.packageName
        _isLeaving.value = next.isHolding
        if (next.isHolding == wasHolding) return
        mainHandler.removeCallbacks(release)
        if (next.isHolding) mainHandler.postDelayed(release, HOLD_TIMEOUT_MS)
    }

    private fun onMain(action: () -> Unit) {
        if (mainHandler.looper.isCurrentThread) action() else mainHandler.post(action)
    }

    private fun ActivityManager.RunningTaskInfo.packageOnTop(): String? =
        (topActivity ?: baseActivity)?.packageName

    private fun ActivityManager.RunningTaskInfo.isHome(): Boolean =
        activityType == ACTIVITY_TYPE_HOME || activityType == ACTIVITY_TYPE_RECENTS

    /** A picture-in-picture window lies over the app on screen, it is not that app. */
    private fun ActivityManager.RunningTaskInfo.isPip(): Boolean =
        windowingMode == WINDOWING_MODE_PINNED

    private companion object {
        const val TAG = "AxForegroundApp"
        /** Longer than a swipe up; past it, home is taken to be on screen. */
        const val HOLD_TIMEOUT_MS = 2500L
        /** Enough to look past a picture-in-picture window and the freeform ones. */
        const val MAX_TASKS = 8
    }
}
