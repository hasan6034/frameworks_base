/*
 * Copyright (C) 2023 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.systemui.statusbar.notification.icon.ui.viewmodel

import android.content.res.Resources
import android.graphics.Rect
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.axdynamicbar.domain.AxDynamicBarInteractor
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.dump.DumpManager
import com.android.systemui.keyguard.domain.interactor.KeyguardInteractor
import com.android.systemui.plugins.DarkIconDispatcher
import com.android.systemui.res.R
import com.android.systemui.shade.domain.interactor.ShadeInteractor
import com.android.systemui.statusbar.notification.data.repository.ActiveNotificationListRepository
import com.android.systemui.statusbar.notification.icon.domain.interactor.StatusBarNotificationIconsInteractor
import com.android.systemui.statusbar.phone.domain.interactor.DarkIconInteractor
import com.android.systemui.util.kotlin.FlowDumperImpl
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** View-model for the row of notification icons displayed in the status bar, */
class NotificationIconContainerStatusBarViewModel
@Inject
constructor(
    @Background private val bgContext: CoroutineContext,
    private val darkIconInteractor: DarkIconInteractor,
    dumpManager: DumpManager,
    iconsInteractor: StatusBarNotificationIconsInteractor,
    keyguardInteractor: KeyguardInteractor,
    @Main resources: Resources,
    shadeInteractor: ShadeInteractor,
    private val activeNotificationListRepository: ActiveNotificationListRepository,
    private val axDynamicBarInteractor: AxDynamicBarInteractor,
) : FlowDumperImpl(dumpManager) {

    private val maxIcons = resources.getInteger(R.integer.max_notif_static_icons)

    /** Are changes to the icon container animated? */
    val animationsEnabled: Flow<Boolean> =
        combine(shadeInteractor.isShadeTouchable, keyguardInteractor.isKeyguardShowing) {
                panelTouchesEnabled,
                isKeyguardShowing ->
                panelTouchesEnabled && !isKeyguardShowing
            }
            .flowOn(bgContext)
            .conflate()
            .distinctUntilChanged()

    /** The colors with which to display the notification icons. */
    fun iconColors(displayId: Int): Flow<NotificationIconColors> {
        return darkIconInteractor
            .darkState(displayId)
            .map { (areas: Collection<Rect>, tint: Int) -> IconColorsImpl(tint, areas) }
            .flowOn(bgContext)
            .conflate()
            .distinctUntilChanged()
    }

    /** [NotificationIconsViewData] indicating which icons to display in the view. */
    val icons: Flow<NotificationIconsViewData> =
        combine(
                iconsInteractor.statusBarNotifs,
                axDynamicBarInteractor.uiState,
                axDynamicBarInteractor.isEnabled,
                activeNotificationListRepository.activeNotifications,
                axDynamicBarInteractor.settings.islandCanDraw,
            ) { entries, dbState, isEnabled, activeNotifsStore, canDraw ->
                // Nothing is hidden while the island cannot draw (landscape, fullscreen).
                if (!isEnabled || !canDraw || !dbState.shouldShow) {
                    return@combine NotificationIconsViewData(
                        visibleIcons = entries.mapNotNull { it.toIconInfo(it.statusBarIcon) },
                        iconLimit = maxIcons,
                    )
                }
                // AlphaDroid: an icon the dynamic island already shows (its pill, its side
                // bubble or its alert) is not repeated in the status bar.
                val suppressedKeys = mutableSetOf<String>()
                val suppressedPackages = mutableSetOf<String>()
                fun suppress(event: IslandEvent) {
                    when (event) {
                        is IslandEvent.Notification -> suppressedKeys.add(event.sbn.key)
                        // Only the mirrored one: concurrent promoted ongoings keep their icons.
                        is IslandEvent.PromotedOngoing -> suppressedKeys.add(event.sbn.key)
                        // Media events carry no notification key; the player's package is close.
                        is IslandEvent.Media ->
                            if (event.packageName.isNotEmpty()) suppressedPackages.add(event.packageName)
                        is IslandEvent.Timer,
                        is IslandEvent.Stopwatch,
                        is IslandEvent.Alarm -> {
                            suppressedPackages.add("com.android.deskclock")
                            suppressedPackages.add("com.google.android.deskclock")
                        }
                        is IslandEvent.Sports -> event.sbn?.packageName?.let(suppressedPackages::add)
                        else -> {}
                    }
                }
                dbState.mainEvent?.let(::suppress)
                dbState.secondEvent?.let(::suppress)
                dbState.notificationAlert?.let { suppressedKeys.add(it.sbn.key) }
                val visible =
                    entries.filter { entry ->
                        val packageName =
                            activeNotifsStore.individuals[entry.notifKey]?.packageName
                                ?: activeNotifsStore.groups[entry.notifKey]?.summary?.packageName
                        entry.notifKey !in suppressedKeys && packageName !in suppressedPackages
                    }
                NotificationIconsViewData(
                    visibleIcons = visible.mapNotNull { it.toIconInfo(it.statusBarIcon) },
                    iconLimit = maxIcons,
                )
            }
            .flowOn(bgContext)
            .conflate()
            .distinctUntilChanged()
            .dumpWhileCollecting("icons")

    private class IconColorsImpl(override val tint: Int, private val areas: Collection<Rect>) :
        NotificationIconColors {
        override fun staticDrawableColor(viewBounds: Rect): Int {
            return if (DarkIconDispatcher.isInAreas(areas, viewBounds)) {
                tint
            } else {
                DarkIconDispatcher.DEFAULT_ICON_TINT
            }
        }
    }
}
