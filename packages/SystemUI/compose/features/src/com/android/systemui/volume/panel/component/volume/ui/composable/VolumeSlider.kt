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

package com.android.systemui.volume.panel.component.volume.ui.composable

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon as MaterialIcon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.android.compose.PlatformSliderColors
import com.android.systemui.common.shared.colors.SystemUISliderColors
import com.android.systemui.common.ui.compose.AlphaContainedThumb
import com.android.systemui.common.ui.compose.ControlBarIcon
import com.android.systemui.common.ui.compose.ControlThumbIcon
import com.android.systemui.common.ui.compose.Icon
import com.android.systemui.common.ui.compose.alphaSliderStyle
import com.android.systemui.common.ui.compose.alphaSliderThumb
import com.android.systemui.common.ui.compose.alphaSystemSlider
import com.android.systemui.common.ui.compose.handleSize
import com.android.systemui.common.ui.compose.hasBarIcon
import com.android.systemui.common.ui.compose.hasControlIcons
import com.android.systemui.common.ui.compose.hasThumbIcon
import com.android.systemui.compose.modifiers.sysuiResTag
import com.android.systemui.haptics.slider.compose.ui.SliderHapticsViewModel
import com.android.systemui.qs.ui.compose.borderOnFocus
import com.android.systemui.res.R
import com.android.systemui.volume.dialog.sliders.ui.compose.SliderTrack
import com.android.systemui.volume.haptics.ui.VolumeHapticsConfigsProvider
import com.android.systemui.volume.panel.component.volume.slider.ui.viewmodel.SliderState
import com.android.systemui.volume.ui.compose.slider.AccessibilityParams
import com.android.systemui.volume.ui.compose.slider.Haptics
import com.android.systemui.volume.ui.compose.slider.Slider
import com.android.systemui.volume.ui.compose.slider.SliderIcon
import com.google.common.annotations.VisibleForTesting

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VolumeSlider(
    state: SliderState,
    onValueChange: (newValue: Float) -> Unit,
    onIconTapped: () -> Unit,
    sliderColors: PlatformSliderColors,
    modifier: Modifier = Modifier,
    hapticsViewModelFactory: SliderHapticsViewModel.Factory?,
    onValueChangeFinished: (() -> Unit)? = null,
    button: (@Composable RowScope.() -> Unit)? = null,
    showLabel: Boolean = true,
    dimensions: VolumeSliderDimensions = VolumeSliderDimensions.Defaults,
    materialSliderColors: SliderColors = SystemUISliderColors.Defaults,
    /** The QS style's slider, as in the QS shade; otherwise the system slider of the volume sheet. */
    qs: Boolean = false,
) {
    val style = alphaSliderStyle(qs)
    // The sheet draws the system slider at Settings size, with the stream's icon beside it.
    val system = if (qs) null else alphaSystemSlider()
    val resolvedColors = style.foregroundColors(materialSliderColors)
    val thumbSlot = DpSize(dimensions.thumbWidth, dimensions.thumbHeight)
    val thumbSize = style.handleSize(thumbSlot, dimensions.trackHeight)
    val customIcons = system == null && style.catalog.hasControlIcons()
    if (customIcons) style.catalog?.useControlIcons()
    // A lens or a dial stays inside the track: M3 lays out AOSP's slot, and the handle shifts.
    val contained = system == null && style.catalog?.contained == true
    var trackLength by remember { mutableIntStateOf(0) }
    // A design that places its own icon takes none at the track's ends.
    val trackIcon = state.icon.takeUnless { customIcons }
    Column(
        modifier =
            modifier
                .borderOnFocus(
                    color = MaterialTheme.colorScheme.secondary,
                    cornerSize = CornerSize(style.trackCorner(dimensions.trackHeight)),
                )
                .animateContentSize()
    ) {
        if (showLabel) {
            Text(
                text = state.label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = dimensions.verticalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state is SliderState.Empty) {
                // reserve the space for the slider to avoid excess resizing
                Spacer(modifier = Modifier.weight(1f).height(dimensions.thumbHeight))
            } else {
                Slider(
                    value = state.value,
                    valueRange = state.valueRange,
                    onValueChanged = onValueChange,
                    onValueChangeFinished = { onValueChangeFinished?.invoke() },
                    colors = system?.colors ?: resolvedColors,
                    isEnabled = state.isEnabled,
                    stepDistance = state.step,
                    accessibilityParams =
                        AccessibilityParams(
                            contentDescription = state.a11yContentDescription,
                            stateDescription = state.a11yStateDescription,
                        ),
                    track = { sliderState ->
                        if (system != null) system.Track(sliderState, state.isEnabled)
                        else
                            Box {
                                SliderTrack(
                                    sliderState = sliderState,
                                    colors = resolvedColors,
                                    isEnabled = state.isEnabled,
                                    trackSize = dimensions.trackHeight,
                                    modifier = Modifier.onSizeChanged { trackLength = it.width },
                                    handleInset =
                                        if (contained) (thumbSize.width - thumbSlot.width) / 2
                                        else 0.dp,
                                    activeTrackEndIcon =
                                        trackIcon?.let { icon ->
                                            { iconsState ->
                                                SliderIcon(
                                                    icon = {
                                                        Icon(
                                                            icon = icon,
                                                            tint = null,
                                                            modifier =
                                                                Modifier.size(dimensions.iconSize)
                                                                    .testTag(
                                                                        VolumeSlidersMotionTestKeys
                                                                            .ACTIVE_ICON_TAG
                                                                    ),
                                                        )
                                                    },
                                                    isVisible =
                                                        !iconsState.isInactiveTrackEndIconVisible,
                                                )
                                            }
                                        },
                                    inactiveTrackEndIcon =
                                        trackIcon?.let { icon ->
                                            { iconsState ->
                                                SliderIcon(
                                                    icon = {
                                                        Icon(
                                                            icon = icon,
                                                            tint = null,
                                                            modifier =
                                                                Modifier.size(dimensions.iconSize)
                                                                    .testTag(
                                                                        VolumeSlidersMotionTestKeys
                                                                            .INACTIVE_ICON_TAG
                                                                    ),
                                                        )
                                                    },
                                                    isVisible =
                                                        iconsState.isInactiveTrackEndIconVisible,
                                                )
                                            }
                                        },
                                    trackCornerSize = style.trackCorner(dimensions.trackHeight),
                                    style = style,
                                )
                                state.icon
                                    ?.takeIf { style.catalog.hasBarIcon() }
                                    ?.let { icon ->
                                        ControlBarIcon(
                                            { sliderState.coercedValueAsFraction },
                                            dimensions.trackHeight,
                                            style.trackCorner(dimensions.trackHeight),
                                            vertical = false,
                                            state.isEnabled,
                                            Modifier.matchParentSize(),
                                        ) { iconModifier, ink ->
                                            Icon(icon = icon, tint = ink, modifier = iconModifier)
                                        }
                                    }
                            }
                    },
                    thumb = { sliderState, interactionSource ->
                        if (system != null)
                            system.Thumb(sliderState, interactionSource, state.isEnabled)
                        else if (contained)
                            AlphaContainedThumb(
                                style,
                                thumbSlot,
                                thumbSize,
                                resolvedColors,
                                interactionSource,
                                state.isEnabled,
                                vertical = false,
                                trackLength = { trackLength },
                                position = { trackLength * sliderState.coercedValueAsFraction },
                            ) {
                                state.icon
                                    ?.takeIf { style.catalog.hasThumbIcon() }
                                    ?.let { icon ->
                                        ControlThumbIcon(
                                            style.catalog!!.design,
                                            dimensions.trackHeight,
                                            state.isEnabled,
                                        ) { iconModifier, ink ->
                                            Icon(icon = icon, tint = ink, modifier = iconModifier)
                                        }
                                    }
                            }
                        else
                            SliderDefaults.Thumb(
                                sliderState = sliderState,
                                interactionSource = interactionSource,
                                enabled = state.isEnabled,
                                colors = style.thumbColors(resolvedColors, thumbSize),
                                thumbSize = thumbSize,
                                modifier =
                                    Modifier.alphaSliderThumb(
                                        style,
                                        thumbSize,
                                        resolvedColors,
                                        interactionSource,
                                        state.isEnabled,
                                    ),
                            )
                    },
                    haptics =
                        hapticsViewModelFactory?.let {
                            Haptics.Enabled(
                                hapticsViewModelFactory = it,
                                hapticConfigs =
                                    VolumeHapticsConfigsProvider.continuousConfigs(
                                        state.hapticFilter
                                    ),
                                orientation = Orientation.Horizontal,
                            )
                        } ?: Haptics.Disabled,
                    modifier =
                        Modifier.weight(1f).height(dimensions.thumbHeight).sysuiResTag(state.label),
                )
                if (system != null) {
                    state.icon?.let { icon ->
                        Icon(
                            icon = icon,
                            modifier = Modifier.size(dimensions.iconSize),
                            tint =
                                MaterialTheme.colorScheme.onSurface.copy(
                                    alpha = if (state.isEnabled) 1f else .38f
                                ),
                        )
                    }
                }
            }
            button?.invoke(this)
        }
        state.disabledMessage?.let { disabledMessage ->
            AnimatedVisibility(visible = !state.isEnabled) {
                Row(
                    modifier =
                        Modifier.padding(bottom = 12.dp)
                            .testTag(VolumeSlidersMotionTestKeys.DISABLED_MESSAGE_TAG),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MaterialIcon(
                        painter = painterResource(R.drawable.ic_error_outline),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = disabledMessage,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.basicMarquee().clearAndSetSemantics {},
                    )
                }
            }
        }
    }
}

@VisibleForTesting
object VolumeSlidersMotionTestKeys {
    const val ACTIVE_ICON_TAG = "Volume_Slider_activeStartIcon"
    const val INACTIVE_ICON_TAG = "Volume_Slider_inactiveStartIcon"
    const val DISABLED_MESSAGE_TAG = "disabledMessage"
}

data class VolumeSliderDimensions(
    val iconSize: Dp,
    val thumbHeight: Dp,
    val thumbWidth: Dp,
    val trackHeight: Dp,
    val verticalPadding: Dp,
) {
    companion object {
        val Defaults =
            VolumeSliderDimensions(
                iconSize = 24.dp,
                thumbHeight = 52.dp,
                thumbWidth = 4.dp,
                trackHeight = 40.dp,
                verticalPadding = 4.dp,
            )
    }
}

object VolumeSliderColors {
    val Defaults: SliderColors
        @Composable
        get() {
            // surfaceContainerHigh equals the panel under Alpha palettes.
            val emptyTrack = colorResource(com.android.internal.R.color.alpha_role_inset)
            return SliderDefaults.colors()
                .copy(
                    activeTickColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    inactiveTrackColor = emptyTrack,
                    disabledActiveTickColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    disabledInactiveTrackColor = emptyTrack,
                )
        }
}
