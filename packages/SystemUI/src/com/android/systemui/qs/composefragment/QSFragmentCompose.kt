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

package com.android.systemui.qs.composefragment

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.database.ContentObserver
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import android.os.Bundle
import android.os.Trace
import android.os.UserHandle
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.VisibleForTesting
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeightIn
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.approachLayout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onLayoutRectChanged
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.round
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.android.app.tracing.coroutines.launchTraced
import com.android.compose.animation.scene.ContentKey
import com.android.compose.animation.scene.ContentScope
import com.android.compose.animation.scene.ElementKey
import com.android.compose.animation.scene.ElementMatcher
import com.android.compose.animation.scene.MutableSceneTransitionLayoutState
import com.android.compose.animation.scene.SceneKey
import com.android.compose.animation.scene.SceneTransitionLayout
import com.android.compose.animation.scene.SceneTransitionLayoutState
import com.android.compose.animation.scene.content.state.TransitionState
import com.android.compose.animation.scene.rememberMutableSceneTransitionLayoutState
import com.android.compose.animation.scene.transitions
import com.android.compose.gesture.gesturesDisabled
import com.android.compose.modifiers.height
import com.android.compose.modifiers.padding
import com.android.compose.modifiers.thenIf
import com.android.compose.theme.PlatformTheme
import com.android.systemui.Dumpable
import com.android.systemui.Flags
import com.android.systemui.Flags.notificationShadeBlur
import com.android.systemui.brightness.ui.compose.BrightnessSliderContainer
import com.android.systemui.brightness.ui.compose.ContainerColors
import com.android.systemui.common.ui.compose.AlphaQsScope
import com.android.systemui.compose.modifiers.sysUiResTagContainer
import com.android.systemui.compose.modifiers.sysuiResTag
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dump.DumpManager
import com.android.systemui.initOnBackPressedDispatcherOwner
import com.android.systemui.keyboard.shortcut.ui.composable.InteractionsConfig
import com.android.systemui.keyboard.shortcut.ui.composable.ProvideShortcutHelperIndication
import com.android.systemui.lifecycle.rememberViewModel
import com.android.systemui.lifecycle.repeatWhenAttached
import com.android.systemui.lifecycle.setSnapshotBinding
import com.android.systemui.log.table.TableLogBuffer
import com.android.systemui.media.controls.ui.view.MediaHost
import com.android.systemui.media.remedia.shared.flag.MediaControlsInComposeFlag
import com.android.systemui.media.remedia.ui.compose.Media
import com.android.systemui.media.remedia.ui.compose.MediaPresentationStyle
import com.android.systemui.media.remedia.ui.compose.MediaUiBehavior
import com.android.systemui.media.remedia.ui.viewmodel.MediaViewModel
import com.android.systemui.plugins.qs.QS
import com.android.systemui.plugins.qs.QSContainerController
import com.android.systemui.qs.composefragment.SceneKeys.QuickQuickSettings
import com.android.systemui.qs.composefragment.SceneKeys.QuickSettings
import com.android.systemui.qs.composefragment.SceneKeys.debugName
import com.android.systemui.qs.composefragment.SceneKeys.toIdleSceneKey
import com.android.systemui.qs.composefragment.ui.GridAnchor
import com.android.systemui.qs.composefragment.ui.NotificationScrimClipParams
import com.android.systemui.qs.composefragment.ui.quickQuickSettingsToQuickSettings
import com.android.systemui.qs.composefragment.ui.toEditMode
import com.android.systemui.qs.composefragment.viewmodel.QSFragmentComposeViewModel
import com.android.systemui.qs.footer.ui.compose.FooterActions
import com.android.systemui.qs.footer.ui.viewmodel.FooterActionsButtonViewModel
import com.android.systemui.qs.layout.ControlCentre
import com.android.systemui.qs.layout.ControlCentreEditor
import com.android.systemui.qs.layout.DefaultQsEditor
import com.android.systemui.qs.layout.QsLayoutPolicy
import com.android.systemui.qs.layout.controlCentreCompactMotion
import com.android.systemui.qs.layout.controlCentreSceneMotion
import com.android.systemui.qs.layout.controlCentreToQuickSettings
import com.android.systemui.qs.layout.qsShortPanelHeight
import com.android.systemui.qs.panels.shared.model.QSFragmentComposeClippingTableLog
import com.android.systemui.qs.panels.ui.compose.QuickQuickSettings
import com.android.systemui.qs.panels.ui.compose.TileGrid
import com.android.systemui.qs.shared.ui.QuickSettings.Elements
import com.android.systemui.qs.ui.composable.QuickSettingsShade
import com.android.systemui.qs.ui.composable.QuickSettingsShade.systemGestureExclusionInShade
import com.android.systemui.qs.ui.composable.QuickSettingsTheme
import com.android.systemui.res.R
import com.android.systemui.shade.ShadeDisplayAware
import com.android.systemui.statusbar.policy.ConfigurationController
import com.android.systemui.statusbar.policy.ConfigurationController.ConfigurationListener
import com.android.systemui.util.LifecycleFragment
import com.android.systemui.util.asIndenting
import com.android.systemui.util.kotlin.pairwise
import com.android.systemui.util.printSection
import com.android.systemui.util.println
import java.io.PrintWriter
import java.util.function.Consumer
import javax.inject.Inject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@SuppressLint("ValidFragment")
class QSFragmentCompose
@Inject
constructor(
    private val qsFragmentComposeViewModelFactory: QSFragmentComposeViewModel.Factory,
    @QSFragmentComposeClippingTableLog private val qsClippingTableLogBuffer: TableLogBuffer,
    private val dumpManager: DumpManager,
    @Background private val backgroundDispatcher: CoroutineDispatcher,
    @ShadeDisplayAware private val configurationController: ConfigurationController,
) : LifecycleFragment(), QS, Dumpable {

    private val scrollListener = MutableStateFlow<QS.ScrollListener?>(null)
    private val collapsedMediaVisibilityChangedListener =
        MutableStateFlow<(Consumer<Boolean>)?>(null)
    private val heightListener = MutableStateFlow<QS.HeightListener?>(null)
    private val qqsHeightListener = MutableStateFlow<QS.QqsHeightListener?>(null)
    private val qsContainerController = MutableStateFlow<QSContainerController?>(null)

    private lateinit var viewModel: QSFragmentComposeViewModel

    private val qqsVisible = MutableStateFlow(false)
    private val qqsPositionOnRoot = Rect()
    private val composeViewPositionOnScreen = Rect()
    private val scrollState = ScrollState(0)
    private val locationTemp = IntArray(2)
    private var bottomBarPositionInRoot = IntRect(IntOffset(0, 0), 0)
    private var bottomContentPadding by mutableIntStateOf(0)
    private var appliedQsScrollTranslation = 0

    // Classic's expanded panel ends at its footer, and the shade shows the notifications below.
    private var shortPanelContentHeight by mutableIntStateOf(0)
    private var shortPanelFooterHeight by mutableIntStateOf(0)

    private val shortPanelHeight: Int
        get() =
            if (viewModel.isShortPanel && !viewModel.isEditing && shortPanelContentHeight > 0) {
                qsShortPanelHeight(
                    shortPanelContentHeight,
                    shortPanelFooterHeight,
                    viewModel.qqsHeight,
                )
            } else {
                0
            }

    private val containerView: FrameLayoutTouchPassthrough?
        get() = view as? FrameLayoutTouchPassthrough

    override fun onStart() {
        super.onStart()
        registerDumpable()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        viewModel = qsFragmentComposeViewModelFactory.create(lifecycleScope)

        setListenerCollections()
        lifecycleScope.launch { viewModel.activate() }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val context = inflater.context
        val composeView =
            ComposeView(context).apply {
                id = R.id.quick_settings_container
                repeatWhenAttached {
                    repeatOnLifecycle(Lifecycle.State.CREATED) {
                        initOnBackPressedDispatcherOwner(this@repeatWhenAttached.lifecycle)
                        setContent {
                            this@QSFragmentCompose.Content(Modifier.sysUiResTagContainer())
                        }
                    }
                }
            }

        val canScrollQs =
            object : CanScrollQs {
                override fun forward(): Boolean {
                    return (scrollState.canScrollForward && viewModel.isQsFullyExpanded) ||
                        isCustomizing
                }

                override fun backward(): Boolean {
                    return (scrollState.canScrollBackward && viewModel.isQsFullyExpanded) ||
                        isCustomizing
                }
            }

        val frame =
            FrameLayoutTouchPassthrough(
                context,
                // Only allow scrolling when we are fully expanded. That way, we don't intercept
                // swipes in lockscreen (when somehow QS is receiving touches).
                canScrollQs,
                viewModel::emitMotionEventForFalsingSwipeNested,
                qsClippingTableLogBuffer,
                backgroundDispatcher,
                isInBottomReservedArea = { x, y ->
                    viewModel.isEditing &&
                        bottomBarPositionInRoot.contains(IntOffset(x.toInt(), y.toInt()))
                },
            )
        frame.addView(
            composeView,
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
        )
        return frame
    }

    @Composable
    private fun Content(modifier: Modifier = Modifier) {
        PlatformTheme(isDarkTheme = if (notificationShadeBlur()) isSystemInDarkTheme() else true) {
            ProvideShortcutHelperIndication(interactionsConfig = interactionsConfig()) {
                Box(
                    modifier =
                        modifier
                            .layout { measurable, constraints ->
                                measurable.measure(constraints).run {
                                    layout(width, height) {
                                        if (viewModel.isQsVisibleAndAnyShadeExpanded) {
                                            place(0, 0)
                                        }
                                    }
                                }
                            }
                            .graphicsLayer { alpha = viewModel.viewAlpha }
                            .thenIf(!Flags.notificationShadeBlur()) {
                                Modifier.offset {
                                    IntOffset(
                                        x = 0,
                                        y = viewModel.viewTranslationY.fastRoundToInt(),
                                    )
                                }
                            }
                            // Disable touches in the whole composable while the mirror is
                            // showing. While the mirror is showing, an ancestor of the
                            // ComposeView is made alpha 0, but touches are still being captured
                            // by the composables.
                            .thenIf(viewModel.showingMirror) { Modifier.gesturesDisabled() }
                ) {
                    AlphaQsScope { CollapsableQuickSettingsSTL() }
                }
            }
        }
    }

    /**
     * STL that contains both QQS (tiles) and QS (brightness, tiles, footer actions), but no Edit
     * mode. It tracks [QSFragmentComposeViewModel.expansionState] to drive the transition between
     * [SceneKeys.QuickQuickSettings] and [SceneKeys.QuickSettings].
     */
    @Composable
    private fun CollapsableQuickSettingsSTL() {
        val nextCookie = remember {
            object {
                var value = 0
            }
        }
        val transitionToCookie = remember { mutableMapOf<TransitionState.Transition, Int>() }
        val sceneState =
            rememberMutableSceneTransitionLayoutState(
                initialScene = remember { viewModel.expansionState.toIdleSceneKey() },
                transitions =
                    transitions {
                        from(QuickQuickSettings, QuickSettings) {
                            if (viewModel.isAlphaLayout) {
                                controlCentreToQuickSettings()
                            } else {
                                quickQuickSettingsToQuickSettings(
                                    viewModel::animateTilesExpansion::get
                                )
                            }
                        }
                        to(SceneKeys.EditMode) {
                            spec = tween(durationMillis = EDIT_MODE_TIME_MILLIS)
                            toEditMode()
                        }
                    },
                onTransitionStart = { transition ->
                    val cookie = nextCookie.value++
                    transitionToCookie[transition] = cookie
                    Trace.beginAsyncSection(
                        "CollapsableQuickSettingsSTL ${transition.debugName}",
                        cookie,
                    )
                },
                onTransitionEnd = { transition ->
                    Trace.endAsyncSection(
                        "CollapsableQuickSettingsSTL ${transition.debugName}",
                        transitionToCookie.remove(transition) ?: -1,
                    )
                },
            )

        LaunchedEffect(Unit) {
            launch {
                synchronizeQsState(
                    sceneState,
                    viewModel.containerViewModel.editModeViewModel.isEditing,
                    snapshotFlow { viewModel.expansionState }.map { it.progress },
                )
            }
            // Normally, the Edit mode will stop if the composable leaves, but if the shade
            // is closed, because we are always composed, we don't stop edit mode.
            launch {
                snapshotFlow { viewModel.isQsVisibleAndAnyShadeExpanded }
                    .collect {
                        if (!it) {
                            viewModel.containerViewModel.editModeViewModel.stopEditing()
                        }
                    }
            }
            launch {
                snapshotFlow { viewModel.isQsFullyExpanded }
                    .collect {
                        if (!it && viewModel.isEditing) {
                            viewModel.containerViewModel.editModeViewModel.stopEditing()
                        }
                    }
            }
        }

        SceneTransitionLayout(
            state = sceneState,
            modifier = Modifier.fillMaxSize(),
            debugName = "QuickSettings",
        ) {
            scene(QuickSettings, alwaysCompose = true) {
                LaunchedEffect(Unit) { viewModel.onQSOpen() }
                Element(
                    QuickSettings.rootElementKey,
                    if (viewModel.isAlphaLayout && !viewModel.isInSplitShade)
                        Modifier.controlCentreSceneMotion(
                            progress = { viewModel.expansionState.progress },
                            deckTravel = { viewModel.deckTravel },
                        )
                    else Modifier,
                ) {
                    QuickSettingsElement()
                }
            }

            scene(QuickQuickSettings, alwaysCompose = true) {
                LaunchedEffect(Unit) { viewModel.onQQSOpen() }
                // Cannot pass the element modifier in because the top element has a `testTag`
                // and this would overwrite it.
                Element(
                    QuickQuickSettings.rootElementKey,
                    if (viewModel.isAlphaLayout && !viewModel.isInSplitShade)
                        Modifier.controlCentreCompactMotion(
                            progress = { viewModel.expansionState.progress },
                            deckTravel = { viewModel.deckTravel },
                        )
                    else Modifier,
                ) {
                    QuickQuickSettingsElement()
                }
            }

            scene(SceneKeys.EditMode) {
                Box(Modifier.fillMaxSize()) {
                    Element(SceneKeys.EditMode.rootElementKey, Modifier) {
                        EditModeElement(animateItemBounds = sceneState.isIdle(SceneKeys.EditMode))
                    }
                    /*
                     * This provides the position of the bottom nav bar wrt to the root. As it's
                     * full screen (and the container view has the same bounds) this can be used to
                     * filter out touches in this bottom bar, and allow the shade to process them
                     * if necessary.
                     */
                    Spacer(
                        Modifier
                            // default debounce 64ms (4+ frames of stability)
                            .onLayoutRectChanged { bottomBarPositionInRoot = it.boundsInRoot }
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .windowInsetsBottomHeight(WindowInsets.systemBars)
                    )
                }
            }
        }
    }

    override fun setPanelView(notificationPanelView: QS.HeightListener?) {
        heightListener.value = notificationPanelView
    }

    override fun setQqsHeightListener(listener: QS.QqsHeightListener?) {
        qqsHeightListener.value = listener
    }

    override fun hideImmediately() {
        //        view?.animate()?.cancel()
        //        view?.y = -qsMinExpansionHeight.toFloat()
    }

    override fun getQsMinExpansionHeight(): Int {
        return if (viewModel.isInSplitShade) {
            getQsMinExpansionHeightForSplitShade()
        } else {
            viewModel.qqsHeight
        }
    }

    /**
     * Returns the min expansion height for split shade.
     *
     * On split shade, QS is always expanded and goes from the top of the screen to the bottom of
     * the QS container.
     */
    private fun getQsMinExpansionHeightForSplitShade(): Int {
        view?.getLocationOnScreen(locationTemp)
        val top = locationTemp.get(1)
        // We want to get the original top position, so we subtract any translation currently set.
        val originalTop = (top - (view?.translationY ?: 0f)).toInt()
        // On split shade the QS view doesn't start at the top of the screen, so we need to add the
        // top margin.
        return originalTop + (view?.height ?: 0)
    }

    override fun getDesiredHeight(): Int {
        /*
         * Looking at the code, it seems that
         * * If customizing, then the height is that of the view post-layout, which is set by
         *   QSContainerImpl.calculateContainerHeight, which is the height the customizer takes
         * * If not customizing, it's the measured height. So we may want to surface that.
         */
        return shortPanelHeight.takeIf { it > 0 } ?: view?.height ?: 0
    }

    override fun setHeightOverride(desiredHeight: Int) {
        viewModel.heightOverride = desiredHeight
    }

    override fun setHeaderClickable(qsExpansionEnabled: Boolean) {
        // Empty method
    }

    override fun isCustomizing(): Boolean {
        return viewModel.isEditing
    }

    override fun closeCustomizer() {
        viewModel.containerViewModel.editModeViewModel.stopEditing()
    }

    override fun setOverscrolling(overscrolling: Boolean) {
        viewModel.isStackScrollerOverscrolling = overscrolling
    }

    override fun setPanelExpanded(panelExpanded: Boolean) {
        viewModel.isPanelExpanded = panelExpanded
    }

    override fun setExpanded(qsExpanded: Boolean) {
        viewModel.isQsExpanded = qsExpanded
    }

    override fun setListening(listening: Boolean) {
        // Not needed, views start listening and collection when composed
    }

    override fun setQsVisible(qsVisible: Boolean) {
        containerView?.qsVisible = qsVisible
        viewModel.isQsVisible = qsVisible
    }

    override fun isShowingDetail(): Boolean {
        return isCustomizing
    }

    override fun closeDetail() {
        closeCustomizer()
    }

    override fun animateHeaderSlidingOut() {
        // TODO(b/353254353)
    }

    override fun setQsExpansion(
        qsExpansionFraction: Float,
        panelExpansionFraction: Float,
        headerTranslation: Float,
        squishinessFraction: Float,
    ) {
        viewModel.setQsExpansionValue(qsExpansionFraction)
        viewModel.panelExpansionFraction = panelExpansionFraction
        viewModel.squishinessFraction = squishinessFraction
        viewModel.proposedTranslation = headerTranslation
    }

    override fun setContainerController(controller: QSContainerController?) {
        qsContainerController.value = controller
    }

    override fun setCollapseExpandAction(action: Runnable?) {
        viewModel.collapseExpandAccessibilityAction = action
    }

    override fun setShouldUpdateSquishinessOnMedia(shouldUpdate: Boolean) {
        viewModel.shouldUpdateSquishinessOnMedia = shouldUpdate
    }

    override fun setInSplitShade(isInSplitShade: Boolean) {
        viewModel.isInSplitShade = isInSplitShade
    }

    override fun setTransitionToFullShadeProgress(
        isTransitioningToFullShade: Boolean,
        qsTransitionFraction: Float,
        qsSquishinessFraction: Float,
    ) {
        viewModel.isTransitioningToFullShade = isTransitioningToFullShade
        viewModel.lockscreenToShadeProgress = qsTransitionFraction
        if (isTransitioningToFullShade) {
            viewModel.squishinessFraction = qsSquishinessFraction
        }
    }

    override fun setFancyClipping(
        leftInset: Int,
        top: Int,
        rightInset: Int,
        bottom: Int,
        cornerRadius: Int,
        visible: Boolean,
        fullWidth: Boolean,
    ) {
        // The container draws the clip shifted by its own translation.
        viewModel.notificationClipTop =
            if (visible) top - (containerView?.translationY ?: 0f).fastRoundToInt() else -1
        containerView?.clipData =
            visible to
                NotificationScrimClipParams(
                    top,
                    bottom,
                    if (fullWidth) 0 else leftInset,
                    if (fullWidth) 0 else rightInset,
                    cornerRadius,
                )
    }

    override fun setDeckClip(
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        topRadius: Int,
        bottomRadius: Int,
    ) {
        containerView?.deckClip =
            if (topRadius > 0 || bottomRadius > 0) {
                DeckClip(left, top, right, bottom, topRadius, bottomRadius)
            } else {
                null
            }
    }

    override fun isFullyCollapsed(): Boolean {
        return viewModel.isQsFullyCollapsed
    }

    override fun setCollapsedMediaVisibilityChangedListener(listener: Consumer<Boolean>?) {
        collapsedMediaVisibilityChangedListener.value = listener
    }

    override fun setScrollListener(scrollListener: QS.ScrollListener?) {
        this.scrollListener.value = scrollListener
    }

    override fun setOverScrollAmount(overScrollAmount: Int) {
        viewModel.overScrollAmount = overScrollAmount
    }

    override fun setIsNotificationPanelFullWidth(isFullWidth: Boolean) {
        viewModel.isSmallScreen = isFullWidth
    }

    override fun getHeaderTop(): Int {
        return qqsPositionOnRoot.top
    }

    override fun getHeaderBottom(): Int {
        return qqsPositionOnRoot.bottom
    }

    override fun getHeaderLeft(): Int {
        return qqsPositionOnRoot.left
    }

    override fun getHeaderBoundsOnScreen(outBounds: Rect) {
        outBounds.set(qqsPositionOnRoot)
        view?.getBoundsOnScreen(composeViewPositionOnScreen)
            ?: run { composeViewPositionOnScreen.setEmpty() }
        outBounds.offset(composeViewPositionOnScreen.left, composeViewPositionOnScreen.top)
    }

    override fun isHeaderShown(): Boolean {
        return qqsVisible.value
    }

    override fun setQSContentPaddingBottom(padding: Int) {
        bottomContentPadding = padding
    }

    private val configurationListener =
        object : ConfigurationListener {
            override fun onConfigChanged(newConfig: Configuration) {
                view?.dispatchConfigurationChanged(newConfig)
            }
        }

    private fun setListenerCollections() {
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var lastQqsHeight = -1
                var lastQqsMediaVisible: Boolean? = null
                var lastShortPanelHeight = 0
                this@QSFragmentCompose.view?.setSnapshotBinding {
                    containerView?.deckClipEnabled = !viewModel.isEditing
                    // Control centre and Classic scroll below a fixed shade header.
                    scrollListener.value?.onQsPanelScrollChanged(
                        if (viewModel.isAlphaLayout) 0 else scrollState.value
                    )
                    if (lastQqsMediaVisible != viewModel.qqsMediaVisible) {
                        lastQqsMediaVisible = viewModel.qqsMediaVisible
                        collapsedMediaVisibilityChangedListener.value?.accept(
                            viewModel.qqsMediaVisible
                        )
                    }
                    if (lastQqsHeight != viewModel.qqsHeight) {
                        lastQqsHeight = viewModel.qqsHeight
                        qqsHeightListener.value?.onQqsHeightChanged()
                    }
                    // The view keeps its size, so the shade's layout pass, which reads the desired
                    // height and moves the notifications, has to be asked for.
                    if (lastShortPanelHeight != shortPanelHeight) {
                        lastShortPanelHeight = shortPanelHeight
                        this@QSFragmentCompose.view?.requestLayout()
                    }
                }
                launch {
                    setListenerJob(
                        heightListener,
                        viewModel.containerViewModel.editModeViewModel.isEditing,
                    ) {
                        onQsHeightChanged()
                    }
                }
                launch {
                    setListenerJob(
                        qsContainerController,
                        viewModel.containerViewModel.editModeViewModel.isEditing,
                    ) {
                        setCustomizerShowing(it, EDIT_MODE_TIME_MILLIS.toLong())
                    }
                }
                launch {
                    try {
                        configurationController.addCallback(configurationListener)
                        awaitCancellation()
                    } finally {
                        configurationController.removeCallback(configurationListener)
                    }
                }
            }
        }
    }

    @Composable
    private fun ContentScope.QuickQuickSettingsElement(modifier: Modifier = Modifier) {
        val qqsPadding = viewModel.qqsHeaderHeight + viewModel.deckGapTop
        val bottomPadding = viewModel.qqsBottomPadding
        DisposableEffect(Unit) {
            qqsVisible.value = true

            onDispose { qqsVisible.value = false }
        }
        val squishinessState =
            viewModel.quickQuickSettingsViewModel.squishinessViewModel.squishiness
                .collectAsStateWithLifecycle()

        Column(modifier = modifier.sysuiResTag(ResIdTags.quickQsPanel)) {
            Box(
                modifier =
                    Modifier.fillMaxWidth()
                        .onPlaced { coordinates ->
                            val (leftFromRoot, topFromRoot) = coordinates.positionInRoot().round()
                            qqsPositionOnRoot.set(
                                leftFromRoot,
                                topFromRoot,
                                leftFromRoot + coordinates.size.width,
                                topFromRoot + coordinates.size.height,
                            )
                            if (squishinessState.value == 1f) {
                                viewModel.qqsHeight = coordinates.size.height
                            }
                        }
                        // Use an approach layout to determien the height without squishiness, as
                        // that's the value that NPVC and QuickSettingsController care about
                        // (measured height).
                        .approachLayout(
                            isMeasurementApproachInProgress = { squishinessState.value < 1f }
                        ) { measurable, constraints ->
                            viewModel.qqsHeight = lookaheadSize.height
                            val placeable = measurable.measure(constraints)
                            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                        }
                        .padding(top = { qqsPadding }, bottom = { bottomPadding })
            ) {
                // When always compose is false, this will always be true, and we'll be
                // listening whenever this is composed. When always compose is true, we
                // listen if we are visible and not fully expanded
                val isListening: () -> Boolean =
                    remember(viewModel) {
                            derivedStateOf {
                                viewModel.isQsVisibleAndAnyShadeExpanded &&
                                    viewModel.expansionState.progress < 1f &&
                                    !viewModel.isEditing
                            }
                        }
                        .let { state -> { state.value } }
                val Tiles =
                    @Composable {
                        QuickQuickSettings(
                            viewModel = viewModel.quickQuickSettingsViewModel,
                            listening = isListening,
                        )
                    }
                val Media =
                    @Composable {
                        if (viewModel.qqsMediaVisible) {
                            MediaObject(
                                // In order to have stable constraints passed to the AndroidView
                                // during expansion (available height changing due to squishiness),
                                // We always allow the media here to be as tall as it wants.
                                // (b/383085298)
                                modifier = Modifier.requiredHeightIn(max = Dp.Infinity),
                                mediaHost = viewModel.qqsMediaHost,
                                mediaPresentationStyle =
                                    if (viewModel.qqsMediaInRow) {
                                        MediaPresentationStyle.Compressed
                                    } else {
                                        MediaPresentationStyle.Default
                                    },
                                onSwipeToDismiss = viewModel::onMediaSwipeToDismiss,
                                mediaViewModelFactory = viewModel.mediaViewModelFactory,
                                behavior = viewModel.qqsMediaUiBehavior,
                                visible = isListening,
                                location = Media.Location.SHADE,
                                expansion = { viewModel.expansionState.progress },
                            )
                        }
                    }

                val BrightnessSlider: @Composable () -> Unit = {
                    Element(Elements.BrightnessSlider, modifier = modifier) {
                        BrightnessSlider(viewModel, layoutState)
                    }
                }
                if (viewModel.isQsEnabled) {
                    Box(
                        modifier =
                            Modifier.collapseExpandSemanticAction(
                                    stringResource(
                                        id = R.string.accessibility_quick_settings_expand
                                    )
                                )
                                .padding(horizontal = contentMargin())
                    ) {
                        if (viewModel.isAlphaLayout) {
                            ControlCentre(viewModel, qqs = true, listening = isListening)
                        } else {
                            QuickQuickSettingsLayout(
                                brightness = BrightnessSlider,
                                tiles = Tiles,
                                media = Media,
                                mediaInRow = viewModel.qqsMediaInRow,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f))
        }
    }

    @Composable
    private fun ContentScope.QuickSettingsElement(modifier: Modifier = Modifier) {
        val qqsPadding = viewModel.qqsHeaderHeight + viewModel.deckGapTop
        val qsExtraPadding = dimensionResource(R.dimen.qs_panel_padding_top)
        val alphaLayout = viewModel.isAlphaLayout
        val shortPanel = viewModel.isShortPanel
        Column(
            modifier =
                modifier
                    // The layout's height follows the scenes' sizes while it transitions, so a
                    // shorter scene would move both scenes down until the transition ends.
                    .thenIf(shortPanel) { Modifier.fillMaxSize() }
                    .collapseExpandSemanticAction(
                        stringResource(id = R.string.accessibility_quick_settings_collapse)
                    )
        ) {
            if (viewModel.isQsEnabled) {
                Element(
                    Elements.QuickSettingsContent,
                    modifier =
                        if (shortPanel) {
                            Modifier.weight(1f, fill = false)
                                .heightIn(
                                    min = with(LocalDensity.current) { viewModel.qqsHeight.toDp() }
                                )
                                .onSizeChanged { shortPanelContentHeight = it.height }
                        } else {
                            Modifier.weight(1f)
                        },
                ) {
                    // scrollState never changes
                    LaunchedEffect(Unit) {
                        snapshotFlow { viewModel.isQsFullyCollapsed }
                            .collect { collapsed ->
                                if (collapsed) {
                                    scrollState.scrollTo(0)
                                }
                            }
                    }

                    BoxWithConstraints(
                        if (shortPanel) Modifier.fillMaxWidth() else Modifier.fillMaxSize()
                    ) {
                        val headerPadding =
                            if (alphaLayout && viewModel.isInSplitShade) 4.dp
                            else with(LocalDensity.current) { qqsPadding.toDp() } + qsExtraPadding
                        val controlCentreHeight =
                            with(LocalDensity.current) {
                                (constraints.maxHeight -
                                        headerPadding.roundToPx() -
                                        8.dp.roundToPx())
                                    .coerceAtLeast(0)
                                    .toDp()
                            }
                        if (!alphaLayout) {
                            // Keep the editor preview's viewport current under Default (including
                            // across orientation changes and before switching to another layout).
                            val width = constraints.maxWidth
                            val height =
                                with(LocalDensity.current) {
                                        if (viewModel.isInSplitShade) {
                                            constraints.maxHeight - 12.dp.roundToPx()
                                        } else {
                                            controlCentreHeight.roundToPx()
                                        }
                                    }
                                    .coerceAtLeast(0)
                            val viewport = IntSize(width, height)
                            if (
                                width > 0 &&
                                    height > 0 &&
                                    viewModel.controlCentreViewport != viewport
                            ) {
                                SideEffect { viewModel.controlCentreViewport = viewport }
                            }
                        }
                        Column(
                            modifier =
                                (if (shortPanel) Modifier.fillMaxWidth()
                                    else Modifier.fillMaxSize())
                                    .onPlaced { coordinates ->
                                        val positionOnScreen = coordinates.positionOnScreen()
                                        val left = positionOnScreen.x
                                        val right = left + coordinates.size.width
                                        val top = positionOnScreen.y
                                        val bottom = top + coordinates.size.height
                                        viewModel.applyNewQsScrollerBounds(
                                            left = left,
                                            top = top,
                                            right = right,
                                            bottom = bottom,
                                        )
                                    }
                                    .thenIf(alphaLayout && !viewModel.isInSplitShade) {
                                        // Brought down over the lock screen, the panel slides out
                                        // from under the deck's top edge, clear of the header.
                                        Modifier.drawWithContent {
                                            if (viewModel.qsScrollTranslationY < 0f) {
                                                clipRect(
                                                    top = headerPadding.toPx() -
                                                        viewModel.deckGapTop
                                                ) {
                                                    this@drawWithContent.drawContent()
                                                }
                                            } else {
                                                drawContent()
                                            }
                                        }
                                    }
                                    .offset {
                                        val y = viewModel.qsScrollTranslationY.fastRoundToInt()
                                        appliedQsScrollTranslation = y
                                        IntOffset(x = 0, y = y)
                                    }
                                    .onSizeChanged { viewModel.qsScrollHeight = it.height }
                                    .padding(top = if (alphaLayout) headerPadding else 0.dp)
                                    .verticalScroll(scrollState)
                                    .padding(bottom = 8.dp)
                                    .sysuiResTag(ResIdTags.qsScroll)
                        ) {
                            val containerViewModel = viewModel.containerViewModel
                            if (!alphaLayout) {
                                Spacer(
                                    modifier =
                                        Modifier.height { qqsPadding + qsExtraPadding.roundToPx() }
                                )
                            }
                            val BrightnessSlider: @Composable () -> Unit = {
                                Element(Elements.BrightnessSlider, modifier = modifier) {
                                    BrightnessSlider(viewModel, layoutState)
                                }
                            }
                            // When always compose is false, this will always be true, and
                            // we'll be listening whenever this is composed. When always
                            // compose is true, we look a the second condition and we'll
                            // listen if QS is visible AND we are not fully collapsed.
                            val isListening: () -> Boolean =
                                remember(viewModel) {
                                        derivedStateOf {
                                            viewModel.isQsVisibleAndAnyShadeExpanded &&
                                                viewModel.expansionState.progress >
                                                    QSFragmentComposeViewModel
                                                        .QS_LISTENING_THRESHOLD &&
                                                !viewModel.isEditing &&
                                                !viewModel.isStackScrollerOverscrolling
                                        }
                                    }
                                    .let { state -> { state.value } }
                            val TileGrid =
                                @Composable {
                                    Box {
                                        GridAnchor()

                                        TileGrid(
                                            viewModel = containerViewModel.tileGridViewModel,
                                            modifier = Modifier.fillMaxWidth(),
                                            listening = isListening,
                                        )
                                    }
                                }
                            val Media =
                                @Composable {
                                    if (viewModel.qsMediaVisible) {
                                        MediaObject(
                                            mediaHost = viewModel.qsMediaHost,
                                            mediaViewModelFactory = viewModel.mediaViewModelFactory,
                                            mediaPresentationStyle = MediaPresentationStyle.Default,
                                            onSwipeToDismiss = viewModel::onMediaSwipeToDismiss,
                                            behavior = viewModel.qsMediaUiBehavior,
                                            visible = isListening,
                                            location = Media.Location.QS,
                                            expansion = { viewModel.expansionState.progress },
                                        )
                                    }
                                }
                            Box(
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .thenIf(alphaLayout) {
                                            Modifier.onPlaced { coordinates ->
                                                viewModel.qsContentBottom =
                                                    coordinates.positionInRoot().y.fastRoundToInt() +
                                                        coordinates.size.height -
                                                        appliedQsScrollTranslation
                                            }
                                        }
                                        .sysuiResTag(ResIdTags.quickSettingsPanel)
                                        .padding(
                                            top =
                                                if (alphaLayout) 0.dp
                                                else QuickSettingsShade.Dimensions.VerticalPadding,
                                            start = contentMargin(),
                                            end = contentMargin(),
                                        )
                            ) {
                                if (viewModel.isAlphaLayout) {
                                    ControlCentre(
                                        viewModel,
                                        qqs = false,
                                        listening = isListening,
                                        availableHeight = controlCentreHeight,
                                    )
                                } else {
                                    QuickSettingsLayout(
                                        brightness =
                                            if (viewModel.isBrightnessSliderVisible) {
                                                BrightnessSlider
                                            } else {
                                                {}
                                            },
                                        tiles = TileGrid,
                                        media = Media,
                                        mediaInRow = viewModel.qsMediaInRow,
                                    )
                                }
                            }
                        }
                    }
                }
                QuickSettingsTheme {
                    Element(
                        Elements.FooterActions,
                        Modifier.sysuiResTag(ResIdTags.qsFooterActions)
                            .then(
                                if (shortPanel) {
                                    Modifier.onSizeChanged { shortPanelFooterHeight = it.height }
                                        .padding(bottom = ShortPanelFooterBottomGap)
                                } else {
                                    Modifier
                                }
                            ),
                    ) {
                        BoxWithConstraints {
                            FooterActions(
                                viewModel = viewModel.footerActionsViewModel,
                                edit = controlCentreEditAction(),
                                sidePadding =
                                    if (viewModel.isAlphaLayout) {
                                        maxWidth *
                                            QsLayoutPolicy.sideFraction(viewModel.isInSplitShade)
                                    } else {
                                        null
                                    },
                            )
                        }
                    }
                }
            }
            Spacer(
                Modifier.height {
                        bottomContentPadding + if (shortPanel) 0 else viewModel.deckBottomRoom
                    }
                    .fillMaxWidth()
            )
        }
    }

    @Composable
    private fun BrightnessSlider(
        viewModel: QSFragmentComposeViewModel,
        layoutState: SceneTransitionLayoutState,
    ) {
        Box(
            Modifier.systemGestureExclusionInShade(
                enabled = {
                    /*
                     * While we are transitioning into QS (either from QQS
                     * or from gone), the global position of the brightness
                     * slider will change in every frame. This causes
                     * the modifier to send a new gesture exclusion
                     * rectangle on every frame. Instead, only apply the
                     * modifier when this is settled.
                     */
                    layoutState.transitionState is TransitionState.Idle &&
                        viewModel.isNotTransitioning
                }
            )
        ) {
            AlwaysDarkMode {
                BrightnessSliderContainer(
                    viewModel =
                        viewModel.containerViewModel.brightnessSliderViewModel,
                    containerColors =
                        ContainerColors(
                            Color.Transparent,
                            ContainerColors.defaultContainerColor,
                        ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    /** Control centre and Classic pad themselves, by A16's share of the panel's width. */
    @Composable
    private fun contentMargin(): Dp = if (viewModel.isAlphaLayout) 0.dp else qsHorizontalMargin()

    /** Native keeps its pencil by the tile grid's dots. A16 keeps it with these buttons. */
    @Composable
    private fun controlCentreEditAction(): FooterActionsButtonViewModel? {
        if (!viewModel.isAlphaLayout) return null
        val context = LocalContext.current
        val button =
            rememberViewModel("ControlCentre.edit") { viewModel.controlCentre.editButton.create() }
        if (!button.isEditButtonVisible) return null
        return remember(context, button) {
            FooterActionsButtonViewModel.EditActionViewModel(
                ContextThemeWrapper(context, R.style.Theme_SystemUI_QuickSettings)
            ) {
                if (viewModel.isQsFullyExpanded) button.onButtonClick()
            }
        }
    }

    @Composable
    private fun ContentScope.EditModeElement(
        animateItemBounds: Boolean,
        modifier: Modifier = Modifier,
    ) {
        // No need for top padding, the Scaffold inside takes care of the correct insets
        val horizontalPadding = QuickSettingsShade.Dimensions.HorizontalPadding
        val padded =
            modifier
                .fillMaxWidth()
                .padding(horizontal = { horizontalPadding.roundToPx() })
                .padding(top = { viewModel.qqsHeaderHeight })
        val editMode = viewModel.containerViewModel.editModeViewModel
        androidx.activity.compose.BackHandler { editMode.stopEditing() }
        DisposableEffect(Unit) { onDispose { editMode.stopEditing() } }
        Column(padded.fillMaxSize()) {
            if (viewModel.isAlphaLayout) {
                ControlCentreEditor(viewModel, animateItemBounds, Modifier.weight(1f))
            } else {
                DefaultQsEditor(viewModel, Modifier.weight(1f))
            }
        }
    }

    private fun Modifier.collapseExpandSemanticAction(label: String): Modifier {
        return viewModel.collapseExpandAccessibilityAction?.let {
            semantics {
                customActions =
                    listOf(
                        CustomAccessibilityAction(label) {
                            it.run()
                            true
                        }
                    )
            }
        } ?: this
    }

    private fun registerDumpable() {
        val instanceId = instanceProvider.getNextId()
        // Add an instanceId because the system may have more than 1 of these when re-inflating and
        // DumpManager doesn't like repeated identifiers. Also, put it first because DumpHandler
        // matches by end.
        val stringId = "$instanceId-QSFragmentCompose"
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.CREATED) {
                try {
                    dumpManager.registerNormalDumpable(stringId, this@QSFragmentCompose)
                    awaitCancellation()
                } finally {
                    dumpManager.unregisterDumpable(stringId)
                }
            }
        }
    }

    private val clipData
        get() = containerView?.clipData

    override fun dump(pw: PrintWriter, args: Array<out String>) {
        pw.asIndenting().run {
            printSection("NotificationScrimClippingParams") {
                println("isEnabled", clipData?.first)
                println("params", clipData?.second)
            }
            printSection("QQS positioning") {
                println("qqsHeight", "${headerHeight}px")
                println("qqsTop", "${headerTop}px")
                println("qqsBottom", "${headerBottom}px")
                println("qqsLeft", "${headerLeft}px")
                println("qqsPositionOnRoot", qqsPositionOnRoot)
                val rect = Rect()
                getHeaderBoundsOnScreen(rect)
                println("qqsPositionOnScreen", rect)
            }
            println("QQS visible", qqsVisible.value)
            println("bottom QS padding", bottomContentPadding)
            if (::viewModel.isInitialized) {
                printSection("View Model") { viewModel.dump(this@run, args) }
            }
        }
    }
}

private suspend inline fun <Listener : Any, Data> setListenerJob(
    listenerFlow: MutableStateFlow<Listener?>,
    dataFlow: Flow<Data>,
    crossinline onCollect: suspend Listener.(Data) -> Unit,
) {
    coroutineScope {
        try {
            listenerFlow.collectLatest { listenerOrNull ->
                listenerOrNull?.let { currentListener ->
                    launch {
                        // Called when editing mode changes
                        dataFlow.collect { currentListener.onCollect(it) }
                    }
                }
            }
            awaitCancellation()
        } finally {
            listenerFlow.value = null
        }
    }
}

private val instanceProvider =
    object {
        private var currentId = 0

        fun getNextId(): Int {
            return currentId++
        }
    }

object SceneKeys {
    val QuickQuickSettings = SceneKey("QuickQuickSettingsScene")
    val QuickSettings = SceneKey("QuickSettingsScene")
    val EditMode = SceneKey("EditModeScene")

    val TransitionState.Transition.debugName: String
        get() = "[from=${fromContent.debugName}, to=${toContent.debugName}]"

    fun QSFragmentComposeViewModel.QSExpansionState.toIdleSceneKey(): SceneKey {
        return when {
            progress < 0.5f -> QuickQuickSettings
            else -> QuickSettings
        }
    }

    val QqsTileElementMatcher =
        object : ElementMatcher {
            override fun matches(key: ElementKey, content: ContentKey): Boolean {
                return content == SceneKeys.QuickQuickSettings &&
                    Elements.TileElementMatcher.matches(key, content)
            }
        }
}

private suspend fun synchronizeQsState(
    state: MutableSceneTransitionLayoutState,
    editMode: Flow<Boolean>,
    expansion: Flow<Float>,
) {
    coroutineScope {
        val animationScope = this

        var currentTransition: ExpansionTransition? = null

        fun snapTo(scene: SceneKey) {
            state.snapTo(scene)
            currentTransition = null
        }

        editMode.combine(expansion, ::Pair).collectLatest { (editMode, progress) ->
            if (editMode && state.currentScene != SceneKeys.EditMode) {
                state.setTargetScene(SceneKeys.EditMode, animationScope)?.second?.join()
            } else if (!editMode && state.currentScene == SceneKeys.EditMode) {
                state.setTargetScene(SceneKeys.QuickSettings, animationScope)?.second?.join()
            }
            if (!editMode) {
                when (progress) {
                    0f -> snapTo(QuickQuickSettings)
                    1f -> snapTo(QuickSettings)
                    else -> {
                        val transition = currentTransition
                        if (transition != null) {
                            transition.progress = progress
                            return@collectLatest
                        }

                        val newTransition =
                            ExpansionTransition(progress).also { currentTransition = it }
                        state.startTransitionImmediately(
                            animationScope = animationScope,
                            transition = newTransition,
                        )
                    }
                }
            }
        }
    }
}

private class ExpansionTransition(currentProgress: Float) :
    TransitionState.Transition.ChangeScene(
        fromScene = QuickQuickSettings,
        toScene = QuickSettings,
    ) {
    override val currentScene: SceneKey
        get() {
            // This should return the logical scene. If the QS STLState is only driven by
            // synchronizeQSState() then it probably does not matter which one we return, this is
            // only used to compute the current user actions of a STL.
            return QuickQuickSettings
        }

    override var progress: Float by mutableFloatStateOf(currentProgress)

    override val progressVelocity: Float
        get() = 0f

    override val isInitiatedByUserInput: Boolean
        get() = true

    override val isUserInputOngoing: Boolean
        get() = true

    private val finishCompletable = CompletableDeferred<Unit>()

    override suspend fun run() {
        // This transition runs until it is interrupted by another one.
        finishCompletable.await()
    }

    override fun freezeAndAnimateToCurrentState() {
        finishCompletable.complete(Unit)
    }
}

private const val EDIT_MODE_TIME_MILLIS = 500

/**
 * Classic's notifications start under its footer. The buttons have the content's and the footer's
 * 8dp above them and the footer's 4dp below; this gives them the same room below.
 */
private val ShortPanelFooterBottomGap = 12.dp

/** The deck's bounds and corner radii in [FrameLayoutTouchPassthrough]'s coordinates. */
private data class DeckClip(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val topRadius: Int,
    val bottomRadius: Int,
)

/**
 * Performs different touch handling based on the state of the ComposeView:
 * * Ignore touches below the value returned by [clipData.second.top], when clipping is enabled, as
 *   per [clipData.first].
 * * Intercept touches that would overscroll QS forward and instead allow them to be used to close
 *   the shade.
 * * Ignore touches in [isInBottomReservedArea] (bottom area when editing). This allows the shade to
 *   close on bottom swipes when editing when using gesture nav.
 */
private class FrameLayoutTouchPassthrough(
    context: Context,
    private val canScrollQs: CanScrollQs,
    private val emitMotionEventForFalsing: () -> Unit,
    private val logBuffer: TableLogBuffer,
    private val backgroundDispatcher: CoroutineDispatcher,
    private val isInBottomReservedArea: (Float, Float) -> Boolean,
) : FrameLayout(context) {

    private val lastConfig = Configuration(context.resources.configuration)

    init {
        repeatWhenAttached {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launchTraced("FrameLayoutTouchPassthrough.logs", backgroundDispatcher) {
                    _clipData
                        .pairwise(initialValue = false to NotificationScrimClipParams())
                        .collect { (prev, new) ->
                            logBuffer.logDiffs(
                                columnPrefix = PREFIX_PARAMS,
                                prevVal = prev.second,
                                newVal = new.second,
                            )
                            if (prev.first != new.first) {
                                logBuffer.logChange(
                                    columnName = COL_CLIP_ENABLED,
                                    value = new.first,
                                    isInitial = false,
                                )
                            }
                        }
                }
            }
        }
    }

    private val currentClippingPath = Path()
    private val notifClipRect = android.graphics.RectF()
    private var hasNotifClip = false
    private var notifClipIsRect = false

    private val _clipData = MutableStateFlow(false to NotificationScrimClipParams())

    // [first] is enabled and [second] is the clipping params
    var clipData
        get() = _clipData.value
        set(value) {
            if (_clipData.value != value) {
                _clipData.value = value
                dirtyClipData = true
                invalidate()
            }
        }

    var qsVisible: Boolean = false
        set(value) {
            if (value != field) {
                field = value
                invalidate()
            }
        }

    /** The deck behind Quick Settings, whose round corners the clip cuts out with the rest. */
    var deckClip: DeckClip? = null
        set(value) {
            if (value != field) {
                field = value
                dirtyClipData = true
                invalidate()
            }
        }

    /** The editor covers the whole panel rather than sitting in the deck, so nothing cuts it. */
    var deckClipEnabled = true
        set(value) {
            if (value != field) {
                field = value
                dirtyClipData = true
                invalidate()
            }
        }

    private val deckShapePath = Path()
    private val deckBottomLeftCorner = Path()
    private val deckBottomRightCorner = Path()
    private val deckRadii = FloatArray(8)
    private var hasDeckClip = false
    private var hasDeckBottomCorners = false

    private var dirtyClipData = false

    private val clipEnabled
        get() = clipData.first

    private val clipParams
        get() = clipData.second

    private fun updateClippingPath() {
        hasNotifClip = false
        notifClipIsRect = false
        hasDeckClip = false
        hasDeckBottomCorners = false
        val (clipEnabled, clipParams) = clipData
        if (clipEnabled) {
            val right = (width + clipParams.rightInset).toFloat()
            val left = -clipParams.leftInset.toFloat()
            val top = clipParams.top.toFloat()
            val bottom = clipParams.bottom.toFloat()
            if (right > left && bottom > top) {
                hasNotifClip = true
                if (clipParams.radius <= 0) {
                    notifClipIsRect = true
                    notifClipRect.set(left, top, right, bottom)
                } else {
                    currentClippingPath.rewind()
                    currentClippingPath.addRoundRect(
                        left,
                        top,
                        right,
                        bottom,
                        clipParams.radius.toFloat(),
                        clipParams.radius.toFloat(),
                        Path.Direction.CW,
                    )
                }
            }
            val deck = deckClip?.takeIf { deckClipEnabled }
            if (deck != null && deck.right > deck.left && deck.bottom > deck.top) {
                val deckLeft = deck.left.toFloat()
                val deckTop = deck.top.toFloat()
                val deckRight = deck.right.toFloat()
                val deckBottom = deck.bottom.toFloat()
                val topRadius = deck.topRadius.toFloat()
                val bottomRadius = deck.bottomRadius.toFloat()
                // Keep each clip as a pure rect or RRect so Skia applies it analytically on the
                // GPU instead of building a combined Path.Op mask uploaded to the GPU per draw.
                if (clipParams.top <= deck.bottom) {
                    deckRadii.fill(topRadius, 0, 4)
                    deckRadii.fill(bottomRadius, 4, 8)
                    deckShapePath.rewind()
                    deckShapePath.addRoundRect(
                        deckLeft,
                        deckTop,
                        deckRight,
                        deckBottom,
                        deckRadii,
                        Path.Direction.CW,
                    )
                    hasDeckClip = true
                } else {
                    // When the page-dots cradle extends below deck.bottom into clipParams.top, keep
                    // the top corners as an analytic RRect clip and clip out only the two small
                    // bottom corner spandrels so unrelated tiles stay unmasked.
                    if (topRadius > 0f) {
                        deckRadii.fill(topRadius, 0, 4)
                        deckRadii.fill(0f, 4, 8)
                        deckShapePath.rewind()
                        deckShapePath.addRoundRect(
                            deckLeft,
                            deckTop,
                            deckRight,
                            top,
                            deckRadii,
                            Path.Direction.CW,
                        )
                        hasDeckClip = true
                    }
                    val r = minOf(bottomRadius, (deckRight - deckLeft) / 2f, deckBottom - deckTop)
                    if (r > 0f) {
                        deckBottomLeftCorner.rewind()
                        deckBottomLeftCorner.moveTo(deckLeft, deckBottom)
                        deckBottomLeftCorner.lineTo(deckLeft, deckBottom - r)
                        deckBottomLeftCorner.arcTo(
                            deckLeft,
                            deckBottom - 2f * r,
                            deckLeft + 2f * r,
                            deckBottom,
                            180f,
                            -90f,
                            false,
                        )
                        deckBottomLeftCorner.close()

                        deckBottomRightCorner.rewind()
                        deckBottomRightCorner.moveTo(deckRight, deckBottom)
                        deckBottomRightCorner.lineTo(deckRight - r, deckBottom)
                        deckBottomRightCorner.arcTo(
                            deckRight - 2f * r,
                            deckBottom - 2f * r,
                            deckRight,
                            deckBottom,
                            90f,
                            -90f,
                            false,
                        )
                        deckBottomRightCorner.close()
                        hasDeckBottomCorners = true
                    }
                }
            }
        }
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (dirtyClipData) {
            dirtyClipData = false
            updateClippingPath()
        }
        if (hasNotifClip || hasDeckClip || hasDeckBottomCorners) {
            canvas.translate(0f, -translationY)
            if (hasNotifClip) {
                if (notifClipIsRect) {
                    canvas.clipOutRect(notifClipRect)
                } else {
                    canvas.clipOutPath(currentClippingPath)
                }
            }
            if (hasDeckClip) {
                canvas.clipPath(deckShapePath)
            }
            if (hasDeckBottomCorners) {
                canvas.clipOutPath(deckBottomLeftCorner)
                canvas.clipOutPath(deckBottomRightCorner)
            }
            canvas.translate(0f, translationY)
        }
        if (qsVisible) {
            // If QS should not be visible, there's no need to draw this tree at all. We do this
            // in the view (instead of in compose) so it's completely synchronized with the clip.
            // As this FrameLayout doesn't have any content, and the ComposeView is the only child,
            // this is equivalent to blocking the draw in `drawChild`.
            super.dispatchDraw(canvas)
        }
    }

    override fun isTransformedTouchPointInView(
        x: Float,
        y: Float,
        child: View?,
        outLocalPoint: PointF?,
    ): Boolean {
        return if (clipEnabled && y + translationY > clipParams.top) {
            false
        } else if (isInBottomReservedArea(x, y)) { // no translation as it's relative to root
            false
        } else {
            super.isTransformedTouchPointInView(x, y, child, outLocalPoint)
        }
    }

    val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    var downY = 0f
    var downX = 0f
    var preventingIntercept = false

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        when (action) {
            MotionEvent.ACTION_DOWN -> {
                preventingIntercept = false
                if (canScrollQs.forward()) {
                    // If we can scroll down, make sure we're not intercepted by the parent
                    preventingIntercept = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                } else if (!canScrollQs.backward()) {
                    // Don't pass on the touch to the view, because scrolling will unconditionally
                    // disallow interception even if we can't scroll.
                    // if a user can't scroll at all, we should never listen to the touch.
                    return false
                }
            }
            MotionEvent.ACTION_UP -> {
                if (preventingIntercept) {
                    emitMotionEventForFalsing()
                }
            }
        }
        return super.onTouchEvent(event)
    }

    override fun dispatchConfigurationChanged(newConfig: Configuration) {
        if (lastConfig.updateFrom(newConfig) != 0) {
            super.dispatchConfigurationChanged(newConfig)
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        // If there's a touch on this view and we can scroll down, we don't want to be intercepted
        val action = ev.actionMasked

        when (action) {
            MotionEvent.ACTION_DOWN -> {
                preventingIntercept = false
                // If we can scroll down, make sure none of our parents intercepts us.
                if (canScrollQs.forward()) {
                    preventingIntercept = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                downY = ev.y
                downX = ev.x
            }

            MotionEvent.ACTION_MOVE -> {
                val y = ev.y
                val x = ev.x
                val yDiff = y - downY
                val xDiff = x - downX
                val collapsing = yDiff < -touchSlop && !canScrollQs.forward()
                val vertical = Math.abs(xDiff) < Math.abs(yDiff)
                if (collapsing && vertical) {
                    return true
                }
            }
        }
        return super.onInterceptTouchEvent(ev)
    }

    private companion object {
        const val COL_CLIP_ENABLED = "enabled"
        const val PREFIX_PARAMS = "params"
    }
}

private interface CanScrollQs {
    fun forward(): Boolean

    fun backward(): Boolean
}

@Composable
private fun ContentScope.MediaObject(
    mediaHost: MediaHost,
    modifier: Modifier = Modifier,
    mediaViewModelFactory: MediaViewModel.Factory,
    mediaPresentationStyle: MediaPresentationStyle,
    onSwipeToDismiss: () -> Unit,
    behavior: MediaUiBehavior,
    visible: () -> Boolean,
    location: Media.Location,
    expansion: () -> Float,
) {
    if (MediaControlsInComposeFlag.isEnabled) {
        Element(
            key = Media.Elements.MediaCarousel,
            modifier =
                modifier.thenIf(mediaPresentationStyle == MediaPresentationStyle.Compressed) {
                    Modifier.height {
                        lerp(Media.COMPRESSED_HEIGHT, Media.DEFAULT_HEIGHT, expansion()).roundToPx()
                    }
                },
        ) {
            Media(
                viewModelFactory = mediaViewModelFactory,
                presentationStyle = mediaPresentationStyle,
                behavior = behavior,
                onDismissed = onSwipeToDismiss,
                modifier = Modifier,
                visible = visible,
                location = location,
                expansion = expansion,
            )
        }
    } else {
        Box {
            AndroidView(
                modifier = modifier,
                factory = {
                    mediaHost.hostView.apply {
                        layoutParams =
                            FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.WRAP_CONTENT,
                            )
                    }
                },
                onReset = {},
            )
        }
    }
}

@Composable
@VisibleForTesting
fun QuickQuickSettingsLayout(
    brightness: @Composable () -> Unit,
    tiles: @Composable () -> Unit,
    media: @Composable () -> Unit,
    mediaInRow: Boolean,
) {
    val brightnessSettings = rememberQsBrightnessSettings()
    val sliderAtTop = brightnessSettings.sliderAtTop
    val showSlider = brightnessSettings.showSlider

    Column(verticalArrangement = spacedBy(dimensionResource(R.dimen.qs_tile_margin_vertical))) {
        if (showSlider == 2 && sliderAtTop) {
            brightness()
        }

        if (mediaInRow) {
            Row(
                horizontalArrangement = spacedBy(QuickSettingsShade.Dimensions.HorizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) { tiles() }
                Box(modifier = Modifier.weight(1f)) { media() }
            }
        } else {
            tiles()
            media()
        }

        if (showSlider == 2 && !sliderAtTop) {
            brightness()
        }
    }
}

/** [brightness] is nullable as it might not be there (e.g. on connected displays). */
@Composable
@VisibleForTesting
fun QuickSettingsLayout(
    brightness: @Composable () -> Unit,
    tiles: @Composable () -> Unit,
    media: @Composable () -> Unit,
    mediaInRow: Boolean,
) {
    val brightnessSettings = rememberQsBrightnessSettings()
    val sliderAtTop = brightnessSettings.sliderAtTop
    val showSlider = brightnessSettings.showSlider

    Column(
        verticalArrangement = spacedBy(dimensionResource(R.dimen.qs_tile_margin_vertical)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (showSlider != 0 && sliderAtTop) {
            brightness()
        }

        if (mediaInRow) {
            Row(
                horizontalArrangement = spacedBy(QuickSettingsShade.Dimensions.HorizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) { tiles() }
                Box(modifier = Modifier.weight(1f)) { media() }
            }
        } else {
            tiles()
            if (showSlider != 0 && !sliderAtTop) {
                brightness()
            }
            media()
        }
    }
}

private object ResIdTags {
    const val quickSettingsPanel = "quick_settings_panel"
    const val quickQsPanel = "quick_qs_panel"
    const val qsScroll = "expanded_qs_scroll_view"
    const val qsFooterActions = "qs_footer_actions"
}

@Composable private fun qsHorizontalMargin() = dimensionResource(id = R.dimen.qs_horizontal_margin)

@Composable
private fun interactionsConfig() =
    InteractionsConfig(
        hoverOverlayColor = MaterialTheme.colorScheme.onSurface,
        hoverOverlayAlpha = 0.11f,
        pressedOverlayColor = MaterialTheme.colorScheme.onSurface,
        pressedOverlayAlpha = 0.15f,
        // we are OK using this as our content is clipped and all corner radius are larger than this
        surfaceCornerRadius = 16.dp,
    )

/**
 * Forces the configuration and themes to be dark theme. This is needed in order to have
 * [colorResource] retrieve the dark mode colors.
 *
 * This should be removed when [notificationShadeBlur] is removed
 */
@Composable
private fun AlwaysDarkMode(content: @Composable () -> Unit) {
    if (notificationShadeBlur()) {
        content()
    } else {
        val currentConfig = LocalConfiguration.current
        val darkConfig =
            Configuration(currentConfig).apply {
                uiMode =
                    (uiMode and (Configuration.UI_MODE_NIGHT_MASK.inv())) or
                        Configuration.UI_MODE_NIGHT_YES
            }
        val newContext = LocalContext.current.createConfigurationContext(darkConfig)
        CompositionLocalProvider(
            LocalConfiguration provides darkConfig,
            LocalContext provides newContext,
        ) {
            content()
        }
    }
}

@Composable
internal fun rememberQsBrightnessSettings(
    userId: Int = UserHandle.USER_CURRENT,
): QsBrightnessSettings {
    val context = LocalContext.current
    val cr = remember { context.contentResolver }

    fun readCurrent(): QsBrightnessSettings {
        val position = runCatching {
            Settings.Secure.getIntForUser(
                cr, Settings.Secure.QS_BRIGHTNESS_SLIDER_POSITION,
                0, userId
            )
        }.getOrElse { 0 }

        val showSliderValue = runCatching {
            Settings.Secure.getIntForUser(
                cr, Settings.Secure.QS_SHOW_BRIGHTNESS_SLIDER,
                1, userId
            )
        }.getOrElse { 1 }

        val showAutoValue = runCatching {
            Settings.Secure.getIntForUser(
                cr, Settings.Secure.QS_SHOW_AUTO_BRIGHTNESS,
                1, userId
            )
        }.getOrElse { 1 }

        return QsBrightnessSettings(
            sliderAtTop = position == 0,
            showSlider = showSliderValue,
            showAutoBrightness = showAutoValue != 0,
        )
    }

    var state by remember(userId) {
        mutableStateOf(readCurrent())
    }

    DisposableEffect(userId) {
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                context.mainExecutor.execute {
                    state = readCurrent()
                }
            }
        }
        val userSwitchReceiver =
            object : android.content.BroadcastReceiver() {
                override fun onReceive(c: android.content.Context?, intent: android.content.Intent?) {
                    context.mainExecutor.execute {
                        state = readCurrent()
                    }
                }
            }

        cr.registerContentObserver(
            Settings.Secure.getUriFor(Settings.Secure.QS_BRIGHTNESS_SLIDER_POSITION),
            false, observer, UserHandle.USER_ALL
        )
        cr.registerContentObserver(
            Settings.Secure.getUriFor(Settings.Secure.QS_SHOW_BRIGHTNESS_SLIDER),
            false, observer, UserHandle.USER_ALL
        )
        cr.registerContentObserver(
            Settings.Secure.getUriFor(Settings.Secure.QS_SHOW_AUTO_BRIGHTNESS),
            false, observer, UserHandle.USER_ALL
        )
        context.registerReceiverAsUser(
            userSwitchReceiver,
            UserHandle.ALL,
            android.content.IntentFilter(android.content.Intent.ACTION_USER_SWITCHED),
            null,
            null,
        )

        onDispose {
            cr.unregisterContentObserver(observer)
            context.unregisterReceiver(userSwitchReceiver)
        }
    }

    return state
}

internal data class QsBrightnessSettings(
    val sliderAtTop: Boolean,
    val showSlider: Int,
    val showAutoBrightness: Boolean,
)
