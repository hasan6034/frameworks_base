/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.common.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import com.android.compose.PlatformButtonKind
import com.android.compose.PlatformButtonStyle

/**
 * A Material button with the shape's button corner and the style's [face], [active] for a filled
 * button. Material's button draws its fill over anything its modifier draws, so this one draws its
 * own, as the tile editor's buttons. [fill] is what lies under the style's material: clear under
 * glass, which is a coat over a blurred backdrop.
 */
@Composable
fun AlphaStyledButton(
    onClick: () -> Unit,
    face: Color,
    ink: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = true,
    fill: Color = alphaSurfaceColor(face),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = alphaButtonShape(ButtonDefaults.shape)
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .minimumInteractiveComponentSize()
                .clip(shape)
                .background(fill)
                .alphaStyleSurface(
                    shape,
                    face,
                    ink,
                    active = active,
                    enabled = enabled,
                    part = AlphaQsPart.Button,
                )
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .defaultMinSize(ButtonDefaults.MinWidth, ButtonDefaults.MinHeight)
                .padding(contentPadding),
    ) {
        CompositionLocalProvider(LocalContentColor provides ink) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
        }
    }
}

/**
 * A style's Compose dialog buttons, as its View dialogs' (`AlphaDialogButtons`): a filled button
 * keeps its colors, an outlined or text button becomes a neutral key with the text on it.
 */
object AlphaDialogButtonStyle : PlatformButtonStyle {
    @Composable
    override fun Button(
        kind: PlatformButtonKind,
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        colors: ButtonColors,
        contentPadding: PaddingValues,
        content: @Composable RowScope.() -> Unit,
    ) {
        val filled = kind == PlatformButtonKind.Filled
        val face =
            when {
                !filled -> MaterialTheme.colorScheme.surfaceContainer
                enabled -> colors.containerColor
                else -> colors.disabledContainerColor
            }
        val ink =
            when {
                !enabled -> colors.disabledContentColor
                filled -> colors.contentColor
                else -> MaterialTheme.colorScheme.onSurface
            }
        AlphaStyledButton(
            onClick = onClick,
            face = face,
            ink = ink,
            modifier = modifier,
            enabled = enabled,
            active = filled,
            contentPadding = contentPadding,
            content = content,
        )
    }
}
