/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.volume.dialog.mixer.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
import com.android.systemui.common.ui.compose.AlphaQsPart
import com.android.systemui.common.ui.compose.Icon
import com.android.systemui.common.ui.compose.LocalAlphaQsPackage
import com.android.systemui.common.ui.compose.alphaQsInk
import com.android.systemui.common.ui.compose.alphaStyleSurface
import com.android.systemui.common.ui.compose.alphaSurfaceColor
import com.android.systemui.common.ui.compose.hasAlphaSurface
import com.android.systemui.res.R
import com.android.systemui.volume.dialog.ringer.ui.viewmodel.RingerViewModelState
import com.android.systemui.volume.dialog.sliders.dagger.VolumeDialogSliderComponent
import kotlin.math.roundToInt

/**
 * The Spine & wheel mixer's column, the spine widened: the sound modes on top, a tile per stream
 * (tap one and the wheel beside the column moves it), and captions, Settings › Sound and collapse.
 * The tiles show each level as a number; the wheel is the only slider.
 *
 * @param ink the panel's text colour under the applied style, or null for the theme's
 */
@Composable
fun WheelMixerColumn(
    faders: List<VolumeDialogSliderComponent>,
    streams: List<Int>,
    picked: Int?,
    ringer: RingerViewModelState,
    captionsVisible: Boolean,
    captionsOn: Boolean,
    ink: Color?,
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
    val tile = RoundedCornerShape(minOf(control, 28.dp))
    // On short screens (landscape) the tiles give up height so the column stays on screen.
    val edge = dimensionResource(R.dimen.alpha_volume_oblique_edge_margin)
    val tileHeight =
        minOf(
            56.dp,
            (LocalConfiguration.current.screenHeightDp.dp - edge * 2 - COLUMN_FIXED_HEIGHT) /
                faders.size,
        )

    // "Volume panel on left" turns the dialog right-to-left to move it; the column keeps reading
    // left to right, as Oblique's mixer does.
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
                    StreamTile(
                        component = component,
                        on = stream == picked,
                        height = tileHeight,
                        shape = tile,
                        text = text,
                        onClick = { onPick(stream) },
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
                            tint = if (captionsOn) accent else text,
                        )
                    }
                }
                IconButton(onClick = onSoundSettings) {
                    androidx.compose.material3.Icon(
                        painterResource(R.drawable.ic_settings),
                        contentDescription = stringResource(R.string.accessibility_volume_settings),
                        tint = accent,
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

/** The column's height besides its tiles: padding, the modes, the footer and the gaps. */
private val COLUMN_FIXED_HEIGHT = 164.dp

/** A stream's name and level; the tile holds its place while the level loads. */
@Composable
private fun StreamTile(
    component: VolumeDialogSliderComponent,
    on: Boolean,
    height: Dp,
    shape: Shape,
    text: Color,
    onClick: () -> Unit,
) {
    val viewModel = component.sliderViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle(null)
    val model = state
    val enabled = model?.isDisabled != true
    val styled = hasAlphaSurface() || LocalAlphaQsPackage.current != null
    val tileFace =
        if (on) MaterialTheme.colorScheme.primary
        else if (styled) MaterialTheme.colorScheme.surfaceContainerHigh
        else text.copy(alpha = 0.08f)
    val ink =
        alphaQsInk(
            if (on) MaterialTheme.colorScheme.onPrimary else text,
            active = on,
            enabled = enabled,
            part = AlphaQsPart.Tile,
        )
    Row(
        Modifier.fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(alphaSurfaceColor(tileFace))
            .then(
                if (styled) {
                    Modifier.alphaStyleSurface(
                        shape,
                        tileFace,
                        ink,
                        active = on,
                        enabled = enabled,
                        iconTile = true,
                        part = AlphaQsPart.Tile,
                    )
                } else Modifier
            )
            .clickable(onClick = onClick)
            .semantics { selected = on }
            .padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (model != null) {
            val icon = remember(model.icon) { model.icon.ownCopy() }
            Box(
                Modifier.size(44.dp, height)
                    .then(
                        if (!model.isDisabled) {
                            Modifier.clickable { viewModel.toggleMuted() }
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon = icon, tint = ink, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(
                    model.label,
                    color = ink,
                    fontSize = 12.5.sp,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${model.value.roundToInt()} / ${model.valueRange.endInclusive.roundToInt()}",
                    color = ink.copy(alpha = 0.85f),
                    style =
                        MaterialTheme.typography.labelSmall.copy(
                            textDirection = TextDirection.ContentOrLtr
                        ),
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * A copy of a loaded icon. The wheel draws the same stream's drawable, and a painter sets its tint
 * on the drawable itself, so a shared one would take the selected tile's ink in the hub too.
 */
private fun StreamIcon.ownCopy(): StreamIcon {
    if (this !is StreamIcon.Loaded) return this
    val copy = drawable.constantState?.newDrawable()?.mutate() ?: return this
    return StreamIcon.Loaded(copy, contentDescription, resId, packageName)
}
