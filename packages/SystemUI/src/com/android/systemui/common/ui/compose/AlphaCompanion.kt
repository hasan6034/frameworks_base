/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.common.ui.compose

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.res.colorResource
import com.android.internal.R as InternalR

/** Whether the accent's parts of what is drawn here take the palette's companion. */
val LocalAlphaCompanion = staticCompositionLocalOf { false }

/**
 * Draws [content]'s accent in the palette's companion while [enabled]: the theme's primary and
 * the style's own looks and slider faces alike. Marks the one item picked among several of a kind;
 * the composition is the same either way, so a change of pick keeps [content]'s state.
 */
@Composable
fun AlphaCompanion(enabled: Boolean = true, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val companion = colorResource(InternalR.color.alpha_role_companion)
    val onCompanion = colorResource(InternalR.color.alpha_role_on_companion)
    MaterialTheme(
        colorScheme =
            if (enabled) scheme.copy(primary = companion, onPrimary = onCompanion) else scheme
    ) {
        CompositionLocalProvider(LocalAlphaCompanion provides enabled, content = content)
    }
}
