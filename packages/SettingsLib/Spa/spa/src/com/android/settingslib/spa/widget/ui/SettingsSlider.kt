/*
 * Copyright (C) 2022 The Android Open Source Project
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

package com.android.settingslib.spa.widget.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.android.settingslib.spa.framework.theme.LocalSettingsStyle
import kotlin.math.roundToInt

/**
 * A thick neutral track with the active part in the primary color and an on-accent thumb. The gap
 * around the thumb shows the row behind it.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsSlider(
    initValue: Int,
    modifier: Modifier = Modifier,
    valueRange: IntRange = 0..100,
    onValueChange: ((value: Int) -> Unit)? = null,
    onValueChangeFinished: (() -> Unit)? = null,
    showSteps: Boolean = false,
) {
    var sliderPosition by rememberSaveable { mutableStateOf(initValue.toFloat()) }
    val interactionSource = remember { MutableInteractionSource() }
    val design = rememberSliderParts()
    val density = LocalDensity.current
    val style = LocalSettingsStyle.current
    val styled = style.buttons != null
    val colors =
        SliderDefaults.colors(
            thumbColor = style.sliderThumb.takeOrElse { MaterialTheme.colorScheme.onSurface },
            activeTrackColor =
                if (styled) style.mark.takeOrElse { MaterialTheme.colorScheme.primary }
                else MaterialTheme.colorScheme.primary,
            inactiveTrackColor =
                if (style.channel) style.track
                else if (styled) style.inset.takeOrElse { MaterialTheme.colorScheme.surfaceVariant }
                else MaterialTheme.colorScheme.surfaceVariant,
            disabledActiveTrackColor =
                if (styled)
                    style.disabledTrack.takeOrElse { MaterialTheme.colorScheme.surfaceVariant }
                else MaterialTheme.colorScheme.surfaceVariant,
            disabledInactiveTrackColor =
                if (styled)
                    style.disabledTrack.takeOrElse { MaterialTheme.colorScheme.surfaceVariant }
                else MaterialTheme.colorScheme.surfaceVariant,
        )
    val styleThumb = DpSize(style.sliderThumbWidth, style.sliderThumbHeight)
    // As the View slider: SliderPreference gives it the style's track height and thumb size, and
    // Material scales a custom thumb until its larger side fills that thumb.
    val thumbSize =
        if (design != null)
            with(density) {
                val face =
                    DpSize(design.thumb.intrinsicWidth.toDp(), design.thumb.intrinsicHeight.toDp())
                face * (maxOf(styleThumb.width, styleThumb.height) / maxOf(face.width, face.height))
            }
        else if (styled) styleThumb
        else SliderThumbSize
    val trackHeight =
        if (design != null || styled) style.sliderTrackHeight else SliderTrackHeight
    val thumbGap = if (styled) style.sliderThumbGap else SliderThumbTrackGap
    val thumbColors = if (design == null) colors else colors.copy(thumbColor = Color.Transparent)
    val trackColors =
        if (design == null) colors
        else
            colors.copy(
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent,
            )
    Slider(
        value = sliderPosition,
        onValueChange = {
            sliderPosition = it
            onValueChange?.invoke(sliderPosition.roundToInt())
        },
        modifier = modifier,
        valueRange = valueRange.first.toFloat()..valueRange.last.toFloat(),
        steps = if (showSteps) (valueRange.count() - 2) else 0,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
        interactionSource = interactionSource,
        thumb = { state ->
            SliderDefaults.Thumb(
                interactionSource = interactionSource,
                sliderState = state,
                modifier =
                    if (design == null) Modifier
                    else Modifier.requiredSize(thumbSize).sliderPart(design.thumb),
                colors = thumbColors,
                thumbSize = thumbSize,
            )
        },
        track = { state ->
            SliderDefaults.Track(
                sliderState = state,
                modifier =
                    Modifier.height(trackHeight)
                        .then(
                            if (design == null) Modifier
                            else Modifier.sliderPart(design.track) { state.coercedValueAsFraction }
                        ),
                colors = trackColors,
                drawStopIndicator = null,
                thumbTrackGapSize = thumbGap,
            )
        },
    )
}

private val SliderTrackHeight = 20.dp
private val SliderThumbSize = DpSize(6.dp, 32.dp)
private val SliderThumbTrackGap = 2.dp
