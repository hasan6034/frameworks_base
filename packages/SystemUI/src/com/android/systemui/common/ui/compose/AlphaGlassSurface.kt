/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.common.ui.compose

import android.app.UiModeManager
import android.content.Context
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import com.android.internal.R as InternalR
import com.android.internal.graphics.ColorUtils
import com.android.internal.graphics.alpha.AlphaPalette
import com.android.systemui.res.R
import java.util.function.Consumer

@Composable
@ReadOnlyComposable
fun isAlphaGlass(): Boolean =
    booleanResource(R.bool.alpha_style_applied) && booleanResource(R.bool.alpha_dashboard_glass)

@Composable
@ReadOnlyComposable
fun hasAlphaSurface(): Boolean =
    isAlphaAlloy() ||
        isAlphaTerrace() ||
        isAlphaChannel() ||
        isAlphaAtmos() ||
        isAlphaFilament() ||
        isAlphaDashboard() ||
        isAlphaGlass()

/**
 * The material owns the face; a native fill below it would apply a second coat. A QS package draws
 * its whole face too, and a fill of another color would show at its edge.
 */
@Composable
@ReadOnlyComposable
fun alphaSurfaceColor(native: Color): Color =
    if (isAlphaGlass() || LocalAlphaQsPackage.current != null) Color.Transparent else native

/**
 * The style's surface inside [shape]. In QS, under a QS package, the package's face for [part]
 * replaces it, and [face] and [foreground] are not used.
 */
@Composable
fun Modifier.alphaStyleSurface(
    shape: Shape,
    face: Color,
    foreground: Color,
    active: Boolean = false,
    enabled: Boolean = true,
    hasInnerTarget: Boolean = false,
    iconTile: Boolean = false,
    part: AlphaQsPart = AlphaQsPart.Tile,
    splitAt: (DrawScope.() -> Float)? = null,
): Modifier {
    LocalAlphaQsPackage.current?.let {
        val facePart = if (part == AlphaQsPart.Tile && !iconTile) AlphaQsPart.WideTile else part
        return alphaQsFace(it, shape, facePart, active, enabled, splitAt)
    }
    val glass = alphaGlassMaterial()
    if (glass == null) {
        return when {
            isAlphaTerrace() -> alphaTerraceSurface(shape, face, foreground, active, enabled)
            isAlphaChannel() ->
                alphaChannelSurface(shape, face, foreground, active, enabled, hasInnerTarget)
            isAlphaAtmos() -> alphaAtmosSurface(shape, face, foreground, active, enabled)
            isAlphaFilament() -> alphaFilamentSurface(shape, face, foreground, active, enabled)
            isAlphaDashboard() ->
                alphaDashboardSurface(shape, face, foreground, active, enabled, iconTile)
            else -> alphaAlloySurface(shape, face, foreground, active, enabled)
        }
    }
    return drawWithCache {
        val path =
            Path().apply {
                addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache))
            }
        onDrawBehind {
            drawGlassFace(
                path,
                glass,
                face,
                foreground,
                active,
                enabled,
                well = face.copy(alpha = 1f) == glass.well,
            )
        }
    }
}

@Immutable
data class AlphaGlassMaterial(
    val coat: Float,
    val wellShare: Float,
    val reflection: Float,
    val glint: Float,
    val panel: Color,
    val well: Color,
    val page: Color,
    val edge: Color,
    val text: Color,
    val solid: Boolean,
)

/** Follow contrast and native blur availability while a panel is already open. */
@Composable
fun alphaGlassMaterial(): AlphaGlassMaterial? {
    if (!isAlphaGlass()) return null
    val context = LocalContext.current
    DisposableEffect(Unit) {
        GlassFallback.attach(context)
        onDispose(GlassFallback::detach)
    }
    val res = context.resources
    return AlphaGlassMaterial(
        coat = res.getFloat(R.dimen.alpha_glass_coat),
        wellShare = res.getFloat(R.dimen.alpha_glass_well_share),
        reflection = res.getFloat(R.dimen.alpha_glass_reflection),
        glint = res.getFloat(R.dimen.alpha_glass_glint),
        panel = colorResource(InternalR.color.alpha_role_panel),
        well = colorResource(InternalR.color.alpha_role_inset),
        page = colorResource(InternalR.color.alpha_role_page),
        edge = colorResource(InternalR.color.alpha_role_edge),
        text = colorResource(InternalR.color.alpha_role_text),
        solid = GlassFallback.solid(context),
    )
}

/** One contrast and blur subscription, shared by every glass face on screen. */
private object GlassFallback {
    private var faces = 0
    private var highContrast by mutableStateOf(false)
    private var blur by mutableStateOf(true)
    private val contrastListener = UiModeManager.ContrastChangeListener { highContrast = it > 0.5f }
    private val blurListener = Consumer<Boolean> { blur = it }
    private lateinit var uiMode: UiModeManager
    private lateinit var windows: WindowManager

    /** Before the first face attaches the shared values may be stale, so ask the system. */
    fun solid(context: Context): Boolean {
        val shared = highContrast || !blur
        if (faces > 0) return shared
        val app = context.applicationContext
        return app.getSystemService(UiModeManager::class.java).contrast > 0.5f ||
            !app.getSystemService(WindowManager::class.java).isCrossWindowBlurEnabled
    }

    fun attach(context: Context) {
        if (faces++ > 0) return
        val app = context.applicationContext
        uiMode = app.getSystemService(UiModeManager::class.java)
        windows = app.getSystemService(WindowManager::class.java)
        highContrast = uiMode.contrast > 0.5f
        blur = windows.isCrossWindowBlurEnabled
        uiMode.addContrastChangeListener(app.mainExecutor, contrastListener)
        windows.addCrossWindowBlurEnabledListener(app.mainExecutor, blurListener)
    }

    fun detach() {
        if (--faces > 0) return
        uiMode.removeContrastChangeListener(contrastListener)
        windows.removeCrossWindowBlurEnabledListener(blurListener)
    }
}

/** One coat with a reflective upper face; edges are ink, not another surface. */
internal fun DrawScope.drawGlassFace(
    path: Path,
    glass: AlphaGlassMaterial,
    face: Color,
    ink: Color,
    active: Boolean,
    enabled: Boolean,
    well: Boolean = false,
) {
    val opacity =
        if (active || glass.solid || !enabled) 1f
        else 1f - (1f - glass.coat) * if (well) glass.wellShare else 1f
    val fill =
        (if (active || !enabled) face else if (well) glass.well else glass.panel).copy(
            alpha = opacity
        )
    clipPath(path) {
        if (glass.solid || !enabled) {
            drawPath(path, fill)
        } else {
            val top = reflectiveFace(fill, ink, glass.page, glass.reflection)
            drawPath(
                path,
                Brush.verticalGradient(
                    0f to top,
                    0.34f to fill,
                    1f to fill,
                    startY = 0f,
                    endY = size.height,
                ),
            )
        }
        drawPath(path, glass.edge, style = Stroke(2.dp.toPx()))
        if (!glass.solid && enabled) {
            drawPath(
                path,
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = glass.glint), Color.Transparent),
                    0f,
                    size.height / 2,
                ),
                style = Stroke(2.dp.toPx()),
            )
        }
    }
}

/** Bound the reflection against the composited face; preserve its single coat's alpha. */
internal fun reflectiveFace(face: Color, ink: Color, backdrop: Color, strength: Float): Color {
    val background = backdrop.copy(alpha = 1f).toArgb()
    val foreground = ink.copy(alpha = 1f).toArgb()
    val base = ColorUtils.compositeColors(face.toArgb(), background)
    val label = AlphaPalette.isLabelInk(foreground)
    fun contrast(background: Int): Double =
        if (label) AlphaPalette.fillLabelContrast(foreground, background)
        else ColorUtils.calculateContrast(foreground, background)
    val actual = contrast(base)
    val tiers =
        if (label) doubleArrayOf(75.0, 67.5, 54.0) else doubleArrayOf(7.0, 5.5, 4.5, 3.5, 3.0)
    val floor = tiers.firstOrNull { actual >= it } ?: actual
    val red = AlphaPalette.isRed(base)
    for (step in (255 * strength).toInt() downTo 1) {
        val blended =
            ColorUtils.blendARGB(
                face.copy(alpha = 1f).toArgb(),
                android.graphics.Color.WHITE,
                step / 255f,
            )
        if (red && !AlphaPalette.isRed(blended)) continue
        val candidate = Color(blended).copy(alpha = face.alpha)
        if (contrast(ColorUtils.compositeColors(candidate.toArgb(), background)) >= floor)
            return candidate
    }
    return face
}
