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
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.takeOrElse
import com.android.settingslib.spa.framework.compose.contentDescription
import com.android.settingslib.spa.framework.theme.LocalSettingsStyle
import com.android.settingslib.spa.framework.theme.isSpaExpressiveEnabled
import com.android.settingslib.spa.framework.util.wrapOnSwitchWithLog

/**
 * The Settings switch on its own, as [com.android.settingslib.spa.widget.preference.SwitchPreference]
 * places it at a row's end. [checked] null draws it off and disabled.
 */
@Composable
fun SettingsSwitch(
    checked: Boolean?,
    changeable: () -> Boolean,
    contentDescription: String? = null,
    onCheckedChange: ((newChecked: Boolean) -> Unit)? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val style = LocalSettingsStyle.current
    if (style.switchDesign != 0) {
        val parts = rememberSwitchParts()
        if (parts != null) {
            DesignSwitch(parts, checked == true, checked != null && changeable(),
                contentDescription, wrapOnSwitchWithLog(onCheckedChange), interactionSource)
            return
        }
    }
    if (style.channel && !style.filament || style.glassPanes) {
        ChannelSwitch(checked == true, checked != null && changeable(), contentDescription,
            wrapOnSwitchWithLog(onCheckedChange), interactionSource,
            dashboardGlass = style.glassPanes)
        return
    }
    if (style.switchShapes) {
        StyleSwitch(checked == true, checked != null && changeable(), contentDescription,
            wrapOnSwitchWithLog(onCheckedChange), interactionSource)
        return
    }
    val colors =
        SwitchDefaults.colors().let {
            if (style.buttons == null) {
                it.copy(
                    uncheckedTrackColor = style.switchTrack.takeOrElse { it.uncheckedTrackColor }
                )
            } else if (style.switchRail) {
                it.copy(
                    checkedTrackColor = style.switchTrack.takeOrElse { it.checkedTrackColor },
                    checkedBorderColor = style.mark.takeOrElse { it.checkedBorderColor },
                    checkedThumbColor = style.mark.takeOrElse { it.checkedThumbColor },
                    checkedIconColor = style.onMark.takeOrElse { it.checkedIconColor },
                    uncheckedTrackColor = style.switchTrack.takeOrElse { it.uncheckedTrackColor },
                    uncheckedThumbColor = style.text.takeOrElse { it.uncheckedThumbColor },
                    disabledCheckedTrackColor = style.disabledTrack.takeOrElse { it.disabledCheckedTrackColor },
                    disabledUncheckedTrackColor = style.disabledTrack.takeOrElse { it.disabledUncheckedTrackColor },
                    disabledCheckedThumbColor = style.disabledControl.takeOrElse { it.disabledCheckedThumbColor },
                    disabledUncheckedThumbColor = style.disabledControl.takeOrElse { it.disabledUncheckedThumbColor },
                    disabledCheckedBorderColor = style.disabledControl.takeOrElse { it.disabledCheckedBorderColor },
                    disabledUncheckedBorderColor = style.disabledControl.takeOrElse { it.disabledUncheckedBorderColor },
                    disabledCheckedIconColor = style.disabledTrack.takeOrElse { it.disabledCheckedIconColor },
                    disabledUncheckedIconColor = style.disabledTrack.takeOrElse { it.disabledUncheckedIconColor },
                )
            } else {
                it.copy(
                    checkedTrackColor = style.control.takeOrElse { it.checkedTrackColor },
                    uncheckedTrackColor = style.switchTrack.takeOrElse { it.uncheckedTrackColor },
                    checkedThumbColor = style.onControl.takeOrElse { it.checkedThumbColor },
                    uncheckedThumbColor = style.text.takeOrElse { it.uncheckedThumbColor },
                    disabledCheckedTrackColor = style.disabledTrack.takeOrElse { it.disabledCheckedTrackColor },
                    disabledUncheckedTrackColor = style.disabledTrack.takeOrElse { it.disabledUncheckedTrackColor },
                    disabledCheckedThumbColor = style.disabledControl.takeOrElse { it.disabledCheckedThumbColor },
                    disabledUncheckedThumbColor = style.disabledControl.takeOrElse { it.disabledUncheckedThumbColor },
                    disabledUncheckedBorderColor = style.disabledControl.takeOrElse { it.disabledUncheckedBorderColor },
                    disabledCheckedIconColor = style.disabledTrack.takeOrElse { it.disabledCheckedIconColor },
                    disabledUncheckedIconColor = style.disabledTrack.takeOrElse { it.disabledUncheckedIconColor },
                )
            }
        }
    if (checked != null) {
        Switch(
            checked = checked,
            onCheckedChange = wrapOnSwitchWithLog(onCheckedChange),
            modifier = Modifier.contentDescription(contentDescription),
            enabled = changeable(),
            colors = colors,
            interactionSource = interactionSource,
            thumbContent =
                if (isSpaExpressiveEnabled) {
                    if (checked) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(SwitchDefaults.IconSize),
                            )
                        }
                    } else {
                        {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = null,
                                modifier = Modifier.size(SwitchDefaults.IconSize),
                            )
                        }
                    }
                } else null)
    } else {
        Switch(
            checked = false,
            onCheckedChange = null,
            enabled = false,
            colors = colors,
            interactionSource = interactionSource,
            thumbContent =
            if (isSpaExpressiveEnabled) {
                {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                }
            } else null
        )
    }
}
