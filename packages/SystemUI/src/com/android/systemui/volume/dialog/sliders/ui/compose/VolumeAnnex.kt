/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.volume.dialog.sliders.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.internal.R as InternalR
import com.android.settingslib.volume.shared.model.RingerMode
import com.android.systemui.common.shared.model.Icon as StreamIcon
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
import com.android.systemui.volume.dialog.mixer.ui.compose.modeLabel
import com.android.systemui.volume.dialog.ringer.ui.viewmodel.RingerViewModelState
import com.android.systemui.volume.dialog.sliders.dagger.VolumeDialogSliderComponent
import com.android.systemui.volume.dialog.sliders.ui.VolumeDialogSlider
import com.android.systemui.volume.dialog.sliders.ui.VolumeSliderDimensions
import com.android.systemui.volume.dialog.sliders.ui.viewmodel.VolumeDialogOverscrollViewModel
import com.android.systemui.volume.dialog.sliders.ui.viewmodel.VolumeDialogSliderStateModel
import com.android.systemui.volume.dialog.sliders.ui.viewmodel.VolumeDialogSliderViewModel

/**
 * The Spine & annex compact bar docked on the spine's inner edge: five 1x1 stream buttons
 * displaying only each stream's icon and percentage level in white/primary ink; tapping a button
 * switches which stream the main vertical slider controls.
 */
@Composable
fun VolumeAnnexBar(
    faders: List<VolumeDialogSliderComponent>,
    streams: List<Int>,
    picked: Int?,
    ink: Color?,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = ink ?: MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    val control = dimensionResource(InternalR.dimen.alpha_shape_control)
    val panelCorner = dimensionResource(R.dimen.volume_dialog_background_corner_radius)
    val annexCorner = dimensionResource(R.dimen.alpha_volume_annex_corner)
    val outerCorner = minOf(panelCorner, annexCorner)
    val faceShape = RoundedCornerShape(minOf(control, 14.dp))
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .drawWithContent {
                    drawContent()
                    val stroke = 1.dp.toPx()
                    val half = stroke / 2f
                    val r = (outerCorner.toPx() - half).coerceAtLeast(0f)
                    val w = size.width
                    val h = size.height
                    val edge =
                        Path().apply {
                            if (!mirrored) {
                                moveTo(w, half)
                                lineTo(half + r, half)
                                if (r > 0f) {
                                    arcTo(Rect(half, half, half + 2 * r, half + 2 * r), 270f, -90f, false)
                                }
                                lineTo(half, h - half - r)
                                if (r > 0f) {
                                    arcTo(
                                        Rect(half, h - half - 2 * r, half + 2 * r, h - half),
                                        180f,
                                        -90f,
                                        false,
                                    )
                                }
                                lineTo(w, h - half)
                            } else {
                                moveTo(0f, half)
                                lineTo(w - half - r, half)
                                if (r > 0f) {
                                    arcTo(
                                        Rect(w - half - 2 * r, half, w - half, half + 2 * r),
                                        270f,
                                        90f,
                                        false,
                                    )
                                }
                                lineTo(w - half, h - half - r)
                                if (r > 0f) {
                                    arcTo(
                                        Rect(w - half - 2 * r, h - half - 2 * r, w - half, h - half),
                                        0f,
                                        90f,
                                        false,
                                    )
                                }
                                lineTo(0f, h - half)
                            }
                        }
                    drawPath(edge, color = text.copy(alpha = 0.22f), style = Stroke(stroke))
                }
                .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        faders.forEachIndexed { index, component ->
            val stream = streams[index]
            key(stream) {
                AnnexStreamButton(
                    component = component,
                    on = stream == picked,
                    faceShape = faceShape,
                    text = text,
                    accent = accent,
                    onClick = { onPick(stream) },
                )
            }
        }
    }
}

@Composable
private fun AnnexStreamButton(
    component: VolumeDialogSliderComponent,
    on: Boolean,
    faceShape: RoundedCornerShape,
    text: Color,
    accent: Color,
    onClick: () -> Unit,
) {
    val model by component.sliderViewModel().state.collectAsStateWithLifecycle(null)
    val current = model
    val disabledInk = text.copy(alpha = 0.38f)
    Box(
        Modifier.fillMaxWidth()
            .height(48.dp)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Tab
                selected = on
                if (current != null) contentDescription = current.label
            },
        contentAlignment = Alignment.Center,
    ) {
        if (current != null) {
            val icon = remember(current.icon) { current.icon.ownCopy() }
            val pct = current.percent()
            val enabled = !current.isDisabled
            val styled = hasAlphaSurface() || LocalAlphaQsPackage.current != null
            val onAccent = MaterialTheme.colorScheme.onPrimary
            val lit = if (current.isDisabled) disabledInk else accent
            val ink =
                if (on && styled) alphaQsInk(if (enabled) onAccent else disabledInk, true, enabled, AlphaQsPart.Knob)
                else if (current.isDisabled) disabledInk
                else text
            val faceModifier =
                Modifier.size(38.dp, 40.dp)
                    .clip(faceShape)
                    .then(
                        when {
                            on && styled ->
                                Modifier.background(alphaSurfaceColor(lit))
                                    .alphaStyleSurface(
                                        faceShape,
                                        lit,
                                        ink,
                                        active = true,
                                        enabled = enabled,
                                        part = AlphaQsPart.Knob,
                                    )
                            on ->
                                Modifier.background(lit.copy(alpha = 0.38f))
                                    .border(1.4.dp, lit, faceShape)
                            else -> Modifier
                        }
                    )
            Column(
                faceModifier.padding(vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(icon = icon, tint = ink, modifier = Modifier.size(15.5.dp))
                Spacer(Modifier.height(2.dp))
                Text(
                    text = pct,
                    color = ink,
                    fontSize = 9.sp,
                    fontWeight = if (on) FontWeight.ExtraBold else FontWeight.SemiBold,
                    style = TextStyle(textDirection = TextDirection.Ltr),
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * The Spine & annex main slider stack: the selected stream's level above, the style's slider
 * without a thumb in the middle, and the stream's icon below, which mutes it.
 */
@Composable
fun VolumeAnnexVerticalSlider(
    viewModel: VolumeDialogSliderViewModel,
    overscrollViewModel: VolumeDialogOverscrollViewModel,
    hapticsViewModelFactory: SliderHapticsViewModel.Factory,
    ink: Color?,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle(null)
    val model = state ?: return
    val text = ink ?: MaterialTheme.colorScheme.onSurface
    val itemInk = if (model.isDisabled) text.copy(alpha = 0.38f) else text
    val bandHeight = dimensionResource(R.dimen.alpha_volume_annex_band_height)
    val sliderHeight = dimensionResource(R.dimen.alpha_volume_annex_slider_height)
    val icon = remember(model.icon) { model.icon.ownCopy() }

    Column(modifier = modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(bandHeight), contentAlignment = Alignment.Center) {
            Text(
                text = model.percent(),
                color = itemInk,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.ExtraBold,
                style = TextStyle(textDirection = TextDirection.Ltr),
                maxLines = 1,
            )
        }
        VolumeDialogSlider(
            viewModel = viewModel,
            overscrollViewModel = overscrollViewModel,
            hapticsViewModelFactory = hapticsViewModelFactory,
            isVolumeDialogVertical = true,
            showIcons = false,
            thumbless = true,
            modifier = Modifier.height(sliderHeight),
        )
        Box(
            Modifier.size(48.dp, bandHeight)
                .then(
                    if (!model.isDisabled) Modifier.clickable { viewModel.toggleMuted() }
                    else Modifier
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon = icon, tint = itemInk, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * The Spine & annex expanded mixer: a single 168dp column with sound modes on top, a horizontal
 * slider per stream, and captions, Settings › Sound and collapse at the bottom.
 */
@Composable
fun AnnexMixerColumn(
    faders: List<VolumeDialogSliderComponent>,
    streams: List<Int>,
    picked: Int?,
    ringer: RingerViewModelState,
    captionsVisible: Boolean,
    captionsOn: Boolean,
    ink: Color?,
    hapticsViewModelFactory: SliderHapticsViewModel.Factory,
    onPick: (Int) -> Unit,
    onRingerMode: (RingerMode) -> Unit,
    onCaptions: () -> Unit,
    onSoundSettings: () -> Unit,
    onCollapse: () -> Unit,
) {
    val text = ink ?: MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val control = dimensionResource(InternalR.dimen.alpha_shape_control)
    val face = RoundedCornerShape(minOf(control, 20.dp))
    val edge = dimensionResource(R.dimen.alpha_volume_oblique_edge_margin)
    val tileHeight =
        minOf(
            56.dp,
            (LocalConfiguration.current.screenHeightDp.dp - edge * 2 - ANNEX_COLUMN_FIXED_HEIGHT) /
                faders.size,
        )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            val modes = (ringer as? RingerViewModelState.Available)?.uiModel
            if (modes != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    modes.availableButtons.forEachIndexed { index, button ->
                        val on = index == modes.currentButtonIndex
                        val label = stringResource(modeLabel(button.ringerMode))
                        val styled = hasAlphaSurface() || LocalAlphaQsPackage.current != null
                        val part = if (on) AlphaQsPart.Knob else AlphaQsPart.Button
                        val buttonFace =
                            if (on) accent else MaterialTheme.colorScheme.surfaceContainerHigh
                        val buttonInk =
                            alphaQsInk(if (on) onAccent else text, active = on, part = part)
                        Box(
                            Modifier.size(48.dp)
                                .clickable { if (!on) onRingerMode(button.ringerMode) }
                                .semantics {
                                    role = Role.Tab
                                    selected = on
                                    contentDescription = label
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier.size(40.dp)
                                    .clip(face)
                                    .then(
                                        if (styled) {
                                            Modifier.background(alphaSurfaceColor(buttonFace))
                                                .alphaStyleSurface(
                                                    face,
                                                    buttonFace,
                                                    buttonInk,
                                                    active = on,
                                                    part = part,
                                                )
                                        } else {
                                            Modifier.background(if (on) accent else Color.Transparent)
                                                .border(
                                                    1.dp,
                                                    if (on) accent else text.copy(alpha = 0.3f),
                                                    face,
                                                )
                                        }
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                androidx.compose.material3.Icon(
                                    painterResource(button.imageResId),
                                    contentDescription = null,
                                    tint = buttonInk,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            faders.forEachIndexed { index, component ->
                val stream = streams[index]
                if (index > 0) Spacer(Modifier.height(6.dp))
                key(stream) {
                    AnnexStreamSliderTile(
                        component = component,
                        on = stream == picked,
                        height = tileHeight,
                        hapticsViewModelFactory = hapticsViewModelFactory,
                        onSelect = { onPick(stream) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                if (captionsVisible) {
                    IconButton(onClick = onCaptions) {
                        androidx.compose.material3.Icon(
                            painterResource(
                                if (captionsOn) R.drawable.ic_volume_odi_captions
                                else R.drawable.ic_volume_odi_captions_disabled
                            ),
                            contentDescription = stringResource(R.string.volume_odi_captions_tip),
                            tint = text,
                        )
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
        }
    }
}

private val ANNEX_COLUMN_FIXED_HEIGHT = 164.dp

/**
 * A stream's row in the mixer: the style's horizontal slider without a thumb across the whole row,
 * holding the stream's icon, which mutes it, and its name over its level. The picked stream's row
 * is drawn in the palette's companion and outlined in it, so it stands out even at 0%. A [narrow]
 * row, half a mixer wide, sets its name a little smaller and closer to the icon.
 */
@Composable
internal fun AnnexStreamSliderTile(
    component: VolumeDialogSliderComponent,
    on: Boolean,
    height: Dp,
    hapticsViewModelFactory: SliderHapticsViewModel.Factory,
    onSelect: () -> Unit,
    narrow: Boolean = false,
) {
    val viewModel = component.sliderViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle(null)
    val model = state
    val select by rememberUpdatedState(onSelect)
    val canMute by rememberUpdatedState(model?.isDisabled == false)
    val mute by rememberUpdatedState(viewModel::toggleMuted)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // A row of the mixer, rounded as its buttons are, not as a slider's track.
    val corner = dimensionResource(InternalR.dimen.alpha_shape_control)
    Box(
        Modifier.fillMaxWidth().height(height).pointerInput(rtl) {
            // Touching a row picks its stream for the compact panel; the slider still gets it.
            // A tap on the stream's icon mutes it, and a drag from there sets the level as
            // anywhere on the row: the icon has no touch target of its own over the slider.
            awaitEachGesture {
                val down =
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                select()
                val reach = ICON_REACH.toPx()
                val x = down.position.x
                if (!canMute || (if (rtl) x < size.width - reach else x > reach)) {
                    return@awaitEachGesture
                }
                var moved = Offset.Zero
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        change.consume()
                        mute()
                        break
                    }
                    moved += change.positionChange()
                    if (moved.getDistance() > viewConfiguration.touchSlop) break
                }
            }
        }
    ) {
        if (model != null) {
            AlphaCompanion(enabled = on) {
                VolumeDialogSlider(
                    viewModel = viewModel,
                    overscrollViewModel = component.overscrollViewModel(),
                    hapticsViewModelFactory = hapticsViewModelFactory,
                    isVolumeDialogVertical = false,
                    showIcons = false,
                    dimensions = VolumeSliderDimensions.Horizontal.copy(trackSize = height),
                    thumbless = true,
                    trackCorner = corner,
                    trackOverlay = { fraction, colors ->
                        // On the track, not the row: the slider keeps a minimum thumb slot, so the
                        // track sits a little inside the row's ends.
                        if (on) {
                            val picked = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                            Spacer(
                                Modifier.matchParentSize()
                                    .border(1.4.dp, picked, RoundedCornerShape(corner))
                            )
                        }
                        TrackLabel(model, on, narrow, fraction, colors, !model.isDisabled)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (!model.isDisabled) {
                // The icon's mute for accessibility; touch reaches it through the row.
                Box(
                    Modifier.size(ICON_REACH, height).semantics {
                        role = Role.Button
                        contentDescription = model.label
                        onClick {
                            viewModel.toggleMuted()
                            true
                        }
                    }
                )
            }
        }
    }
}

/** The part of a mixer row, from its start, that the stream's icon takes. */
private val ICON_REACH = 48.dp

/**
 * The stream's icon, name and level over its track, inked as the style inks the track's own icon:
 * one colour over the lit part, the other over the rest.
 */
@Composable
private fun BoxScope.TrackLabel(
    model: VolumeDialogSliderStateModel,
    bold: Boolean,
    narrow: Boolean,
    fraction: () -> Float,
    colors: SliderColors,
    enabled: Boolean,
) {
    val lit = if (enabled) colors.activeTickColor else colors.disabledActiveTickColor
    val unlit = if (enabled) colors.inactiveTickColor else colors.disabledInactiveTickColor
    TrackLabelInk(model, bold, narrow, unlit, fraction) { split ->
        clipRect(left = split) { this@TrackLabelInk.drawContent() }
    }
    TrackLabelInk(model, bold, narrow, lit, fraction) { split ->
        clipRect(right = split) { this@TrackLabelInk.drawContent() }
    }
}

@Composable
private fun BoxScope.TrackLabelInk(
    model: VolumeDialogSliderStateModel,
    bold: Boolean,
    narrow: Boolean,
    color: Color,
    fraction: () -> Float,
    clip: ContentDrawScope.(split: Float) -> Unit,
) {
    // Each ink tints a drawable of its own: a painter sets its tint on the drawable itself.
    val icon = remember(model.icon) { model.icon.ownCopy() }
    val weight = if (bold) FontWeight.Bold else FontWeight.SemiBold
    Row(
        Modifier.matchParentSize()
            .drawWithContent { clip(size.width * fraction()) }
            .padding(start = (ICON_REACH - ICON_SIZE) / 2, end = if (narrow) 8.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon = icon, tint = color, modifier = Modifier.size(ICON_SIZE))
        Spacer(Modifier.width(if (narrow) 8.dp else 12.dp))
        Column {
            Text(
                model.label,
                color = color,
                style =
                    MaterialTheme.typography.labelLarge.copy(
                        fontSize = if (narrow) 11.5.sp else 12.5.sp,
                        lineHeight = 17.sp,
                        fontWeight = weight,
                    ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                model.percent(),
                color = color,
                style =
                    MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = weight,
                        textDirection = TextDirection.Ltr,
                    ),
                maxLines = 1,
            )
        }
    }
}

private val ICON_SIZE = 20.dp

/** A copy of a loaded icon's drawable for one more ink: a painter tints the drawable itself. */
internal fun StreamIcon.ownCopy(): StreamIcon {
    if (this !is StreamIcon.Loaded) return this
    val copy = drawable.constantState?.newDrawable()?.mutate() ?: return this
    return StreamIcon.Loaded(copy, contentDescription, resId, packageName)
}
