/*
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

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.user.data.repository.UserRepository
import com.android.systemui.util.settings.SecureSettings
import com.android.systemui.util.settings.SettingsProxyExt.observerFlow
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class QsLayoutSelection(val userId: Int, val mode: QsLayoutMode)

@OptIn(ExperimentalCoroutinesApi::class)
@SysUISingleton
class QsLayoutRepository
@Inject
constructor(
    private val secureSettings: SecureSettings,
    private val userRepository: UserRepository,
    @Application private val applicationScope: CoroutineScope,
    @Background private val backgroundDispatcher: CoroutineDispatcher,
) {
    private val writer = backgroundDispatcher.limitedParallelism(1)
    private val store =
        QsLayoutStore(
            read = { user, key -> secureSettings.getStringForUser(key, user) },
            write = { user, key, value ->
                secureSettings.putStringForUser(key, value, null, false, user, true)
            },
        )

    val selection: Flow<QsLayoutSelection> =
        userRepository.selectedUserInfo
            .flatMapLatest { user ->
                secureSettings
                    .observerFlow(user.id, QsLayoutMode.SETTING)
                    .onStart { emit(Unit) }
                    .map {
                        QsLayoutSelection(
                            user.id,
                            QsLayoutMode.fromSetting(
                                secureSettings.getIntForUser(QsLayoutMode.SETTING, 0, user.id)
                            ),
                        )
                    }
            }
            .distinctUntilChanged()
            .flowOn(backgroundDispatcher)

    /** Default's record while Default is shown, for AOSP's grid; null under the other layouts. */
    val defaultGrid: StateFlow<QsPresentation?> =
        selection
            .flatMapLatest { selected ->
                if (selected.mode != QsLayoutMode.CURRENT) flowOf(null)
                else
                    presentation(QsLayoutMode.CURRENT)
                        .filter { it.userId == selected.userId }
                        .map { it.presentation }
            }
            .stateIn(applicationScope, SharingStarted.Eagerly, null)

    /** Preserve each layout's record, including any edits queued before this selection. */
    fun select(selection: QsLayoutSelection, mode: QsLayoutMode) {
        applicationScope.launch(writer) {
            if (selection.userId == userRepository.getSelectedUserInfo().id) {
                secureSettings.putIntForUser(
                    QsLayoutMode.SETTING,
                    mode.settingValue,
                    selection.userId,
                )
            }
        }
    }

    fun presentation(mode: QsLayoutMode): Flow<QsLayoutSnapshot> {
        val key = QsLayoutStore.key(mode)
        return userRepository.selectedUserInfo
            .flatMapLatest { user ->
                secureSettings
                    .observerFlow(user.id, key)
                    .onStart { emit(Unit) }
                    .map { store.load(user.id, mode) }
            }
            .distinctUntilChanged()
            .flowOn(backgroundDispatcher)
    }

    suspend fun initialize(
        selection: QsLayoutSelection,
        tiles: List<String>,
        defaults: List<String>,
    ): Boolean =
        withContext(backgroundDispatcher) {
            if (selection.userId != userRepository.getSelectedUserInfo().id)
                return@withContext false
            store.initialize(selection.userId, selection.mode, tiles, defaults)
        }

    fun resolve(
        snapshot: QsLayoutSnapshot,
        tiles: List<String>,
        defaults: List<String>,
    ): QsPresentation = store.resolve(snapshot, tiles, defaults)

    /** Writes stay in order, and outlive an editor that closes straight after its last edit. */
    fun update(
        selection: QsLayoutSelection,
        grids: Map<QsGridLayout, QsSavedGrid>,
        options: Map<String, QsControlOptions> = emptyMap(),
    ) {
        applicationScope.launch(writer) {
            if (selection.userId == userRepository.getSelectedUserInfo().id) {
                store.update(selection.userId, selection.mode, grids, options)
            }
        }
    }

    fun reset(
        selection: QsLayoutSelection,
        tiles: List<String>,
        defaults: List<String>,
    ) {
        applicationScope.launch(writer) {
            if (selection.userId == userRepository.getSelectedUserInfo().id) {
                store.reset(store.load(selection.userId, selection.mode), tiles, defaults)
            }
        }
    }
}
