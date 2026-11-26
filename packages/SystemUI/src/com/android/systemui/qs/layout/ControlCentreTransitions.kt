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

/**
 * The expanded scene fades in as it comes down into place. Under the Control Deck it comes down
 * with the deck's top, by [deckTravel]; without the deck, by A16's 300px.
 */
internal fun Modifier.controlCentreSceneMotion(
    progress: () -> Float,
    deckTravel: () -> Int,
): Modifier = graphicsLayer {
    val expansion = progress().coerceIn(0f, 1f)
    alpha = ((expansion - 0.5f) / 0.5f).coerceIn(0f, 1f)
    val travel = deckTravel().takeIf { it > 0 } ?: 300
    // Keep the hidden, always-composed expanded scene out of the collapsed hit region.
    translationY = if (expansion == 0f) -5000f else -(1f - expansion) * travel
}

/**
 * The compact scene goes down with the Control Deck's top while it fades out, rather than
 * standing above the deck's top as it comes down. It is back in place when idle.
 */
internal fun Modifier.controlCentreCompactMotion(
    progress: () -> Float,
    deckTravel: () -> Int,
): Modifier = graphicsLayer {
    val expansion = progress()
    translationY = if (expansion > 0f && expansion < 1f) expansion * deckTravel() else 0f
}
