package com.android.systemui.axdynamicbar.domain

import com.android.systemui.axdynamicbar.data.source.ClockTimerReader
import com.android.systemui.axdynamicbar.data.source.ForegroundAppTracker
import com.android.systemui.axdynamicbar.model.ownerPackages
import com.android.systemui.axdynamicbar.model.islandKey
import com.android.systemui.axdynamicbar.model.replacesPip
import com.android.systemui.axdynamicbar.shared.CLOCK_PACKAGES
import com.android.systemui.axdynamicbar.shared.LandingApps
import com.android.systemui.axdynamicbar.shared.pinned
import com.android.systemui.axdynamicbar.shared.cycle
import com.android.systemui.axdynamicbar.shared.reselect
import android.view.Display
import com.android.app.displaylib.PerDisplayRepository
import com.android.systemui.display.dagger.SystemUIDisplaySubcomponent
import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.UserHandle
import com.android.internal.logging.InstanceId
import com.android.systemui.axdynamicbar.data.IslandEventRepository
import com.android.systemui.axdynamicbar.model.CutoutPlacementHint
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.model.IslandState
import com.android.systemui.axdynamicbar.model.mirroredStatusBarNotificationKeys
import com.android.systemui.axdynamicbar.model.IslandUiState
import com.android.systemui.axdynamicbar.model.RecordingState
import com.android.systemui.axdynamicbar.shared.CutoutKind
import com.android.systemui.axdynamicbar.shared.IslandActions
import com.android.systemui.axdynamicbar.shared.classifyCutout
import com.android.systemui.axdynamicbar.shared.stripDisplayEdge
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.classifier.Classifier
import com.android.systemui.plugins.FalsingManager
import com.android.systemui.plugins.statusbar.StatusBarStateController
import com.android.systemui.shade.data.repository.ShadeRepository
import com.android.systemui.shade.domain.interactor.ShadeInteractor
import com.android.systemui.statusbar.KeyguardIndicationController
import com.android.systemui.statusbar.StatusBarState
import com.android.systemui.statusbar.chips.screenrecord.domain.interactor.ScreenRecordChipInteractor
import com.android.systemui.statusbar.notification.collection.NotificationEntry
import com.android.systemui.statusbar.policy.ConfigurationController
import com.android.systemui.statusbar.policy.KeyguardStateController
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.DisplayCutout
import android.view.WindowManager
import kotlin.math.min

@SysUISingleton
class AxDynamicBarInteractor
@Inject
constructor(
    @Application val applicationScope: CoroutineScope,
    @Application private val context: Context,
    private val repository: IslandEventRepository,
    val settings: AxDynamicBarSettings,
    private val statusBarStateController: StatusBarStateController,
    private val keyguardStateController: KeyguardStateController,
    private val activityStarter: ActivityStarter,
    private val falsingManager: FalsingManager,
    private val indicationController: KeyguardIndicationController,
    private val shadeInteractor: ShadeInteractor,
    private val shadeRepository: ShadeRepository,
    private val screenRecordChipInteractor: ScreenRecordChipInteractor,
    private val configurationController: ConfigurationController,
    private val displaySubcomponentRepo: PerDisplayRepository<SystemUIDisplaySubcomponent>,
    private val foregroundApp: ForegroundAppTracker,
    private val clockTimerReader: ClockTimerReader,
) : IslandActions {
    private val _uiState = MutableStateFlow(IslandUiState())
    val uiState: StateFlow<IslandUiState> = _uiState.asStateFlow()

    /** Keyguard indications as lane state. Not in [uiState] events. */
    val keyguardIndications: StateFlow<Map<String, IslandEvent.KeyguardIndication>>
        get() = repository.indicationEvents

    private val autoDismissJobs = ConcurrentHashMap<String, Job>()
    @Volatile private var notifAlertJob: Job? = null

    /** How many things hold the alert card open. See [onNotificationAlertInteractionStart]. */
    @Volatile private var notifAlertHolds = 0
    @Volatile private var lastOnKeyguard: Boolean? = null

    private val dismissedEventIds: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Keys of progress notifications already announced as an alert card, cleared on removal. */
    private val alertedProgressKeys: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /**
     * SBN keys the heads-up pipeline already decided should interrupt, and handed to the island
     * instead of binding an AOSP peek. Cleared on show, dismiss, or removal.
     */
    private val pendingRedirectKeys: MutableSet<String> = ConcurrentHashMap.newKeySet()

    override var onFocusableRequested: ((Boolean) -> Unit)? = null

    var onCollapseRequested: (() -> Unit)? = null

    private var isInitialized = false

    private val _isCutoutDisplayEnabled = MutableStateFlow(false)
    val isCutoutDisplayEnabled: StateFlow<Boolean> = _isCutoutDisplayEnabled.asStateFlow()

    private val _isLandscape = MutableStateFlow(false)

    /** Hardware-derived placement hint computed from the display cutout geometry. */
    private val _cutoutPlacementHint = MutableStateFlow(CutoutPlacementHint.CENTER)
    val cutoutPlacementHint: StateFlow<CutoutPlacementHint> = _cutoutPlacementHint.asStateFlow()

    /** Tight physical cutout hole bounds in screen pixels (path outline or circle fallback). */
    private val _cutoutRectPx = MutableStateFlow<Rect?>(null)
    val cutoutRectPx: StateFlow<Rect?> = _cutoutRectPx.asStateFlow()

    private val _cutoutKind = MutableStateFlow(CutoutKind.HOLE)
    val cutoutKind: StateFlow<CutoutKind> = _cutoutKind.asStateFlow()

    /** Edge-stripped cutout outline in display pixels; null for punch holes. */
    private val _cutoutContourPath = MutableStateFlow<Path?>(null)
    val cutoutContourPath: StateFlow<Path?> = _cutoutContourPath.asStateFlow()

    @Volatile private var panelBlocking = false
    private val _isPanelExpanded = MutableStateFlow(false)

    val isPanelExpanded: StateFlow<Boolean> = _isPanelExpanded.asStateFlow()
    @get:JvmName("getIsEnabled")
    val isEnabled: StateFlow<Boolean> = settings.isEnabled

    val qsExpansion: StateFlow<Float> = shadeInteractor.qsExpansion
    
    /** Java-friendly listener for isEnabled changes. */
    fun addIsEnabledListener(listener: java.util.function.Consumer<Boolean>): Job {
        return isEnabled
            .onEach { listener.accept(it) }
            .launchIn(applicationScope)
    }

    /** Java-friendly listener for suppressedSlots changes. */
    fun addSuppressedSlotsListener(listener: java.util.function.Consumer<Set<String>>): Job {
        return suppressedSlots
            .onEach { listener.accept(it) }
            .launchIn(applicationScope)
    }

    /**
     * True if a heads-up for this status bar notification key would duplicate what is already shown
     * in the Dynamic Bar (pinned chip or notification alert). Used for *updates* after the island
     * is already showing that SBN. First posts are redirected in HeadsUpCoordinator after AOSP
     * decides the peek — see [shouldRedirectPeekToDynamicBar].
     */
    fun shouldSuppressHeadsUpForMirroredNotification(sbnKey: String): Boolean {
        if (!settings.isEnabled.value || !settings.islandCanDraw.value) return false
        return sbnKey in _uiState.value.mirroredStatusBarNotificationKeys()
    }

    /**
     * After AOSP has decided this entry should peek, steal the banner if Dynamic Bar notification
     * events are on and the island can actually draw the card. Do not steal on keyguard / doze /
     * open shade — those would drop the interrupt.
     */
    fun shouldRedirectPeekToDynamicBar(entry: NotificationEntry): Boolean {
        if (!settings.isNotificationEventsActive()) return false
        if (!canRenderNotificationAlert()) return false
        return repository.notification.wouldConsumeAsNotificationAlert(entry.sbn)
    }

    /** Whether the user has heads-ups on. The island's alerts do not depend on it. */
    val isHeadsUpEnabled: Boolean
        get() = settings.isHeadsUpEnabled.value

    /**
     * Whether a group whose summary would peek alerts in the island instead, with the newest of
     * its notifications: a summary has nothing of its own to show there.
     */
    fun shouldRedirectGroupPeekToDynamicBar(summary: NotificationEntry): Boolean =
        summary.sbn.notification.isGroupSummary &&
            settings.isNotificationEventsActive() &&
            canRenderNotificationAlert()

    /**
     * Pipeline has suppressed the AOSP peek for [entry] and spent the interrupt. Build and show
     * the island card from the SBN itself so island-side dedup cannot drop it.
     */
    fun onPeekRedirected(entry: NotificationEntry) {
        val key = entry.sbn.key
        pendingRedirectKeys.add(key)
        val event = repository.notification.buildNotificationAlert(entry.sbn) ?: return
        repository.notification.coalesceNotification(event)
        showNotificationAlert(event)
    }

    private fun canRenderNotificationAlert(): Boolean =
        settings.islandCanDraw.value && !panelBlocking && !statusBlocking && !_isOnKeyguard.value

    val suppressedSlots: Flow<Set<String>> = combine(settings.isEnabled, _uiState, _isPanelExpanded, settings.islandCanDraw) { isEnabled, state, isPanelExpanded, canDraw ->
        if (!isEnabled || !canDraw || (!state.shouldShow && !isPanelExpanded)) {
            return@combine emptySet<String>()
        }
        val suppressed = mutableSetOf<String>()
        // Only what the island shows (pill and bubble); a third event keeps its status bar icon.
        state.shownEvents.forEach { event ->
            when (event) {
                is IslandEvent.AospChip -> {
                    when (event.active.key) {
                        "ScreenRecord" -> suppressed.add("screenrecord")
                        "CastToOtherDevice" -> suppressed.add("cast")
                    }
                }
                is IslandEvent.Vpn -> suppressed.add("vpn")
                is IslandEvent.Hotspot -> suppressed.add("hotspot")
                is IslandEvent.Bluetooth -> suppressed.add("bluetooth")
                is IslandEvent.RingerMode -> {
                    suppressed.add("mute")
                    suppressed.add("volume")
                }
                is IslandEvent.Alarm, is IslandEvent.Timer, is IslandEvent.Stopwatch -> {
                    suppressed.add("alarm_clock")
                    suppressed.add("clock")
                    suppressed.add("timer")
                }
                else -> {}
            }
        }
        suppressed
    }.distinctUntilChanged()

    fun isSlotSuppressed(slot: String): Boolean {
        if (!settings.isEnabled.value || !settings.islandCanDraw.value) return false
        val state = _uiState.value
        if (!state.shouldShow && !_isPanelExpanded.value) return false
        val shown = state.shownEvents

        return when (slot) {
            "screenrecord" -> shown.any { it is IslandEvent.AospChip && it.active.key == "ScreenRecord" }
            "vpn" -> shown.any { it is IslandEvent.Vpn }
            "hotspot" -> shown.any { it is IslandEvent.Hotspot }
            "cast" -> shown.any { it is IslandEvent.AospChip && it.active.key == "CastToOtherDevice" }
            "bluetooth" -> shown.any { it is IslandEvent.Bluetooth }
            "mute", "volume" -> shown.any { it is IslandEvent.RingerMode }
            "alarm_clock", "clock", "timer" -> shown.any { it is IslandEvent.Alarm || it is IslandEvent.Timer || it is IslandEvent.Stopwatch }
            else -> false
        }
    }

    val legacyShadeExpansion: StateFlow<Float> = shadeRepository.legacyShadeExpansion
    private val _isOnKeyguard = MutableStateFlow(false)
    val isOnKeyguard: StateFlow<Boolean> = _isOnKeyguard.asStateFlow()
    private val _isKeyguardFadingAway = MutableStateFlow(false)
    val isKeyguardFadingAway: StateFlow<Boolean> = _isKeyguardFadingAway.asStateFlow()
    private val _isBouncerShowing = MutableStateFlow(false)
    val isBouncerShowing: StateFlow<Boolean> = _isBouncerShowing.asStateFlow()
    private val _isDozing = MutableStateFlow(statusBarStateController.isDozing)
    val isDozing: StateFlow<Boolean> = _isDozing.asStateFlow()
    private val _dozeAmount = MutableStateFlow(0f)

    val dozeAmount: StateFlow<Float> = _dozeAmount.asStateFlow()
    @Volatile private var isDreaming = false

    private val statusBlocking: Boolean
        get() = _isDozing.value || isDreaming

    companion object {
        private const val TAG = "AxDynamicBarInteractor"
        private const val NOTIF_ALERT_DURATION_MS = 4500L
        /** Between looks at the alarms while Clock is open. */
        private const val CLOCK_READ_INTERVAL_MS = 2000L

        private fun IslandEvent.Notification.isActiveCall(): Boolean {
            val extras = sbn.notification?.extras ?: return false
            return extras.containsKey(Notification.EXTRA_ANSWER_INTENT) ||
                extras.containsKey(Notification.EXTRA_DECLINE_INTENT) ||
                extras.containsKey(Notification.EXTRA_HANG_UP_INTENT)
        }
    }

    fun init() {
        if (isInitialized) return
        isInitialized = true

        settings.init()

        _isLandscape.value =
            context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        configurationController.addCallback(
            object : ConfigurationController.ConfigurationListener {
                override fun onConfigChanged(newConfig: Configuration) {
                    _isLandscape.value =
                        newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
                }
            }
        )

        // Cutout rendering needs the top status bar band: in landscape the cutout sits on a
        // side edge, and in fullscreen (immersive) the overlay would float over the app and
        // steal touches around the cutout. In both cases fall back to status bar rendering —
        // the chip then follows the status bar's own visibility (hidden in immersive, shown
        // with the transient bar).
        applicationScope.launch {
            // A17: the island only draws in the cutout (the status bar chip mode is gone).
            combine(
                _isLandscape,
                displaySubcomponentRepo[Display.DEFAULT_DISPLAY]!!.statusBarModeRepo.isInFullscreenMode,
            ) { landscape, fullscreen ->
                !landscape && !fullscreen
            }
                .distinctUntilChanged()
                .collect { active ->
                    val changed = _isCutoutDisplayEnabled.value != active
                    _isCutoutDisplayEnabled.value = active
                    // The open card is anchored to the cutout; when the island can no longer
                    // draw (rotation, fullscreen) close it, or it would come back on its own.
                    if (changed && (!active || _isPanelExpanded.value)) onCollapseRequested?.invoke()
                }
        }

        applicationScope.launch {
            combine(_isCutoutDisplayEnabled, _cutoutRectPx) { enabled, rect ->
                    enabled && rect != null
                }
                .collect { settings.islandCanDraw.value = it }
        }

        // Derive hardware cutout placement hint from the display cutout geometry.
        // LEFT  — cutout centerX < screenWidth / 3
        // RIGHT — cutout centerX > 2 * screenWidth / 3
        // CENTER — otherwise (includes no-cutout devices)
        applicationScope.launch {
            _isCutoutDisplayEnabled.collect { enabled ->
                if (enabled) {
                    refreshCutoutGeometry()
                } else {
                    clearCutoutGeometry()
                }
            }
        }

        // Re-derive cutout geometry whenever the display changes (rotation, fold/unfold).
        val displayManager = context.getSystemService(DisplayManager::class.java)
        displayManager?.registerDisplayListener(
            object : DisplayManager.DisplayListener {
                override fun onDisplayChanged(displayId: Int) {
                    if (_isCutoutDisplayEnabled.value) {
                        refreshCutoutGeometry()
                    }
                }
                override fun onDisplayAdded(displayId: Int) {}
                override fun onDisplayRemoved(displayId: Int) {}
            },
            Handler(Looper.getMainLooper()),
        )

        repository.system.onChargingStarted = { scheduleAutoDismiss(it) }
        repository.system.onRingerChanged = { scheduleAutoDismiss(it) }
        repository.system.onClipboardCopied = { scheduleAutoDismiss(it) }

        repository.notification.activeMediaPackageProvider = { repository.media.activeMediaPackage }
        repository.notification.onAlarmEvent = {
            scheduleAutoDismiss(it, if (it.isRinging) 30_000L else 5_000L)
        }

        repository.biometric.onBiometricUnlock = { scheduleAutoDismiss(it) }

        applicationScope.launch {
            repository.notification.audioRecordingEvent.collect { event ->
                if (event?.state == RecordingState.SAVED) {
                    scheduleAutoDismiss(event, 5_000L)
                }
            }
        }

        applicationScope.launch {
            repository.notification.notificationFlow.collect { notification ->
                repository.notification.coalesceNotification(notification)
                val key = notification.sbn.key
                if (
                    key in pendingRedirectKeys ||
                        _uiState.value.notificationAlert?.sbn?.key == key
                ) {
                    showNotificationAlert(notification)
                }
            }
        }

        applicationScope.launch {
            repository.notification.notificationRemovedFlow.collect { key ->
                alertedProgressKeys.remove(key)
                pendingRedirectKeys.remove(key)
                val alert = _uiState.value.notificationAlert ?: return@collect
                if (alert.sbn.key == key) dismissNotificationAlert()
            }
        }

        applicationScope.launch {
            combine(
                _uiState.map { state ->
                    state.shouldShow &&
                        state.events.any { it is IslandEvent.Media && it.isPlaying && it.duration > 0L }
                },
                _isPanelExpanded,
                qsExpansion.map { it > 0f },
            ) { mediaActive, panelExpanded, qsOpen ->
                mediaActive && !panelExpanded && !qsOpen
            }.distinctUntilChanged().collect { needsPolling ->
                repository.media.setProgressUpdatesEnabled(needsPolling)
            }
        }

        _isOnKeyguard.value = statusBarStateController.state == StatusBarState.KEYGUARD
        _isKeyguardFadingAway.value = keyguardStateController.isKeyguardFadingAway
        _isBouncerShowing.value = keyguardStateController.isPrimaryBouncerShowing

        keyguardStateController.addCallback(
            object : KeyguardStateController.Callback {
                override fun onKeyguardFadingAwayChanged() {
                    _isKeyguardFadingAway.value = keyguardStateController.isKeyguardFadingAway
                }

                override fun onPrimaryBouncerShowingChanged() {
                    _isBouncerShowing.value = keyguardStateController.isPrimaryBouncerShowing
                }
            }
        )

        statusBarStateController.addCallback(
            object : StatusBarStateController.StateListener {
                override fun onExpandedChanged(isExpanded: Boolean) {
                    onPanelExpandedChanged(isExpanded)
                }

                override fun onStateChanged(newState: Int) {
                    _isOnKeyguard.value = newState == StatusBarState.KEYGUARD
                    updateChipVisibility()
                }

                override fun onDozingChanged(dozing: Boolean) {
                    _isDozing.value = dozing
                    updateChipVisibility()
                }

                override fun onDozeAmountChanged(linear: Float, eased: Float) {
                    _dozeAmount.value = linear
                }

                override fun onDreamingChanged(dreaming: Boolean) {
                    isDreaming = dreaming
                    updateChipVisibility()
                }
            }
        )

        indicationController.addIndicationListener { type, text ->
            val indicationType = mapIndicationType(type) ?: return@addIndicationListener
            if (text != null && text.isNotEmpty()) {
                val event = IslandEvent.KeyguardIndication(
                    text = text.toString(),
                    indicationType = indicationType,
                )
                repository.updateIndicationEvent(event)
                scheduleAutoDismiss(event)
            } else {
                repository.clearIndicationEvent(indicationType)
            }
        }



        applicationScope.launch {
            settings.isEnabled.collect { enabled ->
                if (enabled) {
                    repository.startListening()
                    foregroundApp.startListening()
                } else {
                    foregroundApp.stopListening()
                    // Clear UI state FIRST so all synchronous queries
                    // (shouldSuppressHeadsUp, isSlotSuppressed) see empty state
                    // before any refresh callbacks or teardown flows fire.
                    _uiState.value = IslandUiState()
                    repository.stopListening()
                    autoDismissJobs.values.forEach { it.cancel() }
                    autoDismissJobs.clear()
                    dismissedEventIds.clear()
                    alertedProgressKeys.clear()
                    pendingRedirectKeys.clear()
                    repository.clearAllIndicationEvents()
                }
            }
        }

        applicationScope.launch {
            settings.disabledEventTypes.collect { disabled ->
                repository.refreshListeners()
                if ("notification" in disabled) {
                    pendingRedirectKeys.clear()
                    dismissNotificationAlert()
                }
            }
        }

        applicationScope.launch {
            combine(
                    settings.isEnabled,
                    _isOnKeyguard,
                    foregroundApp.packageName,
                    foregroundApp.isLeaving,
                ) { enabled, onKeyguard, foreground, isLeaving ->
                    (enabled && !onKeyguard && foreground in CLOCK_PACKAGES) to isLeaving
                }
                .distinctUntilChanged()
                .collectLatest { (isClockOpen, _) ->
                    repository.notification.onClockOnScreen(isClockOpen)
                    // Launcher asks nobody when a swipe ends, so the answer has to be there before.
                    while (isClockOpen) {
                        repository.notification.onClockTimerRead(clockTimerReader.readTimerEnd())
                        delay(CLOCK_READ_INTERVAL_MS)
                    }
                }
        }

        applicationScope.launch {
            combine(
                repository.events,
                settings.disabledEventTypes,
                _isOnKeyguard,
                combine(foregroundApp.packageName, _windowedApps) { foreground, windowed ->
                    if (foreground == null) windowed else windowed + foreground
                },
            ) { raw, _, kg, onScreen ->
                val enabled = raw.filter { settings.isEventEnabled(it) }
                // HyperOS-style: an event steps aside while its own app is on screen.
                val shown =
                    enabled.filter { event -> kg || event.ownerPackages.none { it in onScreen } }
                Triple(enabled, shown, kg)
            }.collect { (enabledEvents, rawEvents, onKeyguard) ->
                if (!settings.isEnabled.value) return@collect
                val keyguardModeChanged = lastOnKeyguard?.let { it != onKeyguard } ?: false
                lastOnKeyguard = onKeyguard
                dismissedEventIds.removeAll { id -> rawEvents.none { it.id == id } }
                val landing =
                    enabledEvents.filter {
                        it.id !in dismissedEventIds && it !is IslandEvent.Notification
                    }
                _landingApps.value =
                    LandingApps(
                        packages = landing.flatMap { it.ownerPackages }.toSet(),
                        insteadOfPip =
                            landing.filter { it.replacesPip }.flatMap { it.ownerPackages }.toSet(),
                    )
                val events = rawEvents.filter { e ->
                    e.id !in dismissedEventIds &&

                        !(onKeyguard && e is IslandEvent.Notification) &&

                        !(onKeyguard && e is IslandEvent.Charging) &&

                        !(onKeyguard && e is IslandEvent.AppSwitch) &&

                        !(onKeyguard && e is IslandEvent.AospChip && e.active.key == "ScreenRecord") &&

                        e !is IslandEvent.KeyguardIndication
                }

                val current = _uiState.value

                val hasNewEvents = events.any { e -> current.events.none { it.id == e.id } }

                val userInitiatedRefresh =
                    events.any { e ->
                        e is IslandEvent.Torch &&
                            current.events.firstOrNull { it.id == e.id }?.let { it != e } == true
                    }

                val hasSignificantChange =
                    !hasNewEvents &&
                        events.any { e ->
                            val old =
                                current.events.firstOrNull { it.id == e.id } ?: return@any false
                            when {
                                e is IslandEvent.Media && old is IslandEvent.Media ->
                                    e.track != old.track || e.artist != old.artist
                                else -> false
                            }
                        }

                val newState =
                    when {
                        events.isEmpty() -> IslandState.HIDDEN
                        panelBlocking || statusBlocking -> IslandState.HIDDEN
                        else -> IslandState.CHIP
                    }

                val shouldReset = hasNewEvents || userInitiatedRefresh || hasSignificantChange

                // A17: which events show in the pill and the bubble follows IslandSelection
                // (a new higher-priority event takes the pill, a manual pick is kept). A16's
                // transient pin of every new event is gone with its index.
                val rebuilt =
                    IslandUiState(
                        events = events,
                        islandState = newState,
                        manuallyHidden = if (shouldReset) false else current.manuallyHidden,
                        forceVisible = false,
                        notificationAlert = current.notificationAlert,
                    )
                // The app that just closed into the island is what the pill shows.
                val landed =
                    landedPackage?.let { landed -> events.firstOrNull { it.landsFrom(landed) } }
                if (landed != null) landedPackage = null
                _uiState.value =
                    rebuilt.copy(
                        selection =
                            if (landed != null) pinned(rebuilt.orderedIds, landed.islandKey)
                            else reselect(rebuilt.orderedIds, current.orderedIds, current.selection)
                    )
            }
        }
    }

    private val _landingApps = MutableStateFlow(LandingApps())

    /** The apps that close into the island: they own an event it shows, or would once closed. */
    val landingApps: StateFlow<LandingApps> = _landingApps.asStateFlow()

    /** The app whose event takes the pill as soon as it is back in the list. */
    @Volatile private var landedPackage: String? = null

    /** [packageName]'s window has started closing; [intoIsland] if it shrinks into the pill. */
    fun onAppClosing(packageName: String, intoIsland: Boolean) {
        if (intoIsland) {
            val current = _uiState.value
            val shown = current.events.firstOrNull { it.landsFrom(packageName) }
            if (shown != null) {
                _uiState.value =
                    current.copy(selection = pinned(current.orderedIds, shown.islandKey))
            } else {
                landedPackage = packageName
            }
        }
        foregroundApp.onAppClosing(packageName)
    }

    private val _windowedApps = MutableStateFlow<Set<String>>(emptySet())

    /** The apps in a freeform window, which are on screen as well. */
    fun onWindowsChanged(packages: Set<String>) {
        _windowedApps.value = packages
    }

    /** [packageName] is about to get a window. */
    fun onWindowOpening(packageName: String) {
        _windowedApps.value += packageName
    }

    fun onWindowFailed(packageName: String) {
        _windowedApps.value -= packageName
    }

    private fun IslandEvent.landsFrom(packageName: String): Boolean =
        this !is IslandEvent.Notification && packageName in ownerPackages

    /** The landing is over: go by what is really on screen from here. */
    fun onLandingFinished() {
        landedPackage = null
        foregroundApp.readTopTask()
    }

    fun onOverviewShown() = foregroundApp.onOverviewShown()

    fun cycleNext() = cycleBy(1)

    fun cyclePrev() = cycleBy(-1)

    private fun cycleBy(step: Int) {
        val current = _uiState.value
        val ordered = current.orderedIds
        if (ordered.size <= 1) return
        _uiState.value = current.copy(selection = cycle(ordered, current.selection, step))
    }

    fun openSettings() {
        // A17: Settings' Alpha > Dynamic island page (an exported alias of its SPA bridge).
        val intent = Intent("com.alpha.settings.action.DYNAMIC_ISLAND").apply {
            setPackage("com.android.settings")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        activityStarter.startActivity(intent, true /* dismissShade */)
    }

    fun pinEventAt(index: Int) {
        val current = _uiState.value
        val event = current.events.getOrNull(index) ?: return
        _uiState.value =
            current.copy(selection = pinned(current.orderedIds, event.islandKey))
    }

    override fun dismissEvent(event: IslandEvent) {
        autoDismissJobs[event.id]?.cancel()
        autoDismissJobs.remove(event.id)
        if (event.behavior.suppressOnDismiss) {
            dismissedEventIds.add(event.id)
        }

        val current = _uiState.value
        val updatedEvents = current.events.filter { it.id != event.id }
        val updated =
            current.copy(
                events = updatedEvents,
                islandState =
                    if (updatedEvents.isEmpty()) IslandState.HIDDEN else current.islandState,
            )
        _uiState.value =
            updated.copy(
                selection = reselect(updated.orderedIds, current.orderedIds, current.selection)
            )

        when (event) {
            is IslandEvent.AudioRecording -> repository.notification.clearAudioRecording()
            is IslandEvent.Sports -> {
                repository.smartspace.clearSportsEvent(event.key)
                repository.notification.clearSportsEvent(event.key)
            }
            is IslandEvent.NowPlaying -> {}
            is IslandEvent.PromotedOngoing ->
                repository.notification.clearPromotedOngoing(event.sbn.key)
            is IslandEvent.Media -> repository.media.clear()
            is IslandEvent.Bluetooth -> repository.connectivity.clearBluetooth()
            is IslandEvent.Hotspot -> repository.connectivity.clearHotspot()
            is IslandEvent.Charging -> repository.system.clearCharging()
            is IslandEvent.Alarm -> repository.notification.clearAlarm()
            is IslandEvent.Call -> repository.notification.clearCall(event.sbn.key)
            is IslandEvent.Timer -> repository.notification.clearTimer()
            is IslandEvent.Stopwatch -> repository.notification.clearStopwatch()
            is IslandEvent.RingerMode -> repository.system.clearRinger()
            is IslandEvent.Vpn -> repository.connectivity.clearVpn()
            is IslandEvent.Clipboard -> repository.system.clearClipboard()
            is IslandEvent.Notification -> repository.notification.dismissNotification(event)
            is IslandEvent.AppSwitch -> repository.appTracking.clear()
            is IslandEvent.Torch -> {
                repository.torch.toggleTorch()
                repository.torch.clear()
            }
            is IslandEvent.BiometricUnlock -> repository.biometric.clear()
            is IslandEvent.KeyguardIndication -> repository.clearIndicationEvent(event.indicationType)
            is IslandEvent.AospChip -> {}
        }
    }

    fun getTopEvent(): IslandEvent? = _uiState.value.topEvent

    override fun collapseIsland() {
        onCollapseRequested?.invoke()
    }

    override fun onNotificationInteraction(eventId: String) {
        autoDismissJobs[eventId]?.cancel()
        autoDismissJobs.remove(eventId)
    }

    override fun onNotificationInteractionEnd(eventId: String) {
        val event = _uiState.value.events.find { it.id == eventId } ?: return
        scheduleAutoDismiss(event)
    }

    /**
     * Two independent things hold the card open — a finger on it, and an open reply field — and
     * they overlap: a tap inside the card while replying would otherwise release the reply's
     * hold when the finger lifts. Counted, so the timer only resumes once the last one lets go.
     */
    override fun onNotificationAlertInteractionStart() {
        notifAlertHolds++
        cancelNotifAlertTimer()
    }

    override fun onNotificationAlertInteractionEnd() {
        if (notifAlertHolds > 0) notifAlertHolds--
        // Cancel before re-arming. Assigning over a live job leaves the old one running and
        // unreachable: it still fires dismissNotificationAlert() on its own schedule, and
        // nothing can stop it because the only reference to it was overwritten. Measured on
        // astonc 2026-08-26: a card died on a coroutine armed two interactions earlier, 20ms
        // off that coroutine's deadline, while notifAlertJob pointed at a timer with 1.2s left.
        cancelNotifAlertTimer()
        if (notifAlertHolds > 0) return
        val current = _uiState.value
        val alert = current.notificationAlert ?: return
        if (alert.isActiveCall()) return
        armNotifAlertTimer()
    }

    private fun cancelNotifAlertTimer() {
        notifAlertJob?.cancel()
        notifAlertJob = null
    }

    private fun armNotifAlertTimer() {
        notifAlertJob?.cancel()
        notifAlertJob = applicationScope.launch {
            delay(NOTIF_ALERT_DURATION_MS)
            dismissNotificationAlert()
        }
    }

    fun dismissNotificationAlert() {
        notifAlertHolds = 0
        cancelNotifAlertTimer()
        val current = _uiState.value
        current.notificationAlert?.sbn?.key?.let { pendingRedirectKeys.remove(it) }
        if (current.notificationAlert != null) {
            _uiState.value = current.copy(notificationAlert = null)
        }
    }

    private fun showNotificationAlert(
        notification: IslandEvent.Notification,
    ) {
        val key = notification.sbn.key
        // The pipeline already spent the peek on this key. Do not refuse it: island dedup,
        // an active call card, a prior progress announce, or a shade opening between steal
        // and show would otherwise drop the interrupt entirely.
        val committed = pendingRedirectKeys.remove(key)
        if (!committed && !canRenderNotificationAlert()) return
        val current = _uiState.value
        val existingAlert = current.notificationAlert
        if (
            !committed &&
                existingAlert != null &&
                existingAlert.isActiveCall() &&
                !notification.isActiveCall()
        ) {
            return
        }

        val hasProgress = notification.progress >= 0 || notification.isProgressIndeterminate
        val isSameKey = existingAlert != null && existingAlert.sbn.key == key

        if (!committed && isSameKey && hasProgress) {
            // Refresh the card's contents as the transfer advances, but leave the running
            // dismissal timer alone so a steady stream of progress updates can't pin the card.
            _uiState.value = current.copy(notificationAlert = notification)
            return
        }

        // A transfer is announced once. Later updates arriving after the card has been dismissed
        // must not pop it back up — the progress keeps showing on the chip.
        if (!committed && hasProgress && !alertedProgressKeys.add(key)) return
        if (committed && hasProgress) alertedProgressKeys.add(key)

        cancelNotifAlertTimer()
        _uiState.value = current.copy(notificationAlert = notification)

        // An app that re-posts while the card is held — Telegram does, on edits and read
        // receipts — must not restart the clock underneath the hold.
        if (!notification.isActiveCall() && notifAlertHolds == 0) {
            armNotifAlertTimer()
        }
    }

    override fun togglePlayPause() = repository.media.togglePlayPause()

    override fun skipNext() = repository.media.skipNext()

    override fun skipPrev() = repository.media.skipPrev()

    override fun sendCustomAction(action: String) = repository.media.sendCustomAction(action)

    override fun openMediaOutputSwitcher() = repository.media.openMediaOutputSwitcher()

    override fun disconnectBluetooth(address: String) = repository.connectivity.disconnectBluetooth(address)

    override fun openUrl(url: String) = repository.system.openUrl(url)

    override fun openMediaApp() = repository.media.openMediaApp()

    override val mediaSessions = repository.media.mediaSessions

    override val selectedMediaSessionKey = repository.media.selectedSessionKey

    override fun selectMediaSession(key: InstanceId) = repository.media.selectSession(key)

    override fun releaseMediaCardTransport() = repository.media.releaseCardTransport()

    override fun seekTo(position: Long) = repository.media.seekTo(position)

    override fun setRingerMode(mode: Int) = repository.system.setRingerMode(mode)

    override fun toggleTorch() = repository.torch.toggleTorch()

    /**
     * Classify a tap on the keyguard, and answer whether it may act.
     *
     * `BrightLineFalsingManager` books any gesture nobody asked about as false, and one that
     * looks like a clean tap draws the higher 0.8 penalty. Two of those put the running belief
     * past 0.9, and from there `isFalseTap` refuses the next *classified* tap outright, for
     * "bad history" — so an unclassified tap on one control is what swallows the tap on the
     * next. Opening a card and pressing a button inside it is exactly two taps, which is why
     * the button read as dead. That is the reason everything tappable on this surface calls
     * this, and not only the actions that can be refused.
     *
     * Past that, two of those false events also make `CentralSurfacesImpl`'s belief listener
     * call `StatusBarKeyguardViewManager.reset(isFalsingReset = true)`, which hides the
     * alternate bouncer and fires `notifyDismissCancelled()`, dropping an already-parked launch.
     *
     * [leavesKeyguard] draws the penalty an unlock-and-launch deserves. An in-place control only
     * needs counting, not charging for, so it takes none — but a bad history still refuses it,
     * which is the point: it is the refusal that keeps the gesture off the unclassified path.
     *
     * A refusal is never final. `isFalseTap` runs its double-tap check before consulting the
     * history, so tapping again goes through. AOSP answers one with `notification_tap_again` in
     * the keyguard indication area; the lane suppresses that area, so the caller's REJECT haptic
     * is the whole of the feedback this surface can give.
     */
    override fun acceptKeyguardTap(leavesKeyguard: Boolean): Boolean =
        !falsingManager.isFalseTap(
            if (leavesKeyguard) FalsingManager.LOW_PENALTY else FalsingManager.NO_PENALTY
        )

    /**
     * A swipe through the lock screen's pile is a gesture somebody asked about too; left
     * unclassified it would be booked false, see [acceptKeyguardTap]. Nothing hangs on the answer.
     */
    fun noteKeyguardSwipe() {
        falsingManager.isFalseTouch(Classifier.QS_SWIPE_NESTED)
    }

    /**
     * Battery usage, not the battery page: `ACTION_POWER_USAGE_SUMMARY` lands on Settings' battery
     * screen, one level above the stats this card's button names.
     *
     * Started from a dismiss action rather than [ActivityStarter.startActivity] so it can ask for
     * `afterKeyguardGone`: the plain-Intent entry points hardcode that to `willLaunchResolverActivity`,
     * which is false for an explicit component, and Settings then draws while the lock screen is
     * still on its way out.
     */
    override fun openBatteryStats(): Boolean {
        if (!acceptKeyguardTap(leavesKeyguard = true)) return false
        val intent = Intent().apply {
            component = ComponentName(
                "com.android.settings",
                "com.android.settings.Settings\$PowerUsageAdvancedActivity",
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        activityStarter.dismissKeyguardThenExecute(
            ActivityStarter.OnDismissAction {
                context.startActivityAsUser(intent, UserHandle.CURRENT)
                false
            },
            /* cancel = */ null,
            /* afterKeyguardGone = */ true,
        )
        return true
    }

    override fun launchNotificationDismissingKeyguard(event: IslandEvent.Notification): Boolean {
        val intent = event.sbn.notification?.contentIntent ?: return false
        if (!acceptKeyguardTap(leavesKeyguard = true)) return false
        activityStarter.startPendingIntentDismissingKeyguard(intent)
        return true
    }

    override fun launchDismissingKeyguard(intent: PendingIntent): Boolean {
        if (!acceptKeyguardTap(leavesKeyguard = true)) return false
        activityStarter.startPendingIntentDismissingKeyguard(intent)
        return true
    }

    override fun setTorchLevel(level: Int) = repository.torch.setLevel(level)

    override fun setTorchLevelTemporary(level: Int) = repository.torch.setLevelTemporary(level)

    override fun copyToClipboard(text: String) = repository.system.copyToClipboard(text)

    override fun copyUriToClipboard(uri: Uri) = repository.system.copyUriToClipboard(uri)

    override fun removeClipboardItem(id: Long) = repository.system.removeClipboardItem(id)

    override fun stopScreenRecording() = screenRecordChipInteractor.stopRecording()

    override fun switchToApp(taskId: Int) = repository.appTracking.switchToApp(taskId)

    fun onPanelExpandedChanged(expanded: Boolean) {
        panelBlocking = expanded
        _isPanelExpanded.value = expanded
        if (expanded) dismissNotificationAlert()
        updateChipVisibility()
    }

    private fun updateChipVisibility() {
        val current = _uiState.value
        val shouldHide = panelBlocking || statusBlocking
        if (shouldHide && current.islandState == IslandState.CHIP) {
            _uiState.value = current.copy(islandState = IslandState.HIDDEN)
        } else if (!shouldHide && current.events.isNotEmpty() && current.islandState == IslandState.HIDDEN && !current.manuallyHidden) {
            _uiState.value = current.copy(islandState = IslandState.CHIP)
        }
    }

    private fun scheduleAutoDismiss(event: IslandEvent, delayOverride: Long? = null) {
        val ms = delayOverride ?: event.behavior.autoDismissMs ?: return
        val eventId = event.id
        autoDismissJobs[eventId]?.cancel()
        autoDismissJobs[eventId] =
            applicationScope.launch {
                delay(ms)
                val current = _uiState.value.events.find { it.id == eventId } ?: event
                dismissEvent(current)
            }
    }



    private fun refreshCutoutGeometry() {
        _cutoutPlacementHint.value = deriveCutoutPlacementHint()
        val wm = context.getSystemService(WindowManager::class.java) ?: run {
            clearCutoutGeometry()
            return
        }
        val displayCutout = wm.currentWindowMetrics.windowInsets.displayCutout ?: run {
            clearCutoutGeometry()
            return
        }
        val rect = physicalCutoutHoleBounds(displayCutout)
        _cutoutRectPx.value = rect
        if (rect == null) {
            _cutoutKind.value = CutoutKind.HOLE
            _cutoutContourPath.value = null
            return
        }
        val dm = context.resources.displayMetrics
        val kind = classifyCutout(rect, dm.widthPixels, dm.heightPixels)
        _cutoutKind.value = kind
        if (kind == CutoutKind.CONTOUR) {
            val native = displayCutout.cutoutPath
            _cutoutContourPath.value =
                if (native != null && !native.isEmpty) {
                    stripDisplayEdge(Path(native), dm.widthPixels, dm.heightPixels)
                } else {
                    null
                }
        } else {
            _cutoutContourPath.value = null
        }
    }

    private fun clearCutoutGeometry() {
        _cutoutRectPx.value = null
        _cutoutKind.value = CutoutKind.HOLE
        _cutoutContourPath.value = null
    }

    fun getCutoutRect(): Rect? {
        val wm = context.getSystemService(WindowManager::class.java) ?: return null
        val displayCutout = wm.currentWindowMetrics.windowInsets.displayCutout ?: return null
        return physicalCutoutHoleBounds(displayCutout)
    }

    /**
     * Same outline source as legacy Cutout Progress Ring (`CutoutRingView`): prefer
     * [DisplayCutout.getCutoutPath] bounds (display coordinates), otherwise approximate the first
     * [DisplayCutout.getBoundingRects] entry as a circle with radius min(w,h)/2 (CPR fallback).
     *
     * [CutoutChip] pads this rect by **2dp on all sides** (including top; symmetric vs notch).
     */
    private fun physicalCutoutHoleBounds(displayCutout: DisplayCutout): Rect? {
        val outline = Path()
        val nativePath = displayCutout.cutoutPath
        val rects = displayCutout.boundingRects
        when {
            nativePath != null && !nativePath.isEmpty -> outline.set(nativePath)
            rects.isNotEmpty() -> {
                val r = rects[0]
                outline.addCircle(
                    r.exactCenterX(),
                    r.exactCenterY(),
                    min(r.width(), r.height()).toFloat() / 2f,
                    Path.Direction.CW,
                )
            }
            else -> return null
        }
        val rectF = RectF()
        outline.computeBounds(rectF, /* exact */ true)
        if (rectF.width() <= 0f || rectF.height() <= 0f) return null
        val rect = Rect()
        rectF.roundOut(rect)
        return rect
    }

    /**
     * Derives the cutout placement hint from the physical display cutout geometry.
     * LEFT  — cutout centerX < screenWidth / 3
     * RIGHT — cutout centerX > 2 * screenWidth / 3
     * CENTER — otherwise, or when no cutout is present
     */
    private fun deriveCutoutPlacementHint(): CutoutPlacementHint {
        val wm = context.getSystemService(WindowManager::class.java)
            ?: return CutoutPlacementHint.CENTER
        val displayCutout = wm.currentWindowMetrics.windowInsets.displayCutout
            ?: return CutoutPlacementHint.CENTER
        val screenWidthPx = context.resources.displayMetrics.widthPixels
        val rect = physicalCutoutHoleBounds(displayCutout)
            ?: return CutoutPlacementHint.CENTER
        val screenWidth = screenWidthPx.toFloat()
        val centerX = rect.exactCenterX()
        return when {
            centerX < screenWidth / 3f -> CutoutPlacementHint.LEFT
            centerX > screenWidth * 2f / 3f -> CutoutPlacementHint.RIGHT
            else -> CutoutPlacementHint.CENTER
        }
    }

    private fun mapIndicationType(type: Int): IslandEvent.KeyguardIndication.IndicationType? =
        when (type) {
            KeyguardIndicationController.AX_TYPE_BIOMETRIC ->
                IslandEvent.KeyguardIndication.IndicationType.BIOMETRIC
            KeyguardIndicationController.AX_TYPE_TRANSIENT ->
                IslandEvent.KeyguardIndication.IndicationType.TRANSIENT
            KeyguardIndicationController.AX_TYPE_TRUST ->
                IslandEvent.KeyguardIndication.IndicationType.TRUST
            KeyguardIndicationController.AX_TYPE_DISCLOSURE ->
                IslandEvent.KeyguardIndication.IndicationType.DISCLOSURE
            KeyguardIndicationController.AX_TYPE_OWNER_INFO ->
                IslandEvent.KeyguardIndication.IndicationType.OWNER_INFO
            KeyguardIndicationController.AX_TYPE_ALIGNMENT ->
                IslandEvent.KeyguardIndication.IndicationType.ALIGNMENT
            KeyguardIndicationController.AX_TYPE_PERSISTENT_UNLOCK ->
                IslandEvent.KeyguardIndication.IndicationType.PERSISTENT_UNLOCK
            else -> null
        }
}
