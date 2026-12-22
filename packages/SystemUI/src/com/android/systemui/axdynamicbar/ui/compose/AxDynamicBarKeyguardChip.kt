@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.android.systemui.axdynamicbar.ui.compose

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.android.systemui.axdynamicbar.shared.*
import com.android.systemui.axdynamicbar.ui.AxDynamicBarChipViewModel
import kotlinx.coroutines.delay

@Composable
fun AxDynamicBarKeyguardChip(
    viewModel: AxDynamicBarChipViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.chipState.collectAsStateWithLifecycle()
    val laneInputs by viewModel.keyguardLaneInputs.collectAsStateWithLifecycle()
    val isOnKeyguard by viewModel.isOnKeyguard.collectAsStateWithLifecycle()
    val isEnabled by viewModel.isEnabled.collectAsStateWithLifecycle()
    val isKeyguardEnabled by viewModel.isKeyguardEnabled.collectAsStateWithLifecycle()
    val isKeyguardExpanded by viewModel.isKeyguardExpanded.collectAsStateWithLifecycle()
    val isEventExpanded by viewModel.isEventExpanded.collectAsStateWithLifecycle()
    val isOccupied by viewModel.keyguardExpansion.isOccupied.collectAsStateWithLifecycle()
    val heldEvent by viewModel.keyguardExpansion.heldEvent.collectAsStateWithLifecycle()
    val lockscreenMediaStyle by viewModel.lockscreenMediaStyle.collectAsStateWithLifecycle()
    val batteryString by viewModel.batteryString.collectAsStateWithLifecycle()
    val isBatteryExpanded by
        viewModel.keyguardExpansion.isBatteryExpanded.collectAsStateWithLifecycle()
    val chargingEvent by viewModel.chargingEvent.collectAsStateWithLifecycle()

    val motionScheme = MaterialTheme.motionScheme
    val pile = remember { NowBarPile() }
    LaunchedEffect(isOnKeyguard) { if (!isOnKeyguard) pile.clear() }

    Box(modifier = modifier) {

        val expandedVisibleState = remember { MutableTransitionState(false) }
        expandedVisibleState.targetState = isEventExpanded && heldEvent != null
        LaunchedEffect(expandedVisibleState.isIdle, expandedVisibleState.currentState, isOccupied) {
            if (expandedVisibleState.isIdle && !expandedVisibleState.currentState && !isOccupied) {
                viewModel.keyguardExpansion.notifyCollapseSettled()
            }
        }
        AnimatedVisibility(
            visibleState = expandedVisibleState,
            enter = fadeIn(motionScheme.defaultEffectsSpec()),
            exit = fadeOut(tween(durationMillis = 250)),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center),
        ) {
            heldEvent?.let { event ->
                KeyguardExpandedContent(
                    event = event,
                    allEvents = state?.allEvents ?: emptyList(),
                    interactor = viewModel.interactor,
                    onCollapse = { viewModel.keyguardExpansion.collapse() },
                    hapticsViewModelFactory = viewModel.interactor.sliderHapticsViewModelFactory,
                    lockscreenMediaStyle = lockscreenMediaStyle,
                )
            }
        }

        val batteryVisibleState = remember { MutableTransitionState(false) }
        batteryVisibleState.targetState = isBatteryExpanded && chargingEvent != null
        LaunchedEffect(batteryVisibleState.isIdle, batteryVisibleState.currentState, isOccupied) {
            if (batteryVisibleState.isIdle && !batteryVisibleState.currentState && !isOccupied) {
                viewModel.keyguardExpansion.notifyCollapseSettled()
            }
        }
        AnimatedVisibility(
            visibleState = batteryVisibleState,
            enter = fadeIn(motionScheme.defaultEffectsSpec()),
            exit = fadeOut(tween(durationMillis = 250)),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center),
        ) {
            chargingEvent?.let {
                KeyguardBatteryPanel(
                    event = it,
                    interactor = viewModel.interactor,
                    onCollapse = { viewModel.keyguardExpansion.collapse() },
                    onDismiss = { viewModel.dismissBattery() },
                )
            }
        }

        val laneVisible =
            isOnKeyguard && isEnabled && isKeyguardEnabled && !isKeyguardExpanded &&
                laneInputs.hasContent
        AnimatedVisibility(
            visible = laneVisible,
            enter = fadeIn(tween(durationMillis = 200, delayMillis = 300)) +
                scaleIn(
                    initialScale = 0.9f,
                    animationSpec = tween(durationMillis = 200, delayMillis = 300),
                ),
            // Leaves in the same frame occupancy flips. The keyguard section swaps the host view
            // to card layout params right then, and this lane is BottomCenter inside it, so
            // anything still animating out is dragged from the shortcut row up to the card's
            // bottom edge — 16dp above the fingerprint. The enter delay above is the other half
            // of the same collision, and the card growing in covers the pop.
            exit = ExitTransition.None,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            CompositionLocalProvider(
                LocalTapGate provides viewModel.interactor::acceptKeyguardTap
            ) {
                KeyguardNowBar(laneInputs, pile, viewModel, batteryString)
            }
        }
    }
}
