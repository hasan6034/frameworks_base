/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.quicklook

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.RemoteException
import android.util.Log
import com.alpha.quicklook.IQuickLookCallback
import com.alpha.quicklook.IQuickLookService
import com.alpha.quicklook.QuickLookTarget
import com.alpha.quicklook.SportsData
import com.alpha.quicklook.nowPlayingData
import com.alpha.quicklook.sportsData
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.util.WeakListenerManager
import javax.inject.Inject

/**
 * Sports scores and Now Playing songs from the QuickLook service, for the dynamic island.
 *
 * A16 had the same client against Axion's QuickLook, where it also fed the clock's weather and
 * calendar; on A17 the clock gets those elsewhere, so only the island's two feeds are kept.
 */
@SysUISingleton
class QuickLookClient @Inject constructor(private val context: Context) {

    interface Callback {
        fun onNowPlayingUpdate(
            nowPlayingText: String,
            artist: String?,
            tapAction: PendingIntent?,
            albumArtUri: String? = null,
            status: String? = null,
            favoritingIntent: PendingIntent? = null,
            isFavorite: Boolean = false,
        ) {}

        fun onSportsUpdate(sports: List<SportsData>) {}
    }

    private data class NowPlaying(
        val title: String = "",
        val artist: String? = null,
        val action: PendingIntent? = null,
        val albumArtUri: String? = null,
        val status: String? = null,
        val favoriting: PendingIntent? = null,
        val isFavorite: Boolean = false,
    )

    private val handler = Handler(Looper.getMainLooper())
    private var service: IQuickLookService? = null
    private var isBound = false
    private var rebindAttempts = 0
    private var cachedNowPlaying = NowPlaying()
    private var cachedSports: List<SportsData> = emptyList()
    private val callbacks = WeakListenerManager<Callback>()

    private val quickLookCallback =
        object : IQuickLookCallback.Stub() {
            override fun onTargetsUpdated(targets: MutableList<QuickLookTarget>) {
                handler.post { processTargets(targets) }
            }
        }

    private val serviceConnection =
        object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                service = IQuickLookService.Stub.asInterface(binder)
                rebindAttempts = 0
                try {
                    service?.registerCallback(quickLookCallback)
                    service?.currentTargets?.let { targets -> handler.post { processTargets(targets) } }
                } catch (e: RemoteException) {
                    Log.e(TAG, "Failed to register callback", e)
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                service = null
                scheduleRebind()
            }
        }

    fun addCallback(callback: Callback) {
        callbacks.addListener(callback)
        if (!isBound) bindService()
        deliverCachedData(callback)
    }

    fun removeCallback(callback: Callback) {
        callbacks.removeListener(callback)
        if (callbacks.isEmpty()) unbindService()
    }

    private fun deliverCachedData(callback: Callback) {
        cachedNowPlaying.takeIf { it.title.isNotEmpty() }?.let { callback.notifyNowPlaying(it) }
        if (cachedSports.isNotEmpty()) callback.onSportsUpdate(cachedSports)
    }

    private fun Callback.notifyNowPlaying(np: NowPlaying) =
        onNowPlayingUpdate(
            np.title,
            np.artist,
            np.action,
            np.albumArtUri,
            np.status,
            np.favoriting,
            np.isFavorite,
        )

    private fun processTargets(targets: List<QuickLookTarget>) {
        var nowPlaying = NowPlaying()
        val sports = mutableListOf<SportsData>()
        for (target in targets) {
            when (target.targetType) {
                QuickLookTarget.TYPE_NOW_PLAYING -> {
                    val np = target.nowPlayingData ?: continue
                    nowPlaying =
                        NowPlaying(
                            title = np.title,
                            artist = np.artist,
                            action = target.primaryAction?.pendingIntent,
                            albumArtUri = np.albumArtUri,
                            status = np.status,
                            // The heart in ASI's own History screen; it rides the extras.
                            favoriting =
                                target.extras?.getParcelable(
                                    QuickLookTarget.EXTRA_NOW_PLAYING_FAVORITING_INTENT,
                                    PendingIntent::class.java,
                                ),
                            isFavorite = np.isFavorite || np.iconOverride == ICON_FAVORITED,
                        )
                }
                QuickLookTarget.TYPE_SPORTS -> target.sportsData?.let(sports::add)
            }
        }
        if (nowPlaying != cachedNowPlaying) {
            cachedNowPlaying = nowPlaying
            callbacks.notify { it.notifyNowPlaying(nowPlaying) }
        }
        if (sports != cachedSports) {
            cachedSports = sports
            callbacks.notify { it.onSportsUpdate(sports) }
        }
    }

    private fun bindService() {
        if (isBound) return
        val intent = Intent(SERVICE_ACTION).setPackage(SERVICE_PACKAGE)
        try {
            isBound = context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        } catch (e: SecurityException) {
            Log.e(TAG, "Failed to bind to QuickLook", e)
        }
    }

    private fun unbindService() {
        if (!isBound) return
        try {
            service?.unregisterCallback(quickLookCallback)
        } catch (e: RemoteException) {
            Log.e(TAG, "Failed to unregister callback", e)
        }
        try {
            context.unbindService(serviceConnection)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Service not registered", e)
        }
        service = null
        isBound = false
        handler.removeCallbacksAndMessages(null)
    }

    private fun scheduleRebind() {
        if (!isBound || callbacks.isEmpty()) return
        rebindAttempts++
        val delay = (REBIND_DELAY_MS * rebindAttempts).coerceAtMost(MAX_REBIND_DELAY_MS)
        handler.postDelayed({ bindService() }, delay)
    }

    companion object {
        private const val TAG = "QuickLookClient"
        private const val SERVICE_ACTION = "com.alpha.quicklook.SERVICE"
        private const val SERVICE_PACKAGE = "com.alpha.quicklook"
        private const val REBIND_DELAY_MS = 5000L
        private const val MAX_REBIND_DELAY_MS = 30000L

        /** ASI's ICON_OVERRIDE for an already-favourited result. */
        private const val ICON_FAVORITED = 8
    }
}
