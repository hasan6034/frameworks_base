/*
 * Copyright (C) 2024 The Android Open Source Project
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

package com.android.systemui.window.data.repository

import android.app.ActivityManager
import android.content.Context
import android.content.res.Resources
import android.database.ContentObserver
import android.os.SystemProperties
import android.os.UserHandle
import android.provider.Settings
import android.view.CrossWindowBlurListeners
import com.android.internal.R as InternalR
import com.android.systemui.common.coroutine.ChannelExt.trySendWithFailureLogging
import com.android.systemui.common.ui.data.repository.ConfigurationRepository
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.shade.ui.ShadeColors
import com.android.systemui.utils.coroutines.flow.conflatedCallbackFlow
import com.android.systemui.window.data.repository.WindowRootViewBlurRepository.Companion.isDisableBlurSysPropSet
import java.util.concurrent.Executor
import java.util.function.Consumer
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

typealias BlurAppliedListener = Consumer<Int>

/** Repository that maintains state for the window blur effect. */
interface WindowRootViewBlurRepository {
    val blurRequestedByShade: MutableStateFlow<Float>

    val scaleRequestedByShade: MutableStateFlow<Float>

    /**
     * Is blur supported based on settings toggle, battery power saver mode and whether the selected
     * style blurs.
     */
    val isBlurSupported: StateFlow<Boolean>

    /**
     * Whether the shade blurs what lies behind it: blur is supported as for [isBlurSupported], and
     * the selected style blurs or the user's shade opacity for it lets the screen show through.
     */
    val isShadeBlurSupported: StateFlow<Boolean>

    /** The user's shade opacity for the selected style, 0.5 to 1, or null for the style's own. */
    val shadeLevel: StateFlow<Float?>

    var blurAppliedListener: BlurAppliedListener?

    /** true when tracking shade motion that might lead to a shade expansion. */
    val trackingShadeMotion: MutableStateFlow<Boolean>

    companion object {
        /**
         * Whether the `persist.sysui.disableBlur` is set, this is used to disable blur for tests.
         */
        @JvmStatic
        fun isDisableBlurSysPropSet() = SystemProperties.getBoolean(DISABLE_BLUR_PROPERTY, false)

        // property that can be used to disable the cross window blur for tests
        private const val DISABLE_BLUR_PROPERTY = "persist.sysui.disableBlur"
    }
}

@SysUISingleton
class WindowRootViewBlurRepositoryImpl
@Inject
constructor(
    crossWindowBlurListeners: CrossWindowBlurListeners,
    @Main private val executor: Executor,
    @Application private val scope: CoroutineScope,
    @Main private val resources: Resources,
    @Main configurationRepository: ConfigurationRepository,
    @Application context: Context,
    @Background backgroundDispatcher: CoroutineDispatcher,
) : WindowRootViewBlurRepository {

    override val trackingShadeMotion = MutableStateFlow(false)

    override val blurRequestedByShade = MutableStateFlow(0.0f)

    override val scaleRequestedByShade = MutableStateFlow(1.0f)

    private val deviceBlurs: StateFlow<Boolean> =
        conflatedCallbackFlow {
                val sendUpdate =
                    Consumer<Boolean> { value: Boolean ->
                        trySendWithFailureLogging(
                            isBlurAllowed() && value,
                            TAG,
                            "unable to send blur enabled/disable state change",
                        )
                    }
                crossWindowBlurListeners.addListener(executor, sendUpdate)
                sendUpdate.accept(crossWindowBlurListeners.isCrossWindowBlurEnabled)

                awaitClose { crossWindowBlurListeners.removeListener(sendUpdate) }
            } // stateIn because this is backed by a binder call.
            .stateIn(scope, SharingStarted.Eagerly, false)

    // A style change reaches SystemUI as a configuration change, without a restart.
    private val styleBlurs: StateFlow<Boolean> =
        configurationRepository.onAnyConfigurationChange
            .onStart { emit(Unit) }
            .map { resources.getBoolean(InternalR.bool.alpha_style_blur) }
            .stateIn(scope, SharingStarted.Eagerly, false)

    // The level lives in the theme record, which changes no overlay.
    override val shadeLevel: StateFlow<Float?> =
        conflatedCallbackFlow {
                val observer =
                    object : ContentObserver(null) {
                        override fun onChange(selfChange: Boolean) {
                            trySendWithFailureLogging(Unit, TAG, "unable to send shade level")
                        }
                    }
                context.contentResolver.registerContentObserver(
                    Settings.Secure.getUriFor(
                        Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES
                    ),
                    false,
                    observer,
                    UserHandle.USER_ALL,
                )
                trySendWithFailureLogging(Unit, TAG, "unable to send shade level")

                awaitClose { context.contentResolver.unregisterContentObserver(observer) }
            }
            .map { ShadeColors.shadeLevel(context) }
            .flowOn(backgroundDispatcher)
            .stateIn(scope, SharingStarted.Eagerly, null)

    override val isBlurSupported: StateFlow<Boolean> =
        combine(deviceBlurs, styleBlurs) { supported, styleBlurs -> supported && styleBlurs }
            .stateIn(scope, SharingStarted.Eagerly, false)

    override val isShadeBlurSupported: StateFlow<Boolean> =
        combine(deviceBlurs, styleBlurs, shadeLevel) { supported, styleBlurs, level ->
                supported && (styleBlurs || (level != null && level < 1f))
            }
            .stateIn(scope, SharingStarted.Eagerly, false)

    override var blurAppliedListener: BlurAppliedListener? = null

    private fun isBlurAllowed(): Boolean {
        return ActivityManager.isHighEndGfx() && !isDisableBlurSysPropSet()
    }

    companion object {
        const val TAG = "WindowRootViewBlurRepository"
    }
}
