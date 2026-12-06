/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.settingslib.spa.framework.theme

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A container's edge, drawn after a Material Surface, which paints its own opaque face: Dashboard's
 * like its cards, Filament's in its group line.
 */
internal fun Modifier.channelContainer(style: SettingsStyle, radius: Dp): Modifier =
    when {
        style.dashboard -> border(1.dp, style.groupEdge, RoundedCornerShape(radius))
        style.channel -> border(1.dp, style.groupLine, RoundedCornerShape(radius))
        else -> this
    }
