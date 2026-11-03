/*
 * Copyright 2025-2026 AxionOS
 * Copyright (C) 2026 The AlphaDroid Project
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

package com.android.systemui.qs.layout

import android.content.Context
import android.content.Intent
import android.os.UserHandle
import android.os.UserManager
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.media.controls.domain.pipeline.MediaDataManager
import com.android.systemui.media.controls.shared.model.MediaData
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.plugins.FalsingManager
import com.android.systemui.statusbar.NotificationLockscreenUserManager
import com.android.systemui.user.data.repository.UserRepository
import com.android.systemui.util.settings.SecureSettings
import com.android.systemui.util.settings.SettingsProxyExt.observerFlow
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The app that last played media, which Control centre's player opens when nothing is playing. */
@OptIn(ExperimentalCoroutinesApi::class)
@SysUISingleton
class ControlCentreMediaHistory
@Inject
constructor(
    @Application private val context: Context,
    private val mediaDataManager: MediaDataManager,
    private val secureSettings: SecureSettings,
    private val userRepository: UserRepository,
    private val activityStarter: ActivityStarter,
    private val falsingManager: FalsingManager,
    private val lockscreenUserManager: NotificationLockscreenUserManager,
    private val userManager: UserManager,
    @Application private val applicationScope: CoroutineScope,
    @Background private val backgroundDispatcher: CoroutineDispatcher,
) : MediaDataManager.Listener {
    private val savedPackages = ConcurrentHashMap<Int, QsMediaHistoryEntry>()
    private val writes = Channel<SaveRequest>(Channel.UNLIMITED)

    val lastPackage: StateFlow<String?> =
        userRepository.selectedUserInfo
            .flatMapLatest { user ->
                secureSettings
                    .observerFlow(user.id, SETTING)
                    .onStart { emit(Unit) }
                    .map { readEntry(user.id)?.packageName }
            }
            .distinctUntilChanged()
            .flowOn(backgroundDispatcher)
            .stateIn(applicationScope, SharingStarted.Eagerly, null)

    init {
        applicationScope.launch(backgroundDispatcher) {
            for (request in writes) {
                if (request.expected != null && readEntry(request.userId) != request.expected)
                    continue
                secureSettings.putStringForUser(SETTING, request.entry?.encode(), request.userId)
            }
        }
        mediaDataManager.addListener(this)
    }

    override fun onMediaDataLoaded(
        key: String,
        oldKey: String?,
        data: MediaData,
        immediately: Boolean,
    ) {
        val packageName =
            data.packageName.takeIf { data.isPlaying == true && it.isNotBlank() } ?: return
        val userId = userRepository.getSelectedUserInfo().id
        if (!canOpen(userId, data.userId)) return
        val entry = QsMediaHistoryEntry(data.userId, packageName)
        if (savedPackages.put(userId, entry) == entry) return
        writes.trySend(SaveRequest(userId, entry))
    }

    fun open() {
        if (falsingManager.isFalseTap(FalsingManager.LOW_PENALTY)) return
        applicationScope.launch {
            val user = userRepository.getSelectedUserInfo()
            val entry = withContext(backgroundDispatcher) { readEntry(user.id) } ?: return@launch
            if (!canOpen(user.id, entry.userId)) return@launch
            val profile = UserHandle.of(entry.userId)
            val intent =
                withContext(backgroundDispatcher) {
                    val launch =
                        try {
                            context
                                .createContextAsUser(profile, 0)
                                .packageManager
                                .getLaunchIntentForPackage(entry.packageName)
                        } catch (_: SecurityException) {
                            return@withContext null
                        }
                    // Uninstalled, or no longer launchable: forget it.
                    if (launch == null) {
                        savedPackages.remove(user.id, entry)
                        writes.trySend(SaveRequest(user.id, null, expected = entry))
                    }
                    launch
                } ?: return@launch
            // Resolving an app can outlive a user switch or a profile becoming unavailable.
            if (!canOpen(user.id, entry.userId)) return@launch
            activityStarter.postStartActivityDismissingKeyguard(
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                0,
                null,
                null,
                profile,
            )
        }
    }

    private fun canOpen(ownerId: Int, profileId: Int): Boolean =
        profileId >= 0 &&
            userRepository.getSelectedUserInfo().id == ownerId &&
            lockscreenUserManager.currentUserId == ownerId &&
            lockscreenUserManager.isCurrentProfile(profileId) &&
            lockscreenUserManager.isProfileAvailable(profileId) &&
            userManager.isUserUnlocked(UserHandle.of(profileId)) &&
            !userManager.isQuietModeEnabled(UserHandle.of(profileId))

    private fun readEntry(userId: Int): QsMediaHistoryEntry? =
        QsMediaHistoryEntry.decode(secureSettings.getStringForUser(SETTING, userId), userId)

    private data class SaveRequest(
        val userId: Int,
        val entry: QsMediaHistoryEntry?,
        val expected: QsMediaHistoryEntry? = null,
    )

    private companion object {
        const val SETTING = "alpha_qs_last_media_package"
    }
}
