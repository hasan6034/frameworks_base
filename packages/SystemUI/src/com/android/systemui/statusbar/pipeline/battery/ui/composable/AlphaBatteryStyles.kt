/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.pipeline.battery.ui.composable

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.LayoutDirection
import com.android.systemui.statusbar.pipeline.battery.data.repository.BatteryRepository
import com.android.systemui.statusbar.pipeline.battery.shared.ui.BatteryColors
import com.android.systemui.statusbar.pipeline.battery.shared.ui.BatteryFrame
import com.android.systemui.statusbar.pipeline.battery.shared.ui.BatteryGlyph
import com.android.systemui.statusbar.pipeline.battery.ui.viewmodel.BatteryViewModel.Companion.glyphRepresentation
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure Compose Canvas renderers for AlphaDroid's standalone status bar battery styles.
 *
 * Kept separate from [UnifiedBattery] so upstream AOSP changes to the default pill merge cleanly.
 * Every style draws inside a normalized viewport whose height equals [BatteryFrame.innerHeight]
 * (13 units) and scales uniformly from the measured height, preserving crisp vector geometry and
 * [BatteryGlyph] digits across all densities and font scales.
 */
internal fun isAlphaBatteryStyle(iconStyle: Int): Boolean =
    when (iconStyle) {
        BatteryRepository.ICON_STYLE_CIRCLE,
        BatteryRepository.ICON_STYLE_CIRCLE_DOTTED,
        BatteryRepository.ICON_STYLE_CAPSULE,
        BatteryRepository.ICON_STYLE_PORTRAIT,
        BatteryRepository.ICON_STYLE_SEGMENTED,
        BatteryRepository.ICON_STYLE_ARC,
        BatteryRepository.ICON_STYLE_SLIM_BAR,
        BatteryRepository.ICON_STYLE_FILLED_CIRCLE,
        BatteryRepository.ICON_STYLE_HEXAGON,
        BatteryRepository.ICON_STYLE_BRACKET,
        BatteryRepository.ICON_STYLE_VERTICAL_PILL,
        BatteryRepository.ICON_STYLE_SLANTED,
        BatteryRepository.ICON_STYLE_IOS,
        BatteryRepository.ICON_STYLE_ONE_UI,
        BatteryRepository.ICON_STYLE_LOOP,
        BatteryRepository.ICON_STYLE_GAUGE -> true
        else -> false
    }

/** Virtual width in [BatteryFrame.innerHeight] (= 13f) units for the given style. */
internal fun alphaBatteryViewportWidth(iconStyle: Int, showDigitsInside: Boolean): Float =
    when (iconStyle) {
        BatteryRepository.ICON_STYLE_CIRCLE,
        BatteryRepository.ICON_STYLE_CIRCLE_DOTTED -> VIEWPORT_HEIGHT
        BatteryRepository.ICON_STYLE_CAPSULE -> 24.5f
        BatteryRepository.ICON_STYLE_PORTRAIT -> if (showDigitsInside) 13.4f else 8.6f
        BatteryRepository.ICON_STYLE_SEGMENTED -> 24.5f
        BatteryRepository.ICON_STYLE_ARC -> 13.4f
        BatteryRepository.ICON_STYLE_SLIM_BAR -> 22.5f
        BatteryRepository.ICON_STYLE_FILLED_CIRCLE -> 13.2f
        BatteryRepository.ICON_STYLE_HEXAGON -> 13.6f
        BatteryRepository.ICON_STYLE_BRACKET -> 24.5f
        BatteryRepository.ICON_STYLE_VERTICAL_PILL -> if (showDigitsInside) 13.4f else 9.0f
        BatteryRepository.ICON_STYLE_SLANTED -> 25.0f
        BatteryRepository.ICON_STYLE_IOS -> 24.5f
        BatteryRepository.ICON_STYLE_ONE_UI -> 22.6f
        BatteryRepository.ICON_STYLE_LOOP -> 21.5f
        BatteryRepository.ICON_STYLE_GAUGE -> 17.6f
        else -> BatteryFrame.innerWidth
    }

@Composable
internal fun AlphaBatteryBody(
    iconStyleProvider: () -> Int,
    attribution: BatteryGlyph?,
    levelProvider: () -> Int?,
    showLevelProvider: () -> Boolean,
    glyphsProvider: () -> List<BatteryGlyph>,
    colorsProvider: () -> BatteryColors,
    modifier: Modifier = Modifier,
    contentDescription: String = "",
) {
    val clipPath = remember { Path() }
    val auxPath = remember { Path() }
    val dottedEffect = remember { PathEffect.dashPathEffect(floatArrayOf(1.6f, 1.15f), 0f) }

    Canvas(modifier = modifier, contentDescription = contentDescription) {
        val iconStyle = iconStyleProvider()
        val rawLevel = levelProvider()
        val level = rawLevel?.coerceIn(0, 100)
        val fraction = (level ?: 0) / 100f
        val colors = colorsProvider()
        val rtl = layoutDirection == LayoutDirection.Rtl

        val digitGlyphs =
            if (attribution is BatteryGlyph.Question) {
                emptyList()
            } else {
                glyphsProvider().ifEmpty {
                    if (showLevelProvider() && level != null) level.glyphRepresentation()
                    else emptyList()
                }
            }
        val showDigits = digitGlyphs.isNotEmpty()

        val viewportWidth = alphaBatteryViewportWidth(iconStyle, showDigits)
        val uniformScale = min(size.width / viewportWidth, size.height / VIEWPORT_HEIGHT)
        if (uniformScale <= 0f) return@Canvas

        val isColoredState =
            colors !is BatteryColors.DarkTheme.Default &&
                colors !is BatteryColors.LightTheme.Default
        val isErrorState =
            colors is BatteryColors.DarkTheme.Error || colors is BatteryColors.LightTheme.Error

        val fg = colors.attribution
        val track = fg.copy(alpha = 0.26f)
        val mutedStroke = fg.copy(alpha = 0.52f)
        val frameStroke = if (isColoredState) colors.fill.copy(alpha = 0.90f) else fg.copy(alpha = 0.80f)
        val capColor = if (isColoredState) colors.fill else mutedStroke
        val fill = colors.fill
        // Error red carries higher contrast with white glyphs than dark translucent black.
        val onFillGlyph = if (isErrorState) Color.White else colors.glyph
        val onEmptyGlyph = fg

        val combinedGlyphs =
            buildList(digitGlyphs.size + 1) {
                addAll(digitGlyphs)
                if (attribution != null) add(attribution)
            }
        // In compact square/upright interiors (~13sp wide), combining digits with an inline
        // attribution shrinks glyphs below ~10px on phone screens. Keep the digits full-size
        // while the semantic fill color (charging green / saver amber) signals the state; show
        // the attribution glyph at full size whenever digits are not shown inside.
        val compactGlyphs =
            when {
                attribution is BatteryGlyph.Question -> listOf(BatteryGlyph.Question)
                showDigits -> digitGlyphs
                attribution != null -> listOf(attribution)
                else -> emptyList()
            }

        scale(scale = uniformScale, pivot = Offset.Zero) {
            when (iconStyle) {
                BatteryRepository.ICON_STYLE_CIRCLE,
                BatteryRepository.ICON_STYLE_CIRCLE_DOTTED ->
                    drawCircleStyle(
                        viewportWidth = viewportWidth,
                        fraction = fraction,
                        dotted = iconStyle == BatteryRepository.ICON_STYLE_CIRCLE_DOTTED,
                        dottedEffect = dottedEffect,
                        track = track,
                        fill = fill,
                        glyphColor = if (isColoredState) fill else fg,
                        glyphs = compactGlyphs,
                    )

                BatteryRepository.ICON_STYLE_CAPSULE ->
                    drawCapsuleStyle(
                        viewportWidth = viewportWidth,
                        rtl = rtl,
                        fraction = fraction,
                        frameColor = frameStroke,
                        capColor = capColor,
                        fill = fill,
                        onFillGlyph = onFillGlyph,
                        onEmptyGlyph = onEmptyGlyph,
                        glyphs = combinedGlyphs,
                        clipPath = clipPath,
                    )

                BatteryRepository.ICON_STYLE_PORTRAIT ->
                    drawPortraitStyle(
                        viewportWidth = viewportWidth,
                        showDigits = showDigits,
                        fraction = fraction,
                        frameColor = frameStroke,
                        capColor = capColor,
                        fill = fill,
                        onFillGlyph = onFillGlyph,
                        onEmptyGlyph = onEmptyGlyph,
                        glyphs = compactGlyphs,
                        clipPath = clipPath,
                    )

                BatteryRepository.ICON_STYLE_SEGMENTED ->
                    drawSegmentedStyle(
                        viewportWidth = viewportWidth,
                        rtl = rtl,
                        fraction = fraction,
                        frameColor = if (isColoredState) fill else mutedStroke,
                        capColor = capColor,
                        track = track,
                        fill = fill,
                        glyphColor = if (isColoredState) fill else fg,
                        glyphs = combinedGlyphs,
                        clipPath = clipPath,
                    )

                BatteryRepository.ICON_STYLE_ARC ->
                    drawArcStyle(
                        viewportWidth = viewportWidth,
                        fraction = fraction,
                        track = track,
                        fill = fill,
                        digitColor = if (isColoredState) fill else fg,
                        digitGlyphs = digitGlyphs,
                        attribution = attribution,
                    )

                BatteryRepository.ICON_STYLE_SLIM_BAR ->
                    drawSlimBarStyle(
                        viewportWidth = viewportWidth,
                        rtl = rtl,
                        showDigits = showDigits,
                        fraction = fraction,
                        frameColor = frameStroke,
                        capColor = capColor,
                        fill = fill,
                        onFillGlyph = onFillGlyph,
                        onEmptyGlyph = onEmptyGlyph,
                        digitGlyphs = digitGlyphs,
                        attribution = attribution,
                        clipPath = clipPath,
                    )

                BatteryRepository.ICON_STYLE_FILLED_CIRCLE ->
                    drawFilledCircleStyle(
                        viewportWidth = viewportWidth,
                        fraction = fraction,
                        track = track,
                        rimColor = if (isColoredState) fill else mutedStroke,
                        fill = fill,
                        onFillGlyph = onFillGlyph,
                        onEmptyGlyph = onEmptyGlyph,
                        glyphs = compactGlyphs,
                        clipPath = clipPath,
                    )

                BatteryRepository.ICON_STYLE_HEXAGON ->
                    drawHexagonStyle(
                        viewportWidth = viewportWidth,
                        fraction = fraction,
                        track = track,
                        rimColor = frameStroke,
                        fill = fill,
                        onFillGlyph = onFillGlyph,
                        onEmptyGlyph = onEmptyGlyph,
                        glyphs = compactGlyphs,
                        clipPath = clipPath,
                        auxPath = auxPath,
                    )

                BatteryRepository.ICON_STYLE_BRACKET ->
                    drawBracketStyle(
                        viewportWidth = viewportWidth,
                        rtl = rtl,
                        fraction = fraction,
                        frameColor = frameStroke,
                        capColor = capColor,
                        track = track,
                        fill = fill,
                        onFillGlyph = onFillGlyph,
                        onEmptyGlyph = onEmptyGlyph,
                        glyphs = combinedGlyphs,
                        clipPath = clipPath,
                        auxPath = auxPath,
                    )

                BatteryRepository.ICON_STYLE_VERTICAL_PILL ->
                    drawVerticalPillStyle(
                        viewportWidth = viewportWidth,
                        showDigits = showDigits,
                        fraction = fraction,
                        pillBg = fg.copy(alpha = 0.42f),
                        fill = fill,
                        onFillGlyph = onFillGlyph,
                        onEmptyGlyph = onEmptyGlyph,
                        glyphs = compactGlyphs,
                        clipPath = clipPath,
                    )

                BatteryRepository.ICON_STYLE_SLANTED ->
                    drawSlantedStyle(
                        viewportWidth = viewportWidth,
                        rtl = rtl,
                        fraction = fraction,
                        frameColor = frameStroke,
                        capColor = capColor,
                        track = track,
                        fill = fill,
                        onFillGlyph = onFillGlyph,
                        onEmptyGlyph = onEmptyGlyph,
                        glyphs = combinedGlyphs,
                        clipPath = clipPath,
                        auxPath = auxPath,
                    )

                BatteryRepository.ICON_STYLE_IOS ->
                    drawIosStyle(
                        viewportWidth = viewportWidth,
                        rtl = rtl,
                        fraction = fraction,
                        isColoredState = isColoredState,
                        fg = fg,
                        fill = fill,
                        onFillGlyph = onFillGlyph,
                        onEmptyGlyph = onEmptyGlyph,
                        glyphs = combinedGlyphs,
                        clipPath = clipPath,
                        auxPath = auxPath,
                    )

                BatteryRepository.ICON_STYLE_ONE_UI ->
                    drawOneUiStyle(
                        viewportWidth = viewportWidth,
                        rtl = rtl,
                        fraction = fraction,
                        pillBg = fg.copy(alpha = 0.42f),
                        fill = fill,
                        onFillGlyph = onFillGlyph,
                        onEmptyGlyph = onEmptyGlyph,
                        glyphs = combinedGlyphs,
                        clipPath = clipPath,
                    )

                BatteryRepository.ICON_STYLE_LOOP ->
                    drawLoopStyle(
                        viewportWidth = viewportWidth,
                        rtl = rtl,
                        fraction = fraction,
                        isColoredState = isColoredState,
                        track = track,
                        capColor = if (isColoredState || fraction >= 0.99f) fill else mutedStroke,
                        fill = fill,
                        glyphColor = if (isColoredState) fill else fg,
                        glyphs = combinedGlyphs,
                        auxPath = auxPath,
                    )

                BatteryRepository.ICON_STYLE_GAUGE ->
                    drawGaugeStyle(
                        viewportWidth = viewportWidth,
                        fraction = fraction,
                        track = track,
                        fill = fill,
                        fg = if (isColoredState) fill else fg,
                        digitGlyphs = digitGlyphs,
                        attribution = attribution,
                    )
            }
        }
    }
}

private fun DrawScope.drawCircleStyle(
    viewportWidth: Float,
    fraction: Float,
    dotted: Boolean,
    dottedEffect: PathEffect,
    track: Color,
    fill: Color,
    glyphColor: Color,
    glyphs: List<BatteryGlyph>,
) {
    val strokeWidth = 1.9f
    val cx = viewportWidth / 2f
    val cy = VIEWPORT_HEIGHT / 2f
    val radius = VIEWPORT_HEIGHT / 2f - strokeWidth / 2f - 0.15f

    drawCircle(
        color = track,
        radius = radius,
        center = Offset(cx, cy),
        style = Stroke(width = strokeWidth),
    )

    if (fraction > 0.005f) {
        drawArc(
            color = fill,
            startAngle = 270f,
            sweepAngle = 360f * fraction,
            useCenter = false,
            topLeft = Offset(cx - radius, cy - radius),
            size = Size(radius * 2f, radius * 2f),
            style =
                Stroke(
                    width = strokeWidth,
                    pathEffect = if (dotted) dottedEffect else null,
                ),
        )
    }

    if (glyphs.isNotEmpty()) {
        drawGlyphRow(
            glyphs = glyphs,
            boxLeft = cx - 3.6f,
            boxTop = cy - 2.45f,
            boxWidth = 7.2f,
            boxHeight = 4.9f,
            color = glyphColor,
            gap = 0.35f,
        )
    }
}

private fun DrawScope.drawCapsuleStyle(
    viewportWidth: Float,
    rtl: Boolean,
    fraction: Float,
    frameColor: Color,
    capColor: Color,
    fill: Color,
    onFillGlyph: Color,
    onEmptyGlyph: Color,
    glyphs: List<BatteryGlyph>,
    clipPath: Path,
) {
    val bodyW = 21.1f
    val bodyH = 11.4f
    val bodyY = 0.8f
    val capW = 1.35f
    val capH = 4.8f
    val bodyX = if (rtl) viewportWidth - 0.7f - bodyW else 0.7f
    val capX = if (rtl) 0.3f else viewportWidth - 0.3f - capW

    drawRoundRect(
        color = frameColor,
        topLeft = Offset(bodyX, bodyY),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(3.8f),
        style = Stroke(width = 1.25f),
    )
    drawRoundRect(
        color = capColor,
        topLeft = Offset(capX, (VIEWPORT_HEIGHT - capH) / 2f),
        size = Size(capW, capH),
        cornerRadius = CornerRadius(0.7f),
    )

    val inset = 1.55f
    val innerX = bodyX + inset
    val innerY = bodyY + inset
    val innerW = bodyW - inset * 2f
    val innerH = bodyH - inset * 2f
    val fillW = innerW * fraction
    val fillLeft = if (rtl) innerX + innerW - fillW else innerX
    val fillRight = if (rtl) innerX + innerW else innerX + fillW

    if (fillW > 0.15f) {
        clipPath.reset()
        clipPath.addRoundRect(
            RoundRect(
                rect = Rect(innerX, innerY, innerX + innerW, innerY + innerH),
                cornerRadius = CornerRadius(2.3f),
            )
        )
        clipPath(clipPath) {
            drawRect(
                color = fill,
                topLeft = Offset(fillLeft, innerY),
                size = Size(fillW, innerH),
            )
        }
    }

    if (glyphs.isNotEmpty()) {
        drawHorizontalDualClipGlyphs(
            viewportWidth = viewportWidth,
            fillLeft = fillLeft,
            fillRight = fillRight,
            boxLeft = innerX + 0.8f,
            boxTop = innerY + 0.4f,
            boxWidth = innerW - 1.6f,
            boxHeight = innerH - 0.8f,
            onFillColor = onFillGlyph,
            onEmptyColor = onEmptyGlyph,
            glyphs = glyphs,
        )
    }
}

private fun DrawScope.drawPortraitStyle(
    viewportWidth: Float,
    showDigits: Boolean,
    fraction: Float,
    frameColor: Color,
    capColor: Color,
    fill: Color,
    onFillGlyph: Color,
    onEmptyGlyph: Color,
    glyphs: List<BatteryGlyph>,
    clipPath: Path,
) {
    val capW = if (showDigits) 5.0f else 3.6f
    val capH = 1.25f
    drawRoundRect(
        color = capColor,
        topLeft = Offset((viewportWidth - capW) / 2f, 0.35f),
        size = Size(capW, capH),
        cornerRadius = CornerRadius(0.6f),
    )

    val bodyX = 0.75f
    val bodyY = 2.1f
    val bodyW = viewportWidth - 1.5f
    val bodyH = 10.25f
    drawRoundRect(
        color = frameColor,
        topLeft = Offset(bodyX, bodyY),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(2.3f),
        style = Stroke(width = 1.2f),
    )

    val inset = 1.2f
    val innerX = bodyX + inset
    val innerY = bodyY + inset
    val innerW = bodyW - inset * 2f
    val innerH = bodyH - inset * 2f
    val fillH = innerH * fraction
    val fillTop = innerY + innerH - fillH

    if (fillH > 0.15f) {
        clipPath.reset()
        clipPath.addRoundRect(
            RoundRect(
                rect = Rect(innerX, innerY, innerX + innerW, innerY + innerH),
                cornerRadius = CornerRadius(1.3f),
            )
        )
        clipPath(clipPath) {
            drawRect(
                color = fill,
                topLeft = Offset(innerX, fillTop),
                size = Size(innerW, fillH),
            )
        }
    }

    if (glyphs.isNotEmpty()) {
        drawVerticalDualClipGlyphs(
            viewportWidth = viewportWidth,
            fillTop = fillTop,
            boxLeft = innerX + 0.3f,
            boxTop = innerY + 0.8f,
            boxWidth = innerW - 0.6f,
            boxHeight = innerH - 1.6f,
            onFillColor = onFillGlyph,
            onEmptyColor = onEmptyGlyph,
            glyphs = glyphs,
            gap = 0.4f,
        )
    }
}

private fun DrawScope.drawSegmentedStyle(
    viewportWidth: Float,
    rtl: Boolean,
    fraction: Float,
    frameColor: Color,
    capColor: Color,
    track: Color,
    fill: Color,
    glyphColor: Color,
    glyphs: List<BatteryGlyph>,
    clipPath: Path,
) {
    val bodyW = 21.2f
    val bodyH = 11.3f
    val bodyY = 0.85f
    val capW = 1.3f
    val capH = 4.6f
    val bodyX = if (rtl) viewportWidth - 0.65f - bodyW else 0.65f
    val capX = if (rtl) 0.45f else viewportWidth - 0.45f - capW

    drawRoundRect(
        color = frameColor,
        topLeft = Offset(bodyX, bodyY),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(2.0f),
        style = Stroke(width = 1.1f),
    )
    drawRoundRect(
        color = capColor,
        topLeft = Offset(capX, (VIEWPORT_HEIGHT - capH) / 2f),
        size = Size(capW, capH),
        cornerRadius = CornerRadius(0.45f),
    )

    val inset = 1.45f
    val innerX = bodyX + inset
    val innerY = bodyY + inset
    val innerW = bodyW - inset * 2f
    val innerH = bodyH - inset * 2f
    val cellCount = 4
    val cellGap = 1.15f
    val cellW = (innerW - cellGap * (cellCount - 1)) / cellCount

    for (i in 0 until cellCount) {
        val visualIndex = if (rtl) (cellCount - 1 - i) else i
        val cx = innerX + visualIndex * (cellW + cellGap)
        val cellFrac = ((fraction - i.toFloat() / cellCount) * cellCount).coerceIn(0f, 1f)

        drawRoundRect(
            color = track,
            topLeft = Offset(cx, innerY),
            size = Size(cellW, innerH),
            cornerRadius = CornerRadius(0.9f),
        )
        if (cellFrac > 0.04f) {
            val fillCellW = cellW * cellFrac
            val fillCellX = if (rtl) cx + cellW - fillCellW else cx
            clipPath.reset()
            clipPath.addRoundRect(
                RoundRect(
                    rect = Rect(cx, innerY, cx + cellW, innerY + innerH),
                    cornerRadius = CornerRadius(0.9f),
                )
            )
            clipPath(clipPath) {
                drawRect(
                    color = fill,
                    topLeft = Offset(fillCellX, innerY),
                    size = Size(fillCellW, innerH),
                )
            }
        }
    }

    if (glyphs.isNotEmpty()) {
        // Punch a centered negative-space window so digits never collide with vertical cell seams
        // while keeping the segmented notches visible along the top and bottom edges.
        val plateW = min(innerW - 1.4f, glyphs.size * 4.2f + 2.4f)
        val plateH = 6.6f
        val px = innerX + (innerW - plateW) / 2f
        val py = innerY + (innerH - plateH) / 2f
        drawRoundRect(
            color = Color.Black,
            topLeft = Offset(px, py),
            size = Size(plateW, plateH),
            cornerRadius = CornerRadius(1.8f),
            blendMode = BlendMode.Clear,
        )
        drawGlyphRow(
            glyphs = glyphs,
            boxLeft = px + 0.7f,
            boxTop = py + 0.5f,
            boxWidth = plateW - 1.4f,
            boxHeight = plateH - 1.0f,
            color = glyphColor,
            gap = 0.45f,
        )
    }
}

private fun DrawScope.drawArcStyle(
    viewportWidth: Float,
    fraction: Float,
    track: Color,
    fill: Color,
    digitColor: Color,
    digitGlyphs: List<BatteryGlyph>,
    attribution: BatteryGlyph?,
) {
    val strokeWidth = 1.95f
    val cx = viewportWidth / 2f
    val cy = VIEWPORT_HEIGHT / 2f + 0.3f
    val radius = 5.2f

    drawArc(
        color = track,
        startAngle = 135f,
        sweepAngle = 270f,
        useCenter = false,
        topLeft = Offset(cx - radius, cy - radius),
        size = Size(radius * 2f, radius * 2f),
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
    )

    if (fraction > 0.005f) {
        drawArc(
            color = fill,
            startAngle = 135f,
            sweepAngle = 270f * fraction,
            useCenter = false,
            topLeft = Offset(cx - radius, cy - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
    }

    if (digitGlyphs.isNotEmpty()) {
        drawGlyphRow(
            glyphs = digitGlyphs,
            boxLeft = cx - 3.6f,
            boxTop = cy - 2.65f,
            boxWidth = 7.2f,
            boxHeight = 4.8f,
            color = digitColor,
            gap = 0.35f,
        )
        if (attribution != null) {
            drawGlyphRow(
                glyphs = listOf(attribution),
                boxLeft = cx - 1.6f,
                boxTop = VIEWPORT_HEIGHT - 3.45f,
                boxWidth = 3.2f,
                boxHeight = 3.2f,
                color = fill,
            )
        }
    } else if (attribution != null) {
        drawGlyphRow(
            glyphs = listOf(attribution),
            boxLeft = cx - 2.4f,
            boxTop = cy - 2.5f,
            boxWidth = 4.8f,
            boxHeight = 5.0f,
            color = fill,
        )
    }
}

private fun DrawScope.drawSlimBarStyle(
    viewportWidth: Float,
    rtl: Boolean,
    showDigits: Boolean,
    fraction: Float,
    frameColor: Color,
    capColor: Color,
    fill: Color,
    onFillGlyph: Color,
    onEmptyGlyph: Color,
    digitGlyphs: List<BatteryGlyph>,
    attribution: BatteryGlyph?,
    clipPath: Path,
) {
    val bodyH = if (showDigits) 8.8f else 5.8f
    val bodyY = (VIEWPORT_HEIGHT - bodyH) / 2f
    val bodyW = 19.6f
    val capW = 1.1f
    val capH = 2.8f
    val bodyX = if (rtl) viewportWidth - 0.65f - bodyW else 0.65f
    val capX = if (rtl) 0.4f else viewportWidth - 0.4f - capW

    drawRoundRect(
        color = frameColor,
        topLeft = Offset(bodyX, bodyY),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(bodyH / 2f),
        style = Stroke(width = 1.1f),
    )
    drawRoundRect(
        color = capColor,
        topLeft = Offset(capX, (VIEWPORT_HEIGHT - capH) / 2f),
        size = Size(capW, capH),
        cornerRadius = CornerRadius(0.55f),
    )

    val pad = 1.25f
    val innerX = bodyX + pad
    val innerY = bodyY + pad
    val innerW = bodyW - pad * 2f
    val innerH = bodyH - pad * 2f
    val fillW = innerW * fraction
    val fillLeft = if (rtl) innerX + innerW - fillW else innerX
    val fillRight = if (rtl) innerX + innerW else innerX + fillW

    if (fillW > 0.15f) {
        clipPath.reset()
        clipPath.addRoundRect(
            RoundRect(
                rect = Rect(innerX, innerY, innerX + innerW, innerY + innerH),
                cornerRadius = CornerRadius(innerH / 2f),
            )
        )
        clipPath(clipPath) {
            drawRect(
                color = fill,
                topLeft = Offset(fillLeft, innerY),
                size = Size(fillW, innerH),
            )
        }
    }

    if (showDigits) {
        val glyphs =
            buildList(digitGlyphs.size + 1) {
                addAll(digitGlyphs)
                if (attribution != null) add(attribution)
            }
        drawHorizontalDualClipGlyphs(
            viewportWidth = viewportWidth,
            fillLeft = fillLeft,
            fillRight = fillRight,
            boxLeft = innerX + 1.0f,
            boxTop = innerY + 0.35f,
            boxWidth = innerW - 2.0f,
            boxHeight = innerH - 0.7f,
            onFillColor = onFillGlyph,
            onEmptyColor = onEmptyGlyph,
            glyphs = glyphs,
            gap = 0.45f,
        )
    } else if (attribution != null) {
        val center = Offset(bodyX + bodyW / 2f, VIEWPORT_HEIGHT / 2f)
        drawCircle(
            color = Color.Black,
            radius = 3.25f,
            center = center,
            blendMode = BlendMode.Clear,
        )
        drawGlyphRow(
            glyphs = listOf(attribution),
            boxLeft = center.x - 2.4f,
            boxTop = center.y - 2.6f,
            boxWidth = 4.8f,
            boxHeight = 5.2f,
            color = fill,
        )
    }
}

private fun DrawScope.drawFilledCircleStyle(
    viewportWidth: Float,
    fraction: Float,
    track: Color,
    rimColor: Color,
    fill: Color,
    onFillGlyph: Color,
    onEmptyGlyph: Color,
    glyphs: List<BatteryGlyph>,
    clipPath: Path,
) {
    val cx = viewportWidth / 2f
    val cy = VIEWPORT_HEIGHT / 2f
    val radius = 5.85f

    drawCircle(color = track, radius = radius, center = Offset(cx, cy))

    val fillTop = (cy + radius) - (2f * radius * fraction)
    if (fraction > 0.005f) {
        clipPath.reset()
        clipPath.addOval(
            Rect(
                left = cx - radius + 0.25f,
                top = cy - radius + 0.25f,
                right = cx + radius - 0.25f,
                bottom = cy + radius - 0.25f,
            )
        )
        clipPath(clipPath) {
            drawRect(
                color = fill,
                topLeft = Offset(0f, fillTop),
                size = Size(viewportWidth, VIEWPORT_HEIGHT - fillTop),
            )
        }
    }

    drawCircle(
        color = rimColor,
        radius = radius,
        center = Offset(cx, cy),
        style = Stroke(width = 0.95f),
    )

    if (glyphs.isNotEmpty()) {
        drawVerticalDualClipGlyphs(
            viewportWidth = viewportWidth,
            fillTop = fillTop,
            boxLeft = cx - 4.2f,
            boxTop = cy - 2.75f,
            boxWidth = 8.4f,
            boxHeight = 5.5f,
            onFillColor = onFillGlyph,
            onEmptyColor = onEmptyGlyph,
            glyphs = glyphs,
            gap = 0.35f,
        )
    }
}

private fun buildHexPath(path: Path, cx: Float, cy: Float, radius: Float) {
    path.reset()
    for (i in 0 until 6) {
        val angle = (PI / 3.0) * i - PI / 2.0
        val px = cx + (radius * cos(angle)).toFloat()
        val py = cy + (radius * sin(angle)).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
}

private fun DrawScope.drawHexagonStyle(
    viewportWidth: Float,
    fraction: Float,
    track: Color,
    rimColor: Color,
    fill: Color,
    onFillGlyph: Color,
    onEmptyGlyph: Color,
    glyphs: List<BatteryGlyph>,
    clipPath: Path,
    auxPath: Path,
) {
    val cx = viewportWidth / 2f
    val cy = VIEWPORT_HEIGHT / 2f
    val radius = 5.75f

    buildHexPath(auxPath, cx, cy, radius)
    drawPath(path = auxPath, color = track)

    val fillTop = (cy + radius) - (2f * radius * fraction)
    if (fraction > 0.005f) {
        buildHexPath(clipPath, cx, cy, radius - 0.3f)
        clipPath(clipPath) {
            drawRect(
                color = fill,
                topLeft = Offset(0f, fillTop),
                size = Size(viewportWidth, VIEWPORT_HEIGHT - fillTop),
            )
        }
    }

    drawPath(
        path = auxPath,
        color = rimColor,
        style = Stroke(width = 1.15f, join = StrokeJoin.Round),
    )

    if (glyphs.isNotEmpty()) {
        drawVerticalDualClipGlyphs(
            viewportWidth = viewportWidth,
            fillTop = fillTop,
            boxLeft = cx - 3.9f,
            boxTop = cy - 2.6f,
            boxWidth = 7.8f,
            boxHeight = 5.2f,
            onFillColor = onFillGlyph,
            onEmptyColor = onEmptyGlyph,
            glyphs = glyphs,
            gap = 0.35f,
        )
    }
}

private fun DrawScope.drawBracketStyle(
    viewportWidth: Float,
    rtl: Boolean,
    fraction: Float,
    frameColor: Color,
    capColor: Color,
    track: Color,
    fill: Color,
    onFillGlyph: Color,
    onEmptyGlyph: Color,
    glyphs: List<BatteryGlyph>,
    clipPath: Path,
    auxPath: Path,
) {
    val bw = 21.0f
    val bh = 11.0f
    val by = 1.0f
    val bx = if (rtl) viewportWidth - 0.75f - bw else 0.75f
    val capW = 1.3f
    val capH = 4.8f
    val capX = if (rtl) 0.35f else viewportWidth - 0.35f - capW
    val leg = 3.2f
    val cr = 1.4f
    val stroke = Stroke(width = 1.3f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    auxPath.reset()
    auxPath.moveTo(bx + leg, by)
    auxPath.lineTo(bx + cr, by)
    auxPath.arcTo(Rect(bx, by, bx + cr * 2f, by + cr * 2f), -90f, -90f, false)
    auxPath.lineTo(bx, by + bh - cr)
    auxPath.arcTo(Rect(bx, by + bh - cr * 2f, bx + cr * 2f, by + bh), 180f, -90f, false)
    auxPath.lineTo(bx + leg, by + bh)
    drawPath(path = auxPath, color = frameColor, style = stroke)

    auxPath.reset()
    auxPath.moveTo(bx + bw - leg, by)
    auxPath.lineTo(bx + bw - cr, by)
    auxPath.arcTo(Rect(bx + bw - cr * 2f, by, bx + bw, by + cr * 2f), -90f, 90f, false)
    auxPath.lineTo(bx + bw, by + bh - cr)
    auxPath.arcTo(
        Rect(bx + bw - cr * 2f, by + bh - cr * 2f, bx + bw, by + bh),
        0f,
        90f,
        false,
    )
    auxPath.lineTo(bx + bw - leg, by + bh)
    drawPath(path = auxPath, color = frameColor, style = stroke)

    drawRoundRect(
        color = capColor,
        topLeft = Offset(capX, (VIEWPORT_HEIGHT - capH) / 2f),
        size = Size(capW, capH),
        cornerRadius = CornerRadius(0.65f),
    )

    val ix = bx + 1.65f
    val iy = by + 1.5f
    val iw = bw - 3.3f
    val ih = bh - 3.0f
    drawRoundRect(
        color = track,
        topLeft = Offset(ix, iy),
        size = Size(iw, ih),
        cornerRadius = CornerRadius(2.0f),
    )

    val fillW = iw * fraction
    val fillLeft = if (rtl) ix + iw - fillW else ix
    val fillRight = if (rtl) ix + iw else ix + fillW
    if (fillW > 0.15f) {
        clipPath.reset()
        clipPath.addRoundRect(
            RoundRect(Rect(ix, iy, ix + iw, iy + ih), CornerRadius(2.0f))
        )
        clipPath(clipPath) {
            drawRect(color = fill, topLeft = Offset(fillLeft, iy), size = Size(fillW, ih))
        }
    }

    if (glyphs.isNotEmpty()) {
        drawHorizontalDualClipGlyphs(
            viewportWidth = viewportWidth,
            fillLeft = fillLeft,
            fillRight = fillRight,
            boxLeft = ix + 0.7f,
            boxTop = iy + 0.4f,
            boxWidth = iw - 1.4f,
            boxHeight = ih - 0.8f,
            onFillColor = onFillGlyph,
            onEmptyColor = onEmptyGlyph,
            glyphs = glyphs,
            gap = 0.5f,
        )
    }
}

private fun DrawScope.drawVerticalPillStyle(
    viewportWidth: Float,
    showDigits: Boolean,
    fraction: Float,
    pillBg: Color,
    fill: Color,
    onFillGlyph: Color,
    onEmptyGlyph: Color,
    glyphs: List<BatteryGlyph>,
    clipPath: Path,
) {
    val capW = if (showDigits) 4.8f else 3.6f
    drawRoundRect(
        color = if (fraction >= 0.99f) fill else pillBg,
        topLeft = Offset((viewportWidth - capW) / 2f, 0.25f),
        size = Size(capW, 1.25f),
        cornerRadius = CornerRadius(0.6f),
    )

    val bx = 0.5f
    val by = 2.0f
    val bw = viewportWidth - 1.0f
    val bh = 10.6f
    drawRoundRect(
        color = pillBg,
        topLeft = Offset(bx, by),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(2.7f),
    )

    val fillH = bh * fraction
    val fillTop = by + bh - fillH
    if (fillH > 0.15f) {
        clipPath.reset()
        clipPath.addRoundRect(
            RoundRect(Rect(bx, by, bx + bw, by + bh), CornerRadius(2.7f))
        )
        clipPath(clipPath) {
            drawRect(color = fill, topLeft = Offset(bx, fillTop), size = Size(bw, fillH))
        }
    }

    if (glyphs.isNotEmpty()) {
        drawVerticalDualClipGlyphs(
            viewportWidth = viewportWidth,
            fillTop = fillTop,
            boxLeft = bx + 1.0f,
            boxTop = by + 1.4f,
            boxWidth = bw - 2.0f,
            boxHeight = bh - 2.8f,
            onFillColor = onFillGlyph,
            onEmptyColor = onEmptyGlyph,
            glyphs = glyphs,
            gap = 0.4f,
        )
    }
}

private fun DrawScope.drawSlantedStyle(
    viewportWidth: Float,
    rtl: Boolean,
    fraction: Float,
    frameColor: Color,
    capColor: Color,
    track: Color,
    fill: Color,
    onFillGlyph: Color,
    onEmptyGlyph: Color,
    glyphs: List<BatteryGlyph>,
    clipPath: Path,
    auxPath: Path,
) {
    val skew = 2.3f
    val x0 = 0.7f
    val y0 = 1.0f
    val bw = 20.0f
    val bh = 11.0f
    fun mx(x: Float): Float = if (rtl) viewportWidth - x else x

    fun buildSlant(target: Path, pad: Float) {
        val lx = x0 + pad
        val rx = x0 + bw - pad
        val ty = y0 + pad
        val by = y0 + bh - pad
        val sk = skew * ((by - ty) / bh)
        target.reset()
        target.moveTo(mx(lx + sk), ty)
        target.lineTo(mx(rx + sk), ty)
        target.lineTo(mx(rx), by)
        target.lineTo(mx(lx), by)
        target.close()
    }

    buildSlant(clipPath, 1.45f)
    drawPath(path = clipPath, color = track)

    val fillX = (x0 + 1.45f) + (bw - 2.9f) * fraction
    if (fraction > 0.005f) {
        auxPath.reset()
        auxPath.moveTo(mx(0f), 0f)
        auxPath.lineTo(mx(fillX + skew), 0f)
        auxPath.lineTo(mx(fillX), VIEWPORT_HEIGHT)
        auxPath.lineTo(mx(0f), VIEWPORT_HEIGHT)
        auxPath.close()
        clipPath(clipPath) { drawPath(path = auxPath, color = fill) }
    }

    buildSlant(auxPath, 0f)
    drawPath(
        path = auxPath,
        color = frameColor,
        style = Stroke(width = 1.2f, join = StrokeJoin.Round),
    )

    val cx0 = x0 + bw + 1.6f
    val cy0 = 4.2f
    val cw = 1.4f
    val ch = 4.6f
    val csk = ch * (skew / bh)
    auxPath.reset()
    auxPath.moveTo(mx(cx0 + csk), cy0)
    auxPath.lineTo(mx(cx0 + cw + csk), cy0)
    auxPath.lineTo(mx(cx0 + cw), cy0 + ch)
    auxPath.lineTo(mx(cx0), cy0 + ch)
    auxPath.close()
    drawPath(path = auxPath, color = capColor)

    if (glyphs.isNotEmpty()) {
        val boxW = bw - 3.0f
        val boxH = bh - 4.0f
        val boxLeft =
            if (rtl) viewportWidth - (x0 + skew * 0.5f + 1.5f + boxW)
            else x0 + skew * 0.5f + 1.5f
        val boxTop = y0 + 2.0f

        auxPath.reset()
        auxPath.moveTo(mx(0f), 0f)
        auxPath.lineTo(mx(fillX + skew), 0f)
        auxPath.lineTo(mx(fillX), VIEWPORT_HEIGHT)
        auxPath.lineTo(mx(0f), VIEWPORT_HEIGHT)
        auxPath.close()
        clipPath(auxPath) {
            drawGlyphRow(glyphs, boxLeft, boxTop, boxW, boxH, onFillGlyph, 0.5f)
        }

        auxPath.reset()
        auxPath.moveTo(mx(fillX + skew), 0f)
        auxPath.lineTo(mx(viewportWidth), 0f)
        auxPath.lineTo(mx(viewportWidth), VIEWPORT_HEIGHT)
        auxPath.lineTo(mx(fillX), VIEWPORT_HEIGHT)
        auxPath.close()
        clipPath(auxPath) {
            drawGlyphRow(glyphs, boxLeft, boxTop, boxW, boxH, onEmptyGlyph, 0.5f)
        }
    }
}

private fun DrawScope.drawIosStyle(
    viewportWidth: Float,
    rtl: Boolean,
    fraction: Float,
    isColoredState: Boolean,
    fg: Color,
    fill: Color,
    onFillGlyph: Color,
    onEmptyGlyph: Color,
    glyphs: List<BatteryGlyph>,
    clipPath: Path,
    auxPath: Path,
) {
    val bw = 20.4f
    val bh = 10.7f
    val by = 1.15f
    val bx = if (rtl) viewportWidth - 0.85f - bw else 0.85f
    val rx = 2.95f
    val borderColor = (if (isColoredState) fill else fg).copy(alpha = if (isColoredState) 0.58f else 0.42f)

    drawRoundRect(
        color = borderColor,
        topLeft = Offset(bx, by),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(rx),
        style = Stroke(width = 1.05f),
    )

    val capAlpha =
        when {
            fraction >= 0.99f -> 0.95f
            isColoredState -> 0.58f
            else -> 0.42f
        }
    val capColor = (if (fraction >= 0.99f || isColoredState) fill else fg).copy(alpha = capAlpha)
    auxPath.reset()
    if (rtl) {
        val cx = viewportWidth - 22.25f
        val tip = viewportWidth - 24.05f
        auxPath.moveTo(cx, 4.75f)
        auxPath.cubicTo(tip, 5.15f, tip, 7.85f, cx, 8.25f)
    } else {
        auxPath.moveTo(22.25f, 4.75f)
        auxPath.cubicTo(24.05f, 5.15f, 24.05f, 7.85f, 22.25f, 8.25f)
    }
    auxPath.close()
    drawPath(path = auxPath, color = capColor)

    val pad = 1.25f
    val ix = bx + pad
    val iy = by + pad
    val iw = bw - pad * 2f
    val ih = bh - pad * 2f
    val fillW = iw * fraction
    val fillLeft = if (rtl) ix + iw - fillW else ix
    val fillRight = if (rtl) ix + iw else ix + fillW
    if (fillW > 0.15f) {
        clipPath.reset()
        clipPath.addRoundRect(
            RoundRect(Rect(ix, iy, ix + iw, iy + ih), CornerRadius(1.85f))
        )
        clipPath(clipPath) {
            val drawW = max(fillW, 1.2f)
            val drawX = if (rtl) ix + iw - drawW else ix
            drawRoundRect(
                color = fill,
                topLeft = Offset(drawX, iy),
                size = Size(drawW, ih),
                cornerRadius = CornerRadius(min(1.85f, drawW / 2f)),
            )
        }
    }

    if (glyphs.isNotEmpty()) {
        drawHorizontalDualClipGlyphs(
            viewportWidth = viewportWidth,
            fillLeft = fillLeft,
            fillRight = fillRight,
            boxLeft = ix + 0.8f,
            boxTop = iy + 0.55f,
            boxWidth = iw - 1.6f,
            boxHeight = ih - 1.1f,
            onFillColor = onFillGlyph,
            onEmptyColor = onEmptyGlyph,
            glyphs = glyphs,
            gap = 0.45f,
        )
    }
}

private fun DrawScope.drawOneUiStyle(
    viewportWidth: Float,
    rtl: Boolean,
    fraction: Float,
    pillBg: Color,
    fill: Color,
    onFillGlyph: Color,
    onEmptyGlyph: Color,
    glyphs: List<BatteryGlyph>,
    clipPath: Path,
) {
    val bx = 0.6f
    val by = 0.9f
    val bw = viewportWidth - 1.2f
    val bh = 11.2f
    val r = bh / 2f

    drawRoundRect(
        color = pillBg,
        topLeft = Offset(bx, by),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(r),
    )

    val fillW = bw * fraction
    val fillLeft = if (rtl) bx + bw - fillW else bx
    val fillRight = if (rtl) bx + bw else bx + fillW
    if (fillW > 0.15f) {
        clipPath.reset()
        clipPath.addRoundRect(
            RoundRect(Rect(bx, by, bx + bw, by + bh), CornerRadius(r))
        )
        clipPath(clipPath) {
            drawRect(color = fill, topLeft = Offset(fillLeft, by), size = Size(fillW, bh))
        }
    }

    if (glyphs.isNotEmpty()) {
        drawHorizontalDualClipGlyphs(
            viewportWidth = viewportWidth,
            fillLeft = fillLeft,
            fillRight = fillRight,
            boxLeft = bx + 2.3f,
            boxTop = by + 1.85f,
            boxWidth = bw - 4.6f,
            boxHeight = bh - 3.7f,
            onFillColor = onFillGlyph,
            onEmptyColor = onEmptyGlyph,
            glyphs = glyphs,
            gap = 0.45f,
        )
    }
}

private fun DrawScope.drawLoopStyle(
    viewportWidth: Float,
    rtl: Boolean,
    fraction: Float,
    isColoredState: Boolean,
    track: Color,
    capColor: Color,
    fill: Color,
    glyphColor: Color,
    glyphs: List<BatteryGlyph>,
    auxPath: Path,
) {
    val w = 17.6f
    val h = 10.1f
    val y = 1.45f
    val x = if (rtl) viewportWidth - 1.25f - w else 1.25f
    val sw = 1.65f
    val r = h / 2f

    drawRoundRect(
        color = track,
        topLeft = Offset(x, y),
        size = Size(w, h),
        cornerRadius = CornerRadius(r),
        style = Stroke(width = sw),
    )

    if (fraction > 0.003f) {
        val straight = max(0f, w - 2f * r)
        val cx0 = x + r
        val cx1 = x + w - r
        val cy = y + r
        val xm = x + w / 2f
        val l1 = straight / 2f
        val l2 = (PI * r).toFloat()
        val l3 = straight
        val l4 = l2
        val l5 = l1
        var rem = fraction.coerceIn(0f, 1f) * (2f * straight + 2f * l2)

        auxPath.reset()
        auxPath.moveTo(xm, y)
        if (rem > 0f && l1 > 0f) {
            val t = min(rem, l1)
            auxPath.lineTo(xm + t, y)
            rem -= t
        }
        if (rem > 0f) {
            val t = min(rem, l2)
            auxPath.arcTo(
                rect = Rect(cx1 - r, cy - r, cx1 + r, cy + r),
                startAngleDegrees = -90f,
                sweepAngleDegrees = (t / l2) * 180f,
                forceMoveTo = false,
            )
            rem -= t
        }
        if (rem > 0f && l3 > 0f) {
            val t = min(rem, l3)
            auxPath.lineTo(cx1 - t, y + h)
            rem -= t
        }
        if (rem > 0f) {
            val t = min(rem, l4)
            auxPath.arcTo(
                rect = Rect(cx0 - r, cy - r, cx0 + r, cy + r),
                startAngleDegrees = 90f,
                sweepAngleDegrees = (t / l4) * 180f,
                forceMoveTo = false,
            )
            rem -= t
        }
        if (rem > 0f && l5 > 0f) {
            val t = min(rem, l5)
            auxPath.lineTo(cx0 + t, y)
        }
        drawPath(
            path = auxPath,
            color = fill,
            style = Stroke(width = sw, cap = StrokeCap.Round),
        )
    }

    val capW = 1.05f
    val capH = 4.0f
    val capX = if (rtl) 0.35f else viewportWidth - 0.35f - capW
    drawRoundRect(
        color = capColor,
        topLeft = Offset(capX, (VIEWPORT_HEIGHT - capH) / 2f),
        size = Size(capW, capH),
        cornerRadius = CornerRadius(0.52f),
    )

    if (glyphs.isNotEmpty()) {
        drawGlyphRow(
            glyphs = glyphs,
            boxLeft = x + 2.0f,
            boxTop = y + 1.85f,
            boxWidth = w - 4.0f,
            boxHeight = h - 3.7f,
            color = if (isColoredState) fill else glyphColor,
            gap = 0.45f,
        )
    }
}

private fun DrawScope.drawGaugeStyle(
    viewportWidth: Float,
    fraction: Float,
    track: Color,
    fill: Color,
    fg: Color,
    digitGlyphs: List<BatteryGlyph>,
    attribution: BatteryGlyph?,
) {
    val cx = viewportWidth / 2f
    val cy = 9.5f
    val r = 7.2f
    val sw = 1.8f

    drawArc(
        color = track,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - r, cy - r),
        size = Size(r * 2f, r * 2f),
        style = Stroke(width = sw, cap = StrokeCap.Round),
    )

    if (fraction > 0.005f) {
        drawArc(
            color = fill,
            startAngle = 180f,
            sweepAngle = 180f * fraction,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = sw, cap = StrokeCap.Round),
        )
    }

    when {
        attribution is BatteryGlyph.Question ->
            drawGlyphRow(
                glyphs = listOf(BatteryGlyph.Question),
                boxLeft = cx - 4.3f,
                boxTop = 6.2f,
                boxWidth = 8.6f,
                boxHeight = 5.2f,
                color = fg,
            )

        digitGlyphs.isNotEmpty() ->
            drawGlyphRow(
                glyphs = digitGlyphs,
                boxLeft = cx - 4.3f,
                boxTop = 6.2f,
                boxWidth = 8.6f,
                boxHeight = 5.2f,
                color = fg,
                gap = 0.35f,
            )

        else -> {
            val angle = PI + PI * fraction.toDouble()
            val hubY = cy + 0.15f
            drawLine(
                color = fg,
                start = Offset(cx, hubY),
                end = Offset(
                    cx + (4.75 * cos(angle)).toFloat(),
                    hubY + (4.75 * sin(angle)).toFloat(),
                ),
                strokeWidth = 1.35f,
                cap = StrokeCap.Round,
            )
            drawCircle(color = fg, radius = 1.25f, center = Offset(cx, hubY))
        }
    }
}

private fun DrawScope.drawHorizontalDualClipGlyphs(
    viewportWidth: Float,
    fillLeft: Float,
    fillRight: Float,
    boxLeft: Float,
    boxTop: Float,
    boxWidth: Float,
    boxHeight: Float,
    onFillColor: Color,
    onEmptyColor: Color,
    glyphs: List<BatteryGlyph>,
    gap: Float = 0.55f,
) {
    if (fillRight > fillLeft) {
        clipRect(left = fillLeft, top = 0f, right = fillRight, bottom = VIEWPORT_HEIGHT) {
            drawGlyphRow(glyphs, boxLeft, boxTop, boxWidth, boxHeight, onFillColor, gap)
        }
    }
    if (fillLeft > 0f) {
        clipRect(left = 0f, top = 0f, right = fillLeft, bottom = VIEWPORT_HEIGHT) {
            drawGlyphRow(glyphs, boxLeft, boxTop, boxWidth, boxHeight, onEmptyColor, gap)
        }
    }
    if (fillRight < viewportWidth) {
        clipRect(left = fillRight, top = 0f, right = viewportWidth, bottom = VIEWPORT_HEIGHT) {
            drawGlyphRow(glyphs, boxLeft, boxTop, boxWidth, boxHeight, onEmptyColor, gap)
        }
    }
}

private fun DrawScope.drawVerticalDualClipGlyphs(
    viewportWidth: Float,
    fillTop: Float,
    boxLeft: Float,
    boxTop: Float,
    boxWidth: Float,
    boxHeight: Float,
    onFillColor: Color,
    onEmptyColor: Color,
    glyphs: List<BatteryGlyph>,
    gap: Float = 0.4f,
) {
    if (fillTop < VIEWPORT_HEIGHT) {
        clipRect(left = 0f, top = fillTop, right = viewportWidth, bottom = VIEWPORT_HEIGHT) {
            drawGlyphRow(glyphs, boxLeft, boxTop, boxWidth, boxHeight, onFillColor, gap)
        }
    }
    if (fillTop > 0f) {
        clipRect(left = 0f, top = 0f, right = viewportWidth, bottom = fillTop) {
            drawGlyphRow(glyphs, boxLeft, boxTop, boxWidth, boxHeight, onEmptyColor, gap)
        }
    }
}

private fun DrawScope.drawGlyphRow(
    glyphs: List<BatteryGlyph>,
    boxLeft: Float,
    boxTop: Float,
    boxWidth: Float,
    boxHeight: Float,
    color: Color,
    gap: Float = 0.55f,
) {
    if (glyphs.isEmpty() || boxWidth <= 0f || boxHeight <= 0f) return

    var totalWidth = 0f
    var maxHeight = 0f
    glyphs.forEachIndexed { index, glyph ->
        totalWidth += glyph.width + if (index > 0) gap else 0f
        if (glyph.height > maxHeight) maxHeight = glyph.height
    }
    if (totalWidth <= 0f || maxHeight <= 0f) return

    val glyphScale = min(boxWidth / totalWidth, boxHeight / maxHeight)
    var curX = boxLeft + (boxWidth - totalWidth * glyphScale) / 2f
    val centerY = boxTop + boxHeight / 2f

    for (glyph in glyphs) {
        val top = centerY - (glyph.height * glyphScale) / 2f
        withTransform({
            translate(left = curX, top = top)
            scale(scaleX = glyphScale, scaleY = glyphScale, pivot = Offset.Zero)
        }) {
            drawPath(path = glyph.path, color = color)
        }
        curX += (glyph.width + gap) * glyphScale
    }
}

private const val VIEWPORT_HEIGHT = BatteryFrame.innerHeight
