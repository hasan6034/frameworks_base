/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-FileCopyrightText: 2026 The AlphaDroid Project
 * SPDX-License-Identifier: Apache-2.0
 *
 * Original QS preview and contextual editor by Oscar <osm1019@gmail.com>.
 * Adapted for AlphaDroid's Control centre renderer and layout policy.
 */
package com.android.systemui.qs.layout

import android.content.res.Configuration
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.android.compose.animation.scene.ContentScope
import com.android.internal.R as InternalR
import com.android.systemui.media.remedia.ui.viewmodel.MediaViewModel
import com.android.systemui.qs.composefragment.viewmodel.QSFragmentComposeViewModel
import com.android.systemui.res.R
import kotlin.math.roundToInt

class ControlCentrePreviewState(
    val presentation: QsPresentation,
    val media: MediaViewModel,
    val selectedId: String?,
    val onSelect: (String) -> Unit,
)

/** The visual controls remain real; only the editor's selection target receives input. */
@Composable
internal fun ControlCentrePreviewItem(
    id: String,
    control: QsControl?,
    label: String,
    preview: ControlCentrePreviewState,
    modifier: Modifier = Modifier.fillMaxSize(),
    selectable: Boolean = true,
    content: @Composable () -> Unit,
) {
    val description = stringResource(R.string.alpha_qs_preview_select, label)
    BoxWithConstraints(
        modifier.then(
            if (selectable)
                Modifier.clickable(role = Role.Button) { preview.onSelect(id) }
                    .semantics {
                        contentDescription = description
                        selected = preview.selectedId == id
                    }
            else Modifier.clearAndSetSemantics {}
        )
    ) {
        Box(Modifier.fillMaxSize().controlCentrePreview()) { content() }
        Spacer(Modifier.matchParentSize().controlCentreInertInput())
        if (selectable && preview.selectedId == id) {
            Box(
                Modifier.matchParentSize()
                    .border(
                        2.dp,
                        colorResource(InternalR.color.alpha_role_text),
                        controlCentreEditorShape(control, maxWidth),
                    )
            )
        }
    }
}

@Composable
internal fun ContentScope.ControlCentrePreviewPage(
    viewModel: QSFragmentComposeViewModel,
    qqs: Boolean,
    preview: ControlCentrePreviewState,
    modifier: Modifier,
    settings: @Composable () -> Unit,
) {
    val viewport = viewModel.controlCentreViewport
    val density = LocalDensity.current
    val panel: @Composable (Modifier) -> Unit = { frameModifier ->
        if (viewport.width > 0 && viewport.height > 0) {
            ControlCentrePreviewFrame(viewport, frameModifier) {
                CompositionLocalProvider(LocalControlCentrePreview provides true) {
                    Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                        ControlCentre(
                            viewModel,
                            qqs,
                            listening = { true },
                            availableHeight =
                                if (qqs) Dp.Infinity else with(density) { viewport.height.toDp() },
                            preview = preview,
                        )
                    }
                }
            }
        }
    }
    val controls: @Composable (Modifier) -> Unit = { settingsModifier ->
        Column(
            settingsModifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.alpha_qs_preview_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = colorResource(InternalR.color.alpha_role_sub),
            )
            settings()
        }
    }
    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            panel(Modifier.weight(1f).fillMaxSize())
            controls(Modifier.weight(1f).fillMaxSize())
        }
    } else {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            panel(Modifier.weight(1f).fillMaxWidth())
            controls(Modifier.fillMaxWidth().heightIn(max = 200.dp))
        }
    }
}

/** Measure the actual device layout, then scale only the result and its hit targets. */
@Composable
private fun ControlCentrePreviewFrame(
    viewport: IntSize,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier.clipToBounds()) { measurables, constraints ->
        val child =
            measurables
                .single()
                .measure(
                    Constraints(
                        minWidth = viewport.width,
                        maxWidth = viewport.width,
                        maxHeight = viewport.height,
                    )
                )
        val scale =
            minOf(
                1f,
                constraints.maxWidth.toFloat() / viewport.width,
                constraints.maxHeight.toFloat() / child.height.coerceAtLeast(1),
            )
        val width = (child.width * scale).roundToInt()
        layout(constraints.maxWidth, constraints.maxHeight) {
            child.placeWithLayer((constraints.maxWidth - width) / 2, 0) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}
