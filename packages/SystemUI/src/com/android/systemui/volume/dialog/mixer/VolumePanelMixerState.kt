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
 * Whether the Oblique, Spine & annex or a deck panel shows its mixer, and, for Spine & annex, the
 * stream picked to adjust; null for the one the volume keys move.
 */
@VolumeDialogScope
class VolumePanelMixerState @Inject constructor() {
    private val _expanded = MutableStateFlow(false)
    val expanded: StateFlow<Boolean> = _expanded.asStateFlow()

    private val _pickedStream = MutableStateFlow<Int?>(null)
    val pickedStream: StateFlow<Int?> = _pickedStream.asStateFlow()

    /**
     * True when the panel sets other streams than the keys' one outside the mixer: Spine & annex's
     * switcher, Duo rail's second rail, and a deck's mixer while it folds away.
     */
    var holdsOtherStreams: Boolean = false

    fun setExpanded(expanded: Boolean) {
        _expanded.value = expanded
    }

    fun pickStream(stream: Int) {
        _pickedStream.value = stream
    }
}
