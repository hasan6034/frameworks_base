/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.ui

import android.content.Context
import android.graphics.Rect
import android.os.Bundle
import android.os.IBinder
import android.os.ServiceManager
import android.util.Log
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.model.WindowTarget
import com.android.systemui.axdynamicbar.model.windowTarget
import com.android.systemui.axdynamicbar.shared.IslandMode
import com.android.systemui.axdynamicbar.shared.IslandRect
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.libremobileos.freeform.island.IIslandWindows
import com.libremobileos.freeform.island.IIslandWindowsListener
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Between the island and the freeform windows of the system server, which an open card turns
 * into when it is pulled down, and which close back into the pill.
 */
@SysUISingleton
class IslandWindowBridge
@Inject
constructor(
    @Application private val context: Context,
    @Application private val scope: CoroutineScope,
    @Background private val background: CoroutineDispatcher,
) {
    /** Where the next window opens, px. */
    data class Place(val bounds: IslandRect, val corner: Float)

    interface Listener {
        fun onWindowShown(packageName: String)

        fun onWindowFailed(packageName: String)

        fun onWindowsChanged(packages: Set<String>)

        fun onLanding(landing: Bundle)
    }

    private var windows: IIslandWindows? = null
    private var listener: Listener? = null
    private var landingApps = emptySet<String>()
    private var pill = Rect()
    /** Asked once per app: a card asks again with every change of its event. */
    private val launchable = HashMap<String, Boolean>()

    private val _place = MutableStateFlow<Place?>(null)
    /** Null while no window can be opened. */
    val place: StateFlow<Place?> = _place.asStateFlow()

    private val callback =
        object : IIslandWindowsListener.Stub() {
            override fun onShown(packageName: String) = tell { onWindowShown(packageName) }

            override fun onFailed(packageName: String) = tell { onWindowFailed(packageName) }

            override fun onWindowsChanged(packages: Array<String>) = tell {
                onWindowsChanged(packages.toSet())
            }

            override fun onLanding(landing: Bundle) = tell { onLanding(landing) }
        }

    fun init(listener: Listener, mode: StateFlow<IslandMode>) {
        this.listener = listener
        scope.launch {
            windows = withContext(background) { connect() }
            sendDock()
            readPlace()
        }
        // The screen may have turned or changed its density since.
        mode.filter { it == IslandMode.EXPANDED }.onEach { readPlace() }.launchIn(scope)
    }

    private fun connect(): IIslandWindows? =
        try {
            val binder: IBinder? = ServiceManager.getService(SERVICE)?.extension
            IIslandWindows.Stub.asInterface(binder)?.also { it.setListener(callback) }
        } catch (e: Exception) {
            Log.w(TAG, "No freeform windows", e)
            null
        }

    private suspend fun readPlace() {
        val from = windows ?: return
        _place.value =
            withContext(background) {
                try {
                    from.openBounds.let { (left, top, width, height, corner) ->
                        Place(IslandRect(left, top, left + width, top + height), corner)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Freeform windows are gone", e)
                    null
                }
            }
    }

    /** What the event's window would show, or null if it has no app to show. */
    fun targetOf(event: IslandEvent?): WindowTarget? {
        val target = event?.windowTarget ?: return null
        val installed = target.packages.firstOrNull { launchable.getOrPut(it) { canLaunch(it) } }
        return when {
            target.intent != null -> target
            installed != null -> target.copy(packages = listOf(installed))
            else -> null
        }
    }

    private fun canLaunch(packageName: String) =
        context.packageManager.getLaunchIntentForPackage(packageName) != null

    fun open(target: WindowTarget) {
        val to = windows ?: return
        try {
            to.open(target.packages.first(), target.userId, target.intent)
        } catch (e: Exception) {
            Log.w(TAG, "Could not open a window", e)
            listener?.onWindowFailed(target.packages.first())
        }
    }

    /** The apps that close into the island, and where its pill is, px. */
    fun setDock(packages: Set<String>, bounds: Rect) {
        landingApps = packages
        pill = bounds
        sendDock()
    }

    private fun sendDock() {
        try {
            windows?.setDock(
                landingApps.toTypedArray(),
                floatArrayOf(
                    pill.left.toFloat(),
                    pill.top.toFloat(),
                    pill.width().toFloat(),
                    pill.height().toFloat(),
                ),
            )
        } catch (e: Exception) {
            Log.w(TAG, "Freeform windows are gone", e)
        }
    }

    private fun tell(what: Listener.() -> Unit) {
        scope.launch { listener?.what() }
    }

    private companion object {
        const val TAG = "IslandWindowBridge"
        const val SERVICE = "lmo_freeform"
    }
}
