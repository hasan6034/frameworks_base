/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.media.dialog

import android.graphics.drawable.Drawable
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.android.compose.theme.PlatformTheme
import com.android.systemui.common.shared.colors.SystemUISliderColors
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.common.ui.compose.Icon
import com.android.systemui.common.ui.compose.alphaSliderStyle
import com.android.systemui.common.ui.compose.alphaSliderThumb
import com.android.systemui.common.ui.compose.alphaSystemSlider
import com.android.systemui.res.R
import com.android.systemui.volume.dialog.sliders.ui.compose.SliderTrack
import com.android.systemui.volume.ui.compose.slider.AccessibilityParams
import com.android.systemui.volume.ui.compose.slider.Slider
import com.android.systemui.volume.ui.compose.slider.SliderIcon
import com.google.android.material.slider.Slider as MaterialSlider
import kotlin.math.roundToInt

/**
 * A device's volume in the output switcher, drawn under a style as the volume panel's slider. The
 * adapter keeps binding [model], which stays hidden: this mirrors it and returns the user's moves.
 */
internal class AlphaOutputSlider private constructor(private val model: MaterialSlider) {
    private val view = ComposeView(model.context)
    private var value by mutableFloatStateOf(0f)
    private var max by mutableFloatStateOf(1f)
    private var enabled by mutableStateOf(true)
    private var icon by mutableStateOf<Drawable?>(null)
    private var label by mutableStateOf("")
    private var state by mutableStateOf<String?>(null)
    private var onUser: (Float) -> Unit = {}
    private var onDragging: (Boolean) -> Unit = {}
    private var dragging = false

    init {
        val parent = model.parent as ViewGroup
        val margin =
            model.resources.getDimensionPixelSize(R.dimen.media_output_dialog_margin_horizontal)
        val params =
            LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
                .apply {
                    marginStart = margin
                    marginEnd = margin
                }
        parent.addView(view, parent.indexOfChild(model) + 1, params)
        view.setContent { PlatformTheme { Content() } }
    }

    /** Takes the model's state once the adapter has bound or changed it. */
    fun sync() {
        view.visibility = model.visibility
        model.visibility = View.GONE
        max = model.valueTo
        enabled = model.isEnabled
        if (!dragging) value = model.value
        decor()
    }

    /** The adapter's handlers for a volume the user sets and for the drag around it. */
    fun bind(onUser: (Float) -> Unit, onDragging: (Boolean) -> Unit) {
        this.onUser = onUser
        this.onDragging = onDragging
    }

    private fun decor() {
        icon = model.trackIconInactiveEnd ?: model.trackIconActiveEnd
        label = model.contentDescription?.toString().orEmpty()
        state = model.stateDescription?.toString()
    }

    private fun change(raw: Float) {
        if (!dragging) {
            dragging = true
            onDragging(true)
        }
        // The model takes whole steps only.
        val volume = raw.roundToInt().coerceIn(0, model.valueTo.toInt()).toFloat()
        value = volume
        if (volume == model.value) return
        model.value = volume
        onUser(volume)
        decor()
    }

    private fun finish() {
        if (!dragging) return
        dragging = false
        onDragging(false)
    }

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    private fun Content() {
        val style = alphaSliderStyle(qs = false)
        // The system slider at Settings size, with the device's icon beside it.
        val system = alphaSystemSlider()
        val colors = style.foregroundColors(SystemUISliderColors.Defaults)
        val thumbSize = style.thumbSize(DpSize(ThumbWidth, ThumbHeight))
        val end = icon?.let { Icon.Loaded(it, contentDescription = null) }
        val range = 0f..max.coerceAtLeast(1f)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = value.coerceIn(range),
                valueRange = range,
                onValueChanged = ::change,
                onValueChangeFinished = { finish() },
                isEnabled = enabled,
                accessibilityParams = AccessibilityParams(label, state),
                stepDistance = 1f,
                colors = system?.colors ?: colors,
                track = { sliderState ->
                    if (system != null) system.Track(sliderState, enabled)
                    else SliderTrack(
                        sliderState = sliderState,
                        colors = colors,
                        isEnabled = enabled,
                        trackSize = TrackHeight,
                        trackCornerSize = style.trackCorner(TrackHeight),
                        style = style,
                        activeTrackEndIcon =
                            end?.let { icon ->
                                { iconsState ->
                                    SliderIcon(
                                        icon = {
                                            Icon(icon, tint = null, modifier = Modifier.size(IconSize))
                                        },
                                        isVisible = !iconsState.isInactiveTrackEndIconVisible,
                                    )
                                }
                            },
                        inactiveTrackEndIcon =
                            end?.let { icon ->
                                { iconsState ->
                                    SliderIcon(
                                        icon = {
                                            Icon(icon, tint = null, modifier = Modifier.size(IconSize))
                                        },
                                        isVisible = iconsState.isInactiveTrackEndIconVisible,
                                    )
                                }
                            },
                    )
                },
                thumb = { sliderState, interactionSource ->
                    if (system != null) system.Thumb(sliderState, interactionSource, enabled)
                    else SliderDefaults.Thumb(
                        sliderState = sliderState,
                        interactionSource = interactionSource,
                        enabled = enabled,
                        colors = style.thumbColors(colors, thumbSize),
                        thumbSize = thumbSize,
                        modifier =
                            Modifier.alphaSliderThumb(
                                style,
                                thumbSize,
                                colors,
                                interactionSource,
                                enabled,
                            ),
                    )
                },
                modifier = Modifier.weight(1f).height(ThumbHeight),
            )
            if (system != null) {
                end?.let { icon ->
                    Icon(
                        icon,
                        modifier = Modifier.padding(start = 8.dp).size(IconSize),
                        tint =
                            MaterialTheme.colorScheme.onSurface.copy(
                                alpha = if (enabled) 1f else .38f
                            ),
                    )
                }
            }
        }
    }

    companion object {
        // The volume panel's slider.
        private val ThumbWidth = 4.dp
        private val ThumbHeight = 52.dp
        private val TrackHeight = 40.dp
        private val IconSize = 24.dp

        /** Null under Stock, whose output switcher keeps the Material slider. */
        fun replace(model: MaterialSlider): AlphaOutputSlider? =
            if (model.context.alphaOutputStyled()) AlphaOutputSlider(model) else null
    }
}
