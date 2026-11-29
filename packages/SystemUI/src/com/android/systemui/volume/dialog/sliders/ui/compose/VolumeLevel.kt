/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.volume.dialog.sliders.ui.compose

import com.android.systemui.volume.dialog.sliders.ui.viewmodel.VolumeDialogSliderStateModel
import kotlin.math.roundToInt

/** The level as a share of the stream's range, so streams with different ranges read alike. */
internal fun VolumeDialogSliderStateModel.percent(): String {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    return "${(fraction * 100f).roundToInt()}%"
}
