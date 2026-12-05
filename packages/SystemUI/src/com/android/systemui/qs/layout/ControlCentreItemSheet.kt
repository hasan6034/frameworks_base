/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-FileCopyrightText: 2026 The AlphaDroid Project
 * SPDX-License-Identifier: Apache-2.0
 *
 * Original contextual editor by Oscar <osm1019@gmail.com>.
 * Adapted for AlphaDroid's Control centre editor and layout policy.
 */
package com.android.systemui.qs.layout

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.internal.R as InternalR
import com.android.systemui.res.R

/**
 * What a tap on an item in the editor opens: the sizes it can take, its own options, its section,
 * removing it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ControlCentreItemSheet(
    item: QsEditItem,
    label: String,
    state: ControlCentreEditState,
    onSave: () -> Unit,
    options: QsControlOptions,
    onOptions: (QsControlOptions) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rules = state.rules
    val apply: (List<QsEditItem>?) -> Unit = { items ->
        if (items != null) {
            state.updateItems(items)
            onSave()
        }
    }
    EditorItemSheet(label, onClose, modifier) {
        val spans = rules.availableSpans(state.items, item.id)
        if (spans.size > 1) {
            EditorChoices(
                stringResource(R.string.alpha_qs_edit_size),
                spans,
                item.item.span,
                { stringResource(R.string.alpha_qs_edit_span, it.columns, it.rows) },
            ) {
                apply(rules.resize(state.items, item.id, it))
            }
        }
        when (QsLayoutPolicy.control(item.id)) {
            QsControl.VOLUME,
            QsControl.VOLUME_HORIZONTAL ->
                EditorChoices(
                    stringResource(R.string.alpha_qs_edit_sound),
                    QsVolumeStream.entries,
                    options.stream ?: QsVolumeStream.MEDIA,
                    {
                        stringResource(
                            when (it) {
                                QsVolumeStream.MEDIA -> R.string.alpha_qs_edit_sound_media
                                QsVolumeStream.RING -> R.string.alpha_qs_edit_sound_ring
                                QsVolumeStream.ALARM -> R.string.alpha_qs_edit_sound_alarm
                            }
                        )
                    },
                ) {
                    onOptions(options.copy(stream = it))
                }
            QsControl.MEDIA -> {
                EditorChoices(
                    stringResource(R.string.alpha_qs_edit_artwork),
                    listOf(true, false),
                    options.artwork != false,
                    {
                        stringResource(
                            if (it) R.string.alpha_qs_edit_artwork_cover
                            else R.string.alpha_qs_edit_artwork_none
                        )
                    },
                ) {
                    onOptions(options.copy(artwork = it))
                }
                if (item.item.span.rows > 1) {
                    EditorChoices(
                        stringResource(R.string.alpha_qs_edit_buttons),
                        listOf(true, false),
                        options.navigation != false,
                        {
                            stringResource(
                                if (it) R.string.alpha_qs_edit_buttons_all
                                else R.string.alpha_qs_edit_buttons_play
                            )
                        },
                    ) {
                        onOptions(options.copy(navigation = it))
                    }
                }
            }
            else -> Unit
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val destination =
                if (item.section == QsGridSection.CONTROLS) QsGridSection.TILES
                else QsGridSection.CONTROLS
            rules.moveToSection(state.items, item.id, destination)?.let { moved ->
                EditorButton(
                    stringResource(
                        if (destination == QsGridSection.CONTROLS)
                            R.string.alpha_qs_edit_move_controls
                        else R.string.alpha_qs_edit_move_tiles
                    ),
                    false,
                    { apply(moved) },
                )
            }
            EditorButton(
                stringResource(R.string.alpha_qs_edit_remove),
                false,
                {
                    apply(state.items.filterNot { it.id == item.id })
                    onClose()
                },
            )
        }
    }
}

/** The editor's sheet for the selected item: its [label] and a close button over [content]. */
@Composable
internal fun EditorItemSheet(
    label: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ink = colorResource(InternalR.color.alpha_role_text)
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Column(
        modifier
            .fillMaxWidth()
            // The picker's wash, which keeps its contrast with the items on any style's shade.
            .background(ink.copy(alpha = .08f), controlCentrePanelShape())
            .heightIn(max = if (landscape) 176.dp else 300.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                color = ink,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier.minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = stringResource(R.string.accessibility_desc_close),
                    tint = ink,
                )
            }
        }
        content()
    }
}

/** One of [choices], as radio buttons after their [title]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> EditorChoices(
    title: String,
    choices: List<T>,
    chosen: T,
    label: @Composable (T) -> String,
    onChoose: (T) -> Unit,
) {
    FlowRow(
        Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
            Text(
                title,
                color = colorResource(InternalR.color.alpha_role_sub),
                style = MaterialTheme.typography.labelLarge,
            )
        }
        choices.forEach { choice ->
            EditorButton(
                label(choice),
                choice == chosen,
                { if (choice != chosen) onChoose(choice) },
                role = Role.RadioButton,
            )
        }
    }
}
