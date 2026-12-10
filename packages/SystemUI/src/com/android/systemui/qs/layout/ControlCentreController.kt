/*
 * Copyright (C) 2026 The AlphaDroid Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.qs.layout

import android.app.NotificationManager
import android.media.AudioManager
import android.os.Vibrator
import android.provider.Settings
import android.service.notification.ZenModeConfig
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.qs.panels.domain.interactor.EditTilesResetInteractor
import com.android.systemui.qs.panels.domain.interactor.LargeTileSpanInteractor
import com.android.systemui.qs.panels.ui.viewmodel.IconTilesViewModel
import com.android.systemui.qs.panels.ui.viewmodel.toolbar.EditModeButtonViewModel
import com.android.systemui.qs.pipeline.domain.interactor.CurrentTilesInteractor
import com.android.systemui.shade.domain.interactor.ShadeDialogContextInteractor
import com.android.systemui.statusbar.phone.SystemUIDialogFactory
import com.android.systemui.statusbar.policy.ZenModeController
import com.android.systemui.util.RingerModeTracker
import com.android.systemui.utils.coroutines.flow.conflatedCallbackFlow
import java.util.Optional
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose

@SysUISingleton
class ControlCentreController
@Inject
constructor(
    val repository: QsLayoutRepository,
    val tiles: CurrentTilesInteractor,
    val ringer: RingerModeTracker,
    private val audioManager: AudioManager,
    private val vibrator: Optional<Vibrator>,
    private val zenModeController: ZenModeController,
    val editButton: EditModeButtonViewModel.Factory,
    val dialogs: SystemUIDialogFactory,
    val dialogContext: ShadeDialogContextInteractor,
    val mediaHistory: ControlCentreMediaHistory,
    val iconTiles: IconTilesViewModel,
    val largeTileSpan: LargeTileSpanInteractor,
    val defaultReset: EditTilesResetInteractor,
) {
    val ringerModes: List<Int>
        get() = buildList {
            add(AudioManager.RINGER_MODE_NORMAL)
            if (vibrator.orElse(null)?.hasVibrator() == true) add(AudioManager.RINGER_MODE_VIBRATE)
            add(AudioManager.RINGER_MODE_SILENT)
        }

    private fun blocked(): Boolean =
        zenModeController.zen == Settings.Global.ZEN_MODE_ALARMS ||
            zenModeController.zen == Settings.Global.ZEN_MODE_NO_INTERRUPTIONS ||
            (zenModeController.zen == Settings.Global.ZEN_MODE_IMPORTANT_INTERRUPTIONS &&
                zenModeController.consolidatedPolicy?.let {
                    ZenModeConfig.areAllPriorityOnlyRingerSoundsMuted(it)
                } == true)

    val ringerBlocked = conflatedCallbackFlow {
        val callback =
            object : ZenModeController.Callback {
                override fun onZenChanged(zen: Int) {
                    trySend(blocked())
                }

                override fun onConsolidatedPolicyChanged(policy: NotificationManager.Policy) {
                    trySend(blocked())
                }
            }
        zenModeController.addCallback(callback)
        trySend(blocked())
        awaitClose { zenModeController.removeCallback(callback) }
    }

    fun setRingerMode(mode: Int) {
        if (!blocked() && mode in ringerModes) audioManager.ringerModeInternal = mode
    }
}
