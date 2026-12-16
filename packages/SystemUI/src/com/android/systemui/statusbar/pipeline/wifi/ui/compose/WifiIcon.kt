/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.systemui.statusbar.pipeline.wifi.ui.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.settingslib.graph.AlphaSignalCanvasHolder
import com.android.settingslib.graph.drawAlphaWifi
import com.android.systemui.common.ui.compose.load
import com.android.systemui.statusbar.pipeline.shared.ui.AlphaStatusBarIconStyles
import com.android.systemui.statusbar.pipeline.shared.ui.composable.ActivityIndicators
import com.android.systemui.statusbar.shared.ui.compose.StatusBarIcon
import com.android.systemui.statusbar.systemstatusicons.ui.viewmodel.SystemStatusIconViewModel

/** Composable for displaying a wifi icon. */
@Composable
fun WifiIcon(viewModel: SystemStatusIconViewModel.Wifi, modifier: Modifier = Modifier) {
    val icon = viewModel.icon ?: return
    val contentColor = LocalContentColor.current
    val wifiStyle by
        AlphaStatusBarIconStyles.wifiStyle(LocalContext.current).collectAsStateWithLifecycle()

    @Composable
    fun WifiGlyph() {
        val rawLevel = viewModel.wifiLevel
        if (AlphaStatusBarIconStyles.isCustomWifiStyle(wifiStyle) && rawLevel != null) {
            AlphaWifiIconCanvas(
                style = wifiStyle,
                level = rawLevel,
                showExclamation = viewModel.showExclamation,
                color = contentColor,
                contentDescription = icon.contentDescription?.load(),
            )
        } else {
            StatusBarIcon(icon = icon)
        }
    }

    Box(modifier = modifier) {
        if (viewModel.isActivityContainerVisible) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column {
                    ActivityIndicators(
                        isActivityInVisible = viewModel.isActivityInVisible,
                        isActivityOutVisible = viewModel.isActivityOutVisible,
                        color = contentColor,
                    )
                }
                WifiGlyph()
            }
        } else {
            WifiGlyph()
        }
    }
}

@Composable
private fun AlphaWifiIconCanvas(
    style: Int,
    level: Int,
    showExclamation: Boolean,
    color: Color,
    contentDescription: String?,
) {
    val holder = remember { AlphaSignalCanvasHolder() }
    val (w, h) = with(LocalDensity.current) { 16.5.sp.toDp() to 12.sp.toDp() }
    Canvas(
        Modifier.width(w)
            .height(h)
            .semantics { contentDescription?.let { this.contentDescription = it } }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    ) {
        drawIntoCanvas { composeCanvas ->
            drawAlphaWifi(
                canvas = composeCanvas.nativeCanvas,
                width = size.width,
                height = size.height,
                style = style,
                level = level,
                showExclamation = showExclamation,
                color = color.toArgb(),
                holder = holder,
            )
        }
    }
}
