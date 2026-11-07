/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.screencapture.common.ui.compose

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import com.android.compose.PlatformIconButton
import com.android.internal.R as InternalR
import com.android.systemui.common.ui.compose.alphaButtonShape
import com.android.systemui.common.ui.compose.alphaStyleSurface
import com.android.systemui.common.ui.compose.alphaSurfaceColor
import com.android.systemui.common.ui.compose.hasAlphaSurface

/**
 * AOSP's icon button, or under a style a key with the shape's button corner and the style's panel
 * face, as the tile editor's back arrow.
 */
@Composable
fun StyledIconButton(
    @DrawableRes iconResource: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    colors: IconButtonColors,
    modifier: Modifier = Modifier,
) {
    val shape = alphaButtonShape(IconButtonDefaults.standardShape)
    if (!hasAlphaSurface()) {
        PlatformIconButton(
            onClick = onClick,
            modifier = modifier,
            colors = colors,
            shape = shape,
            iconResource = iconResource,
            contentDescription = contentDescription,
        )
        return
    }
    val face = colorResource(InternalR.color.alpha_role_panel)
    val ink = colorResource(InternalR.color.alpha_role_text)
    IconButton(
        onClick = onClick,
        modifier = modifier,
        shape = shape,
        colors =
            IconButtonDefaults.iconButtonColors(
                containerColor = alphaSurfaceColor(face),
                contentColor = ink,
            ),
    ) {
        // Material's button draws its fill over its modifier, so the material sits in the content.
        Box(
            Modifier.fillMaxSize().alphaStyleSurface(shape, face, ink),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(iconResource), contentDescription, tint = ink)
        }
    }
}

/** Text on a recorder panel: the style's text colour, or [native]. */
@Composable
@ReadOnlyComposable
fun capturePanelText(native: Color): Color =
    if (hasAlphaSurface()) colorResource(InternalR.color.alpha_role_text) else native

/** Secondary text on a recorder panel: the style's, or [native]. */
@Composable
@ReadOnlyComposable
fun capturePanelSubtext(native: Color): Color =
    if (hasAlphaSurface()) colorResource(InternalR.color.alpha_role_sub) else native
