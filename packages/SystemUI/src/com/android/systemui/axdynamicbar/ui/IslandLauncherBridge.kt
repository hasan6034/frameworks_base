/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.ui

import android.content.Context
import android.graphics.Rect
import android.os.Bundle
import android.os.SystemClock
import com.android.systemui.LauncherProxyService
import com.android.systemui.LauncherProxyService.LauncherProxyListener
import com.android.systemui.axdynamicbar.shared.LandingApps
import com.android.systemui.axdynamicbar.shared.IslandDimens
import com.android.systemui.axdynamicbar.shared.IslandLanding
import com.android.systemui.axdynamicbar.shared.IslandRect
import com.android.systemui.axdynamicbar.shared.compactPill
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * Between the island and Launcher, for apps closing into the pill: Launcher is told which apps do
 * and where the pill is, and tells back when one starts closing (Launcher's IslandLanding). The
 * same goes for freeform windows and the system server.
 */
@SysUISingleton
class IslandLauncherBridge
@Inject
constructor(
    @Application private val context: Context,
    @Application private val applicationScope: CoroutineScope,
    private val launcherProxy: LauncherProxyService,
    private val viewModel: AxDynamicBarChipViewModel,
    private val windows: IslandWindowBridge,
) {
    private data class Dock(val apps: LandingApps = LandingApps(), val pill: Rect = Rect())

    private var dock = Dock()

    private val listener =
        object : LauncherProxyListener {
            override fun onConnectionChanged(isConnected: Boolean) {
                if (isConnected) send()
            }

            override fun onOverviewShown() = viewModel.interactor.onOverviewShown()

            override fun onIslandLanding(landing: Bundle) = onLanding(landing)
        }

    fun init() {
        val pill =
            combine(
                viewModel.cutoutRectPx,
                viewModel.islandScaleX,
                viewModel.islandScaleY,
                viewModel.islandOffsetXDp,
                viewModel.islandOffsetYDp,
            ) { cutout, scaleX, scaleY, offsetX, offsetY ->
                cutout?.let { pillOnScreen(it, scaleX, scaleY, offsetX, offsetY) }
            }
        combine(
                pill,
                viewModel.interactor.landingApps,
                viewModel.isEnabled,
                viewModel.interactor.settings.islandCanDraw,
                viewModel.isOnKeyguard,
            ) { rect, apps, enabled, canDraw, onKeyguard ->
                if (rect == null || !enabled || !canDraw || onKeyguard) Dock()
                else Dock(apps, rect)
            }
            .distinctUntilChanged()
            .onEach {
                dock = it
                send()
                windows.setDock(it.apps.packages, it.pill)
            }
            .launchIn(applicationScope)
        launcherProxy.addCallback(listener)
        windows.init(windowListener, viewModel.mode)
    }

    private val windowListener =
        object : IslandWindowBridge.Listener {
            override fun onWindowShown(packageName: String) = viewModel.onWindowShown(packageName)

            override fun onWindowFailed(packageName: String) = viewModel.onWindowFailed(packageName)

            override fun onWindowsChanged(packages: Set<String>) =
                viewModel.interactor.onWindowsChanged(packages)

            override fun onLanding(landing: Bundle) = this@IslandLauncherBridge.onLanding(landing)
        }

    private fun send() =
        launcherProxy.onIslandDockChanged(
            dock.apps.packages.toList(),
            dock.apps.insteadOfPip.toList(),
            dock.pill,
        )

    private fun pillOnScreen(
        cutout: Rect,
        scaleX: Float,
        scaleY: Float,
        offsetX: Float,
        offsetY: Float,
    ): Rect {
        val metrics = context.resources.displayMetrics
        val density = metrics.density
        val hole =
            IslandRect(
                cutout.left / density,
                cutout.top / density,
                cutout.right / density,
                cutout.bottom / density,
            )
        val pill =
            compactPill(
                hole,
                scaleX,
                scaleY,
                offsetX,
                offsetY,
                metrics.widthPixels / density,
                IslandDimens.SIDE_ESTIMATE,
            )
        return Rect(
            (pill.left * density).roundToInt(),
            (pill.top * density).roundToInt(),
            (pill.right * density).roundToInt(),
            (pill.bottom * density).roundToInt(),
        )
    }

    private fun onLanding(bundle: Bundle) {
        val packageName = bundle.getString("package") ?: return
        val landing = bundle.toLanding(packageName)
        if (landing != null) viewModel.startLanding(landing) else viewModel.onAppClosing(packageName)
    }

    /** Null when the app closes some other way, or what was sent makes no sense. */
    private fun Bundle.toLanding(packageName: String): IslandLanding? {
        if (!containsKey("start_uptime_ms")) return null
        val from = IslandRect(getFloat("left"), getFloat("top"), getFloat("right"), getFloat("bottom"))
        val landing =
            IslandLanding(
                packageName = packageName,
                startUptimeMs = getLong("start_uptime_ms"),
                durationScale = getFloat("duration_scale", 1f),
                from = from,
                velocityX = getFloat("velocity_x"),
                velocityY = getFloat("velocity_y"),
                omegaX = sqrt(getFloat("stiffness_x")),
                omegaY = sqrt(getFloat("stiffness_y")),
                omegaSize = sqrt(getFloat("stiffness_size")),
            )
        val sane =
            from.width > 0f &&
                from.height > 0f &&
                landing.omegaX > 0f &&
                landing.omegaY > 0f &&
                landing.omegaSize > 0f &&
                landing.durationScale in 0f..10f &&
                abs(SystemClock.uptimeMillis() - landing.startUptimeMs) < 1000L
        return landing.takeIf { sane }
    }
}
