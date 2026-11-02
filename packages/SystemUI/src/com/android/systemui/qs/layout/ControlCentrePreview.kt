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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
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
import com.android.systemui.qs.panels.ui.viewmodel.EditTileViewModel
import com.android.systemui.res.R
import kotlin.math.roundToInt

internal class ControlCentrePreviewState(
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
    content: @Composable () -> Unit,
) {
    val description = stringResource(R.string.alpha_qs_preview_select, label)
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .clickable(role = Role.Button) { preview.onSelect(id) }
            .semantics {
                contentDescription = description
                selected = preview.selectedId == id
            }
    ) {
        Box(Modifier.fillMaxSize().focusProperties { canFocus = false }.clearAndSetSemantics {}) {
            content()
        }
        Spacer(Modifier.matchParentSize().controlCentreInertInput())
        if (preview.selectedId == id) {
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
internal fun ContentScope.ControlCentrePreviewEditor(
    viewModel: QSFragmentComposeViewModel,
    qqs: Boolean,
    presentation: QsPresentation,
    tiles: List<EditTileViewModel>,
    added: Set<String>,
    media: MediaViewModel,
    rules: QsEditRules,
    modifier: Modifier,
    settings: @Composable () -> Unit,
    onWrite: (Map<QsGridLayout, QsSavedGrid>) -> Unit,
) {
    var selectedId by remember { mutableStateOf<String?>(null) }
    val items =
        rules.items(
            presentation,
            tiles.filter { it.isCurrent || it.tileSpec.spec in added }.map { it.tileSpec.spec },
        )
    val known = tiles.mapTo(mutableSetOf()) { it.tileSpec.spec }
    val item = items.firstOrNull { it.id == selectedId }
    LaunchedEffect(item) { if (item == null) selectedId = null }
    val previewState =
        ControlCentrePreviewState(presentation, media, selectedId) { selectedId = it }
    val viewport = viewModel.controlCentreViewport
    val density = LocalDensity.current
    val preview: @Composable (Modifier) -> Unit = { frameModifier ->
        if (viewport.width > 0 && viewport.height > 0) {
            ControlCentrePreviewFrame(viewport, frameModifier) {
                // Keep pagination at the panel's finite budget, not the editor's smaller frame.
                Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    ControlCentrePreview(
                        viewModel,
                        qqs,
                        if (qqs) Dp.Infinity else with(density) { viewport.height.toDp() },
                        previewState,
                    )
                }
            }
        }
    }
    val inspector: @Composable (Modifier) -> Unit = { inspectorModifier ->
        Column(
            inspectorModifier.verticalScroll(rememberScrollState()).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (item == null) {
                Text(
                    stringResource(R.string.alpha_qs_preview_hint),
                    color = colorResource(InternalR.color.alpha_role_sub),
                    style = MaterialTheme.typography.bodyMedium,
                )
                settings()
            } else {
                val label =
                    QsLayoutPolicy.control(item.id)?.let { controlCentreControlLabel(it) }
                        ?: tiles.firstOrNull { it.tileSpec.spec == item.id }?.label?.text.orEmpty()
                Text(
                    label,
                    color = colorResource(InternalR.color.alpha_role_text),
                    style = MaterialTheme.typography.titleMedium,
                )
                val spans = rules.availableSpans(items, item.id)
                Text(
                    stringResource(R.string.alpha_qs_preview_size),
                    color = colorResource(InternalR.color.alpha_role_sub),
                    style = MaterialTheme.typography.labelLarge,
                )
                spans.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { span ->
                            EditorButton(
                                stringResource(
                                    R.string.alpha_qs_preview_span,
                                    span.columns,
                                    span.rows,
                                ),
                                span == item.item.span,
                                {
                                    rules.resize(items, item.id, span)?.let {
                                        onWrite(rules.grids(presentation, it, known))
                                    }
                                },
                                Modifier.weight(1f),
                                Role.Tab,
                            )
                        }
                    }
                }
                val destination =
                    if (item.section == QsGridSection.CONTROLS) QsGridSection.TILES
                    else QsGridSection.CONTROLS
                val moved = rules.moveToSection(items, item.id, destination)
                if (moved != null) {
                    EditorButton(
                        stringResource(
                            if (destination == QsGridSection.CONTROLS)
                                R.string.alpha_qs_preview_move_controls
                            else R.string.alpha_qs_preview_move_tiles
                        ),
                        false,
                        { onWrite(rules.grids(presentation, moved, known)) },
                        Modifier.fillMaxWidth(),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditorButton(
                        stringResource(R.string.alpha_qs_preview_remove),
                        false,
                        {
                            onWrite(
                                rules.grids(
                                    presentation,
                                    items.filterNot { it.id == item.id },
                                    known,
                                )
                            )
                            selectedId = null
                        },
                        Modifier.weight(1f),
                    )
                    EditorButton(
                        stringResource(R.string.alpha_qs_preview_grid),
                        false,
                        { selectedId = null },
                        Modifier.weight(1f),
                    )
                }
            }
        }
    }
    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            preview(Modifier.weight(1f).fillMaxSize())
            inspector(Modifier.weight(1f).fillMaxSize())
        }
    } else {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            preview(Modifier.weight(1f).fillMaxWidth())
            inspector(Modifier.fillMaxWidth().heightIn(max = 240.dp))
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
