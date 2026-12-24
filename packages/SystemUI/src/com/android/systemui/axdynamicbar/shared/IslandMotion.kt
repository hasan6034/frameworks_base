/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.axdynamicbar.shared

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * How things move on an open island card. All of it follows the system's animation scale, so with
 * animations off a card simply stands there.
 */

/** Quick off the mark, long to settle. */
internal val IslandEaseOut = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

// ---- Coming in ----

/** By then everything on a card has started in. */
private const val ENTRANCE_MS = 700L
private const val ENTER_FADE_MS = 220
private val EnterRise = 16.dp
private const val ENTER_SCALE = 0.86f
private val EnterSpring = spring<Float>(dampingRatio = 0.62f, stiffness = 420f)

/** One opening of a card. What comes onto the card after it does not make an entrance. */
internal class CardEntrance {
    private val startedMs = SystemClock.uptimeMillis()
    val isOver: Boolean
        get() = SystemClock.uptimeMillis() - startedMs > ENTRANCE_MS
}

/** Null where cards do not open but are simply there, as on the lock screen. */
internal val LocalCardEntrance = staticCompositionLocalOf<CardEntrance?> { null }

@Composable
private fun rememberMakesEntrance(): Boolean {
    val entrance = LocalCardEntrance.current
    return remember { entrance != null && !entrance.isOver }
}

private suspend fun delayScaled(ms: Int) {
    val scale = currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f
    delay((ms * scale).toLong())
}

/** Springs into its place as the card opens, the [index]th of the card to do so. */
@Composable
internal fun Modifier.cardEnter(
    index: Int,
    origin: TransformOrigin = TransformOrigin.Center,
): Modifier {
    if (!rememberMakesEntrance()) return this
    val fade = remember { Animatable(0f) }
    val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delayScaled(enterDelayMs(index))
        launch { fade.animateTo(1f, tween(ENTER_FADE_MS)) }
        rise.animateTo(1f, EnterSpring)
    }
    return graphicsLayer {
        alpha = fade.value
        translationY = (1f - rise.value) * EnterRise.toPx()
        val scale = lerp(ENTER_SCALE, 1f, rise.value)
        scaleX = scale
        scaleY = scale
        transformOrigin = origin
    }
}

/** For text, which grows out of its first letter. */
internal val FromStart = TransformOrigin(0f, 0.5f)

private const val FILL_MS = 900
private const val FILL_AFTER_MS = 180

/** 0 to 1 as a card opens, for a bar that fills and a number that counts up; else 1. */
@Composable
internal fun rememberCardFill(): State<Float> {
    val makesEntrance = rememberMakesEntrance()
    val fill: Animatable<Float, AnimationVector1D> =
        remember { Animatable(if (makesEntrance) 0f else 1f) }
    LaunchedEffect(Unit) { fill.animateTo(1f, tween(FILL_MS, FILL_AFTER_MS, IslandEaseOut)) }
    return fill.asState()
}

// ---- Digits ----

private const val ROLL_MS = 320
private const val ROLL_SCALE = 0.8f

private val DigitRoll =
    ContentTransform(
        targetContentEnter =
            slideInVertically(tween(ROLL_MS, easing = IslandEaseOut)) { it * 6 / 10 } +
                fadeIn(tween(ROLL_MS)) +
                scaleIn(tween(ROLL_MS, easing = IslandEaseOut), ROLL_SCALE),
        initialContentExit =
            slideOutVertically(tween(ROLL_MS, easing = IslandEaseOut)) { -it * 6 / 10 } +
                fadeOut(tween(ROLL_MS / 2)) +
                scaleOut(tween(ROLL_MS, easing = IslandEaseOut), ROLL_SCALE),
        sizeTransform = SizeTransform(clip = false),
    )

/** A running time of which only the digits that change roll over. [style] has equal digits. */
@Composable
internal fun RollingDigits(value: String, style: TextStyle, modifier: Modifier = Modifier) {
    val whole = AnnotatedString(value)
    Row(modifier.clearAndSetSemantics { text = whole }) {
        value.forEachIndexed { index, char ->
            // Counted from the end: at 10:00 the seconds are still the seconds.
            key(value.length - index) {
                AnimatedContent(char, transitionSpec = { DigitRoll }, label = "digit") {
                    Text(it.toString(), style = style, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

// ---- Glyphs ----

private const val MORPH_MS = 240
private const val GLYPH_GRID = 24f

// Corners of the two halves, in the glyph's 24 units: two bars, or one triangle cut in two.
private val PauseLeft = floatArrayOf(7.3f, 5.3f, 9.7f, 5.3f, 9.7f, 18.7f, 7.3f, 18.7f)
private val PauseRight = floatArrayOf(14.3f, 5.3f, 16.7f, 5.3f, 16.7f, 18.7f, 14.3f, 18.7f)
private val PlayLeft = floatArrayOf(8.2f, 5.8f, 13f, 8.8f, 13f, 15.2f, 8.2f, 18.2f)
private val PlayRight = floatArrayOf(13f, 8.8f, 18.1f, 12f, 18.1f, 12f, 13f, 15.2f)

/** The pause bars, folding into the play triangle when not [playing]. */
@Composable
internal fun PlayPauseGlyph(playing: Boolean, tint: Color, size: Dp) {
    val toPlay =
        animateFloatAsState(
            if (playing) 0f else 1f,
            tween(MORPH_MS, easing = FastOutSlowInEasing),
            label = "play_pause",
        )
    val path = remember { Path() }
    Canvas(Modifier.size(size)) {
        val unit = this.size.width / GLYPH_GRID
        val p = toPlay.value
        path.rewind()
        for ((from, to) in listOf(PauseLeft to PlayLeft, PauseRight to PlayRight)) {
            for (i in 0 until 4) {
                val x = lerp(from[2 * i], to[2 * i], p) * unit
                val y = lerp(from[2 * i + 1], to[2 * i + 1], p) * unit
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
        }
        drawPath(path, tint, style = Fill)
        // The outline rounds the corners.
        drawPath(path, tint, style = Stroke(1.6f * unit, join = StrokeJoin.Round))
    }
}

/** Shakes like a ringing phone, then rests, over and over. */
@Composable
internal fun Modifier.ringing(): Modifier {
    val angle =
        rememberInfiniteTransition(label = "ringing")
            .animateFloat(
                initialValue = 0f,
                targetValue = 0f,
                animationSpec =
                    infiniteRepeatable(
                        keyframes {
                            durationMillis = 1600
                            -14f at 80
                            14f at 160
                            -14f at 240
                            14f at 320
                            -8f at 400
                            0f at 480
                        }
                    ),
                label = "ringing_angle",
            )
    return graphicsLayer { rotationZ = angle.value }
}

private const val RIPPLE_MS = 2000
private const val RIPPLE_REACH = 0.45f

/** Rings spreading from a round picture: this is who calls. */
@Composable
internal fun Modifier.callRipples(color: Color): Modifier {
    val transition = rememberInfiniteTransition(label = "call_ripples")
    val phase =
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(RIPPLE_MS, easing = LinearEasing)),
            label = "call_ripple",
        )
    return drawBehind {
        for (lag in floatArrayOf(0f, 0.35f)) {
            val p = IslandEaseOut.transform((phase.value + 1f - lag) % 1f)
            drawCircle(
                color.copy(alpha = 0.6f * (1f - p)),
                radius = size.minDimension / 2f * (1f + RIPPLE_REACH * p),
                style = Stroke(2.dp.toPx()),
            )
        }
    }
}

private const val SHINE_MS = 2600

/** Where a light passing over a bar is, from 0 before its start to 1 past its end. */
@Composable
internal fun rememberShine(): State<Float> =
    rememberInfiniteTransition(label = "shine")
        .animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    keyframes {
                        durationMillis = SHINE_MS
                        0f at SHINE_MS / 3 using FastOutSlowInEasing
                        1f at SHINE_MS
                    }
                ),
            label = "shine_at",
        )

// ---- Glow ----

private const val RISE_MS = 1000
private const val DRIFT_MS = 7000
private const val BREATH_MS = 900

/** The movement of the glow under an open card, read while drawing. */
internal class AuroraMotion(
    private val risen: State<Float>,
    private val drift: State<Float>?,
    private val breath: State<Float>?,
) {
    /** How far up it has come, 0 to 1. */
    val rise: Float
        get() = risen.value

    /** To the left or right, as a share of the card's width. */
    val sway: Float
        get() = drift?.let { 0.08f * kotlin.math.sin(it.value * TWO_PI) } ?: 0f

    /** Taller than at rest by this share. */
    val swell: Float
        get() =
            breath?.let { 0.16f * it.value }
                ?: drift?.let { 0.05f * (1f - kotlin.math.cos(it.value * TWO_PI)) }
                ?: 0f

    companion object {
        private const val TWO_PI = 2f * Math.PI.toFloat()

        /** Still, and fully there. */
        val Still = AuroraMotion(constant(1f), null, null)

        private fun constant(at: Float) =
            object : State<Float> {
                override val value = at
            }
    }
}

/**
 * The glow rises when it is first [lit], then wanders slowly for as long as it [moves]; with
 * [breathes] it swells in the rhythm of the live dot instead.
 */
@Composable
internal fun rememberAuroraMotion(lit: Boolean, moves: Boolean, breathes: Boolean): AuroraMotion {
    val rise = remember { Animatable(0f) }
    LaunchedEffect(lit) {
        if (lit) rise.animateTo(1f, tween(RISE_MS, easing = IslandEaseOut)) else rise.snapTo(0f)
    }
    val risen = remember { rise.asState() }
    if (!lit || !moves) return remember(risen) { AuroraMotion(risen, null, null) }
    val transition = rememberInfiniteTransition(label = "aurora")
    val phase =
        if (breathes) {
            transition.animateFloat(
                0f,
                1f,
                infiniteRepeatable(
                    tween(BREATH_MS, easing = FastOutSlowInEasing),
                    RepeatMode.Reverse,
                ),
                label = "aurora_breath",
            )
        } else {
            transition.animateFloat(
                0f,
                1f,
                infiniteRepeatable(tween(DRIFT_MS, easing = LinearEasing)),
                label = "aurora_drift",
            )
        }
    return remember(phase, breathes) {
        if (breathes) AuroraMotion(risen, null, phase) else AuroraMotion(risen, phase, null)
    }
}
