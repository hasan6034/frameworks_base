/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.data.source

import android.content.Context
import android.os.ParcelFileDescriptor
import android.os.ServiceManager
import android.os.SystemClock
import android.util.Log
import com.android.systemui.axdynamicbar.shared.CLOCK_PACKAGES
import com.android.systemui.axdynamicbar.shared.timerEndElapsed
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Finds the timer running in the Clock app while Clock itself says nothing: it takes its timer
 * notification back as long as it is on screen. The alarm that will end the timer is the only
 * other trace of it, and the alarm service lists other apps' alarms in its dump alone.
 */
@SysUISingleton
class ClockTimerReader
@Inject
constructor(@Background private val backgroundDispatcher: CoroutineDispatcher) {

    /** When the running timer ends, in elapsed realtime, or null if none runs. */
    suspend fun readTimerEnd(): Long? =
        withContext(backgroundDispatcher) {
            try {
                timerEndElapsed(dumpAlarms(), CLOCK_PACKAGES, SystemClock.elapsedRealtime())
            } catch (e: Exception) {
                Log.w(TAG, "Could not read the alarms", e)
                null
            }
        }

    private fun dumpAlarms(): String {
        val service = ServiceManager.getService(Context.ALARM_SERVICE) ?: return ""
        val (readEnd, writeEnd) = ParcelFileDescriptor.createPipe()
        return ParcelFileDescriptor.AutoCloseInputStream(readEnd).use { input ->
            writeEnd.use { service.dumpAsync(it.fileDescriptor, emptyArray()) }
            input.bufferedReader().readText()
        }
    }

    private companion object {
        const val TAG = "AxClockTimer"
    }
}
