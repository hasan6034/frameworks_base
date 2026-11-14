/* Copyright (C) 2026 The AlphaDroid Project. SPDX-License-Identifier: Apache-2.0 */
@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.android.systemui.qs.layout

import android.media.AudioManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.ui.graphics.drawInOverlay
import com.android.internal.R as InternalR
import com.android.systemui.brightness.domain.model.GammaBrightness
import com.android.systemui.brightness.ui.viewmodel.BrightnessSliderViewModel
import com.android.systemui.brightness.ui.viewmodel.Drag
import com.android.systemui.common.shared.model.Icon as IconModel
import com.android.systemui.common.ui.compose.AlphaQsPart
import com.android.systemui.common.ui.compose.ControlBarIcon
import com.android.systemui.common.ui.compose.ControlThumbIcon
import com.android.systemui.common.ui.compose.MinSplitSegment
import com.android.systemui.common.ui.compose.alphaButtonShape
import com.android.systemui.common.ui.compose.alphaQsInk
import com.android.systemui.common.ui.compose.alphaSliderStyle
import com.android.systemui.common.ui.compose.alphaSliderThumb
import com.android.systemui.common.ui.compose.alphaStyleSurface
import com.android.systemui.common.ui.compose.alphaSurfaceColor
import com.android.systemui.common.ui.compose.handleSize
import com.android.systemui.common.ui.compose.hasBarIcon
import com.android.systemui.common.ui.compose.hasControlIcons
import com.android.systemui.common.ui.compose.hasThumbIcon
import com.android.systemui.common.ui.compose.splitSegmentPath
import com.android.systemui.haptics.slider.SeekableSliderTrackerConfig
import com.android.systemui.haptics.slider.SliderHapticFeedbackConfig
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults
import com.android.systemui.res.R
import com.android.systemui.util.policy.PolicyRestriction
import com.android.systemui.volume.dialog.sliders.ui.compose.SliderTrack
import com.android.systemui.volume.haptics.ui.VolumeHapticsConfigs
import com.android.systemui.volume.haptics.ui.VolumeHapticsConfigsProvider
import com.android.systemui.volume.panel.component.volume.slider.ui.viewmodel.AudioStreamSliderViewModel
import com.android.systemui.volume.panel.component.volume.slider.ui.viewmodel.SliderState
import com.android.systemui.volume.ui.compose.slider.AccessibilityParams
import com.android.systemui.volume.ui.compose.slider.Haptics
import com.android.systemui.volume.ui.compose.slider.Slider
import com.android.systemui.volume.ui.compose.slider.SliderIcon
import kotlin.math.roundToInt
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext

/** The stream a volume control adjusts: media, unless its options name another. */
internal val QsControlOptions.audioStream: Int
    get() =
        when (stream ?: QsVolumeStream.MEDIA) {
            QsVolumeStream.MEDIA -> AudioManager.STREAM_MUSIC
            QsVolumeStream.RING -> AudioManager.STREAM_RING
            QsVolumeStream.ALARM -> AudioManager.STREAM_ALARM
        }

@Composable
internal fun ControlCentreControl(
    control: QsControl,
    brightness: BrightnessSliderViewModel,
    volume: AudioStreamSliderViewModel,
    controller: ControlCentreController,
    modifier: Modifier,
    userId: Int,
) {
    when (control) {
        QsControl.BRIGHTNESS,
        QsControl.BRIGHTNESS_HORIZONTAL ->
            ControlBrightness(brightness, control.isVerticalSlider, modifier, controller, userId)
        QsControl.VOLUME,
        QsControl.VOLUME_HORIZONTAL ->
            key(volume) {
                val state by volume.slider.collectAsStateWithLifecycle()
                // The slider keeps the range it is first composed with, and Empty's isn't the
                // stream's.
                if (state !is SliderState.Empty) {
                    val factory = volume.getSliderHapticsViewModelFactory()
                    val haptics =
                        Haptics.Enabled(
                            factory,
                            VolumeHapticsConfigsProvider.discreteConfigs(
                                state.step,
                                state.hapticFilter,
                            ),
                            if (control.isVerticalSlider) Orientation.Vertical
                            else Orientation.Horizontal,
                        )
                    key(state.valueRange) {
                        ControlCentreSlider(
                            state.value,
                            state.valueRange,
                            state.isEnabled,
                            control.isVerticalSlider,
                            { iconModifier, tint ->
                                state.icon?.let {
                                    com.android.systemui.common.ui.compose.Icon(
                                        it.unshared(),
                                        modifier = iconModifier,
                                        tint = tint,
                                    )
                                }
                            },
                            state.a11yContentDescription,
                            onChange = { volume.onValueChanged(state, it) },
                            onFinished = { volume.onValueChangeFinished() },
                            modifier = modifier,
                            haptics = haptics,
                            step = state.step,
                        )
                    }
                }
            }
        QsControl.AUTO_BRIGHTNESS -> {
            val restriction by
                brightness.policyRestriction.collectAsStateWithLifecycle(
                    PolicyRestriction.NoRestriction
                )
            val supported =
                androidx.compose.ui.res.booleanResource(
                    InternalR.bool.config_automatic_brightness_available
                )
            val restricted = restriction as? PolicyRestriction.Restricted
            ControlButton(
                stringResource(R.string.alpha_qs_auto_brightness),
                brightness.autoMode,
                supported,
                {
                    if (restricted != null) brightness.showPolicyRestrictionDialog(restricted)
                    else brightness.onIconClick()
                },
                modifier,
            ) { iconModifier, tint ->
                Icon(Icons.Default.BrightnessAuto, null, modifier = iconModifier, tint = tint)
            }
        }
        QsControl.VOLUME_MUTE -> {
            val state by volume.slider.collectAsStateWithLifecycle()
            // As A16's: the stream's own icon, which shows whether it is muted.
            ControlButton(
                stringResource(R.string.alpha_qs_volume_mute),
                volume.isMuted(state),
                state.isEnabled && state.isMutable,
                { volume.toggleMuted(state) },
                modifier,
            ) { iconModifier, tint ->
                state.icon?.let {
                    com.android.systemui.common.ui.compose.Icon(
                        it.unshared(),
                        modifier = iconModifier,
                        tint = tint,
                    )
                }
            }
        }
        QsControl.RINGER -> ControlRinger(controller, modifier)
        QsControl.MEDIA -> Unit
    }
}

@Composable
private fun ControlBrightness(
    viewModel: BrightnessSliderViewModel,
    vertical: Boolean,
    modifier: Modifier,
    controller: ControlCentreController,
    userId: Int,
) {
    val gamma = viewModel.currentBrightness.value
    if (gamma == BrightnessSliderViewModel.initialValue.value) return
    var dragging by remember { mutableStateOf(false) }
    DisposableEffect(viewModel) { onDispose { viewModel.setIsDragging(false) } }
    val mirrored = dragging && viewModel.showMirror
    val events = remember(viewModel, userId) { Channel<Drag>(Channel.UNLIMITED) }
    LaunchedEffect(viewModel, userId) {
        var pending: GammaBrightness? = null
        try {
            for (event in events) {
                if (controller.tiles.userId.value != userId) break
                pending = event.brightness
                viewModel.onDrag(event)
                if (event is Drag.Stopped) pending = null
            }
        } finally {
            events.close()
            // Commit a scrub interrupted by layout removal; never write for the next user.
            pending?.let { value ->
                withContext(NonCancellable) {
                    if (controller.tiles.userId.value == userId)
                        viewModel.onDrag(Drag.Stopped(value))
                }
            }
        }
    }
    val context = LocalContext.current
    val restriction by
        viewModel.policyRestriction.collectAsStateWithLifecycle(PolicyRestriction.NoRestriction)
    val overridden by viewModel.brightnessOverriddenByWindow.collectAsStateWithLifecycle()
    val restricted = restriction as? PolicyRestriction.Restricted
    ControlCentreSlider(
        gamma.toFloat(),
        viewModel.minBrightness.value.toFloat()..viewModel.maxBrightness.value.toFloat(),
        restricted == null && !overridden,
        vertical,
        { iconModifier, tint ->
            val percentage =
                (gamma - viewModel.minBrightness.value).toFloat() * 100f /
                    (viewModel.maxBrightness.value - viewModel.minBrightness.value).coerceAtLeast(1)
            Icon(
                painterResource(
                    if (viewModel.autoMode) R.drawable.ic_qs_brightness_auto_on
                    else BrightnessSliderViewModel.getIconForPercentage(percentage)
                ),
                null,
                modifier = iconModifier,
                tint = tint,
            )
        },
        stringResource(R.string.accessibility_brightness),
        onChange = { value ->
            if (!dragging) {
                dragging = true
                viewModel.setIsDragging(true)
            }
            events.trySend(Drag.Dragging(GammaBrightness(value.toInt())))
        },
        onFinished = { value ->
            dragging = false
            viewModel.setIsDragging(false)
            viewModel.emitBrightnessTouchForFalsing()
            events.trySend(Drag.Stopped(GammaBrightness(value.toInt())))
        },
        modifier =
            modifier.then(if (mirrored) Modifier.drawInOverlay() else Modifier).then(
                if (restricted != null)
                    Modifier.clickable { viewModel.showPolicyRestrictionDialog(restricted) }
                else if (overridden)
                    Modifier.clickable {
                        viewModel.showToast(context, InternalR.string.brightness_unable_adjust_msg)
                    }
                else Modifier
            ),
        haptics =
            Haptics.Enabled(
                viewModel.hapticsViewModelFactory,
                VolumeHapticsConfigs(SliderHapticFeedbackConfig(), SeekableSliderTrackerConfig()),
                if (vertical) Orientation.Vertical else Orientation.Horizontal,
            ),
        trackBacking =
            if (mirrored) colorResource(InternalR.color.alpha_role_panel) else Color.Transparent,
    )
}

/** Inside the editor's previews, which draw a control without letting it take input. */
internal val LocalControlCentrePreview = staticCompositionLocalOf { false }

@Composable
internal fun ControlCentreSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    vertical: Boolean,
    icon: @Composable (Modifier, Color) -> Unit,
    label: String,
    onChange: (Float) -> Unit,
    onFinished: (Float) -> Unit,
    modifier: Modifier,
    haptics: Haptics,
    step: Float = 0f,
    trackBacking: Color = Color.Transparent,
) {
    if (range.endInclusive <= range.start) return
    val boundary = colorResource(InternalR.color.alpha_role_boundary)
    val activeInk =
        colorResource(
            if (enabled) InternalR.color.alpha_role_on_control
            else InternalR.color.alpha_role_on_disabled_surface
        )
    val inactiveInk =
        colorResource(
            if (enabled) InternalR.color.alpha_role_text
            else InternalR.color.alpha_role_on_disabled_surface
        )
    val baseStyle = alphaSliderStyle()
    val style =
        baseStyle.copy(
            thumbEdge =
                Color(com.android.systemui.shade.ui.ShadeSurfaceColors.thumbEdge(boundary.toArgb()))
        )
    val customIcons = style.catalog.hasControlIcons()
    if (customIcons) style.catalog?.useControlIcons()
    val colors =
        style
            .foregroundColors(
                SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = colorResource(InternalR.color.alpha_role_control),
                    inactiveTrackColor = colorResource(InternalR.color.alpha_role_inset),
                    activeTickColor = activeInk,
                    inactiveTickColor = inactiveInk,
                    disabledThumbColor =
                        colorResource(InternalR.color.alpha_role_on_disabled_surface),
                    disabledActiveTrackColor =
                        colorResource(InternalR.color.alpha_role_disabled_surface),
                    disabledInactiveTrackColor =
                        colorResource(InternalR.color.alpha_role_disabled_surface),
                )
            )
            .copy(thumbColor = Color.White)
    val gesture = remember { QsSliderGesture() }
    val finish by rememberUpdatedState(onFinished)
    val view = LocalView.current
    val input =
        if (!enabled) Modifier
        else
            Modifier.pointerInput(view, enabled) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                    gesture.pointerDown = true
                    view.parent?.requestDisallowInterceptTouchEvent(true)
                    try {
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                        } while (event.changes.any { it.pressed })
                    } finally {
                        gesture.pointerDown = false
                        gesture.finish()?.let(finish)
                        view.parent?.requestDisallowInterceptTouchEvent(false)
                    }
                }
            }
    val activeTrack = if (enabled) colors.activeTrackColor else colors.disabledActiveTrackColor
    val inactiveTrack =
        if (enabled) colors.inactiveTrackColor else colors.disabledInactiveTrackColor
    BoxWithConstraints(modifier.then(input), contentAlignment = Alignment.Center) {
        val scale = if (vertical) maxWidth / CommonTileDefaults.TileHeight else 1f
        val thickness = controlCentreSliderThickness(maxWidth, vertical)
        val across = if (vertical) maxWidth else HorizontalHandleLength
        val thumbAlong = ThumbAlongTrack * scale
        val thumb = if (vertical) DpSize(across, thumbAlong) else DpSize(thumbAlong, across)
        val handle = style.handleSize(thumb, thickness, vertical)
        val handleAlong = if (vertical) handle.height else handle.width
        val trackLength = (if (vertical) maxHeight else maxWidth) - thumbAlong
        val iconSize = if (vertical) VerticalIconSize * scale else HorizontalIconSize
        val corner = style.trackCorner(thickness)
        val plainTrack =
            style.catalog == null &&
                style.bevel == null &&
                style.glass == null &&
                style.terrace == null
        Box(Modifier.fillMaxSize()) {
            Slider(
                value = value,
                valueRange = range,
                onValueChanged = { userValue ->
                    if (enabled) {
                        gesture.change(userValue)
                        onChange(userValue)
                        // Keyboard and accessibility changes have no pointer-up event.
                        if (!gesture.pointerDown) gesture.finish()?.let(finish)
                    }
                },
                onValueChangeFinished = { gesture.finish()?.let(finish) },
                // A preview swallows keys, so focus must stay out of every slider target.
                // Its appearance still follows [enabled].
                isEnabled = enabled && !LocalControlCentrePreview.current,
                accessibilityParams = AccessibilityParams(label),
                modifier = Modifier.fillMaxSize(),
                stepDistance = step,
                colors = colors,
                haptics = haptics,
                isVertical = vertical,
                isReverseDirection = vertical,
                thumb = { state, interactions ->
                    // Keep the handle's size while held, and keep it inside both limits.
                    Box(Modifier.size(thumb), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier.offset {
                                    val track = trackLength.toPx()
                                    val fraction = state.coercedValueAsFraction
                                    val shift =
                                        qsSliderHandleShift(
                                                track * if (vertical) 1 - fraction else fraction,
                                                track,
                                                handleAlong.toPx(),
                                                thumbAlong.toPx(),
                                            )
                                            .roundToInt()
                                    if (vertical) IntOffset(0, shift) else IntOffset(shift, 0)
                                }
                                .requiredSize(handle)
                                .alphaSliderThumb(
                                    style,
                                    handle,
                                    colors,
                                    interactions,
                                    enabled,
                                    vertical,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (style.catalog.hasThumbIcon())
                                ControlThumbIcon(style.catalog!!.design, thickness, enabled, icon)
                        }
                    }
                },
                track = { state ->
                    Box {
                        SliderTrack(
                            sliderState = state,
                            style = style,
                            isEnabled = enabled,
                            colors =
                                if (plainTrack)
                                    colors.copy(
                                        activeTrackColor = Color.Transparent,
                                        inactiveTrackColor = Color.Transparent,
                                        disabledActiveTrackColor = Color.Transparent,
                                        disabledInactiveTrackColor = Color.Transparent,
                                    )
                                else colors,
                            trackSize = thickness,
                            isVertical = vertical,
                            handleInset = ((handleAlong - thumbAlong) / 2).coerceAtLeast(0.dp),
                            trackCornerSize = corner,
                            modifier =
                                Modifier.controlSliderTrack(
                                    { state.coercedValueAsFraction },
                                    vertical,
                                    corner,
                                    style.insideCorner(2.dp),
                                    handleAlong,
                                    thumbAlong,
                                    style.gap(6.dp),
                                    if (plainTrack) activeTrack else trackBacking,
                                    if (plainTrack) inactiveTrack else trackBacking,
                                ),
                            // One rule decides for both, so the icon always has a side to be on.
                            activeTrackEndIcon =
                                if (customIcons) null
                                else
                                    { icons ->
                                        SliderIcon(
                                            icon = {
                                                icon(
                                                    Modifier.size(iconSize),
                                                    if (style.catalog != null)
                                                        colors.activeTickColor
                                                    else activeInk,
                                                )
                                            },
                                            isVisible =
                                                if (vertical) icons.isActiveTrackEndIconVisible
                                                else !icons.isInactiveTrackEndIconVisible,
                                        )
                                    },
                            inactiveTrackEndIcon =
                                if (customIcons) null
                                else
                                    { icons ->
                                        SliderIcon(
                                            icon = {
                                                icon(
                                                    Modifier.size(iconSize),
                                                    if (style.catalog != null)
                                                        colors.inactiveTickColor
                                                    else inactiveInk,
                                                )
                                            },
                                            isVisible =
                                                if (vertical) !icons.isActiveTrackEndIconVisible
                                                else icons.isInactiveTrackEndIconVisible,
                                        )
                                    },
                        )
                        if (style.catalog.hasBarIcon())
                            ControlBarIcon(
                                { state.coercedValueAsFraction },
                                thickness,
                                corner,
                                vertical,
                                enabled,
                                Modifier.matchParentSize(),
                                icon,
                            )
                    }
                },
            )
        }
    }
}

/**
 * A plain track, drawn here because Material gives each of its two segments the outer corner and
 * shrinks it as the segment gets short, which flattens the track's end near either limit. A track
 * split around its handle is drawn side by side as the styles draw theirs, so the corners that
 * face the handle keep their size at any value. One that meets under the handle is a silhouette
 * that the value cuts. Alloy and glass paint their own, and only need a backing of the same
 * outline, where the mirror takes away the panel behind a translucent face.
 */
private fun Modifier.controlSliderTrack(
    fraction: () -> Float,
    vertical: Boolean,
    corner: Dp,
    insideCorner: Dp,
    handle: Dp,
    thumb: Dp,
    gap: Dp,
    active: Color,
    inactive: Color,
): Modifier = drawWithCache {
    val outer = corner.toPx()
    val silhouette =
        Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(outer))) }
    val inside = insideCorner.toPx()
    onDrawBehind {
        val reversed = vertical || layoutDirection == LayoutDirection.Rtl
        val length = if (vertical) size.height else size.width
        val value = fraction()
        val position = length * if (reversed) 1 - value else value
        val center = position + qsSliderHandleShift(position, length, handle.toPx(), thumb.toPx())
        val cut = handle.toPx() / 2 + gap.toPx()
        fun rect(start: Float, end: Float) =
            if (vertical) Rect(0f, start, size.width, end) else Rect(start, 0f, end, size.height)
        val startColor = if (reversed) inactive else active
        val endColor = if (reversed) active else inactive
        val startEnd = (center - cut).coerceIn(0f, length)
        val endStart = (center + cut).coerceIn(0f, length)
        if (inside > 0f) {
            fun side(start: Float, end: Float, atStart: Boolean, color: Color) {
                if (end - start < MinSplitSegment.toPx()) return
                drawPath(
                    splitSegmentPath(size, rect(start, end), outer, inside, vertical, atStart),
                    color,
                )
            }
            side(0f, startEnd, atStart = true, startColor)
            side(endStart, length, atStart = false, endColor)
        } else {
            clipPath(silhouette) {
                rect(0f, startEnd).let { drawRect(startColor, it.topLeft, it.size) }
                rect(endStart, length).let { drawRect(endColor, it.topLeft, it.size) }
            }
        }
    }
}

/**
 * The audio owner hands every consumer one drawable, and a painter tints a drawable by changing its
 * filter, so the slider's two icons would overwrite each other's color. A resource is tinted per
 * draw.
 */
private fun IconModel.Loaded.unshared(): IconModel =
    resId?.let { IconModel.Resource(it, contentDescription) } ?: this

@Composable
@ReadOnlyComposable
internal fun controlCentreSliderThickness(cellWidth: Dp, vertical: Boolean): Dp =
    if (vertical) VerticalTrackThickness * (cellWidth / CommonTileDefaults.TileHeight)
    else HorizontalTrackThickness

// A16's slider: a track a little narrower than its cell and a handle as wide as the cell, both
// scaled from a 72dp tile.
private val VerticalTrackThickness = 64.dp
private val VerticalIconSize = 20.dp
private val ThumbAlongTrack = 4.dp
private val HorizontalTrackThickness = 40.dp
private val HorizontalHandleLength = 52.dp
private val HorizontalIconSize = 28.dp

@Composable
private fun ControlButton(
    description: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    icon: @Composable (Modifier, Color) -> Unit,
) {
    val shape = controlCentreCellShape()
    val face =
        colorResource(
            if (active) InternalR.color.alpha_role_control else InternalR.color.alpha_role_panel
        )
    val ink =
        alphaQsInk(
            colorResource(
                if (active) InternalR.color.alpha_role_on_control
                else InternalR.color.alpha_role_text
            ),
            active,
        )
    Box(
        modifier
            .clip(shape)
            .background(alphaSurfaceColor(face))
            .alphaStyleSurface(shape, face, ink, active, enabled, part = AlphaQsPart.Button)
            .semantics {
                contentDescription = description
                selected = active
            }
            .clickable(enabled = enabled, role = Role.Switch, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        icon(
            Modifier.size(ButtonIconSize),
            if (enabled) ink
            else
                alphaQsInk(
                    colorResource(InternalR.color.alpha_role_on_disabled_surface),
                    active,
                    enabled = false,
                ),
        )
    }
}

/** A button or the ringer is a cell of the grid, so it has the corners of the tiles beside it. */
@Composable
internal fun controlCentreCellShape(): Shape =
    RoundedCornerShape(CommonTileDefaults.ActiveTileCornerRadius)

/** A16's ringer: a dot for each mode, and a knob that moves to the one that is set. */
@Composable
private fun ControlRinger(controller: ControlCentreController, modifier: Modifier) {
    var mode by remember {
        mutableIntStateOf(
            controller.ringer.ringerModeInternal.value ?: AudioManager.RINGER_MODE_NORMAL
        )
    }
    DisposableEffect(controller) {
        val observer = Observer<Int> { mode = it }
        controller.ringer.ringerModeInternal.observeForever(observer)
        onDispose { controller.ringer.ringerModeInternal.removeObserver(observer) }
    }
    val blocked by controller.ringerBlocked.collectAsStateWithLifecycle(initialValue = true)
    val modes = controller.ringerModes
    val index = modes.indexOf(mode).coerceAtLeast(0)
    val position = remember { Animatable(index.toFloat()) }
    LaunchedEffect(index) {
        position.animateTo(index.toFloat(), tween(250, easing = LinearOutSlowInEasing))
    }
    val shape = controlCentreCellShape()
    val knobShape = alphaButtonShape(CircleShape)
    val face = colorResource(InternalR.color.alpha_role_panel)
    val ink =
        alphaQsInk(
            colorResource(InternalR.color.alpha_role_text),
            active = false,
            part = AlphaQsPart.Bar,
        )
    val accent = colorResource(InternalR.color.alpha_role_control)
    val onAccent =
        alphaQsInk(
            colorResource(InternalR.color.alpha_role_on_control),
            active = true,
            enabled = !blocked,
            part = AlphaQsPart.Knob,
        )
    BoxWithConstraints(
        modifier
            .graphicsLayer { alpha = if (blocked) .5f else 1f }
            .clip(shape)
            .background(alphaSurfaceColor(face))
            .alphaStyleSurface(shape, face, ink, part = AlphaQsPart.Bar),
        contentAlignment = Alignment.CenterStart,
    ) {
        val slot = minOf(RingerKnobSize, maxHeight, (maxWidth - RingerPadding * 2) / modes.size)
        val travel = (maxWidth - RingerPadding * 2 - slot).coerceAtLeast(0.dp)
        val step = if (modes.size > 1) travel / (modes.size - 1) else 0.dp
        val shown = modes[position.value.roundToInt().coerceIn(modes.indices)]
        Row(
            Modifier.fillMaxSize().padding(horizontal = RingerPadding),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            modes.forEach { candidate ->
                val dot by
                    animateFloatAsState(
                        if (candidate == shown) 0f else .4f,
                        tween(200),
                        label = "RingerDot",
                    )
                Box(Modifier.size(slot), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(RingerDotSize)
                            .graphicsLayer { alpha = dot }
                            .background(ink, CircleShape)
                    )
                }
            }
        }
        Box(
            Modifier.offset { IntOffset((RingerPadding + step * position.value).roundToPx(), 0) }
                .size(slot)
                .clip(knobShape)
                .background(alphaSurfaceColor(accent))
                .alphaStyleSurface(
                    knobShape,
                    accent,
                    onAccent,
                    true,
                    !blocked,
                    part = AlphaQsPart.Knob,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                ringerIcon(shown),
                null,
                tint = onAccent,
                modifier = Modifier.size(minOf(RingerIconSize, slot / 2)),
            )
        }
        Row(Modifier.fillMaxSize()) {
            modes.forEach { candidate ->
                val label = stringResource(ringerLabel(candidate))
                Box(
                    Modifier.weight(1f)
                        .fillMaxHeight()
                        .semantics {
                            selected = candidate == mode
                            contentDescription = label
                        }
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            enabled = !blocked,
                            role = Role.RadioButton,
                        ) {
                            controller.setRingerMode(candidate)
                        }
                )
            }
        }
    }
}

private fun ringerIcon(mode: Int): ImageVector =
    when (mode) {
        AudioManager.RINGER_MODE_NORMAL -> Icons.Default.NotificationsActive
        AudioManager.RINGER_MODE_VIBRATE -> Icons.Default.Vibration
        else -> Icons.Default.NotificationsOff
    }

private fun ringerLabel(mode: Int): Int =
    when (mode) {
        AudioManager.RINGER_MODE_NORMAL -> R.string.volume_ringer_status_normal
        AudioManager.RINGER_MODE_VIBRATE -> R.string.volume_ringer_status_vibrate
        else -> R.string.volume_ringer_status_silent
    }

private val ButtonIconSize = 24.dp
private val RingerKnobSize = 42.dp
private val RingerPadding = 8.dp
private val RingerIconSize = 20.dp
private val RingerDotSize = 6.dp
