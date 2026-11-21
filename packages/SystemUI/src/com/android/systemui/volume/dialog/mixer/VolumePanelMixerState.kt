/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.volume.dialog.mixer

import com.android.systemui.volume.dialog.dagger.scope.VolumeDialogScope
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether the Oblique, Spine & wheel or Spine & annex panel shows its mixer in place of the
 * compact panel, and, for wheel/annex, the stream picked to adjust; null for the one the volume
 * keys move.
 */
@VolumeDialogScope
class VolumePanelMixerState @Inject constructor() {
    private val _expanded = MutableStateFlow(false)
    val expanded: StateFlow<Boolean> = _expanded.asStateFlow()

    private val _wheelStream = MutableStateFlow<Int?>(null)
    val wheelStream: StateFlow<Int?> = _wheelStream.asStateFlow()

    /** True when the compact panel itself lets non-key streams be adjusted (Spine & annex). */
    var hasAnnex: Boolean = false

    fun setExpanded(expanded: Boolean) {
        _expanded.value = expanded
    }

    fun setWheelStream(stream: Int) {
        _wheelStream.value = stream
    }
}
