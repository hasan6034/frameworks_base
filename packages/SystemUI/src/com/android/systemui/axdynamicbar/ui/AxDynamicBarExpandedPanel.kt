/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.ui

import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.view.WindowManager
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.setViewTreeOnBackPressedDispatcherOwner
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.android.compose.theme.PlatformTheme
import com.android.systemui.axdynamicbar.shared.IslandMode
import com.android.systemui.axdynamicbar.ui.compose.IslandShell
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Main
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * The window the dynamic island draws in (A17).
 *
 * It spans the screen's width from its physical top, through the cutout, so [IslandShell] can
 * place the pill in screen coordinates. While compact or alerting, the window's touchable region
 * is cut down to the island's own bounds, so touches beside it reach the app or status bar
 * below. While the card is open it takes the whole screen (a tap beside the card closes it) and
 * can take focus for an inline reply.
 */
@SysUISingleton
class AxDynamicBarExpandedPanel
@Inject
constructor(
    @Application private val context: Context,
    private val windowManager: WindowManager,
    @Application private val applicationScope: CoroutineScope,
    @Main private val mainHandler: Handler,
    private val viewModel: AxDynamicBarChipViewModel,
) {
    private var overlayView: ComposeView? = null
    private var panelLifecycleOwner: PanelLifecycleOwner? = null
    private var hideOverlayJob: Job? = null
    private var overlayWantsIme = false

    private val _statusBarHeightPx = MutableStateFlow(0)
    private val statusBarHeightPx: StateFlow<Int> = _statusBarHeightPx.asStateFlow()

    private val internalInsetsListener =
        ViewTreeObserver.OnComputeInternalInsetsListener { info ->
            // While the card is open the whole window is touchable (a tap beside it closes it),
            // but never while the island cannot draw: an invisible window must not eat touches.
            if (overlayView?.visibility != View.VISIBLE) {
                info.setTouchableInsets(ViewTreeObserver.InternalInsetsInfo.TOUCHABLE_INSETS_REGION)
                info.touchableRegion.setEmpty()
            } else if (viewModel.mode.value == IslandMode.EXPANDED &&
                viewModel.interactor.settings.islandCanDraw.value
            ) {
                info.setTouchableInsets(ViewTreeObserver.InternalInsetsInfo.TOUCHABLE_INSETS_FRAME)
            } else {
                // An empty region while the bounds are unknown steals nothing; the island
                // reports them on its first layout.
                info.setTouchableInsets(ViewTreeObserver.InternalInsetsInfo.TOUCHABLE_INSETS_REGION)
                val bounds = viewModel.pillTouchBoundsPx.value
                if (bounds != null) info.touchableRegion.set(bounds) else info.touchableRegion.setEmpty()
            }
        }

    fun init() {
        viewModel.interactor.onCollapseRequested = { viewModel.collapsePanel() }
        viewModel.interactor.onFocusableRequested = { focusable ->
            ensureMainThread {
                overlayWantsIme = focusable
                updateOverlayWindow()
            }
        }

        refreshStatusBarHeight()
        context
            .getSystemService(DisplayManager::class.java)
            ?.registerDisplayListener(
                object : DisplayManager.DisplayListener {
                    override fun onDisplayChanged(displayId: Int) = refreshStatusBarHeight()

                    override fun onDisplayAdded(displayId: Int) {}

                    override fun onDisplayRemoved(displayId: Int) {}
                },
                mainHandler,
            )

        combine(
            // A card turning into a window is still drawn once the island has nothing else to show.
            combine(viewModel.mode, viewModel.cardWindow) { mode, window ->
                mode != IslandMode.HIDDEN || window != null
            },
            viewModel.isOnKeyguard,
            viewModel.interactor.isCutoutDisplayEnabled,
            viewModel.interactor.legacyShadeExpansion.map { it > 0f }.distinctUntilChanged(),
            viewModel.interactor.qsExpansion.map { it > 0f }.distinctUntilChanged(),
        ) { isShown, onKeyguard, cutoutMode, shadeOpen, qsOpen ->
            // The island steps aside while the notification shade or quick settings is pulled.
            !onKeyguard && cutoutMode && isShown && !shadeOpen && !qsOpen
        }
            .onEach { needed ->
                hideOverlayJob?.cancel()
                hideOverlayJob = null
                if (needed) {
                    showOverlay()
                    ensureMainThread { overlayView?.visibility = View.VISIBLE }
                } else {
                    // Gone at once (a shade pulled over it must not show the island for a beat),
                    // the window itself a little later.
                    ensureMainThread { overlayView?.visibility = View.INVISIBLE }
                    hideOverlayJob =
                        applicationScope.launch {
                            delay(400)
                            hideOverlay()
                        }
                }
            }
            .launchIn(applicationScope)

        viewModel.mode.onEach { ensureMainThread { updateOverlayWindow() } }.launchIn(applicationScope)

        // The touchable region is read during traversals; ask for one when it moves.
        viewModel.pillTouchBoundsPx
            .onEach { ensureMainThread { overlayView?.requestLayout() } }
            .launchIn(applicationScope)
    }

    private fun refreshStatusBarHeight() {
        _statusBarHeightPx.value =
            windowManager.currentWindowMetrics.windowInsets
                .getInsets(WindowInsets.Type.statusBars())
                .top
    }

    private fun ensureMainThread(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) action() else mainHandler.post(action)
    }

    private fun showOverlay() = ensureMainThread { showOverlayInternal() }

    private fun hideOverlay() = ensureMainThread { hideOverlayInternal() }

    private fun showOverlayInternal() {
        if (overlayView != null) return
        val lifecycleOwner = PanelLifecycleOwner()
        lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        refreshStatusBarHeight()

        val view =
            ComposeView(context).apply {
                setContent {
                    // The island is black in either theme, so its text is always the light one.
                    PlatformTheme(isDarkTheme = true) {
                        val statusBarHeight by statusBarHeightPx.collectAsStateWithLifecycle()
                        IslandShell(viewModel, statusBarHeight)
                    }
                }
            }
        view.setViewTreeLifecycleOwner(lifecycleOwner)
        view.setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        view.setViewTreeOnBackPressedDispatcherOwner(lifecycleOwner)
        panelLifecycleOwner = lifecycleOwner

        // No FLAG_LAYOUT_INSET_DECOR: the window must start at the physical top, the cutout's
        // band, not below the status bar.
        val params =
            WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_STATUS_BAR_SUB_PANEL,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT,
            )
        params.gravity = Gravity.TOP or Gravity.FILL_HORIZONTAL
        params.layoutInDisplayCutoutMode =
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        params.title = "AxDynamicIsland"
        // The window covers the screen while the island moves. Input drops every touch that passes
        // under an untrusted window to another app, wherever its touchable region is.
        params.setTrustedOverlay()
        applyWindowGeometry(params)

        windowManager.addView(view, params)
        view.viewTreeObserver.addOnComputeInternalInsetsListener(internalInsetsListener)
        overlayView = view
    }

    private fun hideOverlayInternal() {
        overlayWantsIme = false
        overlayView?.let { view ->
            view.viewTreeObserver.removeOnComputeInternalInsetsListener(internalInsetsListener)
            panelLifecycleOwner?.apply {
                handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            }
            windowManager.removeViewImmediate(view)
        }
        overlayView = null
        panelLifecycleOwner = null
    }

    private fun updateOverlayWindow() {
        val view = overlayView ?: return
        val params = view.layoutParams as? WindowManager.LayoutParams ?: return
        applyWindowGeometry(params)
        windowManager.updateViewLayout(view, params)
    }

    private fun applyWindowGeometry(params: WindowManager.LayoutParams) {
        val expanded = viewModel.mode.value == IslandMode.EXPANDED
        // An inline reply from the alert asks for the keyboard; the open card can always take it.
        val wantsFocus = expanded || overlayWantsIme
        params.flags =
            if (wantsFocus) params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
            else params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        params.softInputMode =
            if (overlayWantsIme) {
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN or
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
            } else {
                WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED
            }
        params.width = WindowManager.LayoutParams.MATCH_PARENT
        params.height =
            if (expanded) WindowManager.LayoutParams.MATCH_PARENT
            else WindowManager.LayoutParams.WRAP_CONTENT
        params.x = 0
        params.y = 0
    }
}

private class PanelLifecycleOwner :
    LifecycleOwner, SavedStateRegistryOwner, OnBackPressedDispatcherOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val backDispatcher = OnBackPressedDispatcher()

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val savedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    override val onBackPressedDispatcher: OnBackPressedDispatcher
        get() = backDispatcher

    init {
        savedStateRegistryController.performRestore(null)
    }

    fun handleLifecycleEvent(event: Lifecycle.Event) {
        lifecycleRegistry.handleLifecycleEvent(event)
    }
}
