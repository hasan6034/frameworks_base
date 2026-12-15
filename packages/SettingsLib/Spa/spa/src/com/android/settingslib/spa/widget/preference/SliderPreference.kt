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

package com.android.settingslib.spa.widget.preference

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessAlarm
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.MusicOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.settingslib.spa.R
import com.android.settingslib.spa.framework.theme.LocalSettingsStyle
import com.android.settingslib.spa.framework.theme.SettingsDimension
import com.android.settingslib.spa.framework.theme.SettingsTheme
import com.android.settingslib.spa.framework.theme.cornerOr
import com.android.settingslib.spa.widget.ui.SettingsSlider
import com.android.settingslib.spa.widget.ui.settingsBodyColor
import kotlin.math.roundToInt

/** The widget model for [SliderPreference] widget. */
interface SliderPreferenceModel {
    /** The title of this [SliderPreference]. */
    val title: String

    /** The initial position of the [SliderPreference]. */
    val initValue: Int

    /** The value range for this [SliderPreference]. */
    val valueRange: IntRange
        get() = 0..100

    /**
     * The lambda to be invoked during the value change by dragging or a click. This callback is
     * used to get the real time value of the [SliderPreference].
     */
    val onValueChange: ((value: Int) -> Unit)?
        get() = null

    /**
     * The lambda to be invoked when value change has ended. This callback is used to get when the
     * user has completed selecting a new value by ending a drag or a click.
     */
    val onValueChangeFinished: (() -> Unit)?
        get() = null

    /**
     * The start icon image for [SliderPreference]. If not specified, the slider hides the icon by
     * default.
     */
    val iconStart: ImageVector?
        get() = null

    /**
     * The end icon image for [SliderPreference]. If not specified, the slider hides the icon by
     * default.
     */
    val iconEnd: ImageVector?
        get() = null

    /**
     * Indicates whether to show step marks. If show step marks, when user finish sliding, the
     * slider will automatically jump to the nearest step mark. Otherwise, the slider hides the step
     * marks by default.
     *
     * The step is fixed to 1.
     */
    val showSteps: Boolean
        get() = false

    /**
     * Formats the value shown at the end of the title, which follows the thumb. If not specified,
     * no value is shown.
     */
    val valueText: ((value: Int) -> String)?
        get() = null

    /**
     * The value that a reset button after the value returns to. The button shows while the value
     * differs from it; a long press resets, a click says so. If not specified, there is no reset
     * button.
     */
    val defaultValue: Int?
        get() = null

    /**
     * Whether buttons on either side of the slider step it by 1. A long press goes to the middle
     * of the range, then to its end.
     */
    val stepButtons: Boolean
        get() = false
}

/**
 * Settings slider widget.
 *
 * Data is provided through [SliderPreferenceModel].
 */
@Composable
fun SliderPreference(model: SliderPreferenceModel) {
    SliderPreference(
        title = model.title,
        initValue = model.initValue,
        valueRange = model.valueRange,
        onValueChange = model.onValueChange,
        onValueChangeFinished = model.onValueChangeFinished,
        iconStart = model.iconStart,
        iconEnd = model.iconEnd,
        showSteps = model.showSteps,
        valueText = model.valueText,
        defaultValue = model.defaultValue,
        stepButtons = model.stepButtons,
    )
}

@Composable
internal fun SliderPreference(
    title: String,
    initValue: Int,
    modifier: Modifier = Modifier,
    valueRange: IntRange = 0..100,
    onValueChange: ((value: Int) -> Unit)? = null,
    onValueChangeFinished: (() -> Unit)? = null,
    iconStart: ImageVector? = null,
    iconEnd: ImageVector? = null,
    showSteps: Boolean = false,
    valueText: ((value: Int) -> String)? = null,
    defaultValue: Int? = null,
    stepButtons: Boolean = false,
) {
    if (valueText != null || defaultValue != null || stepButtons) {
        SeekBarPreference(
            title = title,
            initValue = initValue,
            modifier = modifier,
            valueRange = valueRange,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            iconStart = iconStart,
            iconEnd = iconEnd,
            showSteps = showSteps,
            valueText = valueText,
            defaultValue = defaultValue,
            stepButtons = stepButtons,
        )
        return
    }

    BaseLayout(
        title = title,
        subTitle = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (iconStart != null) {
                    SliderIcon(icon = iconStart)
                    Spacer(Modifier.padding(SettingsDimension.paddingSmall))
                }
                Box(Modifier.weight(1f)) {
                    SettingsSlider(
                        initValue,
                        modifier,
                        valueRange,
                        onValueChange,
                        onValueChangeFinished,
                        showSteps,
                    )
                }
                if (iconEnd != null) {
                    Spacer(Modifier.padding(SettingsDimension.paddingSmall))
                    SliderIcon(icon = iconEnd)
                }
            }
        },
    )
}

/** The slider with its value, a reset and step buttons, as Alpha's seek bar preference has them. */
@Composable
private fun SeekBarPreference(
    title: String,
    initValue: Int,
    modifier: Modifier,
    valueRange: IntRange,
    onValueChange: ((value: Int) -> Unit)?,
    onValueChangeFinished: (() -> Unit)?,
    iconStart: ImageVector?,
    iconEnd: ImageVector?,
    showSteps: Boolean,
    valueText: ((value: Int) -> String)?,
    defaultValue: Int?,
    stepButtons: Boolean,
) {
    var position by rememberSaveable { mutableFloatStateOf(initValue.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    // A value written elsewhere moves the thumb, unless a drag holds it.
    LaunchedEffect(initValue) { if (!dragging) position = initValue.toFloat() }
    val value = position.roundToInt().coerceIn(valueRange)
    val min = valueRange.first
    val max = valueRange.last
    val moveTo: (Int) -> Unit = { target ->
        position = target.coerceIn(valueRange).toFloat()
        onValueChange?.invoke(position.roundToInt())
        onValueChangeFinished?.invoke()
    }
    BaseLayout(
        title = title,
        titleEnd =
            if (valueText == null && defaultValue == null) null
            else {
                {
                    if (valueText != null) {
                        Text(
                            text = valueText(value),
                            modifier = Modifier.padding(start = 8.dp),
                            color = settingsBodyColor(),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    if (defaultValue != null) {
                        ResetButton(shown = value != defaultValue) { moveTo(defaultValue) }
                    }
                }
            },
        subTitle = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (iconStart != null) {
                    SliderIcon(icon = iconStart)
                    Spacer(Modifier.padding(SettingsDimension.paddingSmall))
                }
                if (stepButtons) {
                    SliderButton(
                        icon = Icons.Outlined.Remove,
                        label = stringResource(R.string.spa_slider_decrease),
                        enabled = value > min,
                        onClick = { moveTo(value - 1) },
                        onLongClick = {
                            val middle = Math.floorDiv(min + max, 2)
                            moveTo(if (max - min > 2 && min + max < value * 2) middle else min)
                        },
                    )
                }
                Box(Modifier.weight(1f)) {
                    SettingsSlider(
                        position = position,
                        onPositionChange = {
                            dragging = true
                            position = it
                            onValueChange?.invoke(it.roundToInt())
                        },
                        modifier = modifier,
                        valueRange = valueRange,
                        onValueChangeFinished = {
                            dragging = false
                            position = position.roundToInt().toFloat()
                            onValueChangeFinished?.invoke()
                        },
                        showSteps = showSteps,
                    )
                }
                if (stepButtons) {
                    SliderButton(
                        icon = Icons.Outlined.Add,
                        label = stringResource(R.string.spa_slider_increase),
                        enabled = value < max,
                        onClick = { moveTo(value + 1) },
                        onLongClick = {
                            val middle = -Math.floorDiv(-(min + max), 2)
                            moveTo(if (max - min > 2 && min + max > value * 2) middle else max)
                        },
                    )
                }
                if (iconEnd != null) {
                    Spacer(Modifier.padding(SettingsDimension.paddingSmall))
                    SliderIcon(icon = iconEnd)
                }
            }
        },
    )
}

@Composable
private fun ResetButton(shown: Boolean, onReset: () -> Unit) {
    if (!shown) {
        // Holds the place, so that the value doesn't move when the button comes.
        Spacer(Modifier.minimumInteractiveComponentSize().size(SliderButtonSize))
        return
    }
    val context = LocalContext.current
    val hint = stringResource(R.string.spa_slider_reset_hint)
    SliderButton(
        icon = Icons.Outlined.Refresh,
        label = stringResource(R.string.spa_slider_reset),
        enabled = true,
        onClick = { Toast.makeText(context, hint, Toast.LENGTH_SHORT).show() },
        onLongClick = onReset,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SliderButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val style = LocalSettingsStyle.current
    val haptic = LocalHapticFeedback.current
    Box(
        Modifier.minimumInteractiveComponentSize()
            .size(SliderButtonSize)
            .clip(style.cornerOr(CircleShape, style.buttonRadius))
            .combinedClickable(
                enabled = enabled,
                onLongClickLabel = label,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(20.dp),
            tint =
                if (enabled) settingsBodyColor()
                else LocalContentColor.current.copy(alpha = 0.38f),
        )
    }
}

private val SliderButtonSize = 40.dp

@Composable
fun SliderIcon(icon: ImageVector) {
    Box(modifier = Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
        Icon(imageVector = icon, contentDescription = null)
    }
}

@Preview
@Composable
private fun SliderPreferencePreview() {
    SettingsTheme {
        val initValue = 30
        var sliderPosition by rememberSaveable { mutableStateOf(initValue) }
        SliderPreference(
            title = "Alarm Volume",
            initValue = 30,
            onValueChange = { sliderPosition = it },
            onValueChangeFinished = {
                println("onValueChangeFinished: the value is $sliderPosition")
            },
            iconStart = Icons.Outlined.AccessAlarm,
        )
    }
}

@Preview
@Composable
private fun SliderPreferenceIconChangePreview() {
    SettingsTheme {
        var icon by remember { mutableStateOf(Icons.Outlined.MusicNote) }
        SliderPreference(
            title = "Media Volume",
            initValue = 40,
            onValueChange = { it: Int ->
                icon = if (it > 0) Icons.Outlined.MusicNote else Icons.Outlined.MusicOff
            },
            iconEnd = icon,
        )
    }
}

@Preview
@Composable
private fun SliderPreferenceTwoIconPreview() {
    SettingsTheme {
        val iconStart by remember { mutableStateOf(Icons.Outlined.MusicNote) }
        val iconEnd by remember { mutableStateOf(Icons.Outlined.MusicOff) }
        SliderPreference(
            title = "Media Volume",
            initValue = 40,
            iconStart = iconStart,
            iconEnd = iconEnd,
        )
    }
}

@Preview
@Composable
private fun SliderPreferenceStepsPreview() {
    SettingsTheme {
        SliderPreference(title = "Display Text", initValue = 2, valueRange = 1..5, showSteps = true)
    }
}
