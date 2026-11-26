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

package com.android.systemui.volume.dialog.sliders.ui

import android.view.View
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.theme.PlatformTheme
import com.android.systemui.common.ui.compose.AlphaContainedThumb
import com.android.systemui.common.ui.compose.AlphaQsScope
import com.android.systemui.common.ui.compose.ControlBarIcon
import com.android.systemui.common.ui.compose.ControlThumbIcon
import com.android.systemui.common.ui.compose.Icon
import com.android.systemui.common.ui.compose.alphaSliderStyle
import com.android.systemui.common.ui.compose.alphaSliderThumb
import com.android.systemui.common.ui.compose.handleSize
import com.android.systemui.common.ui.compose.hasBarIcon
import com.android.systemui.common.ui.compose.hasControlIcons
import com.android.systemui.common.ui.compose.hasThumbIcon
import com.android.systemui.haptics.slider.SliderHapticFeedbackFilter
import com.android.systemui.haptics.slider.compose.ui.SliderHapticsViewModel
import com.android.systemui.res.R
import com.android.systemui.volume.dialog.domain.interactor.ExpandedAudioTileDetailsFeatureInteractor
import com.android.systemui.volume.dialog.sliders.dagger.VolumeDialogSliderScope
import com.android.systemui.volume.dialog.sliders.ui.compose.SliderTrack
import com.android.systemui.volume.dialog.sliders.ui.compose.VolumeDialogStreamBlock
import com.android.systemui.volume.dialog.sliders.ui.compose.VolumeWheel
import com.android.systemui.volume.dialog.sliders.ui.compose.VolumeWheelReadout
import com.android.systemui.volume.dialog.sliders.ui.viewmodel.VolumeDialogOverscrollViewModel
import com.android.systemui.volume.dialog.sliders.ui.viewmodel.VolumeDialogSliderViewModel
import com.android.systemui.volume.haptics.ui.VolumeHapticsConfigsProvider
import com.android.systemui.volume.ui.compose.slider.AccessibilityParams
import com.android.systemui.volume.ui.compose.slider.Haptics
import com.android.systemui.volume.ui.compose.slider.Slider
import com.android.systemui.volume.ui.compose.slider.SliderIcon
import javax.inject.Inject
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive

@VolumeDialogSliderScope
class VolumeDialogSliderViewBinder
@Inject
constructor(
    private val viewModel: VolumeDialogSliderViewModel,
    private val overscrollViewModel: VolumeDialogOverscrollViewModel,
    private val hapticsViewModelFactory: SliderHapticsViewModel.Factory,
    private val expandedAudioTileDetailsFeatureInteractor: ExpandedAudioTileDetailsFeatureInteractor,
) {
    /**
     * [streamBlock], when the layout has one, names the slider's stream beside it. With
     * [wheelReadout] the slider is the Spine & wheel layout's wheel, and the readout shows its
     * level on the spine.
     */
    fun bind(view: View, streamBlock: ComposeView? = null, wheelReadout: ComposeView? = null) {
        // Use horizontal volume dialog if the audio tile details view is enabled
        val isVolumeDialogVertical = !expandedAudioTileDetailsFeatureInteractor.isEnabled()
        val sliderComposeViewId =
            if (isVolumeDialogVertical) {
                R.id.volume_dialog_slider
            } else {
                R.id.volume_dialog_slider_horizontal
            }
        val sliderComposeView: ComposeView = view.requireViewById(sliderComposeViewId)
        if (wheelReadout != null) {
            sliderComposeView.setContent {
                PlatformTheme { AlphaQsScope { VolumeWheel(viewModel, hapticsViewModelFactory) } }
            }
            wheelReadout.setContent { PlatformTheme { VolumeWheelReadout(viewModel) } }
            return
        }
        sliderComposeView.setContent {
            PlatformTheme {
                AlphaQsScope {
                    VolumeDialogSlider(
                        viewModel = viewModel,
                        overscrollViewModel = overscrollViewModel,
                        hapticsViewModelFactory = hapticsViewModelFactory,
                        isVolumeDialogVertical = isVolumeDialogVertical,
                        // The block shows the stream's icon upright; on a leaning slider it would tilt.
                        showIcons = streamBlock == null,
                    )
                }
            }
        }
        streamBlock?.setContent {
            PlatformTheme { AlphaQsScope { VolumeDialogStreamBlock(viewModel) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun VolumeDialogSlider(
    viewModel: VolumeDialogSliderViewModel,
    overscrollViewModel: VolumeDialogOverscrollViewModel,
    hapticsViewModelFactory: SliderHapticsViewModel.Factory,
    isVolumeDialogVertical: Boolean,
    showIcons: Boolean,
    modifier: Modifier = Modifier,
    dimensions: VolumeSliderDimensions =
        if (isVolumeDialogVertical) {
            VolumeSliderDimensions.Vertical
        } else {
            VolumeSliderDimensions.Horizontal
        },
    /** Draws no thumb: the style's track alone shows the level. */
    thumbless: Boolean = false,
    /** The track's corner for an object that is more than a slider track; null for the style's. */
    trackCorner: Dp? = null,
    /** Drawn over the track, with the level as a fraction and the colours that ink the track. */
    trackOverlay: (@Composable BoxScope.(fraction: () -> Float, colors: SliderColors) -> Unit)? =
        null,
) {
    val style = alphaSliderStyle()
    val colors =
        style.foregroundColors(
            // Stock keeps AOSP's upright inks; a style inks its lit part as the horizontal dialog.
            if (isVolumeDialogVertical && !booleanResource(R.bool.alpha_style_applied)) {
                SliderDefaults.colors(
                    activeTickColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    disabledActiveTickColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    disabledInactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            } else {
                SliderDefaults.colors(
                    activeTickColor = MaterialTheme.colorScheme.onPrimary,
                    inactiveTickColor = MaterialTheme.colorScheme.onSurface,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    disabledActiveTickColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    disabledInactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            }
        )
    val customIcons = showIcons && style.catalog.hasControlIcons()
    if (customIcons) style.catalog?.useControlIcons()
    val thumbSlot =
        if (thumbless) DpSize.Zero else DpSize(dimensions.thumbWidth, dimensions.thumbHeight)
    val thumbSize =
        if (thumbless) DpSize.Zero
        else style.handleSize(thumbSlot, dimensions.trackSize, isVolumeDialogVertical)
    // A lens or a dial stays inside the track: M3 lays out AOSP's slot, and the handle shifts.
    // The horizontal dialog runs its values in reverse, and keeps M3's own layout.
    val contained = !thumbless && style.catalog?.contained == true && isVolumeDialogVertical
    var trackLength by remember { mutableIntStateOf(0) }
    val collectedSliderStateModel by viewModel.state.collectAsStateWithLifecycle(null)
    val sliderStateModel = collectedSliderStateModel ?: return
    val controlIcon: @Composable (Modifier, Color) -> Unit = { iconModifier, ink ->
        Icon(icon = sliderStateModel.icon, tint = ink, modifier = iconModifier)
    }
    val interactionSource = remember { MutableInteractionSource() }

    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect {
            when (it) {
                is DragInteraction.Start -> viewModel.onSliderDragStarted()
                is DragInteraction.Cancel -> viewModel.onSliderDragFinished()
                is DragInteraction.Stop -> viewModel.onSliderDragFinished()
            }
        }
    }

    Slider(
        value = sliderStateModel.value,
        valueRange = sliderStateModel.valueRange,
        onValueChanged = { value ->
            overscrollViewModel.setSlider(
                value = value,
                min = sliderStateModel.valueRange.start,
                max = sliderStateModel.valueRange.endInclusive,
            )
            viewModel.setStreamVolume(value, true)
        },
        onValueChangeFinished = { viewModel.onSliderChangeFinished(it) },
        isEnabled = !sliderStateModel.isDisabled,
        isReverseDirection = true,
        isVertical = isVolumeDialogVertical,
        isRelativeDrag = thumbless,
        colors = colors,
        interactionSource = interactionSource,
        haptics =
            Haptics.Enabled(
                hapticsViewModelFactory = hapticsViewModelFactory,
                hapticConfigs =
                    VolumeHapticsConfigsProvider.continuousConfigs(SliderHapticFeedbackFilter()),
                orientation =
                    if (isVolumeDialogVertical) {
                        Orientation.Vertical
                    } else {
                        Orientation.Horizontal
                    },
            ),
        stepDistance = 1f,
        track = { sliderState ->
            Box {
                SliderTrack(
                    sliderState,
                    colors = colors,
                    isEnabled = !sliderStateModel.isDisabled,
                    isVertical = isVolumeDialogVertical,
                    modifier =
                        Modifier.onSizeChanged {
                            trackLength = if (isVolumeDialogVertical) it.height else it.width
                        },
                    handleInset =
                        if (contained) (thumbSize.height - thumbSlot.height) / 2 else 0.dp,
                    thumbless = thumbless,
                    catalogCorner = trackCorner,
                    style = style,
                    activeTrackEndIcon =
                        if (customIcons || !showIcons) null
                        else
                            { iconsState ->
                                SliderIcon(
                                    icon = {
                                        Icon(
                                            icon = sliderStateModel.icon,
                                            tint = null,
                                            modifier = Modifier.size(dimensions.iconSize),
                                        )
                                    },
                                    isVisible = !iconsState.isInactiveTrackEndIconVisible,
                                )
                            },
                    inactiveTrackEndIcon =
                        if (customIcons || !showIcons) null
                        else
                            { iconsState ->
                                SliderIcon(
                                    icon = {
                                        Icon(
                                            icon = sliderStateModel.icon,
                                            tint = null,
                                            modifier = Modifier.size(dimensions.iconSize),
                                        )
                                    },
                                    isVisible = iconsState.isInactiveTrackEndIconVisible,
                                )
                            },
                    trackSize = dimensions.trackSize,
                    trackCornerSize = trackCorner ?: style.trackCorner(dimensions.trackSize),
                )
                if (showIcons && style.catalog.hasBarIcon())
                    ControlBarIcon(
                        { sliderState.coercedValueAsFraction },
                        isVolumeDialogVertical,
                        !sliderStateModel.isDisabled,
                        Modifier.matchParentSize(),
                        controlIcon,
                    )
                trackOverlay?.invoke(this, { sliderState.coercedValueAsFraction }, colors)
            }
        },
        thumb = { sliderState, interactions ->
            if (thumbless) Spacer(Modifier.size(0.dp))
            else if (contained)
                AlphaContainedThumb(
                    style,
                    thumbSlot,
                    thumbSize,
                    colors,
                    interactions,
                    !sliderStateModel.isDisabled,
                    vertical = true,
                    trackLength = { trackLength },
                    position = { trackLength * (1 - sliderState.coercedValueAsFraction) },
                ) {
                    if (showIcons && style.catalog.hasThumbIcon())
                        ControlThumbIcon(
                            style.catalog!!.design,
                            dimensions.trackSize,
                            !sliderStateModel.isDisabled,
                            controlIcon,
                        )
                }
            else SliderDefaults.Thumb(
                sliderState = sliderState,
                interactionSource = interactions,
                enabled = !sliderStateModel.isDisabled,
                colors = style.thumbColors(colors, thumbSize),
                thumbSize = thumbSize,
                modifier =
                    Modifier.alphaSliderThumb(
                        style,
                        thumbSize,
                        colors,
                        interactions,
                        !sliderStateModel.isDisabled,
                        isVolumeDialogVertical,
                    ),
            )
        },
        accessibilityParams = AccessibilityParams(contentDescription = sliderStateModel.label),
        modifier =
            modifier.pointerInput(Unit) {
                coroutineScope {
                    val currentContext = currentCoroutineContext()
                    awaitPointerEventScope {
                        while (currentContext.isActive) {
                            viewModel.onTouchEvent(awaitPointerEvent())
                        }
                    }
                }
            },
    )
}

data class VolumeSliderDimensions(
    val iconSize: Dp,
    val thumbHeight: Dp,
    val thumbWidth: Dp,
    val trackSize: Dp,
) {
    companion object {
        val Vertical =
            VolumeSliderDimensions(
                iconSize = 20.dp,
                thumbWidth = 52.dp,
                thumbHeight = 4.dp,
                trackSize = 40.dp,
            )

        val Horizontal =
            VolumeSliderDimensions(
                iconSize = 24.dp,
                thumbHeight = 40.dp,
                thumbWidth = 3.dp,
                trackSize = 32.dp,
            )
    }
}
