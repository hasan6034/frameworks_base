/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.volume.dialog.sliders.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.systemui.common.ui.compose.AlphaQsPart
import com.android.systemui.common.ui.compose.Icon
import com.android.systemui.common.ui.compose.LocalAlphaQsPackage
import com.android.systemui.common.ui.compose.alphaQsInk
import com.android.systemui.common.ui.compose.alphaStyleSurface
import com.android.systemui.common.ui.compose.alphaSurfaceColor
import com.android.systemui.common.ui.compose.hasAlphaSurface
import com.android.systemui.res.R
import com.android.systemui.volume.dialog.sliders.ui.viewmodel.VolumeDialogSliderViewModel
import kotlin.math.roundToInt

/**
 * The Oblique panel's stream block: the stream's icon, its name read upward and its level in
 * steps, on the slider's lit colour. The slider carries the stream for TalkBack, so the block is
 * left out of the accessibility tree.
 */
@Composable
fun VolumeDialogStreamBlock(viewModel: VolumeDialogSliderViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle(null)
    val model = state ?: return
    val inset = dimensionResource(R.dimen.alpha_volume_oblique_block_inset)
    // Inside the panel's rim, concentric with its corners; square where it meets the slider.
    val corner =
        (dimensionResource(R.dimen.volume_dialog_background_corner_radius) - inset)
            .coerceAtLeast(0.dp)
    val colors = MaterialTheme.colorScheme
    // "Volume panel on left" turns the dialog right-to-left; a level has no letters to set its
    // direction, so it would read "30 /" there.
    val level = TextDirection.ContentOrLtr
    val enabled = !model.isDisabled
    val styled = hasAlphaSurface() || LocalAlphaQsPackage.current != null
    val blockShape = RoundedCornerShape(topStart = corner, bottomStart = corner)
    val fill = if (model.isDisabled) colors.surfaceContainerHighest else colors.primary
    val baseInk = if (model.isDisabled) colors.onSurfaceVariant else colors.onPrimary
    val ink =
        if (styled) alphaQsInk(baseInk, active = enabled, enabled = enabled, part = AlphaQsPart.Tile)
        else baseInk
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            Modifier.fillMaxSize()
                .padding(start = inset, top = inset, bottom = inset)
                .clip(blockShape)
                .background(alphaSurfaceColor(fill))
                .then(
                    if (styled) {
                        Modifier.alphaStyleSurface(
                            blockShape,
                            fill,
                            ink,
                            active = enabled,
                            enabled = enabled,
                            iconTile = true,
                            part = AlphaQsPart.Tile,
                        )
                    } else Modifier
                )
                .padding(vertical = 14.dp)
                .clearAndSetSemantics {},
    ) {
        Icon(
            icon = model.icon,
            tint = ink,
            modifier =
                Modifier.size(22.dp)
                    .then(
                        if (!model.isDisabled) {
                            Modifier.clickable { viewModel.toggleMuted() }
                        } else {
                            Modifier
                        }
                    ),
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp),
        ) {
            UpwardText(model.label.uppercase(), ink)
        }
        Text(
            text = model.value.roundToInt().toString(),
            color = ink,
            style = MaterialTheme.typography.titleMedium.copy(textDirection = level),
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
        Text(
            text = "/ ${model.valueRange.endInclusive.roundToInt()}",
            color = ink.copy(alpha = 0.82f),
            style = MaterialTheme.typography.labelSmall.copy(textDirection = level),
            maxLines = 1,
        )
    }
}

/** One line of text turned to read bottom to top, measured against the height it is given. */
@Composable
private fun UpwardText(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontSize = 16.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 2.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
            Modifier.layout { measurable, constraints ->
                val line =
                    measurable.measure(
                        Constraints(maxWidth = constraints.maxHeight, maxHeight = constraints.maxWidth)
                    )
                layout(line.height, line.width) {
                    line.placeWithLayer(
                        x = (line.height - line.width) / 2,
                        y = (line.width - line.height) / 2,
                    ) {
                        rotationZ = -90f
                    }
                }
            },
    )
}
