/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.volume.dialog.mixer.ui.compose

import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.internal.R as InternalR
import com.android.settingslib.volume.shared.model.RingerMode
import com.android.systemui.common.ui.compose.AlphaCompanion
import com.android.systemui.common.ui.compose.AlphaQsPart
import com.android.systemui.common.ui.compose.Icon
import com.android.systemui.common.ui.compose.LocalAlphaQsPackage
import com.android.systemui.common.ui.compose.alphaQsInk
import com.android.systemui.common.ui.compose.alphaStyleSurface
import com.android.systemui.common.ui.compose.alphaSurfaceColor
import com.android.systemui.common.ui.compose.hasAlphaSurface
import com.android.systemui.haptics.slider.compose.ui.SliderHapticsViewModel
import com.android.systemui.res.R
import com.android.systemui.volume.dialog.ringer.ui.viewmodel.RingerViewModelState
import com.android.systemui.volume.dialog.sliders.dagger.VolumeDialogSliderComponent
import com.android.systemui.volume.dialog.sliders.ui.VolumeDialogSlider
import com.android.systemui.volume.dialog.sliders.ui.compose.percent
import kotlin.math.sin

/**
 * Oblique's mixer: a header, every stream on a slider leaning like the compact panel's, and the
 * sound modes and captions in one row. Each slider's icon, level as a percentage and name sit
 * under its foot, in the panel's ink. The slider of the stream the volume keys move is drawn in
 * the palette's companion, so it stands out among the five.
 *
 * @param ink the panel's text colour under the applied style, or null for the theme's
 */
@Composable
fun ObliqueMixer(
    faders: List<VolumeDialogSliderComponent>,
    streams: List<Int>,
    keysStream: Int?,
    ringer: RingerViewModelState,
    captionsVisible: Boolean,
    captionsOn: Boolean,
    ink: Color?,
    hapticsViewModelFactory: SliderHapticsViewModel.Factory,
    onRingerMode: (RingerMode) -> Unit,
    onCaptions: () -> Unit,
    onSoundSettings: () -> Unit,
    onCollapse: () -> Unit,
) {
    val text = ink ?: MaterialTheme.colorScheme.onSurface
    val quiet = text.copy(alpha = 0.72f)
    val off = text.copy(alpha = 0.38f)
    val padding = dimensionResource(R.dimen.alpha_volume_mixer_padding)
    // Narrower screens take narrower columns, and short ones (landscape) shorter sliders, so the
    // mixer stays on screen; the header, labels and modes keep their sizes.
    val screen = LocalConfiguration.current
    val edge = dimensionResource(R.dimen.alpha_volume_oblique_edge_margin)
    val column =
        minOf(
            dimensionResource(R.dimen.alpha_volume_mixer_column_width),
            (screen.screenWidthDp.dp - edge * 2 - padding * 2) / faders.size,
        )
    val length =
        minOf(
            dimensionResource(R.dimen.alpha_volume_mixer_slider_height),
            screen.screenHeightDp.dp - edge * 2 - padding * 2 - FIXED_HEIGHT,
        )
    val lean = integerResource(R.integer.alpha_volume_oblique_tilt).toFloat()
    // "Volume panel on left" turns the dialog right-to-left to move it. The mixer keeps reading
    // left to right, and only its lean mirrors: the tops lean toward the panel's edge, and the
    // labels follow each slider's foot.
    val left = LocalLayoutDirection.current == LayoutDirection.Rtl
    val tilt = if (left) -lean else lean
    val foot = length / 2 * sin(Math.toRadians(lean.toDouble())).toFloat()
    val footOffset = if (left) foot else -foot
    val level = TextDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(Modifier.width(column * faders.size + padding * 2).padding(padding)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.alpha_volume_mixer_title),
                        color = text,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    val keysIndex = streams.indexOf(keysStream)
                    if (keysIndex >= 0) {
                        val keysState by
                            faders[keysIndex]
                                .sliderViewModel()
                                .state
                                .collectAsStateWithLifecycle(null)
                        keysState?.let {
                            Text(
                                stringResource(R.string.alpha_volume_mixer_keys, it.label),
                                color = quiet,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                IconButton(onClick = onSoundSettings) {
                    androidx.compose.material3.Icon(
                        painterResource(R.drawable.ic_settings),
                        contentDescription = stringResource(R.string.accessibility_volume_settings),
                        tint = text,
                    )
                }
                IconButton(onClick = onCollapse) {
                    androidx.compose.material3.Icon(
                        painterResource(R.drawable.alpha_ic_volume_collapse),
                        contentDescription = stringResource(R.string.alpha_volume_collapse),
                        tint = text,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row {
                faders.forEachIndexed { index, component ->
                    val sliderState by
                        component.sliderViewModel().state.collectAsStateWithLifecycle(null)
                    val model = sliderState
                    val keys = streams[index] == keysStream
                    Column(
                        Modifier.width(column),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.size(
                                    dimensionResource(R.dimen.volume_dialog_slider_width),
                                    length,
                                )
                                .graphicsLayer { rotationZ = tilt }
                        ) {
                            AlphaCompanion(enabled = keys) {
                                VolumeDialogSlider(
                                    viewModel = component.sliderViewModel(),
                                    overscrollViewModel = component.overscrollViewModel(),
                                    hapticsViewModelFactory = hapticsViewModelFactory,
                                    isVolumeDialogVertical = true,
                                    showIcons = false,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        if (model != null) {
                            Column(
                                Modifier.offset(x = footOffset),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                val ink = if (model.isDisabled) off else text
                                Icon(
                                    icon = model.icon,
                                    tint = ink,
                                    modifier =
                                        Modifier.size(20.dp)
                                            .then(
                                                if (!model.isDisabled) {
                                                    Modifier.clickable {
                                                        component.sliderViewModel().toggleMuted()
                                                    }
                                                } else {
                                                    Modifier
                                                }
                                            ),
                                )
                                Text(
                                    model.percent(),
                                    color = ink,
                                    style =
                                        MaterialTheme.typography.labelLarge.copy(
                                            textDirection = level
                                        ),
                                    fontWeight =
                                        if (keys) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                                Text(
                                    model.label,
                                    color = if (model.isDisabled) off else quiet,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight =
                                        if (keys) FontWeight.SemiBold else FontWeight.Normal,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(column),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            ModesRow(ringer, captionsVisible, captionsOn, text, onRingerMode, onCaptions)
        }
    }
}

/** The sound modes, each one tap away, and captions when Live Caption is available. */
@Composable
private fun ModesRow(
    ringer: RingerViewModelState,
    captionsVisible: Boolean,
    captionsOn: Boolean,
    text: Color,
    onRingerMode: (RingerMode) -> Unit,
    onCaptions: () -> Unit,
) {
    val buttons = (ringer as? RingerViewModelState.Available)?.uiModel
    if (buttons == null && !captionsVisible) return
    val corner = dimensionResource(InternalR.dimen.alpha_shape_control)
    val outer = RoundedCornerShape(corner + 4.dp)
    val inner = RoundedCornerShape(corner)
    val styled = hasAlphaSurface() || LocalAlphaQsPackage.current != null
    val barFace =
        if (styled) MaterialTheme.colorScheme.surfaceContainerHigh else text.copy(alpha = 0.08f)
    Row(
        Modifier.height(48.dp)
            .clip(outer)
            .background(alphaSurfaceColor(barFace))
            .then(
                if (styled) {
                    Modifier.alphaStyleSurface(
                        outer,
                        barFace,
                        text,
                        active = false,
                        part = AlphaQsPart.Bar,
                    )
                } else Modifier
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        buttons?.availableButtons?.forEachIndexed { index, button ->
            val on = index == buttons.currentButtonIndex
            Segment(
                icon = button.imageResId,
                label = stringResource(modeLabel(button.ringerMode)),
                on = on,
                text = text,
                shape = inner,
                onClick = { if (!on) onRingerMode(button.ringerMode) },
            )
        }
        if (captionsVisible) {
            Segment(
                icon =
                    if (captionsOn) R.drawable.ic_volume_odi_captions
                    else R.drawable.ic_volume_odi_captions_disabled,
                label = stringResource(R.string.volume_odi_captions_tip),
                on = captionsOn,
                text = text,
                shape = inner,
                onClick = onCaptions,
                labelVisible = false,
            )
        }
    }
}

@Composable
private fun RowScope.Segment(
    icon: Int,
    label: String,
    on: Boolean,
    text: Color,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    labelVisible: Boolean = true,
) {
    val ink = modeInk(on, text)
    Row(
        Modifier.weight(1f)
            .fillMaxHeight()
            .clip(shape)
            .then(modeFace(on, shape, ink))
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Tab
                selected = on
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        androidx.compose.material3.Icon(
            painterResource(icon),
            contentDescription = if (labelVisible) null else label,
            tint = ink,
            modifier = Modifier.size(18.dp),
        )
        if (labelVisible) {
            Spacer(Modifier.width(6.dp))
            Text(
                label,
                color = ink,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Oblique's sound modes in the compact panel: a row over the slider, each mode one tap away and
 * the chosen one on the accent. Nothing opens, so the panel keeps its size.
 *
 * @param ink the panel's text colour under the applied style, or null for the theme's
 */
@Composable
fun ObliqueModes(ringer: RingerViewModelState, ink: Color?, onRingerMode: (RingerMode) -> Unit) {
    val buttons = (ringer as? RingerViewModelState.Available)?.uiModel ?: return
    val text = ink ?: MaterialTheme.colorScheme.onSurface
    val face = dimensionResource(R.dimen.alpha_volume_oblique_modes_face)
    val shape =
        RoundedCornerShape(minOf(dimensionResource(InternalR.dimen.alpha_shape_control), face / 2))
    // The modes keep their order with the panel on the left, as the mixer's row does.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(Modifier.fillMaxSize()) {
            buttons.availableButtons.forEachIndexed { index, button ->
                val on = index == buttons.currentButtonIndex
                val label = stringResource(modeLabel(button.ringerMode))
                val press = remember { MutableInteractionSource() }
                val iconInk = modeInk(on, text)
                Box(
                    Modifier.weight(1f)
                        .fillMaxHeight()
                        .clickable(interactionSource = press, indication = null) {
                            if (!on) onRingerMode(button.ringerMode)
                        }
                        .semantics {
                            role = Role.Tab
                            selected = on
                            contentDescription = label
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(face)
                            .clip(shape)
                            .then(modeFace(on, shape, iconInk))
                            .indication(press, ripple()),
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.material3.Icon(
                            painterResource(button.imageResId),
                            contentDescription = null,
                            tint = iconInk,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

/** The chosen sound mode's face: the accent, in the applied style's material for it. */
@Composable
internal fun modeFace(on: Boolean, shape: Shape, ink: Color): Modifier {
    if (!on) return Modifier
    val face = MaterialTheme.colorScheme.primary
    return if (hasAlphaSurface() || LocalAlphaQsPackage.current != null) {
        Modifier.background(alphaSurfaceColor(face))
            .alphaStyleSurface(shape, face, ink, active = true, part = AlphaQsPart.Knob)
    } else {
        Modifier.background(face)
    }
}

/** A sound mode's icon and label: on the chosen mode's face, or in the panel's [text]. */
@Composable
internal fun modeInk(on: Boolean, text: Color): Color =
    if (on) alphaQsInk(MaterialTheme.colorScheme.onPrimary, active = true, part = AlphaQsPart.Knob)
    else text

/** The mixer's height besides its sliders: header, spacing, labels and the modes row. */
private val FIXED_HEIGHT = 196.dp

/** A sound mode's name, as the drawer's buttons are named. */
internal fun modeLabel(mode: RingerMode): Int =
    when (mode.value) {
        AudioManager.RINGER_MODE_VIBRATE -> R.string.volume_ringer_status_vibrate
        AudioManager.RINGER_MODE_SILENT -> R.string.volume_ringer_status_silent
        else -> R.string.volume_ringer_status_normal
    }
