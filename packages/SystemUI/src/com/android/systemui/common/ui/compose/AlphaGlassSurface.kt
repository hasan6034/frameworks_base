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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.booleanResource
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
    val own = alphaOwnLook() ?: return this
    return alphaOwnSurface(
        own,
        shape,
        face,
        foreground,
        active,
        enabled,
        hasInnerTarget,
        iconTile,
        part,
        glass,
    )
}

/** What Dashboard glass's consumer owns: its coat, and the live solid fallback. */
@Immutable
data class AlphaGlassMaterial(
    val coat: Float,
    val wellShare: Float,
    val reflection: Float,
    val glint: Float,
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
