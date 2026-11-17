/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.media.remedia.ui.compose

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.dp
import com.android.internal.R as InternalR
import com.android.systemui.common.ui.compose.AlphaQsPart
import com.android.systemui.common.ui.compose.LocalAlphaQsPackage
import com.android.systemui.common.ui.compose.alphaGlassMaterial
import com.android.systemui.common.ui.compose.alphaOwnLook
import com.android.systemui.common.ui.compose.alphaOwnSurface
import com.android.systemui.common.ui.compose.alphaQsFace
import com.android.systemui.res.R

internal val LocalMediaInk = staticCompositionLocalOf { Color.White }
internal val LocalMediaArtwork = staticCompositionLocalOf { true }

@Composable
internal fun alphaMediaEnabled() =
    booleanResource(R.bool.alpha_style_applied) && booleanResource(R.bool.alpha_media_style)

/** Over artwork the content stays white on its scrim; without it, the palette's text. */
@Composable
internal fun alphaMediaInk(artwork: Boolean): Color =
    if (alphaMediaEnabled() && !artwork) colorResource(InternalR.color.alpha_role_text)
    else Color.White

@Composable
internal fun alphaMediaShape(native: Shape, control: Boolean = false): Shape =
    if (booleanResource(InternalR.bool.alpha_theme_aosp)) native
    else
        RoundedCornerShape(
            dimensionResource(
                if (control) InternalR.dimen.alpha_shape_control
                else InternalR.dimen.alpha_shape_group
            )
        )

/** Artwork already owns a protective scrim. Add only the material's edge above that image. */
@Composable
internal fun Modifier.alphaMediaRim(): Modifier {
    if (!alphaMediaEnabled()) return this
    val shape = alphaMediaShape(RoundedCornerShape(32.dp))
    LocalAlphaQsPackage.current?.let {
        return alphaQsFace(it, shape, AlphaQsPart.Rim, on = false, enabled = true)
    }
    val glass = alphaGlassMaterial()
    val own = alphaOwnLook() ?: return this
    return alphaOwnSurface(
        own,
        shape,
        Color.Transparent,
        Color.Transparent,
        active = false,
        enabled = true,
        hasInnerTarget = false,
        iconTile = false,
        part = AlphaQsPart.Rim,
        glass = glass,
    )
}
