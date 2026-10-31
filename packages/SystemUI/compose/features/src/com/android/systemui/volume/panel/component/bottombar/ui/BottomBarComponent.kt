/*
 * Copyright (C) 2023 The Android Open Source Project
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

package com.android.systemui.volume.panel.component.bottombar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.compose.PlatformButton
import com.android.compose.PlatformOutlinedButton
import com.android.systemui.common.ui.compose.alphaButtonShape
import com.android.systemui.common.ui.compose.alphaStyleSurface
import com.android.systemui.common.ui.compose.hasAlphaSurface
import com.android.systemui.res.R
import com.android.systemui.volume.panel.component.bottombar.ui.viewmodel.BottomBarViewModel
import com.android.systemui.volume.panel.dagger.scope.VolumePanelScope
import com.android.systemui.volume.panel.ui.composable.ComposeVolumePanelUiComponent
import com.android.systemui.volume.panel.ui.composable.VolumePanelComposeScope
import javax.inject.Inject

@VolumePanelScope
class BottomBarComponent @Inject constructor(private val viewModel: BottomBarViewModel) :
    ComposeVolumePanelUiComponent {

    @Composable
    override fun VolumePanelComposeScope.Content(modifier: Modifier) {
        val shape = alphaButtonShape(ButtonDefaults.shape)
        val styledSurface = hasAlphaSurface()
        val neutral = MaterialTheme.colorScheme.surfaceContainer
        val accent = MaterialTheme.colorScheme.primary
        Row(
            modifier = modifier.heightIn(min = if (isLargeScreen) 54.dp else 48.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ButtonTouchTarget(styledSurface) {
                PlatformOutlinedButton(
                    onClick = viewModel::onSettingsClicked,
                    shape = shape,
                    border = if (styledSurface) null else BorderStroke(1.dp, accent),
                    colors =
                        ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                    modifier =
                        Modifier.alphaStyleSurface(
                            shape,
                            neutral,
                            MaterialTheme.colorScheme.onSurface,
                        ),
                ) {
                    Text(text = stringResource(R.string.volume_panel_dialog_settings_button))
                }
            }
            ButtonTouchTarget(styledSurface) {
                PlatformButton(
                    onClick = viewModel::onDoneClicked,
                    shape = shape,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = if (styledSurface) Color.Transparent else accent,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    modifier =
                        Modifier.alphaStyleSurface(
                            shape,
                            accent,
                            MaterialTheme.colorScheme.onPrimary,
                            active = true,
                        ),
                ) {
                    Text(stringResource(R.string.inline_done_button))
                }
            }
        }
    }
}

/** Keep M3's touch reservation outside the material's visible button face. */
@Composable
private fun ButtonTouchTarget(styledSurface: Boolean, content: @Composable () -> Unit) {
    if (styledSurface) {
        Box(Modifier.minimumInteractiveComponentSize(), contentAlignment = Alignment.Center) {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                content()
            }
        }
    } else {
        content()
    }
}
