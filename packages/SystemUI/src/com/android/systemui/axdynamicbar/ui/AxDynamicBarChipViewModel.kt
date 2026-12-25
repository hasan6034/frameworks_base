package com.android.systemui.axdynamicbar.ui

import android.graphics.Path
import android.graphics.Rect
import com.android.systemui.animation.Expandable
import com.android.systemui.axdynamicbar.data.ChargingEventSource
import com.android.systemui.axdynamicbar.domain.AxDynamicBarInteractor
import com.android.systemui.axdynamicbar.model.CutoutPlacementHint
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.model.islandKey
import com.android.systemui.axdynamicbar.shared.CutoutKind
import com.android.systemui.axdynamicbar.shared.IslandInput
import com.android.systemui.axdynamicbar.shared.IslandLanding
import com.android.systemui.axdynamicbar.shared.IslandMode
import com.android.systemui.axdynamicbar.shared.NOTIFICATION_GROUP_ID
import com.android.systemui.axdynamicbar.shared.nextMode
import com.android.systemui.biometrics.AuthController
import com.android.systemui.biometrics.domain.interactor.UdfpsOverlayInteractor
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.media.ax.ui.model.AxLockscreenMediaStyle
import com.android.systemui.qs.ax.data.repository.AxMediaSettingsRepository
import com.android.systemui.statusbar.KeyguardIndicationController
import com.android.systemui.statusbar.chips.ui.model.OngoingActivityChipModel
import com.android.systemui.statusbar.pipeline.battery.domain.interactor.BatteryInteractor
import com.android.systemui.statusbar.policy.BatteryController
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class AxDynamicBarChipState(
    val event: IslandEvent,
    val eventCount: Int,
    val pinnedIndex: Int,
    val allEvents: List<IslandEvent>,
    val notificationAlert: IslandEvent.Notification? = null,
    /** The side bubble's event (A17), null when only one event is on. */
    val secondEvent: IslandEvent? = null,
    /** How many notifications the notification entry holds. */
    val notificationCount: Int = 0,
)

data class KeyguardBatteryInfo(
    val level: Int,
    val isCharging: Boolean,
    val isPowerSave: Boolean,
    val isWireless: Boolean,
    val timeRemaining: String?,
)

@OptIn(ExperimentalCoroutinesApi::class)
@SysUISingleton
class AxDynamicBarChipViewModel
@Inject
constructor(
    @Application private val applicationScope: CoroutineScope,
    val interactor: AxDynamicBarInteractor,
    batteryInteractor: BatteryInteractor,
    private val batteryController: BatteryController,
    authController: AuthController,
    udfpsOverlayInteractor: UdfpsOverlayInteractor,
    val keyguardExpansion: AxDynamicBarKeyguardExpansion,
    val statusBarExpansion: AxDynamicBarStatusBarExpansion,
    private val keyguardIndicationController: KeyguardIndicationController,
    chargingEventSource: ChargingEventSource,
    mediaSettingsRepository: AxMediaSettingsRepository,
    private val windows: IslandWindowBridge,
) {
    // Declared first: init blocks below run collectors on the main thread while the object is
    // still being constructed, and those reach onInput(), which reads this.
    private val _mode = MutableStateFlow(IslandMode.HIDDEN)
    val mode: StateFlow<IslandMode> = _mode.asStateFlow()

    private val _openKey = MutableStateFlow<String?>(null)

    /** Whose card is open (an id of IslandUiState.orderedIds); only means something then. */
    val openKey: StateFlow<String?> = _openKey.asStateFlow()

    /**
     * Lockscreen media style (Glass / Minimal / Waveform). Shared with surface B so A and E follow
     * the same setting when the user has Dynamic Bar keyguard media on.
     */
    val lockscreenMediaStyle: StateFlow<AxLockscreenMediaStyle> =
        mediaSettingsRepository.lockscreenMediaStyle
    val isLowUdfps: StateFlow<Boolean> =
        udfpsOverlayInteractor.udfpsOverlayParams
            .map { params ->
                if (!authController.isUdfpsSupported) return@map false
                val sensorBottom = params.sensorBounds.bottom
                val displayHeight = params.naturalDisplayHeight
                if (displayHeight <= 0) return@map false
                sensorBottom > displayHeight * LOW_UDFPS_THRESHOLD
            }
            .distinctUntilChanged()
            .stateIn(applicationScope, SharingStarted.Eagerly, false)

    val chipState: StateFlow<AxDynamicBarChipState?> =
        interactor.uiState
            .map { uiState ->
                if (!uiState.shouldShow) return@map null
                val alert = uiState.notificationAlert
                val topEvent = uiState.topEvent ?: alert ?: return@map null
                AxDynamicBarChipState(
                    event = topEvent,
                    eventCount = uiState.activeEvents.size,
                    pinnedIndex = uiState.events.indexOf(topEvent).coerceAtLeast(0),
                    allEvents = uiState.events,
                    notificationAlert = alert,
                    secondEvent = uiState.secondEvent,
                    notificationCount = uiState.notificationCount,
                )
            }
            .distinctUntilChanged()
            .stateIn(applicationScope, SharingStarted.Lazily, null)

    val isEnabled: StateFlow<Boolean> = interactor.settings.isEnabled
    val isKeyguardEnabled: StateFlow<Boolean> = interactor.settings.isKeyguardEnabled
    val islandScaleX: StateFlow<Float> = interactor.settings.islandScaleX
    val islandScaleY: StateFlow<Float> = interactor.settings.islandScaleY
    val islandOffsetXDp: StateFlow<Float> = interactor.settings.islandOffsetXDp
    val islandOffsetYDp: StateFlow<Float> = interactor.settings.islandOffsetYDp

    /** Hardware-derived cutout placement hint — used by OverlayContent for pill alignment. */
    val cutoutPlacementHint: StateFlow<CutoutPlacementHint> =
        interactor.cutoutPlacementHint
            .stateIn(
                applicationScope,
                SharingStarted.Eagerly,
                CutoutPlacementHint.CENTER,
            )

    /** Physical cutout bounding rect in screen pixels — null when cutout mode is off. */
    val cutoutRectPx: StateFlow<Rect?> =
        interactor.cutoutRectPx
            .stateIn(applicationScope, SharingStarted.Eagerly, null)

    val cutoutKind: StateFlow<CutoutKind> =
        interactor.cutoutKind
            .stateIn(applicationScope, SharingStarted.Eagerly, CutoutKind.HOLE)

    val cutoutContourPath: StateFlow<Path?> =
        interactor.cutoutContourPath
            .stateIn(applicationScope, SharingStarted.Eagerly, null)

    /**
     * The charging event the source already builds, read directly rather than through the stack.
     *
     * `IslandEvent.Charging` is filtered on the keyguard so the lane's battery occupant is the
     * only charging display; borrowing it here gives the card watts / amps / volts / temperature
     * without putting the event back into the stack to compete for a lane slot.
     */
    val chargingEvent: StateFlow<IslandEvent.Charging?> = chargingEventSource.chargingEvent

    // isActuallyCharging, not batteryInteractor.isCharging: the latter is "plugged in", which
    // stays true under bypass charging and would leave this chip showing a charging session
    // that never advances. This mirrors what the stock lock screen indication does.
    val keyguardBatteryInfo: StateFlow<KeyguardBatteryInfo> =
        combine(
            batteryInteractor.level,
            chargingEventSource.isActuallyCharging,
            batteryInteractor.powerSave,
            batteryInteractor.batteryTimeRemainingEstimate,
        ) { level, charging, powerSave, timeRemaining ->
            KeyguardBatteryInfo(
                level = level ?: 0,
                isCharging = charging,
                isPowerSave = powerSave,
                isWireless = batteryController.isPluggedInWireless,
                timeRemaining = timeRemaining,
            )
        }.stateIn(
            applicationScope,
            SharingStarted.Lazily,
            KeyguardBatteryInfo(0, false, false, false, null),
        )

    /**
     * The battery card's dismiss, held here because the occupant has no event to suppress.
     *
     * Cleared when the charging session ends (see [init]), which is the lifetime
     * `dismissedEventIds` gives a dismissed event: gone until the thing it describes is.
     */
    private val _batteryDismissed = MutableStateFlow(false)

    /** Drops the battery occupant for the rest of this charging session, and closes its card. */
    fun dismissBattery() {
        _batteryDismissed.value = true
        keyguardExpansion.collapse()
    }

    /**
     * The lane's battery occupant, or null when the lane must not hold one.
     *
     * Gated on [chargingEvent] — the card's own source — and not merely on charging.
     * `expandBattery` opens that flow, and dismissing the charging event on any other surface
     * runs `clearCharging()`, which nulls it and latches for the rest of the session while
     * `isActuallyCharging` stays true. Reading what the card reads is what keeps the occupant
     * from outliving its card and taking taps that can never open anything.
     */
    private val laneBattery: StateFlow<KeyguardBatteryInfo?> =
        combine(keyguardBatteryInfo, chargingEvent, _batteryDismissed) { info, event, dismissed ->
            batteryForLane(info, hasCard = event != null, dismissed = dismissed)
        }
            .stateIn(applicationScope, SharingStarted.Lazily, null)

    /**
     * Lockscreen lane inputs. Occupancy (temporary indication / row / persistent indication)
     * is resolved in composition once the usable width is known.
     */
    internal val keyguardLaneInputs: StateFlow<KeyguardLaneInputs> =
        combine(
            interactor.keyguardIndications,
            laneBattery,
            interactor.uiState,
            interactor.isOnKeyguard,
        ) { indications, battery, ui, onKg ->
            if (!onKg) {
                KeyguardLaneInputs(null, null, null, emptyList())
            } else {
                val values = indications.values
                KeyguardLaneInputs(
                    temporaryIndication = pickTemporaryIndication(values),
                    persistentIndication = pickPersistentIndication(values),
                    battery = battery,
                    events = ui.events,
                    mainEventId = ui.topEvent?.id,
                )
            }
        }
            .stateIn(
                applicationScope,
                SharingStarted.Lazily,
                KeyguardLaneInputs(null, null, null, emptyList()),
            )

    init {
        applicationScope.launch {
            keyguardBatteryInfo
                .map { it.isCharging }
                .distinctUntilChanged()
                .collect { if (!it) _batteryDismissed.value = false }
        }

        applicationScope.launch {
            interactor.uiState
                .map { state ->
                    state.events
                        .filterIsInstance<IslandEvent.Call>()
                        .firstOrNull { it.callType == "Phone:incoming" }
                        ?.id
                }
                .distinctUntilChanged()
                .collect { incomingCallId ->
                    if (incomingCallId != null) {
                        interactor.dismissNotificationAlert()
                        if (interactor.isOnKeyguard.value) {
                            keyguardExpansion.expandFor(incomingCallId)
                        } else {
                            openCard(incomingCallId)
                        }
                    } else {
                        collapsePanel()
                        keyguardExpansion.collapse()
                    }
                }
        }
    }

    // Re-compute charging string only when battery state changes. Polling this while idle is costly
    // because KeyguardIndicationController formats through Resources on the main thread.
    val batteryString: StateFlow<String> =
        keyguardBatteryInfo
            .map {
                if (it.isCharging) {
                    formatChargingString(keyguardIndicationController.powerChargingString)
                } else {
                    ""
                }
            }
            .distinctUntilChanged()
            .stateIn(applicationScope, SharingStarted.Lazily, "")

    val isOnKeyguard: StateFlow<Boolean> = interactor.isOnKeyguard

    val isKeyguardFadingAway: StateFlow<Boolean> = interactor.isKeyguardFadingAway

    val isBouncerShowing: StateFlow<Boolean> = interactor.isBouncerShowing

    private val _keyguardCarrierText = MutableStateFlow("")
    val keyguardCarrierText: StateFlow<String> = _keyguardCarrierText.asStateFlow()

    fun updateKeyguardCarrierText(text: String) {
        _keyguardCarrierText.value = text
    }

    private val _chipCenterXFraction = MutableStateFlow(0.5f)
    val chipCenterXFraction: StateFlow<Float> = _chipCenterXFraction.asStateFlow()

    fun updateChipCenterX(fraction: Float) {
        _chipCenterXFraction.value = fraction
    }

    /**
     * Actual on-screen bounds (window px, badge-safe padding included) of the cutout pill or
     * ring — whatever is currently rendered. [AxDynamicBarExpandedPanel] carves the overlay
     * window's touchable region to this rect so the badge/guard slack in the WM window stays
     * visual-only and never swallows touches meant for the app or status bar underneath.
     */
    private val _pillTouchBoundsPx = MutableStateFlow<android.graphics.Rect?>(null)
    val pillTouchBoundsPx: StateFlow<android.graphics.Rect?> = _pillTouchBoundsPx.asStateFlow()

    fun updatePillTouchBounds(bounds: android.graphics.Rect?) {
        _pillTouchBoundsPx.value = bounds
    }

    val isExpanded: StateFlow<Boolean> = statusBarExpansion.isExpanded

    /**
     * Compact pill, grown alert or open card (A17). [statusBarExpansion] keeps A16's open/closed
     * intent and its auto-collapse rules (shade, QS, keyguard); the interactor keeps the alert
     * and its timer, so an alert's end arrives here as [IslandInput.AlertTimeout].
     */

    fun onInput(input: IslandInput) {
        val before = _mode.value
        var step = nextMode(before, input)
        // The status bar card cannot open over the keyguard (its own chip is there) or empty.
        if (step.mode == IslandMode.EXPANDED && before != IslandMode.EXPANDED &&
            (interactor.isOnKeyguard.value || interactor.uiState.value.events.isEmpty())
        ) {
            step = step.copy(mode = before)
        }
        if (step.mode == IslandMode.EXPANDED && before != IslandMode.EXPANDED) {
            val ui = interactor.uiState.value
            val alerted = NOTIFICATION_GROUP_ID.takeIf { before == IslandMode.ALERT && it in ui.orderedIds }
            _openKey.value = alerted ?: ui.mainEvent?.islandKey
        }
        _mode.value = step.mode
        if (step.mode == before) return
        if (step.mode == IslandMode.EXPANDED) {
            // The card now shows the notifications; the alert has done its job.
            interactor.dismissNotificationAlert()
            statusBarExpansion.expand()
        } else if (before == IslandMode.EXPANDED) {
            statusBarExpansion.collapse()
        }
    }

    private val _landing = MutableStateFlow<IslandLanding?>(null)

    /** The app closing into the pill right now, in screen pixels; null when none is. */
    val landing: StateFlow<IslandLanding?> = _landing.asStateFlow()

    private var landingJob: Job? = null

    /** An app's window is shrinking into the pill; the pill is drawn along its path. */
    fun startLanding(landing: IslandLanding) {
        interactor.onAppClosing(landing.packageName, intoIsland = true)
        _landing.value = landing
        landingJob?.cancel()
        landingJob =
            applicationScope.launch {
                delay((IslandLanding.DURATION_MS * landing.durationScale).toLong())
                _landing.value = null
                interactor.onLandingFinished()
            }
    }

    /**
     * A card that has been pulled into a window: it covers the window, black, until that shows
     * its app, and then [isUncovering]. Lengths are px.
     */
    data class CardWindow(
        val key: String,
        val event: IslandEvent,
        val packageName: String,
        val place: IslandWindowBridge.Place,
        val isUncovering: Boolean = false,
    )

    private val _cardWindow = MutableStateFlow<CardWindow?>(null)
    val cardWindow: StateFlow<CardWindow?> = _cardWindow.asStateFlow()

    private val shownWindow = MutableStateFlow<String?>(null)
    private var cardWindowJob: Job? = null

    /** The event a pulled card opens a window for; the notifications' if they are all one app's. */
    fun windowEvent(key: String, event: IslandEvent?): IslandEvent? {
        val opened =
            if (key != NOTIFICATION_GROUP_ID) event
            else {
                val all = interactor.uiState.value.notificationEvents
                all.firstOrNull().takeIf { all.distinctBy { it.sbn.packageName }.size == 1 }
            }
        return opened?.takeIf { windows.targetOf(it) != null }
    }

    /** Turns the open card of [key] into a window of its app. */
    fun openWindow(key: String, event: IslandEvent) {
        val target = windows.targetOf(event) ?: return
        val place = windows.place.value ?: return
        val packageName = target.packages.first()
        shownWindow.value = null
        _cardWindow.value = CardWindow(key, event, packageName, place)
        interactor.onWindowOpening(packageName)
        collapsePanel()
        windows.open(target)
        cardWindowJob?.cancel()
        cardWindowJob =
            applicationScope.launch {
                delay(CARD_TO_WINDOW_MS)
                withTimeoutOrNull(WINDOW_TIMEOUT_MS) { shownWindow.first { it == packageName } }
                _cardWindow.value = _cardWindow.value?.copy(isUncovering = true)
                delay(UNCOVER_MS.toLong())
                _cardWindow.value = null
            }
    }

    fun onWindowShown(packageName: String) {
        shownWindow.value = packageName
    }

    /** There will be no window: the card's shape goes back to the pill. */
    fun onWindowFailed(packageName: String) {
        interactor.onWindowFailed(packageName)
        if (_cardWindow.value?.packageName != packageName) return
        cardWindowJob?.cancel()
        _cardWindow.value = null
    }

    val canOpenWindows: StateFlow<Boolean> =
        windows.place
            .map { it != null }
            .stateIn(applicationScope, SharingStarted.Eagerly, false)

    /** An app that has something in the island is closing some other way. */
    fun onAppClosing(packageName: String) =
        interactor.onAppClosing(packageName, intoIsland = false)

    /** Opens the card of the event [key], or moves the open card over to it. */
    fun openCard(key: String) {
        if (key !in interactor.uiState.value.orderedIds) return
        if (_mode.value != IslandMode.EXPANDED) onInput(IslandInput.Tap)
        if (_mode.value == IslandMode.EXPANDED) _openKey.value = key
    }

    /** Either card — drives the host view's layout swap and the hidden keyguard views. */
    val isKeyguardExpanded: StateFlow<Boolean> = keyguardExpansion.isAnyExpanded

    /** The event card specifically, for the composable that renders it. */
    val isEventExpanded: StateFlow<Boolean> = keyguardExpansion.isExpanded

    @Volatile private var collapseOnNullJob: Job? = null

    init {
        interactor.uiState
            .map { it.events.size }
            .distinctUntilChanged()
            .onEach { onInput(IslandInput.EventsChanged(it)) }
            .launchIn(applicationScope)
        interactor.uiState
            .map { it.notificationAlert?.sbn?.key }
            .distinctUntilChanged()
            .onEach { key ->
                onInput(if (key != null) IslandInput.AlertArrived else IslandInput.AlertTimeout)
            }
            .launchIn(applicationScope)
        // The open event ended or was dismissed: its card goes with it.
        combine(interactor.uiState, _openKey, _mode) { ui, key, mode ->
                mode == IslandMode.EXPANDED && key !in ui.orderedIds
            }
            .distinctUntilChanged()
            .onEach { ended -> if (ended) collapsePanel() }
            .launchIn(applicationScope)
        // Closed from outside (shade or QS pulled, keyguard shown, events gone).
        statusBarExpansion.isExpanded
            .onEach { expanded -> if (!expanded) onInput(IslandInput.Collapse) }
            .launchIn(applicationScope)

        chipState.onEach { state ->
            if (state == null) {
                collapseOnNullJob?.cancel()
                collapseOnNullJob = applicationScope.launch {
                    delay(200)
                    collapseDynamicBarPanel()
                }
            } else {
                collapseOnNullJob?.cancel()
                collapseOnNullJob = null
            }
        }.launchIn(applicationScope)

        interactor.isPanelExpanded.onEach { if (it) collapseDynamicBarPanel() }.launchIn(applicationScope)
        interactor.qsExpansion.map { it > 0f }.distinctUntilChanged().onEach { if (it) collapseDynamicBarPanel() }.launchIn(applicationScope)
        isBouncerShowing.onEach { if (it) collapseDynamicBarPanel() }.launchIn(applicationScope)
        isOnKeyguard.onEach { if (!it) collapseDynamicBarPanel() }.launchIn(applicationScope)
        combine(interactor.legacyShadeExpansion, isOnKeyguard) { expansion, onKg ->
            onKg && expansion < 0.95f
        }.onEach { dismissing -> if (dismissing) collapseDynamicBarPanel() }.launchIn(applicationScope)
        interactor.isDozing.drop(1).onEach { collapseDynamicBarPanel() }.launchIn(applicationScope)
        interactor.dozeAmount.map { it > 0f }.distinctUntilChanged().onEach { if (it) collapseDynamicBarPanel() }.launchIn(applicationScope)
    }

    private fun collapseDynamicBarPanel() {
        statusBarExpansion.collapse()
    }

    fun expandPanel() {
        if (chipState.value != null && _mode.value != IslandMode.EXPANDED) onInput(IslandInput.Tap)
    }

    fun collapsePanel() {
        collapseDynamicBarPanel()
        onInput(IslandInput.Collapse)
    }

    fun togglePanel() = onInput(IslandInput.Tap)

    fun cycleNext() = interactor.cycleNext()

    fun cyclePrev() = interactor.cyclePrev()

    fun openSettings() {
        collapsePanel()
        interactor.openSettings()
    }

    fun dismissEvent(event: IslandEvent) = interactor.dismissEvent(event)

    fun togglePlayPause() = interactor.togglePlayPause()

    fun skipNext() = interactor.skipNext()

    fun skipPrev() = interactor.skipPrev()

    fun toggleTorch() = interactor.toggleTorch()

    fun launchNotificationFromKeyguard(event: IslandEvent.Notification): Boolean =
        interactor.launchNotificationDismissingKeyguard(event)

    fun handleAospChipTap(event: IslandEvent.AospChip, expandable: Expandable): Boolean {
        val active = event.active
        return when (val behavior = active.clickBehavior) {
            is OngoingActivityChipModel.ClickBehavior.ShowHeadsUpNotification -> {
                behavior.onClick()
                true
            }
            is OngoingActivityChipModel.ClickBehavior.HideHeadsUpNotification -> {
                behavior.onClick()
                true
            }
            is OngoingActivityChipModel.ClickBehavior.ExpandAction -> {
                behavior.onClick(expandable)
                true
            }
            is OngoingActivityChipModel.ClickBehavior.None -> false
        }
    }

    companion object {
        private const val LOW_UDFPS_THRESHOLD = 0.93f
        /** By then a pulled card has the window's place, to the pixel. */
        private const val CARD_TO_WINDOW_MS = 400L
        /** The window itself gives up waiting for its app before this. */
        private const val WINDOW_TIMEOUT_MS = 3000L
        const val UNCOVER_MS = 180
    }

    private fun formatChargingString(text: String?): String {
        val cleaned = text?.trim()
        return if (cleaned.isNullOrEmpty()) "" else cleaned
    }
}
