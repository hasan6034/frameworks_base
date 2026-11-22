/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.volume.dialog.sliders.ui.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.internal.R as InternalR
import com.android.internal.graphics.drawable.AlphaSliderLayout
import com.android.systemui.common.ui.compose.AlphaQsPart
import com.android.systemui.common.ui.compose.AlphaSliderStyle
import com.android.systemui.common.ui.compose.Icon
import com.android.systemui.common.ui.compose.LocalAlphaQsPackage
import com.android.systemui.common.ui.compose.alphaGlassMaterial
import com.android.systemui.common.ui.compose.alphaSliderStyle
import com.android.systemui.common.ui.compose.alphaSliderThumb
import com.android.systemui.common.ui.compose.handleSize
import com.android.systemui.common.ui.compose.hasAlphaSurface
import com.android.systemui.haptics.slider.SliderHapticFeedbackFilter
import com.android.systemui.haptics.slider.compose.ui.SliderHapticsViewModel
import com.android.systemui.lifecycle.rememberViewModel
import com.android.systemui.res.R
import com.android.systemui.volume.dialog.sliders.ui.VolumeSliderDimensions
import com.android.systemui.volume.dialog.sliders.ui.viewmodel.VolumeDialogSliderViewModel
import com.android.systemui.volume.haptics.ui.VolumeHapticsConfigsProvider
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

/**
 * The Spine & wheel layout's slider: a band turning around a centre on the panel's inner edge,
 * drawn for the half of the disc beside the panel. Level 0 is at the bottom of the band and the
 * top is the maximum; a drag anywhere on the band takes the level from its angle. The band's ends
 * take the style's track corner, and the lit part meets the thumb with 2dp corners. The thumb is
 * the style's own, as the standard slider draws it, laid across the band.
 */
@Composable
fun VolumeWheel(
    viewModel: VolumeDialogSliderViewModel,
    hapticsViewModelFactory: SliderHapticsViewModel.Factory,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle(null)
    val model = state ?: return
    val range = model.valueRange
    val steps = (range.endInclusive - range.start).roundToInt().coerceAtLeast(1)
    val inner = dimensionResource(R.dimen.alpha_volume_wheel_band_inner)
    val outer = dimensionResource(R.dimen.alpha_volume_wheel_band_outer)
    val hub = dimensionResource(R.dimen.alpha_volume_wheel_hub)
    val outline = dimensionResource(R.dimen.alpha_volume_wheel_outline)
    val span = integerResource(R.integer.alpha_volume_wheel_span).toFloat()
    val style = alphaSliderStyle()
    val qsPack = LocalAlphaQsPackage.current
    val glass = alphaGlassMaterial()
    val styled = hasAlphaSurface() || qsPack != null
    val roleEdge = colorResource(InternalR.color.alpha_role_edge)
    val roleBoundary = colorResource(InternalR.color.alpha_role_boundary)
    val rolePanel = colorResource(InternalR.color.alpha_role_panel)
    val corner = style.trackCorner(outer - inner)
    val gap = style.gap(6.dp)
    val inside = style.insideCorner(2.dp)
    val contained = style.catalog?.contained == true
    // The standard vertical slider's colours and thumb, its overhang kept on the thinner band.
    val bar = VolumeSliderDimensions.Vertical
    val thumbColors =
        style.foregroundColors(
            SliderDefaults.colors(
                activeTickColor = MaterialTheme.colorScheme.onPrimary,
                inactiveTickColor = MaterialTheme.colorScheme.onSurface,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                disabledActiveTickColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                disabledInactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
        )
    val handle =
        style.handleSize(
            DpSize(outer - inner + bar.thumbWidth - bar.trackSize, bar.thumbHeight),
            outer - inner,
            vertical = true,
        )
    val thumbSpan = if (contained) outer - inner else handle.height
    var area by remember { mutableStateOf(IntSize.Zero) }
    val fraction =
        ((model.value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    // The panel sits at the end; "Volume panel on left" turns the dialog right-to-left.
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    val colors = MaterialTheme.colorScheme
    val enabled = !model.isDisabled
    val lit =
        when {
            !enabled -> colors.onSurface.copy(alpha = 0.38f)
            qsPack != null -> qsPack.face(AlphaQsPart.Tile, on = true, enabled = true)
            else -> colors.primary
        }
    val unlit =
        when {
            qsPack != null -> qsPack.face(AlphaQsPart.Tile, on = false, enabled = enabled)
            glass != null && !glass.solid && enabled -> rolePanel.copy(alpha = glass.coat)
            else -> colors.surfaceContainerHighest
        }
    val ink = colors.onSurface
    val measurer = rememberTextMeasurer()
    val interactions = remember { MutableInteractionSource() }
    val scope = rememberCoroutineScope()
    val haptics =
        rememberViewModel(traceName = "VolumeWheelHaptics") {
            val configs =
                VolumeHapticsConfigsProvider.continuousConfigs(SliderHapticFeedbackFilter())
            hapticsViewModelFactory.create(
                interactions,
                range,
                Orientation.Vertical,
                configs.hapticFeedbackConfig,
                configs.sliderTrackerConfig,
            )
        }
    val current by rememberUpdatedState(model)

    Box(modifier.fillMaxSize().onSizeChanged { area = it }) {
        Canvas(
            Modifier.fillMaxSize()
                .semantics {
                    contentDescription = model.label
                    progressBarRangeInfo =
                        ProgressBarRangeInfo(model.value, range, (steps - 1).coerceAtLeast(0))
                    if (model.isDisabled) disabled()
                    setProgress { value ->
                        viewModel.setStreamVolume(value.coerceIn(range), true)
                        true
                    }
                }
                .pointerInput(mirrored, model.isDisabled, thumbSpan) {
                    if (model.isDisabled) return@pointerInput
                    val geometry =
                        WheelGeometry(
                            size.width.toFloat(),
                            size.height.toFloat(),
                            inner.toPx(),
                            outer.toPx(),
                            span,
                            mirrored,
                            thumbSpan.toPx(),
                        )
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        if (!geometry.onBand(down.position)) return@awaitEachGesture
                        down.consume()
                        val start = DragInteraction.Start()
                        scope.launch { interactions.emit(start) }
                        viewModel.onSliderDragStarted()
                        var value = current.value
                        fun moveTo(position: Offset) {
                            val r = current.valueRange
                            value =
                                r.start + geometry.fraction(position) * (r.endInclusive - r.start)
                            haptics.onValueChange(value)
                            viewModel.setStreamVolume(value, true)
                        }
                        moveTo(down.position)
                        drag(down.id) { change ->
                            change.consume()
                            moveTo(change.position)
                        }
                        haptics.onValueChangeEnded()
                        scope.launch { interactions.emit(DragInteraction.Stop(start)) }
                        viewModel.onSliderDragFinished()
                        viewModel.onSliderChangeFinished(value)
                    }
                }
        ) {
            val g =
                WheelGeometry(
                    size.width,
                    size.height,
                    inner.toPx(),
                    outer.toPx(),
                    span,
                    mirrored,
                    thumbSpan.toPx(),
                )
            val end = corner.toPx()
            val insidePx = inside.toPx()
            val rimStrokeWidth = 1.dp.toPx()
            fun drawStyledBand(sector: Path, fill: Color) {
                drawPath(sector, fill)
                if (!styled) return
                val bounds = sector.getBounds()
                if (bounds.height <= 0f) return
                if (glass != null) {
                    val base = roleEdge
                    if (!glass.solid && enabled && glass.glint > 0f) {
                        val top = Color.White.copy(alpha = glass.glint).compositeOver(base)
                        drawPath(
                            sector,
                            brush =
                                Brush.verticalGradient(
                                    0f to top,
                                    0.5f to base,
                                    1f to base,
                                    startY = bounds.top,
                                    endY = bounds.bottom,
                                ),
                            style = Stroke(rimStrokeWidth),
                        )
                    } else {
                        drawPath(sector, base, style = Stroke(rimStrokeWidth))
                    }
                } else {
                    drawPath(sector, roleBoundary.copy(alpha = 0.55f), style = Stroke(rimStrokeWidth))
                }
            }
            if (contained) {
                val full = g.sector(g.start, g.end, end, end)
                drawPath(full, unlit)
                if (fraction >= 1f) {
                    drawStyledBand(full, lit)
                } else {
                    if (fraction > 0f) {
                        drawPath(g.sector(g.start, g.thumbAngle(fraction), end, 2.dp.toPx()), lit)
                    }
                    if (styled) drawStyledBand(full, Color.Transparent)
                }
            } else {
                val cutPx = if (gap > 0.dp) handle.height.toPx() / 2f + gap.toPx() else 0f
                val cut = (cutPx / g.middle) * 180f / PI.toFloat()
                val at = g.thumbAngle(fraction)
                val litEnd = at - g.sense * cut
                val unlitStart = at + g.sense * cut
                if (fraction < 1f && (g.end - unlitStart) * g.sense > 0.5f) {
                    drawStyledBand(g.sector(unlitStart, g.end, insidePx, end), unlit)
                }
                if (fraction > 0f && (litEnd - g.start) * g.sense > 0.5f) {
                    drawStyledBand(g.sector(g.start, litEnd, end, insidePx), lit)
                }
            }
            // The scale: one tick per step, longer at the ends, the middle and every fifth step.
            for (i in 0..steps) {
                val major = i == 0 || i == steps || i * 2 == steps || (steps > 10 && i % 5 == 0)
                val angle = g.thumbAngle(i.toFloat() / steps)
                drawLine(
                    ink.copy(alpha = if (major) 0.55f else 0.25f),
                    g.point(g.inner - 6.dp.toPx(), angle),
                    g.point(g.inner - (if (major) 14 else 10).dp.toPx(), angle),
                    strokeWidth = (if (major) 1.4f else 1f).dp.toPx(),
                )
            }
            listOf(0, steps / 2, steps).forEach { i ->
                label(
                    measurer.measure(
                        (range.start.roundToInt() + i).toString(),
                        TextStyle(
                            color = ink.copy(alpha = 0.7f),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            textDirection = TextDirection.Ltr,
                        ),
                    ),
                    g.point(g.inner - 24.dp.toPx(), g.thumbAngle(i.toFloat() / steps)),
                )
            }
            val signs = listOf("−" to g.start - 8f * g.sense, "+" to g.end + 8f * g.sense)
            signs.forEach { (sign, at) ->
                label(
                    measurer.measure(
                        sign,
                        TextStyle(
                            color = ink.copy(alpha = 0.7f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    ),
                    g.point(g.outer + 2.dp.toPx(), at),
                )
            }
            val arcStart = if (mirrored) -90f else 90f
            val rimStroke = outline.toPx()
            val rimRadius = (size.width - rimStroke / 2f).coerceAtLeast(0f)
            drawArc(
                color = ink.copy(alpha = 0.2f),
                startAngle = arcStart,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(g.centre.x - rimRadius, g.centre.y - rimRadius),
                size = Size(rimRadius * 2f, rimRadius * 2f),
                style = Stroke(rimStroke),
            )
            val hubPx = hub.toPx()
            drawCircle(colors.surfaceContainerHigh, hubPx, g.centre)
            drawArc(
                color = ink.copy(alpha = 0.2f),
                startAngle = arcStart,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(g.centre.x - hubPx, g.centre.y - hubPx),
                size = Size(hubPx * 2f, hubPx * 2f),
                style = Stroke(1.dp.toPx()),
            )
        }
        Box(
            Modifier.align(AbsoluteAlignment.TopLeft)
                .absoluteOffset {
                    val g = wheel(area, inner.toPx(), outer.toPx(), span, mirrored, thumbSpan.toPx())
                    val at = g.point((g.inner + g.outer) / 2, g.thumbAngle(fraction))
                    IntOffset(
                        (at.x - handle.width.toPx() / 2).roundToInt(),
                        (at.y - handle.height.toPx() / 2).roundToInt(),
                    )
                }
                .size(handle)
                .graphicsLayer {
                    val g = wheel(area, inner.toPx(), outer.toPx(), span, mirrored, thumbSpan.toPx())
                    // Upright at the band's middle, so a lit bevel keeps its light from above.
                    rotationZ = g.thumbAngle(fraction) - if (mirrored) 0f else 180f
                }
                .wheelThumb(style, handle, thumbColors, interactions, !model.isDisabled)
        )
        // The stream's icon, in the hub's visible half; tap to toggle mute.
        Icon(
            icon = model.icon,
            tint = if (model.isDisabled) ink.copy(alpha = 0.38f) else ink,
            modifier =
                Modifier.align(Alignment.CenterEnd)
                    .offset(x = -(hub / 2 - 11.dp))
                    .size(22.dp)
                    .then(
                        if (!model.isDisabled) {
                            Modifier.clickable { viewModel.toggleMuted() }
                        } else {
                            Modifier
                        }
                    )
                    .clearAndSetSemantics {},
        )
    }
}

/** The spine's readout beside the wheel's hub: the level, its maximum and the stream's name. */
@Composable
fun VolumeWheelReadout(viewModel: VolumeDialogSliderViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle(null)
    val model = state ?: return
    val colors = MaterialTheme.colorScheme
    val level = TextDirection.ContentOrLtr
    Column(
        Modifier.fillMaxWidth().clearAndSetSemantics {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            model.value.roundToInt().toString(),
            color = if (model.isDisabled) colors.onSurfaceVariant else colors.onSurface,
            style = MaterialTheme.typography.titleLarge.copy(textDirection = level),
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
        Text(
            "/ ${model.valueRange.endInclusive.roundToInt()}",
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall.copy(textDirection = level),
            maxLines = 1,
        )
        Text(
            model.label.uppercase(),
            color = colors.primary,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp,
            maxLines = 1,
        )
    }
}

private fun DrawScope.label(text: TextLayoutResult, centre: Offset) {
    drawText(text, topLeft = centre - Offset(text.size.width / 2f, text.size.height / 2f))
}

private fun wheel(
    area: IntSize,
    inner: Float,
    outer: Float,
    span: Float,
    mirrored: Boolean,
    thumbSpan: Float,
) = WheelGeometry(area.width.toFloat(), area.height.toFloat(), inner, outer, span, mirrored, thumbSpan)

/** The style's thumb as the standard slider draws it, or M3's own pill where M3 draws it there. */
private fun Modifier.wheelThumb(
    style: AlphaSliderStyle,
    size: DpSize,
    colors: SliderColors,
    interactions: InteractionSource,
    enabled: Boolean,
): Modifier =
    if (
        style.drawsThumb(size) &&
            !(style.catalog != null && AlphaSliderLayout.barThumb(style.catalog.design))
    ) {
        alphaSliderThumb(style, size, colors, interactions, enabled, vertical = true)
    } else {
        drawBehind {
            drawRoundRect(
                if (enabled) colors.thumbColor else colors.disabledThumbColor,
                cornerRadius = CornerRadius(this.size.minDimension / 2),
            )
        }
    }

/**
 * The wheel in the view's pixels. Angles are on screen, in degrees clockwise from the right. The
 * centre is on the view's end edge; [start] is the band's bottom end (level 0) and [end] its top,
 * reached by turning in [sense].
 */
private class WheelGeometry(
    width: Float,
    height: Float,
    val inner: Float,
    val outer: Float,
    private val span: Float,
    mirrored: Boolean,
    thumbSpan: Float = outer - inner,
) {
    val centre = Offset(if (mirrored) 0f else width, height / 2)
    val sense = if (mirrored) -1f else 1f
    val start = if (mirrored) span / 2 else 180f - span / 2
    val end = start + span * sense
    val middle = (inner + outer) / 2
    /** The thumb stays inside the band: its travel stops half a thumb short of each end. */
    private val inset = ((thumbSpan / 2f) / middle) * 180f / PI.toFloat()
    private val travel = span - 2 * inset

    fun point(radius: Float, angle: Float): Offset {
        val a = angle * PI.toFloat() / 180f
        return Offset(centre.x + radius * cos(a), centre.y + radius * sin(a))
    }

    fun thumbAngle(fraction: Float): Float = start + sense * (inset + fraction * travel)

    /** How far along the band, from 0 to 1, a touch at [position] is. */
    fun fraction(position: Offset): Float {
        var angle = degrees(atan2(position.y - centre.y, position.x - centre.x))
        // Beside a panel on the right the band spans 180°, where atan2 wraps.
        if (sense > 0 && angle < 0) angle += 360f
        return (((angle - start) * sense - inset) / travel).coerceIn(0f, 1f)
    }

    fun onBand(position: Offset): Boolean {
        val distance = hypot(position.x - centre.x, position.y - centre.y)
        return distance in (inner - 16f)..(outer + 24f)
    }

    /**
     * The band between [from] and [to], its ends rounded by [fromCorner] and [toCorner]. Each
     * fillet stays tangent to the band's circle and to the radial edge, so neither radius changes
     * as the sector shortens.
     */
    fun sector(from: Float, to: Float, fromCorner: Float, toCorner: Float): Path {
        val a0 = minOf(from, to)
        val a1 = maxOf(from, to)
        if (a1 - a0 <= 0.1f) return Path()
        val (c0, c1) = if (from <= to) fromCorner to toCorner else toCorner to fromCorner
        val half = (outer - inner) / 2
        var f0 = c0.coerceIn(0f, half)
        var f1 = c1.coerceIn(0f, half)
        val maxFilletSum = (inner * radians(a1 - a0) * 0.95f).coerceAtLeast(0f)
        if (f0 + f1 > maxFilletSum && f0 + f1 > 0f) {
            val scale = maxFilletSum / (f0 + f1)
            f0 *= scale
            f1 *= scale
        }
        val path = Path()
        val s = ends(a0, f0, 1f)
        val e = ends(a1, f1, -1f)
        path.moveTo(s.lineInner.x, s.lineInner.y)
        path.lineTo(s.lineOuter.x, s.lineOuter.y)
        arc(path, s.outerCentre, f0, s.lineOuter, s.arcOuter)
        arc(path, centre, outer, s.arcOuter, e.arcOuter)
        arc(path, e.outerCentre, f1, e.arcOuter, e.lineOuter)
        path.lineTo(e.lineInner.x, e.lineInner.y)
        arc(path, e.innerCentre, f1, e.lineInner, e.arcInner)
        arc(path, centre, inner, e.arcInner, s.arcInner)
        arc(path, s.innerCentre, f0, s.arcInner, s.lineInner)
        path.close()
        return path
    }

    private class End(
        val lineOuter: Offset,
        val arcOuter: Offset,
        val outerCentre: Offset,
        val lineInner: Offset,
        val arcInner: Offset,
        val innerCentre: Offset,
    )

    private fun ends(angle: Float, fillet: Float, toward: Float): End {
        val dOuter = degrees(asin(fillet / (outer - fillet)))
        val dInner = degrees(asin(fillet / (inner + fillet)))
        return End(
            lineOuter = point((outer - fillet) * cos(radians(dOuter)), angle),
            arcOuter = point(outer, angle + toward * dOuter),
            outerCentre = point(outer - fillet, angle + toward * dOuter),
            lineInner = point((inner + fillet) * cos(radians(dInner)), angle),
            arcInner = point(inner, angle + toward * dInner),
            innerCentre = point(inner + fillet, angle + toward * dInner),
        )
    }

    /** The shorter arc around [around] from [from] to [to]. */
    private fun arc(path: Path, around: Offset, radius: Float, from: Offset, to: Offset) {
        if (radius <= 0f) {
            path.lineTo(to.x, to.y)
            return
        }
        val a = degrees(atan2(from.y - around.y, from.x - around.x))
        val b = degrees(atan2(to.y - around.y, to.x - around.x))
        var sweep = b - a
        while (sweep > 180f) sweep -= 360f
        while (sweep < -180f) sweep += 360f
        path.arcTo(
            Rect(around.x - radius, around.y - radius, around.x + radius, around.y + radius),
            a,
            sweep,
            false,
        )
    }

    private fun degrees(radians: Float) = radians * 180f / PI.toFloat()

    private fun radians(degrees: Float) = degrees * PI.toFloat() / 180f
}
