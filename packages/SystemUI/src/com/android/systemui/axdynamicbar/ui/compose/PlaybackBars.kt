/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.ui.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay

private const val BAR_COUNT = 6
private const val LOOP_MS = 3600
// About 30 fps: wait most of a frame interval, then take the next frame.
private const val FRAME_WAIT_MS = 29L
private const val TWO_PI = (2 * PI).toFloat()

// Whole cycles per loop, so the loop has no seam.
private val BarCycles = intArrayOf(3, 4, 5, 4, 3, 5)
private val BarPhases = floatArrayOf(0f, 1.9f, 0.7f, 3.1f, 4.4f, 2.6f)
private val BarMin = floatArrayOf(0.30f, 0.26f, 0.22f, 0.24f, 0.28f, 0.22f)
private val BarMax = floatArrayOf(0.78f, 0.92f, 0.70f, 0.86f, 1.00f, 0.74f)

/**
 * HyperOS's playing music: thin pale bars that grow both ways from the middle. They play while
 * media plays, not tied to the audio. Only the draw reads the clock, at 30 fps.
 */
@Composable
internal fun PlaybackBars(
    color: Color,
    modifier: Modifier = Modifier,
    barWidth: Dp = 1.8.dp,
    maxBarHeight: Dp = 13.dp,
    spacing: Dp = 1.4.dp,
) {
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis { now -> clock.floatValue = (now % LOOP_MS) / LOOP_MS.toFloat() }
            delay(FRAME_WAIT_MS)
        }
    }

    Canvas(modifier.size(barWidth * BAR_COUNT + spacing * (BAR_COUNT - 1), maxBarHeight)) {
        val t = clock.floatValue * TWO_PI
        val barPx = barWidth.toPx()
        val stepPx = barPx + spacing.toPx()
        val radius = CornerRadius(barPx / 2f)
        for (i in 0 until BAR_COUNT) {
            val wave = (sin(t * BarCycles[i] + BarPhases[i]) + 1f) / 2f
            val barH = size.height * (BarMin[i] + (BarMax[i] - BarMin[i]) * wave)
            drawRoundRect(color, Offset(i * stepPx, (size.height - barH) / 2f), Size(barPx, barH), radius)
        }
    }
}
