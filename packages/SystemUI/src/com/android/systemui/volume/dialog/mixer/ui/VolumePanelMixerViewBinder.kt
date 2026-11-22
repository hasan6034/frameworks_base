/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.volume.dialog.mixer.ui

import android.content.Intent
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.media.AudioManager
import android.provider.Settings
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.app.tracing.coroutines.launchInTraced
import com.android.app.tracing.coroutines.launchTraced
import com.android.compose.theme.PlatformTheme
import com.android.internal.graphics.drawable.AlphaQsFaces
import com.android.systemui.common.ui.compose.AlphaQsScope
import com.android.systemui.common.ui.drawable.AlphaQsView
import com.android.systemui.common.ui.drawable.alphaQsFaces
import com.android.systemui.common.ui.drawable.applyAlphaStyleBackground
import com.android.systemui.common.ui.drawable.setQsFill
import com.android.systemui.haptics.slider.compose.ui.SliderHapticsViewModel
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.res.R
import com.android.systemui.volume.Events
import com.android.systemui.volume.dialog.captions.ui.viewmodel.VolumeDialogCaptionsButtonViewModel
import com.android.systemui.volume.dialog.dagger.scope.VolumeDialogScope
import com.android.systemui.volume.dialog.domain.interactor.VolumeDialogVisibilityInteractor
import com.android.systemui.volume.dialog.mixer.VolumePanelMixerState
import com.android.systemui.volume.dialog.mixer.ui.compose.ObliqueMixer
import com.android.systemui.volume.dialog.mixer.ui.compose.WheelMixerColumn
import com.android.systemui.volume.dialog.ringer.ui.viewmodel.VolumeDialogRingerDrawerViewModel
import com.android.systemui.volume.dialog.sliders.dagger.VolumeDialogSliderComponent
import com.android.systemui.volume.dialog.sliders.domain.interactor.VolumeDialogSlidersInteractor
import com.android.systemui.volume.dialog.sliders.domain.model.VolumeDialogSliderType
import com.android.systemui.volume.dialog.sliders.ui.compose.AnnexMixerColumn
import com.android.systemui.volume.dialog.sliders.ui.compose.VolumeAnnexBar
import com.android.systemui.volume.dialog.sliders.ui.compose.VolumeAnnexVerticalSlider
import com.android.systemui.volume.dialog.sliders.ui.compose.VolumeWheel
import com.android.systemui.volume.dialog.sliders.ui.viewmodel.VolumeDialogSlidersViewModel
import com.android.systemui.volume.dialog.ui.binder.ViewBinder
import com.android.systemui.volume.dialog.ui.utils.applyAnnexBacking
import com.android.systemui.volume.dialog.ui.utils.applyWheelBacking
import com.android.systemui.volume.dialog.ui.viewmodel.VolumeDialogViewModel
import com.android.systemui.window.domain.interactor.WindowRootViewBlurInteractor
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

private fun blurRadius(view: View, supported: Boolean): Int =
    if (supported) {
        view.resources.getDimensionPixelSize(R.dimen.volume_dialog_background_surface_blur_radius)
    } else {
        0
    }

/** The streams the mixer shows, in the order of the full volume sheet. */
private val MIXER_STREAMS =
    listOf(
        AudioManager.STREAM_MUSIC,
        AudioManager.STREAM_VOICE_CALL,
        AudioManager.STREAM_RING,
        AudioManager.STREAM_NOTIFICATION,
        AudioManager.STREAM_ALARM,
    )

/**
 * Binds the mixer that the Oblique and Spine & wheel panels expand into; does nothing in the
 * standard layout. Oblique's puts every stream on its own leaning slider. Spine & wheel's lists the
 * streams in a column, and its wheel moves the one picked there. Both carry the sound modes,
 * captions, and the way to Settings › Sound.
 */
@VolumeDialogScope
class VolumePanelMixerViewBinder
@Inject
constructor(
    private val state: VolumePanelMixerState,
    private val dialogViewModel: VolumeDialogViewModel,
    private val slidersInteractor: VolumeDialogSlidersInteractor,
    private val sliderComponentFactory: VolumeDialogSliderComponent.Factory,
    private val ringerViewModel: VolumeDialogRingerDrawerViewModel,
    private val captionsViewModel: VolumeDialogCaptionsButtonViewModel,
    private val visibilityInteractor: VolumeDialogVisibilityInteractor,
    private val activityStarter: ActivityStarter,
    private val hapticsViewModelFactory: SliderHapticsViewModel.Factory,
    private val slidersViewModel: VolumeDialogSlidersViewModel,
    private val windowRootViewBlurInteractor: WindowRootViewBlurInteractor,
) : ViewBinder {

    override fun CoroutineScope.bind(view: View) {
        val mixer: View = view.findViewById(R.id.alpha_volume_mixer) ?: return
        val card: View = mixer.requireViewById(R.id.alpha_volume_mixer_card)
        val content: ComposeView = mixer.requireViewById(R.id.alpha_volume_mixer_content)
        val wheel: ComposeView? = mixer.findViewById(R.id.alpha_volume_mixer_wheel)
        val annexBar: ComposeView? = view.findViewById(R.id.alpha_volume_annex_bar)
        val compact =
            listOf(
                    R.id.volume_dialog_background,
                    R.id.volume_dialog_stream_block,
                    R.id.alpha_volume_wheel_readout,
                    R.id.alpha_volume_annex_bar,
                    R.id.volume_dialog_top_section_container,
                    R.id.volume_dialog_main_slider_container,
                    R.id.volume_dialog_bottom_section_container,
                    R.id.volume_dialog_floating_sliders_container,
                )
                .mapNotNull { view.findViewById<View>(it) }

        // The compact panel's own material, colour and blur.
        card.applyAlphaStyleBackground(AlphaQsView.Body)
        val faces = card.context.alphaQsFaces()
        val surface = card.background
        if (slidersViewModel.showBlur && surface is GradientDrawable) {
            val blur = card.viewRootImpl.createBackgroundBlurDrawable()
            blur.setCornerRadius(
                card.resources
                    .getDimensionPixelSize(R.dimen.volume_dialog_background_corner_radius)
                    .toFloat()
            )
            card.background = LayerDrawable(arrayOf<Drawable>(blur, surface))
            launchTraced("VPMVB#isBlurCurrentlySupported") {
                windowRootViewBlurInteractor.isBlurCurrentlySupported.collect { supported ->
                    blur.setBlurRadius(blurRadius(card, supported))
                    surface.setColor(
                        faces?.face(AlphaQsFaces.TILE, false, true)
                            ?: card.context.getColor(
                                if (supported) R.color.volume_dialog_view_background_blur
                                else R.color.volume_dialog_view_background_blur_fallback
                            )
                    )
                }
            }
        } else {
            card.background = surface?.mutate()
            faces?.let { card.background?.setQsFill(it.face(AlphaQsFaces.TILE, false, true)) }
        }
        val ink = faces?.let { Color(it.ink(AlphaQsFaces.TILE, false, true)) }

        launchTraced("VPMVB#addTouchableBounds") { dialogViewModel.addTouchableBounds(mixer) }

        val faders =
            MIXER_STREAMS.map { sliderComponentFactory.create(VolumeDialogSliderType.Stream(it)) }
        val keysStream = slidersInteractor.sliders.map { it.slider.audioStream }
        if (annexBar != null) {
            state.hasAnnex = true
            bindAnnexMixer(view, annexBar, content, faders, keysStream, ink)
        } else if (wheel != null) {
            bindWheelMixer(wheel, content, faders, keysStream, ink)
        } else {
            bindObliqueMixer(content, faders, keysStream, ink)
        }

        state.expanded
            .onEach { expanded ->
                compact.forEach { it.visibility = if (expanded) View.INVISIBLE else View.VISIBLE }
                mixer.visibility = if (expanded) View.VISIBLE else View.GONE
                dialogViewModel.resetDialogTimeout()
            }
            .launchInTraced("VPMVB#expanded", this)
    }

    private fun bindObliqueMixer(
        content: ComposeView,
        faders: List<VolumeDialogSliderComponent>,
        keysStream: Flow<Int>,
        ink: Color?,
    ) {
        content.setContent {
            PlatformTheme {
                AlphaQsScope {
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
                        onSoundSettings = ::openSoundSettings,
                        onCollapse = { state.setExpanded(false) },
                    )
                }
            }
        }
    }

    private fun CoroutineScope.bindWheelMixer(
        wheel: ComposeView,
        content: ComposeView,
        faders: List<VolumeDialogSliderComponent>,
        keysStream: Flow<Int>,
        ink: Color?,
    ) {
        applyWheelBacking(wheel, slidersViewModel.showBlur, windowRootViewBlurInteractor)
        // The stream picked in the column, until then the one the volume keys move.
        val picked = combine(state.wheelStream, keysStream) { picked, keys -> picked ?: keys }
        wheel.setContent {
            PlatformTheme {
                AlphaQsScope {
                    val stream by picked.collectAsStateWithLifecycle(null)
                    val index = MIXER_STREAMS.indexOf(stream)
                    if (index >= 0) {
                        key(index) {
                            VolumeWheel(faders[index].sliderViewModel(), hapticsViewModelFactory)
                        }
                    }
                }
            }
        }
        content.setContent {
            PlatformTheme {
                AlphaQsScope {
                    val stream by picked.collectAsStateWithLifecycle(null)
                    val ringer by ringerViewModel.ringerViewModel.collectAsStateWithLifecycle()
                    val captionsVisible by captionsViewModel.isVisible.collectAsStateWithLifecycle()
                    val captionsOn by captionsViewModel.isEnable.collectAsStateWithLifecycle()
                    WheelMixerColumn(
                        faders = faders,
                        streams = MIXER_STREAMS,
                        picked = stream,
                        ringer = ringer,
                        captionsVisible = captionsVisible,
                        captionsOn = captionsOn,
                        ink = ink,
                        onPick = { pickedStream ->
                            state.setWheelStream(pickedStream)
                            dialogViewModel.resetDialogTimeout()
                        },
                        onRingerMode = ringerViewModel::selectRingerMode,
                        onCaptions = captionsViewModel::onButtonClicked,
                        onSoundSettings = ::openSoundSettings,
                        onCollapse = { state.setExpanded(false) },
                    )
                }
            }
        }
    }

    private fun CoroutineScope.bindAnnexMixer(
        view: View,
        annexBar: ComposeView,
        content: ComposeView,
        faders: List<VolumeDialogSliderComponent>,
        keysStream: Flow<Int>,
        ink: Color?,
    ) {
        applyAnnexBacking(annexBar, slidersViewModel.showBlur, windowRootViewBlurInteractor)
        val picked = combine(state.wheelStream, keysStream) { picked, keys -> picked ?: keys }
        val mainSlider: ComposeView = view.requireViewById(R.id.volume_dialog_slider)
        annexBar.setContent {
            PlatformTheme {
                AlphaQsScope {
                    val stream by picked.collectAsStateWithLifecycle(null)
                    VolumeAnnexBar(
                        faders = faders,
                        streams = MIXER_STREAMS,
                        picked = stream,
                        ink = ink,
                        onPick = { pickedStream ->
                            state.setWheelStream(pickedStream)
                            dialogViewModel.resetDialogTimeout()
                        },
                    )
                }
            }
        }
        mainSlider.setContent {
            PlatformTheme {
                AlphaQsScope {
                    val stream by picked.collectAsStateWithLifecycle(null)
                    val index = MIXER_STREAMS.indexOf(stream).let { if (it >= 0) it else 0 }
                    key(index) {
                        VolumeAnnexVerticalSlider(
                            viewModel = faders[index].sliderViewModel(),
                            overscrollViewModel = faders[index].overscrollViewModel(),
                            hapticsViewModelFactory = hapticsViewModelFactory,
                            ink = ink,
                        )
                    }
                }
            }
        }
        content.setContent {
            PlatformTheme {
                AlphaQsScope {
                    val stream by picked.collectAsStateWithLifecycle(null)
                    val ringer by ringerViewModel.ringerViewModel.collectAsStateWithLifecycle()
                    val captionsVisible by captionsViewModel.isVisible.collectAsStateWithLifecycle()
                    val captionsOn by captionsViewModel.isEnable.collectAsStateWithLifecycle()
                    AnnexMixerColumn(
                        faders = faders,
                        streams = MIXER_STREAMS,
                        picked = stream,
                        ringer = ringer,
                        captionsVisible = captionsVisible,
                        captionsOn = captionsOn,
                        ink = ink,
                        hapticsViewModelFactory = hapticsViewModelFactory,
                        onPick = { pickedStream ->
                            state.setWheelStream(pickedStream)
                            dialogViewModel.resetDialogTimeout()
                        },
                        onRingerMode = ringerViewModel::selectRingerMode,
                        onCaptions = captionsViewModel::onButtonClicked,
                        onSoundSettings = ::openSoundSettings,
                        onCollapse = { state.setExpanded(false) },
                    )
                }
            }
        }
    }

    /** The mixer already shows every stream, so its settings button goes to Settings › Sound. */
    private fun openSoundSettings() {
        visibilityInteractor.dismissDialog(Events.DISMISS_REASON_SETTINGS_CLICKED)
        activityStarter.startActivityDismissingKeyguard(
            /* intent = */ Intent(Settings.ACTION_SOUND_SETTINGS),
            /* onlyProvisioned = */ false,
            /* dismissShade = */ true,
            /* disallowEnterPictureInPictureWhileLaunching = */ false,
            /* callback = */ null,
            /* flags = */ Intent.FLAG_ACTIVITY_REORDER_TO_FRONT,
            /* animationController = */ null,
            /* userHandle = */ null,
        )
    }
}
