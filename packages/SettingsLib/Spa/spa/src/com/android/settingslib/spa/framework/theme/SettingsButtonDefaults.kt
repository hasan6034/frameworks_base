/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.spa.framework.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Buttons are 12dp rounded rectangles. Filled buttons keep the primary fill; text and outlined
 * buttons carry neutral labels, and outlined ones a neutral edge.
 */
object SettingsButtonDefaults {
    val Shape: Shape = RoundedCornerShape(SettingsRadius.medium)

    @Composable
    fun textButtonColors(): ButtonColors =
        ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)

    @Composable
    fun outlinedButtonColors(): ButtonColors =
        ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)

    @Composable
    fun outlinedButtonBorder(enabled: Boolean): BorderStroke =
        BorderStroke(
            width = 1.dp,
            color =
                if (enabled) MaterialTheme.colorScheme.outline
                else MaterialTheme.colorScheme.onSurface.copy(alpha = DisabledBorderAlpha),
        )

    private const val DisabledBorderAlpha = 0.12f
}
