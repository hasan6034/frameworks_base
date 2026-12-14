/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.settingslib.spa.framework.theme

import android.annotation.SuppressLint
import android.graphics.drawable.Drawable
import android.view.View
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * The selected variation's surfaces. The framework draws them, for View pages and here alike, as
 * its `alpha_surface_*` drawables; this library may not link the framework's internals, so it
 * reaches them by name.
 */
enum class VariationSurface(internal val drawable: String) {
    /** A whole group: its rows lie on it. */
    Card("alpha_surface_card"),
    /** The first row of a category joined to its tab: open, or at the tab's joint, on top. */
    CardTab("alpha_surface_card_tab"),
    Well("alpha_surface_well"),
    Filled("alpha_surface_filled"),
    /** Outlined and icon buttons. */
    Outlined("alpha_surface_outlined"),
    Divider("alpha_surface_divider"),
}

/** Whether the selected variation draws its own surfaces: every style's choices 1 and 2. */
val SettingsStyle.hasVariationSurfaces: Boolean
    get() = variation / 10 in 1..7 && variation % 10 in 1..2

/** Whether the variation draws [surface]; only Filament's and Dashboard's draw dividers. */
fun SettingsStyle.variationDraws(surface: VariationSurface): Boolean =
    hasVariationSurfaces && (surface != VariationSurface.Divider || variation / 10 in 5..6)

/** Filament's variations keep the rows open on the page: a group is its leading rule. */
val SettingsStyle.variationOpenRows: Boolean
    get() = hasVariationSurfaces && variation / 10 == 5

/** Dashboard glass's variations draw their marks over the style's own glass. */
val SettingsStyle.variationOverOwnBody: Boolean
    get() = hasVariationSurfaces && variation / 10 == 7

/** Dashboard's dividers run the group's full width. */
val SettingsStyle.variationDividerFullWidth: Boolean
    get() = hasVariationSurfaces && variation / 10 == 6

/**
 * Draws [surface] behind the content, at [radius] where it is one shape (wells and buttons; a group
 * takes the style's group corner). Draws nothing where the variation keeps the style's own.
 */
@Composable
fun Modifier.variationSurface(
    surface: VariationSurface,
    enabled: Boolean = true,
    radius: Dp? = null,
): Modifier {
    val style = LocalSettingsStyle.current
    if (!style.variationDraws(surface)) return this
    val drawable = rememberSurfaceDrawable(surface, style.variation) ?: return this
    val button = surface == VariationSurface.Filled || surface == VariationSurface.Outlined
    return drawBehind {
        if (button) onButtonFace { drawSurface(drawable, enabled, radius) }
        else drawSurface(drawable, enabled, radius)
    }
}

/**
 * Draws a group's card [surface] under its rows, at [place] in the group. BaseLayout draws a
 * divider at the top of every row; a style's own group border covers the first row's, but the
 * card lies under it, so where [firstRow] the card's top is cut out and drawn again over it.
 */
@Composable
internal fun Modifier.variationGroupCard(
    surface: VariationSurface = VariationSurface.Card,
    place: Int = android.R.attr.state_single,
    firstRow: Boolean = true,
): Modifier {
    val style = LocalSettingsStyle.current
    if (!style.variationDraws(surface)) return this
    val drawable = rememberSurfaceDrawable(surface, style.variation) ?: return this
    val cut = firstRow && style.groupDivider > 0.dp && !style.variationOverOwnBody &&
        !style.variationDraws(VariationSurface.Divider)
    if (!cut) return drawBehind { drawSurface(drawable, true, null, place) }
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawSurface(drawable, true, null, place)
        drawContent()
        val top = ceil(style.groupDivider.toPx())
        drawRect(Color.Black, size = Size(size.width, top), blendMode = BlendMode.Clear)
        clipRect(bottom = top) { drawSurface(drawable, true, null, place) }
    }
}

/**
 * Runs [block] over a Material button's visible face. The button lays out at its 48dp touch
 * target and centres its 40dp face in it, so what is drawn behind it is given the target.
 */
internal fun DrawScope.onButtonFace(block: DrawScope.() -> Unit) {
    val by =
        if (abs(size.height - TouchTarget.toPx()) < 1f) (TouchTarget - ButtonFace).toPx() / 2f
        else 0f
    inset(0f, by, 0f, by, block)
}

private val TouchTarget = 48.dp
private val ButtonFace = 40.dp

/** An outlined button's face: the variation's outlined surface where it has one. */
@Composable
fun Modifier.styleOutlinedFace(style: SettingsStyle, enabled: Boolean): Modifier =
    variationSurface(VariationSurface.Outlined, enabled, style.buttonRadius)

/** An outlined button's colours: the variation's ink on its face, or the style's own. */
@Composable
fun SettingsStyle.outlinedButtonColors(): ButtonColors =
    if (hasVariationSurfaces) {
        ButtonDefaults.outlinedButtonColors(
            contentColor = text.takeOrElse { MaterialTheme.colorScheme.onSurface },
            disabledContentColor = onDisabledSurface.takeOrElse { text.copy(alpha = 0.38f) },
        )
    } else buttons?.outlinedColors() ?: ButtonDefaults.outlinedButtonColors()

/** An outlined button's border: none where the variation's face draws its own edge. */
@Composable
fun SettingsStyle.outlinedButtonBorder(enabled: Boolean): BorderStroke? =
    if (hasVariationSurfaces) null
    else buttons?.outlinedBorder(enabled) ?: ButtonDefaults.outlinedButtonBorder(enabled)

@Composable
internal fun rememberSurfaceDrawable(surface: VariationSurface, variation: Int): Drawable? {
    val context = LocalContext.current
    return remember(context, surface, variation) {
        @SuppressLint("DiscouragedApi")
        val id = context.resources.getIdentifier(surface.drawable, "drawable", "android")
        if (id == 0) null else context.getDrawable(id)
    }
}

/**
 * Draws [drawable] over the scope. [place] is the piece's place in its group:
 * `state_single` for a whole group, else `state_first`, `state_middle` or `state_last`.
 */
internal fun DrawScope.drawSurface(
    drawable: Drawable,
    enabled: Boolean,
    radius: Dp?,
    place: Int = android.R.attr.state_single,
) {
    drawable.setBounds(0, 0, size.width.roundToInt(), size.height.roundToInt())
    drawable.setLayoutDirection(
        if (layoutDirection == LayoutDirection.Rtl) View.LAYOUT_DIRECTION_RTL
        else View.LAYOUT_DIRECTION_LTR
    )
    drawable.setState(
        if (enabled) intArrayOf(android.R.attr.state_enabled, place) else intArrayOf(place)
    )
    drawable.setLevel(radius?.toPx()?.roundToInt()?.coerceIn(0, 10000) ?: 0)
    drawable.draw(drawContext.canvas.nativeCanvas)
}
