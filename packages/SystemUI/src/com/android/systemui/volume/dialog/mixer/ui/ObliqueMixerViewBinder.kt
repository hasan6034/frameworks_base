/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.volume.dialog.mixer.ui

import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.media.AudioManager
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.app.tracing.coroutines.launchInTraced
import com.android.app.tracing.coroutines.launchTraced
import com.android.compose.theme.PlatformTheme
import com.android.internal.graphics.drawable.AlphaQsFaces
import com.android.systemui.common.ui.drawable.AlphaQsView
import com.android.systemui.common.ui.drawable.alphaQsFaces
import com.android.systemui.common.ui.drawable.applyAlphaStyleBackground
import com.android.systemui.common.ui.drawable.setQsFill
import com.android.systemui.haptics.slider.compose.ui.SliderHapticsViewModel
import com.android.systemui.res.R
import com.android.systemui.volume.dialog.captions.ui.viewmodel.VolumeDialogCaptionsButtonViewModel
import com.android.systemui.volume.dialog.dagger.scope.VolumeDialogScope
import com.android.systemui.volume.dialog.mixer.ObliqueMixerState
import com.android.systemui.volume.dialog.mixer.ui.compose.ObliqueMixer
import com.android.systemui.volume.dialog.ringer.ui.viewmodel.VolumeDialogRingerDrawerViewModel
import com.android.systemui.volume.dialog.settings.ui.viewmodel.VolumeDialogSettingsButtonViewModel
import com.android.systemui.volume.dialog.sliders.dagger.VolumeDialogSliderComponent
import com.android.systemui.volume.dialog.sliders.domain.interactor.VolumeDialogSlidersInteractor
import com.android.systemui.volume.dialog.sliders.domain.model.VolumeDialogSliderType
import com.android.systemui.volume.dialog.sliders.ui.viewmodel.VolumeDialogSlidersViewModel
import com.android.systemui.volume.dialog.ui.binder.ViewBinder
import com.android.systemui.volume.dialog.ui.viewmodel.VolumeDialogViewModel
import com.android.systemui.window.domain.interactor.WindowRootViewBlurInteractor
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

private fun blurRadius(view: View, supported: Boolean): Int =
    if (supported) {
        view.resources.getDimensionPixelSize(R.dimen.volume_dialog_background_surface_blur_radius)
    } else {
        0
    }

/** The streams the mixer shows, in the full sheet's order. */
private val MIXER_STREAMS =
    listOf(
        AudioManager.STREAM_MUSIC,
        AudioManager.STREAM_VOICE_CALL,
        AudioManager.STREAM_RING,
        AudioManager.STREAM_NOTIFICATION,
        AudioManager.STREAM_ALARM,
    )

/**
 * Binds the Oblique panel's mixer: every stream on its own leaning slider, the sound modes and
 * captions in a row, and the full sheet one tap away. Does nothing in other layouts.
 */
@VolumeDialogScope
class ObliqueMixerViewBinder
@Inject
constructor(
    private val state: ObliqueMixerState,
    private val dialogViewModel: VolumeDialogViewModel,
    private val slidersInteractor: VolumeDialogSlidersInteractor,
    private val sliderComponentFactory: VolumeDialogSliderComponent.Factory,
    private val ringerViewModel: VolumeDialogRingerDrawerViewModel,
    private val captionsViewModel: VolumeDialogCaptionsButtonViewModel,
    private val settingsViewModel: VolumeDialogSettingsButtonViewModel,
    private val hapticsViewModelFactory: SliderHapticsViewModel.Factory,
    private val slidersViewModel: VolumeDialogSlidersViewModel,
    private val windowRootViewBlurInteractor: WindowRootViewBlurInteractor,
) : ViewBinder {

    override fun CoroutineScope.bind(view: View) {
        val mixer: View = view.findViewById(R.id.alpha_volume_mixer) ?: return
        val content: ComposeView = mixer.requireViewById(R.id.alpha_volume_mixer_content)
        val compact =
            listOf(
                    R.id.volume_dialog_background,
                    R.id.volume_dialog_stream_block,
                    R.id.volume_dialog_top_section_container,
                    R.id.volume_dialog_main_slider_container,
                    R.id.volume_dialog_bottom_section_container,
                    R.id.volume_dialog_floating_sliders_container,
                )
                .map { view.requireViewById<View>(it) }

        // The compact panel's own material, colour and blur.
        mixer.applyAlphaStyleBackground(AlphaQsView.Body)
        val faces = mixer.context.alphaQsFaces()
        val surface = mixer.background
        if (slidersViewModel.showBlur && surface is GradientDrawable) {
            val blur = mixer.viewRootImpl.createBackgroundBlurDrawable()
            blur.setCornerRadius(
                mixer.resources
                    .getDimensionPixelSize(R.dimen.volume_dialog_background_corner_radius)
                    .toFloat()
            )
            mixer.background = LayerDrawable(arrayOf<Drawable>(blur, surface))
            launchTraced("OMVB#isBlurCurrentlySupported") {
                windowRootViewBlurInteractor.isBlurCurrentlySupported.collect { supported ->
                    blur.setBlurRadius(blurRadius(mixer, supported))
                    surface.setColor(
                        faces?.face(AlphaQsFaces.TILE, false, true)
                            ?: mixer.context.getColor(
                                if (supported) R.color.volume_dialog_view_background_blur
                                else R.color.volume_dialog_view_background_blur_fallback
                            )
                    )
                }
            }
        } else {
            mixer.background = surface?.mutate()
            faces?.let { mixer.background?.setQsFill(it.face(AlphaQsFaces.TILE, false, true)) }
        }
        val ink = faces?.let { Color(it.ink(AlphaQsFaces.TILE, false, true)) }

        launchTraced("OMVB#addTouchableBounds") { dialogViewModel.addTouchableBounds(mixer) }

        val faders =
            MIXER_STREAMS.map { sliderComponentFactory.create(VolumeDialogSliderType.Stream(it)) }
        val keysStream = slidersInteractor.sliders.map { it.slider.audioStream }
        content.setContent {
            PlatformTheme {
                val keys by keysStream.collectAsStateWithLifecycle(null)
                val ringer by ringerViewModel.ringerViewModel.collectAsStateWithLifecycle()
                val captionsVisible by captionsViewModel.isVisible.collectAsStateWithLifecycle()
                val captionsOn by captionsViewModel.isEnable.collectAsStateWithLifecycle()
                ObliqueMixer(
                    faders = faders,
                    streams = MIXER_STREAMS,
                    keysStream = keys,
                    ringer = ringer,
                    captionsVisible = captionsVisible,
                    captionsOn = captionsOn,
                    ink = ink,
                    hapticsViewModelFactory = hapticsViewModelFactory,
                    onRingerMode = ringerViewModel::selectRingerMode,
                    onCaptions = captionsViewModel::onButtonClicked,
                    onFullSheet = settingsViewModel::onButtonClicked,
                    onCollapse = { state.setExpanded(false) },
                )
            }
        }

        state.expanded
            .onEach { expanded ->
                compact.forEach { it.visibility = if (expanded) View.INVISIBLE else View.VISIBLE }
                mixer.visibility = if (expanded) View.VISIBLE else View.GONE
                if (expanded) dialogViewModel.resetDialogTimeout()
            }
            .launchInTraced("OMVB#expanded", this)
    }
}
