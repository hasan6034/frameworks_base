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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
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

class ControlCentrePreviewState(val presentation: QsPresentation, val media: MediaViewModel)

/** The layout preview displays real state without exposing live actions or item editing. */
@Composable
internal fun ControlCentrePreviewItem(
    label: String,
    modifier: Modifier = Modifier.fillMaxSize(),
    content: @Composable () -> Unit,
) {
    Box(modifier.semantics { contentDescription = label }, propagateMinConstraints = true) {
        Box(Modifier.controlCentrePreview(), propagateMinConstraints = true) { content() }
        Spacer(Modifier.matchParentSize().controlCentreInertInput())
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
    QsPreviewPage(
        viewport = viewport,
        modifier = modifier,
        panel = {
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
        },
        settings = settings,
    )
}

/** Shared preview-and-settings page used by Dashboard, Compact and Default editors. */
@Composable
internal fun QsPreviewPage(
    viewport: IntSize,
    modifier: Modifier,
    panel: @Composable () -> Unit,
    settings: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val previewFrame: @Composable (Modifier) -> Unit = { frameModifier ->
        if (viewport.width > 0 && viewport.height > 0) {
            ControlCentrePreviewFrame(viewport, frameModifier, panel)
        }
    }
    val controls: @Composable (Modifier) -> Unit = { settingsModifier ->
        Column(settingsModifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            previewFrame(Modifier.weight(1f).fillMaxSize())
            controls(Modifier.weight(1f).fillMaxSize().verticalScroll(rememberScrollState()))
        }
    } else {
        BoxWithConstraints(modifier.fillMaxWidth()) {
            val availableHeight = constraints.maxHeight
            val gap = with(density) { 8.dp.roundToPx() }
            val minimumPreview = with(density) { 144.dp.roundToPx() }
            // Settings get their natural height first. Only the entire page scrolls if the
            // settings and a usable miniature cannot fit, e.g. with enlarged fonts.
            Layout(
                content = {
                    Box { previewFrame(Modifier.fillMaxSize()) }
                    controls(Modifier.fillMaxWidth())
                },
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            ) { measurables, limits ->
                val measuredSettings =
                    measurables[1].measure(Constraints(maxWidth = limits.maxWidth))
                val previewHeight =
                    (availableHeight - measuredSettings.height - gap)
                        .coerceAtLeast(minimumPreview)
                val miniature =
                    measurables[0].measure(Constraints.fixed(limits.maxWidth, previewHeight))
                layout(limits.maxWidth, miniature.height + gap + measuredSettings.height) {
                    miniature.placeRelative(0, 0)
                    measuredSettings.placeRelative(0, miniature.height + gap)
                }
            }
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
