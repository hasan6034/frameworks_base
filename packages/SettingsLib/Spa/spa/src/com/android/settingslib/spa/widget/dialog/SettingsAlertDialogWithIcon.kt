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

package com.android.settingslib.spa.widget.dialog

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.android.settingslib.spa.framework.theme.filledButtonColors
import com.android.settingslib.spa.framework.theme.styleFilledFace
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import com.android.settingslib.spa.framework.theme.channelContainer
import com.android.settingslib.spa.framework.theme.liquidGlass
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.window.DialogProperties
import com.android.settingslib.spa.framework.theme.LocalSettingsStyle
import com.android.settingslib.spa.framework.theme.SettingsSize
import com.android.settingslib.spa.framework.theme.outlinedButtonBorder
import com.android.settingslib.spa.framework.theme.outlinedButtonColors
import com.android.settingslib.spa.framework.theme.styleOutlinedFace

@Composable
fun SettingsAlertDialogWithIcon(
    onDismissRequest: () -> Unit,
    confirmButton: AlertDialogButton?,
    dismissButton: AlertDialogButton?,
    title: String?,
    icon: ImageVector = Icons.Default.WarningAmber,
    text: @Composable (() -> Unit)?,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(SettingsSize.medium1),
            )
        },
        modifier = Modifier.width(getDialogWidth()).shadow(
            LocalSettingsStyle.current.popupElevation,
            RoundedCornerShape(LocalSettingsStyle.current.popupRadius),
        ).channelContainer(
            LocalSettingsStyle.current, LocalSettingsStyle.current.popupRadius,
            LocalSettingsStyle.current.panel,
        ).liquidGlass(LocalSettingsStyle.current, LocalSettingsStyle.current.panel),
        shape = if (LocalSettingsStyle.current.paintsContainerFaces)
            RoundedCornerShape(LocalSettingsStyle.current.popupRadius) else AlertDialogDefaults.shape,
        containerColor =
            if (LocalSettingsStyle.current.glassPanes) Color.Transparent
            else if (LocalSettingsStyle.current.paintsContainerFaces)
                LocalSettingsStyle.current.popupFill else AlertDialogDefaults.containerColor,
        tonalElevation =
            if (LocalSettingsStyle.current.paintsContainerFaces) 0.dp
            else AlertDialogDefaults.TonalElevation,
        titleContentColor =
            if (LocalSettingsStyle.current.paintsContainerFaces)
                LocalSettingsStyle.current.text else AlertDialogDefaults.titleContentColor,
        textContentColor =
            if (LocalSettingsStyle.current.paintsContainerFaces)
                LocalSettingsStyle.current.summary else AlertDialogDefaults.textContentColor,
        confirmButton = { confirmButton?.let { Button(it) } },
        dismissButton = dismissButton?.let { { OutlinedButton(it) } },
        title = title?.let { { CenterRow { SettingsAlertDialogTitle(it) } } },
        text = text?.let { { SettingsAlertDialogText(text) } },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    )
}

@Composable
private fun Button(button: AlertDialogButton) {
    val style = LocalSettingsStyle.current
    Button(
        onClick = { button.onClick() },
        // AOSP's icon dialog ignores enabled. Channel and Dashboard glass paint this face, so
        // only they take the styled colors; glass draws its accent face behind a clear button.
        enabled = if (style.channel || style.glassPanes) button.enabled else true,
        modifier = if (style.glassPanes) Modifier.styleFilledFace(style, button.enabled)
            else Modifier,
        colors = if (style.channel || style.glassPanes) style.filledButtonColors()
            else ButtonDefaults.buttonColors(),
        shape = style.buttons?.shape ?: ButtonDefaults.shape,
    ) {
        Text(button.text)
    }
}

@Composable
private fun OutlinedButton(button: AlertDialogButton) {
    val style = LocalSettingsStyle.current
    val buttons = style.buttons
    val enabled = if (style.channel || style.glassPanes) button.enabled else true
    OutlinedButton(
        onClick = { button.onClick() },
        enabled = enabled,
        modifier = Modifier.styleOutlinedFace(style, enabled),
        shape = buttons?.shape ?: ButtonDefaults.outlinedShape,
        colors = style.outlinedButtonColors(),
        border = style.outlinedButtonBorder(enabled),
    ) {
        Text(button.text)
    }
}
