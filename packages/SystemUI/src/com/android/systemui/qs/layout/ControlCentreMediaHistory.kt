/*
 * Copyright 2025-2026 AxionOS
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
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.media.controls.domain.pipeline.MediaDataManager
import com.android.systemui.media.controls.shared.model.MediaData
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.plugins.FalsingManager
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
    @Application private val applicationScope: CoroutineScope,
    @Background private val backgroundDispatcher: CoroutineDispatcher,
) : MediaDataManager.Listener {
    private val savedPackages = ConcurrentHashMap<Int, String>()
    private val writes = Channel<SaveRequest>(Channel.UNLIMITED)

    val lastPackage: StateFlow<String?> =
        userRepository.selectedUserInfo
            .flatMapLatest { user ->
                secureSettings
                    .observerFlow(user.id, SETTING)
                    .onStart { emit(Unit) }
                    .map { readPackage(user.id) }
            }
            .distinctUntilChanged()
            .flowOn(backgroundDispatcher)
            .stateIn(applicationScope, SharingStarted.Eagerly, null)

    init {
        applicationScope.launch(backgroundDispatcher) {
            for (request in writes) {
                secureSettings.putStringForUser(SETTING, request.packageName, request.userId)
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
        if (savedPackages.put(userId, packageName) == packageName) return
        writes.trySend(SaveRequest(userId, packageName))
    }

    fun open() {
        if (falsingManager.isFalseTap(FalsingManager.LOW_PENALTY)) return
        applicationScope.launch {
            val user = userRepository.getSelectedUserInfo()
            val intent =
                withContext(backgroundDispatcher) {
                    val packageName = readPackage(user.id) ?: return@withContext null
                    val launch =
                        context
                            .createContextAsUser(user.userHandle, 0)
                            .packageManager
                            .getLaunchIntentForPackage(packageName)
                    // Uninstalled, or no longer launchable: forget it.
                    if (launch == null) {
                        savedPackages.remove(user.id, packageName)
                        writes.trySend(SaveRequest(user.id, null))
                    }
                    launch
                } ?: return@launch
            activityStarter.postStartActivityDismissingKeyguard(
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                0,
                null,
                null,
                user.userHandle,
            )
        }
    }

    private fun readPackage(userId: Int): String? =
        secureSettings.getStringForUser(SETTING, userId)?.trim()?.takeIf(String::isNotEmpty)

    private data class SaveRequest(val userId: Int, val packageName: String?)

    private companion object {
        const val SETTING = "alpha_qs_last_media_package"
    }
}
