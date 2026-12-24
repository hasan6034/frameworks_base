package com.android.systemui.axdynamicbar.domain

import android.database.ContentObserver
import android.os.Handler
import android.os.UserHandle
import android.provider.Settings.Global
import android.provider.Settings.Secure
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.shared.EVENT_TYPE_IDS
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.util.settings.GlobalSettings
import com.android.systemui.util.settings.SecureSettings
import com.android.systemui.util.settings.SystemSettings
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

@SysUISingleton
class AxDynamicBarSettings @Inject constructor(
    @Main private val mainHandler: Handler,
    private val secureSettings: SecureSettings,
    private val systemSettings: SystemSettings,
    private val globalSettings: GlobalSettings,
) {
    companion object {
        const val KEY_ENABLED = "ax_dynamic_bar_enabled"
        const val KEY_EVENTS = "ax_dynamic_bar_events"
        const val KEY_KEYGUARD_ENABLED = "ax_dynamic_bar_keyguard_enabled"
        const val KEY_COMPACT_NOTIFICATIONS = "ax_dynamic_bar_compact_notifications"
        const val KEY_TOUCH_HAPTIC = "alpha_island_haptic"
        // Island fine-tuning (Settings.System). The keys keep their A16 "ring" names so that a
        // value set on A16 still applies; they now move and size the pill, not a ring.
        const val KEY_RING_SCALE_X_X1000 = "cutout_ring_scale_x_x1000"
        const val KEY_RING_SCALE_Y_X1000 = "cutout_ring_scale_y_x1000"
        const val KEY_RING_OFFSET_X_DP10 = "cutout_ring_offset_x_dp10"
        const val KEY_RING_OFFSET_Y_DP10 = "cutout_ring_offset_y_dp10"
        private const val DEF_RING_SCALE_X1000 = 1000 // 1.0f
        private const val DEF_RING_OFFSET_DP10 = 0 // 0.0dp
    }

    private val _isEnabled = MutableStateFlow(false)
    @get:JvmName("getIsEnabled") val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    private val _isKeyguardEnabled = MutableStateFlow(true)
    val isKeyguardEnabled: StateFlow<Boolean> = _isKeyguardEnabled.asStateFlow()

    private val _compactNotifications = MutableStateFlow(true)
    val compactNotifications: StateFlow<Boolean> = _compactNotifications.asStateFlow()

    private val _isTouchHapticOn = MutableStateFlow(true)
    /** A light tick when the pill or the bubble is tapped. */
    val isTouchHapticOn: StateFlow<Boolean> = _isTouchHapticOn.asStateFlow()

    private val _islandScaleX = MutableStateFlow(DEF_RING_SCALE_X1000 / 1000f)
    val islandScaleX: StateFlow<Float> = _islandScaleX.asStateFlow()

    private val _islandScaleY = MutableStateFlow(DEF_RING_SCALE_X1000 / 1000f)
    val islandScaleY: StateFlow<Float> = _islandScaleY.asStateFlow()

    private val _islandOffsetXDp = MutableStateFlow(DEF_RING_OFFSET_DP10 / 10f)
    val islandOffsetXDp: StateFlow<Float> = _islandOffsetXDp.asStateFlow()

    private val _islandOffsetYDp = MutableStateFlow(DEF_RING_OFFSET_DP10 / 10f)
    val islandOffsetYDp: StateFlow<Float> = _islandOffsetYDp.asStateFlow()

    /**
     * True while the island can actually draw: portrait, not fullscreen, with a camera hole at the
     * top. A17 has no status bar fallback, so everything that hides something in favour of the
     * island (heads-up redirect, status bar icons, ongoing chips) must check this. Written by
     * [AxDynamicBarInteractor]; lives here so the chips refiner can read it without a cycle.
     */
    val islandCanDraw = MutableStateFlow(false)

    private val _isHeadsUpEnabled = MutableStateFlow(true)
    val isHeadsUpEnabled: StateFlow<Boolean> = _isHeadsUpEnabled.asStateFlow()

    private val _disabledEventTypes = MutableStateFlow<Set<String>>(emptySet())
    val disabledEventTypes: StateFlow<Set<String>> = _disabledEventTypes.asStateFlow()

    /**
     * Settings' "Pin media player" (`Settings.Secure.MEDIA_CONTROLS_RESUME`).
     *
     * Read here for what the name says rather than what AOSP uses it for: a pinned card is one
     * the user has asked to keep, so the stack card refuses swipe-to-dismiss while it is on.
     */
    private val _isMediaPinned = MutableStateFlow(true)
    val isMediaPinned: StateFlow<Boolean> = _isMediaPinned.asStateFlow()

    init {
        refresh()
    }

    private val settingsObserver =
        object : ContentObserver(mainHandler) {
            override fun onChange(selfChange: Boolean) {
                refresh()
            }
        }

    private var initialized = false

    fun init() {
        if (initialized) return
        initialized = true
        refresh()
        secureSettings.registerContentObserverForUserSync(
            KEY_ENABLED,
            false,
            settingsObserver,
            UserHandle.USER_ALL,
        )
        secureSettings.registerContentObserverForUserSync(
            KEY_EVENTS,
            false,
            settingsObserver,
            UserHandle.USER_ALL,
        )
        secureSettings.registerContentObserverForUserSync(
            KEY_KEYGUARD_ENABLED,
            false,
            settingsObserver,
            UserHandle.USER_ALL,
        )
        secureSettings.registerContentObserverForUserSync(
            KEY_COMPACT_NOTIFICATIONS,
            false,
            settingsObserver,
            UserHandle.USER_ALL,
        )
        secureSettings.registerContentObserverForUserSync(
            KEY_TOUCH_HAPTIC,
            false,
            settingsObserver,
            UserHandle.USER_ALL,
        )
        for (key in arrayOf(
            KEY_RING_SCALE_X_X1000, KEY_RING_SCALE_Y_X1000,
            KEY_RING_OFFSET_X_DP10, KEY_RING_OFFSET_Y_DP10,
        )) {
            systemSettings.registerContentObserverForUserSync(
                key, false, settingsObserver, UserHandle.USER_ALL,
            )
        }
        globalSettings.registerContentObserverSync(
            Global.HEADS_UP_NOTIFICATIONS_ENABLED,
            false,
            settingsObserver,
        )
        secureSettings.registerContentObserverForUserSync(
            Secure.MEDIA_CONTROLS_RESUME,
            false,
            settingsObserver,
            UserHandle.USER_ALL,
        )
    }

    fun destroy() {
        if (!initialized) return
        initialized = false
        secureSettings.getContentResolver().unregisterContentObserver(settingsObserver)
        systemSettings.getContentResolver().unregisterContentObserver(settingsObserver)
        globalSettings.getContentResolver().unregisterContentObserver(settingsObserver)
    }

    private fun refresh() {
        _isEnabled.value =
            secureSettings.getIntForUser(KEY_ENABLED, 0, UserHandle.USER_CURRENT) == 1
        _isKeyguardEnabled.value =
            secureSettings.getIntForUser(KEY_KEYGUARD_ENABLED, 1, UserHandle.USER_CURRENT) == 1
        _compactNotifications.value =
            secureSettings.getIntForUser(KEY_COMPACT_NOTIFICATIONS, 1, UserHandle.USER_CURRENT) == 1
        _isTouchHapticOn.value =
            secureSettings.getIntForUser(KEY_TOUCH_HAPTIC, 1, UserHandle.USER_CURRENT) == 1
        _islandScaleX.value =
            systemSettings.getIntForUser(KEY_RING_SCALE_X_X1000, DEF_RING_SCALE_X1000, UserHandle.USER_CURRENT) / 1000f
        _islandScaleY.value =
            systemSettings.getIntForUser(KEY_RING_SCALE_Y_X1000, DEF_RING_SCALE_X1000, UserHandle.USER_CURRENT) / 1000f
        _islandOffsetXDp.value =
            systemSettings.getIntForUser(KEY_RING_OFFSET_X_DP10, DEF_RING_OFFSET_DP10, UserHandle.USER_CURRENT) / 10f
        _islandOffsetYDp.value =
            systemSettings.getIntForUser(KEY_RING_OFFSET_Y_DP10, DEF_RING_OFFSET_DP10, UserHandle.USER_CURRENT) / 10f
        _isHeadsUpEnabled.value =
            globalSettings.getInt(Global.HEADS_UP_NOTIFICATIONS_ENABLED, 1) == 1
        _isMediaPinned.value =
            secureSettings.getIntForUser(
                Secure.MEDIA_CONTROLS_RESUME,
                1,
                UserHandle.USER_CURRENT,
            ) == 1

        val json = secureSettings.getStringForUser(KEY_EVENTS, UserHandle.USER_CURRENT) ?: ""
        _disabledEventTypes.value =
            try {
                if (json.isBlank()) emptySet()
                else {
                    val arr = JSONArray(json)
                    (0 until arr.length()).mapNotNull { arr.optString(it) }.toSet()
                }
            } catch (_: Exception) {
                emptySet()
            }
    }

    fun isEventEnabled(event: IslandEvent): Boolean {
        val typeId = EVENT_TYPE_IDS[event::class.java] ?: return true
        return typeId !in _disabledEventTypes.value
    }

    fun isNotificationEventsActive(): Boolean =
        _isEnabled.value && "notification" !in _disabledEventTypes.value
}
