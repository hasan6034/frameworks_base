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

package com.android.settingslib.spa.widget.dialog

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import com.android.settingslib.spa.framework.theme.channelContainer
import com.android.settingslib.spa.framework.theme.liquidGlass
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.android.settingslib.spa.framework.theme.LocalSettingsStyle
import com.android.settingslib.spa.framework.theme.filledButtonColors
import com.android.settingslib.spa.framework.theme.styleFilledFace
import com.android.settingslib.spa.framework.theme.isSpaExpressiveEnabled
import com.android.settingslib.spa.framework.theme.outlinedButtonBorder
import com.android.settingslib.spa.framework.theme.outlinedButtonColors
import com.android.settingslib.spa.framework.theme.styleOutlinedFace

data class AlertDialogButton(
    val text: String,
    val enabled: Boolean = true,
    val onClick: () -> Unit = {},
)

interface AlertDialogPresenter {
    /** Opens the dialog. */
    fun open()

    /** Closes the dialog. */
    fun close()
}

@Composable
fun rememberAlertDialogPresenter(
    confirmButton: AlertDialogButton? = null,
    dismissButton: AlertDialogButton? = null,
    title: String? = null,
    text: @Composable (() -> Unit)? = null,
): AlertDialogPresenter {
    var openDialog by rememberSaveable { mutableStateOf(false) }
    val alertDialogPresenter = remember {
        object : AlertDialogPresenter {
            override fun open() {
                openDialog = true
            }

            override fun close() {
                openDialog = false
            }
        }
    }
    if (openDialog) {
        alertDialogPresenter.SettingsAlertDialog(confirmButton, dismissButton, title, text)
    }
    return alertDialogPresenter
}

@Composable
private fun AlertDialogPresenter.SettingsAlertDialog(
    confirmButton: AlertDialogButton?,
    dismissButton: AlertDialogButton?,
    title: String?,
    text: @Composable (() -> Unit)?,
) {
    AlertDialog(
        onDismissRequest = ::close,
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
        confirmButton = {
            confirmButton?.let { if (isSpaExpressiveEnabled) ConfirmButton(it) else Button(it) }
        },
        dismissButton =
            dismissButton?.let {
                { if (isSpaExpressiveEnabled) DismissButton(it) else Button(it) }
            },
        title = title?.let { { SettingsAlertDialogTitle(it) } },
        text = text?.let { { SettingsAlertDialogText(it) } },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    )
}

@Composable
internal fun CenterRow(content: @Composable (() -> Unit)) {
    if (isSpaExpressiveEnabled) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            content()
        }
    } else {
        content()
    }
}

@Composable
fun getDialogWidth(): Dp {
    val configuration = LocalConfiguration.current
    return configuration.screenWidthDp.dp *
            when (configuration.orientation) {
                Configuration.ORIENTATION_LANDSCAPE -> 0.65f
                else -> 0.85f
            }
}

@Composable
internal fun SettingsAlertDialogTitle(title: String) {
    Text(text = title, style = MaterialTheme.typography.headlineSmall)
}

@Composable
internal fun SettingsAlertDialogText(text: @Composable (() -> Unit)) {
    Column(Modifier.verticalScroll(rememberScrollState())) { text() }
}

@Composable
private fun AlertDialogPresenter.Button(button: AlertDialogButton) {
    val buttons = LocalSettingsStyle.current.buttons
    TextButton(
        onClick = {
            close()
            button.onClick()
        },
        enabled = button.enabled,
        shape = buttons?.shape ?: ButtonDefaults.textShape,
        colors = buttons?.textColors() ?: ButtonDefaults.textButtonColors(),
    ) {
        Text(button.text)
    }
}

@Composable
private fun AlertDialogPresenter.DismissButton(button: AlertDialogButton) {
    val buttons = LocalSettingsStyle.current.buttons
    OutlinedButton(
        onClick = {
            close()
            button.onClick()
        },
        enabled = button.enabled,
        modifier = Modifier.styleOutlinedFace(LocalSettingsStyle.current, button.enabled),
        shape = buttons?.shape ?: ButtonDefaults.outlinedShape,
        colors = LocalSettingsStyle.current.outlinedButtonColors(),
        border = LocalSettingsStyle.current.outlinedButtonBorder(button.enabled),
    ) {
        Text(button.text)
    }
}

@Composable
private fun AlertDialogPresenter.ConfirmButton(button: AlertDialogButton) {
    Button(
        onClick = {
            close()
            button.onClick()
        },
        enabled = button.enabled,
        modifier = Modifier.styleFilledFace(LocalSettingsStyle.current, button.enabled),
        shape = LocalSettingsStyle.current.buttons?.shape ?: ButtonDefaults.shape,
        colors = LocalSettingsStyle.current.filledButtonColors(),
    ) {
        Text(button.text)
    }
}

@Preview
@Composable
private fun AlertDialogPreview() {
    val alertDialogPresenter = remember {
        object : AlertDialogPresenter {
            override fun open() {}

            override fun close() {}
        }
    }
    alertDialogPresenter.SettingsAlertDialog(
        confirmButton = AlertDialogButton("Ok"),
        dismissButton = AlertDialogButton("Cancel"),
        title = "Title",
        text = { Text("Text") },
    )
}
