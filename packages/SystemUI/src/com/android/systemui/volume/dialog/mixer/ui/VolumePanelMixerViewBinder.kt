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
import com.android.systemui.volume.dialog.mixer.ui.compose.ObliqueModes
import com.android.systemui.volume.dialog.mixer.ui.compose.VolumeDeck
import com.android.systemui.volume.dialog.ringer.ui.viewmodel.VolumeDialogRingerDrawerViewModel
import com.android.systemui.volume.dialog.sliders.dagger.VolumeDialogSliderComponent
import com.android.systemui.volume.dialog.sliders.domain.interactor.VolumeDialogSlidersInteractor
import com.android.systemui.volume.dialog.sliders.domain.model.VolumeDialogSliderType
import com.android.systemui.volume.dialog.sliders.ui.compose.AnnexMixerColumn
import com.android.systemui.volume.dialog.sliders.ui.compose.VolumeAnnexBar
import com.android.systemui.volume.dialog.sliders.ui.compose.VolumeAnnexVerticalSlider
import com.android.systemui.volume.dialog.sliders.ui.viewmodel.VolumeDialogSlidersViewModel
import com.android.systemui.volume.dialog.ui.binder.ViewBinder
import com.android.systemui.volume.dialog.ui.utils.applyAnnexBacking
import com.android.systemui.volume.dialog.ui.viewmodel.VolumeDialogViewModel
import com.android.systemui.window.domain.interactor.WindowRootViewBlurInteractor
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import org.lineageos.internal.util.VolumePanelLayout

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
 * Binds the mixer that the Oblique and Spine & annex panels expand into, and the deck layouts'
 * panel, which draws its own; does nothing in the standard layout. Oblique's puts every stream on its own leaning slider. Spine & annex's lists the
 * streams in a column of sliders, and its annex picks the stream the spine's slider moves. Both
 * carry the sound modes, captions, and the way to Settings › Sound. Oblique's compact panel also
 * holds its sound modes in a row here.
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
        view.findViewById<ComposeView>(R.id.alpha_volume_deck)?.let {
            bindDeck(view, it)
            return
        }
        val mixer: View = view.findViewById(R.id.alpha_volume_mixer) ?: return
        val card: View = mixer.requireViewById(R.id.alpha_volume_mixer_card)
        val content: ComposeView = mixer.requireViewById(R.id.alpha_volume_mixer_content)
        val annexBar: ComposeView? = view.findViewById(R.id.alpha_volume_annex_bar)
        val compact =
            listOf(
                    R.id.volume_dialog_background,
                    R.id.volume_dialog_stream_block,
                    R.id.alpha_volume_mode_row,
                    R.id.alpha_volume_annex_bar,
                    R.id.volume_dialog_top_section_container,
                    R.id.volume_dialog_main_slider_container,
                    R.id.volume_dialog_bottom_section_container,
                    R.id.volume_dialog_floating_sliders_container,
                )
                .mapNotNull { view.findViewById<View>(it) }

        val ink = applyPanelSurface(card)
        view.findViewById<ComposeView>(R.id.alpha_volume_mode_row)?.setContent {
            PlatformTheme {
                AlphaQsScope {
                    val ringer by ringerViewModel.ringerViewModel.collectAsStateWithLifecycle()
                    ObliqueModes(ringer, ink, ringerViewModel::selectRingerMode)
                }
            }
        }

        launchTraced("VPMVB#addTouchableBounds") { dialogViewModel.addTouchableBounds(mixer) }

        val faders =
            MIXER_STREAMS.map { sliderComponentFactory.create(VolumeDialogSliderType.Stream(it)) }
        val keysStream = slidersInteractor.sliders.map { it.slider.audioStream }
        if (annexBar != null) {
            state.holdsOtherStreams = true
            bindAnnexMixer(view, annexBar, content, faders, keysStream, ink)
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

    /**
     * Gives [card] the compact panel's own material, colour and blur, and returns the ink for what
     * sits on it under the applied style, or null for the theme's.
     */
    private fun CoroutineScope.applyPanelSurface(card: View): Color? {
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
        return faces?.let { Color(it.ink(AlphaQsFaces.TILE, false, true)) }
    }

    /**
     * Pocket bento, Top canopy and Duo rail: one Compose panel on the card draws the compact panel
     * and the mixer, and the keys' slider. The card follows the panel's size; for Top canopy its
     * centred anchor takes the expanded mixer's height so the compact bar sits slightly above
     * centre and unfolds downward into exact centre.
     */
    private fun CoroutineScope.bindDeck(view: View, deck: ComposeView) {
        val card: View = view.requireViewById(R.id.alpha_volume_deck_card)
        val anchor: View? = view.findViewById(R.id.alpha_volume_canopy_anchor)
        val layout = card.tag as? Int ?: VolumePanelLayout.POCKET_BENTO
        val ink = applyPanelSurface(card)
        // Duo rail sets its second stream from the compact panel, and every deck's mixer stays on
        // screen a moment as it folds away: neither may hand the volume keys their stream.
        state.holdsOtherStreams = true
        val faders =
            MIXER_STREAMS.map { sliderComponentFactory.create(VolumeDialogSliderType.Stream(it)) }
        val keysStream = slidersInteractor.sliders.map { it.slider.audioStream }
        fun anchorHeight(mixerHeightPx: Int) {
            if (anchor != null && anchor.minimumHeight != mixerHeightPx) {
                anchor.minimumHeight = mixerHeightPx
            }
        }
        deck.setContent {
            PlatformTheme {
                AlphaQsScope {
                    val main by slidersViewModel.sliders.collectAsStateWithLifecycle(null)
                    val keys by keysStream.collectAsStateWithLifecycle(null)
                    val expanded by state.expanded.collectAsStateWithLifecycle()
                    val ringer by ringerViewModel.ringerViewModel.collectAsStateWithLifecycle()
                    val captionsVisible by captionsViewModel.isVisible.collectAsStateWithLifecycle()
                    val captionsOn by captionsViewModel.isEnable.collectAsStateWithLifecycle()
                    main?.let {
                        VolumeDeck(
                            layout = layout,
                            keys = it.sliderComponent,
                            keysStream = keys,
                            faders = faders,
                            streams = MIXER_STREAMS,
                            expanded = expanded,
                            ringer = ringer,
                            captionsVisible = captionsVisible,
                            captionsOn = captionsOn,
                            ink = ink,
                            hapticsViewModelFactory = hapticsViewModelFactory,
                            onRingerMode = ringerViewModel::selectRingerMode,
                            onCaptions = captionsViewModel::onButtonClicked,
                            onSoundSettings = ::openSoundSettings,
                            onExpand = state::setExpanded,
                            onAnchorHeight = ::anchorHeight,
                        )
                    }
                }
            }
        }
        state.expanded
            .onEach { dialogViewModel.resetDialogTimeout() }
            .launchInTraced("VPMVB#deckExpanded", this)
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

    private fun CoroutineScope.bindAnnexMixer(
        view: View,
        annexBar: ComposeView,
        content: ComposeView,
        faders: List<VolumeDialogSliderComponent>,
        keysStream: Flow<Int>,
        ink: Color?,
    ) {
        applyAnnexBacking(annexBar, slidersViewModel.showBlur, windowRootViewBlurInteractor)
        // The stream picked on the annex or in the mixer, until then the one the volume keys move.
        val picked = combine(state.pickedStream, keysStream) { picked, keys -> picked ?: keys }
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
                            state.pickStream(pickedStream)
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
                            state.pickStream(pickedStream)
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
