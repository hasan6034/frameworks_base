/*
 * Copyright 2025-2026 AxionOS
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

package com.android.systemui.qs.layout

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.android.compose.animation.scene.TransitionBuilder
import com.android.systemui.media.remedia.ui.compose.Media
import com.android.systemui.qs.composefragment.SceneKeys
import com.android.systemui.qs.shared.ui.QuickSettings.Elements
import com.android.systemui.shade.ui.composable.ShadeHeader

/** A16 uses separate presentations, so native shared-tile translation must not run here. */
fun TransitionBuilder.controlCentreToQuickSettings() {
    fractionRange(end = 0.5f) { fade(SceneKeys.QuickQuickSettings.rootElementKey) }
    sharedElement(Elements.TileElementMatcher, enabled = false)
    sharedElement(Elements.BrightnessSlider, enabled = false)
    sharedElement(ShadeHeader.Elements.Clock, enabled = false)
    sharedElement(Media.Elements.PlayPauseButton, enabled = false)
}

internal fun Modifier.controlCentreSceneMotion(progress: () -> Float): Modifier = graphicsLayer {
    val expansion = progress().coerceIn(0f, 1f)
    alpha = ((expansion - 0.5f) / 0.5f).coerceIn(0f, 1f)
    // Keep the hidden, always-composed expanded scene out of the collapsed hit region.
    translationY = if (expansion == 0f) -5000f else -(1f - expansion) * 300f
}
