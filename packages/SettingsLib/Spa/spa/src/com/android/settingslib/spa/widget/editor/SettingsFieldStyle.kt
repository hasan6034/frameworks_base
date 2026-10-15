/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.settingslib.spa.widget.editor

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.isUnspecified
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.android.settingslib.spa.framework.theme.LocalSettingsStyle
import com.android.settingslib.spa.framework.theme.SettingsStyle
import com.android.settingslib.spa.framework.theme.channelLane

/** Channel's paired field roles. */
@Composable
private fun channelFieldColors(style: SettingsStyle): TextFieldColors =
    OutlinedTextFieldDefaults.colors(
        focusedTextColor = style.text,
        unfocusedTextColor = style.text,
        errorTextColor = style.text,
        disabledTextColor = style.text.copy(alpha = 0.38f),
        focusedContainerColor = style.groupFill,
        unfocusedContainerColor = style.groupFill,
        errorContainerColor = style.groupFill,
        disabledContainerColor = style.groupFill,
        focusedBorderColor = style.control,
        unfocusedBorderColor = style.boundary,
        disabledBorderColor = style.disabledControl,
        focusedLabelColor = style.control,
        unfocusedLabelColor = style.summary,
        cursorColor = style.control,
        // Material's semantic error colors and supporting-text behavior remain intact.
    )

/** Dashboard's field: its search field's material, inset with a hairline, the control on focus. */
@Composable
private fun dashboardFieldColors(style: SettingsStyle): TextFieldColors =
    OutlinedTextFieldDefaults.colors(
        focusedTextColor = style.text,
        unfocusedTextColor = style.text,
        errorTextColor = style.text,
        disabledTextColor = style.onDisabledSurface,
        focusedContainerColor = if (style.glassPanes) style.atmosWell else style.inset,
        unfocusedContainerColor = if (style.glassPanes) style.atmosWell else style.inset,
        errorContainerColor = if (style.glassPanes) style.atmosWell else style.inset,
        disabledContainerColor = style.disabledSurface,
        focusedBorderColor = style.control,
        unfocusedBorderColor = style.groupLine,
        disabledBorderColor = style.onDisabledSurface,
        focusedLabelColor = style.control,
        unfocusedLabelColor = style.summary,
        disabledLabelColor = style.onDisabledSurface,
        cursorColor = style.control,
    )

private class FieldFrame {
    var root: LayoutCoordinates? = null
    var container: LayoutCoordinates? = null
}

/**
 * Material's outlined text field. Channel keeps Material's decoration, label and edge but paints
 * the face and the leading plane itself: Material cuts the floating label's notch out of the whole
 * container, fill included, which would open a hole of page color in a filled face. Dashboard
 * paints its inset face the same way, without the plane.
 */
@Composable
internal fun SettingsOutlinedField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier,
    label: @Composable () -> Unit,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    errorMessage: String? = null,
    singleLine: Boolean = false,
    placeholder: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    shape: Shape = OutlinedTextFieldDefaults.shape,
) {
    val style = LocalSettingsStyle.current
    val isError = errorMessage != null
    if (!style.channel && !style.dashboard) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            readOnly = readOnly,
            label = label,
            placeholder = placeholder,
            trailingIcon = trailingIcon,
            supportingText = supportingText,
            isError = isError,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            singleLine = singleLine,
            shape = shape,
        )
        return
    }
    if (style.filament) {
        TextField(
            value = value, onValueChange = onValueChange,
            modifier = modifier.semantics { if (errorMessage != null) error(errorMessage) },
            enabled = enabled, readOnly = readOnly, label = label, placeholder = placeholder,
            trailingIcon = trailingIcon, supportingText = supportingText, isError = isError,
            visualTransformation = visualTransformation, keyboardOptions = keyboardOptions,
            singleLine = singleLine,
            shape = RoundedCornerShape(topStart = style.faceRadius, topEnd = style.faceRadius),
            colors = TextFieldDefaults.colors(
                focusedTextColor = style.text, unfocusedTextColor = style.text,
                errorTextColor = style.text,
                focusedContainerColor = style.panel, unfocusedContainerColor = style.panel,
                errorContainerColor = style.panel, disabledContainerColor = style.disabledSurface,
                disabledTextColor = style.onDisabledSurface, disabledLabelColor = style.onDisabledSurface,
                disabledIndicatorColor = style.disabledTrack,
                focusedIndicatorColor = style.control, unfocusedIndicatorColor = style.boundary,
                focusedLabelColor = style.control, unfocusedLabelColor = style.summary,
                cursorColor = style.control,
            ),
        )
        return
    }
    val colors = if (style.dashboard) dashboardFieldColors(style) else channelFieldColors(style)
    val edgeOnly = colors.copy(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        errorContainerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
    )
    val channelShape = RoundedCornerShape(style.faceRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val face = colors.containerColor(enabled, isError, focused)
    val lane = if (style.dashboard) Color.Unspecified
        else channelLane(face, style.control, style.summary, style.channelContrastFloor)
    val textStyle = LocalTextStyle.current.let {
        it.merge(TextStyle(color = it.color.takeOrElse { colors.textColor(enabled, isError, focused) }))
    }
    // Material's top padding, which centers the floating label on the edge.
    val labelLine = MaterialTheme.typography.bodySmall.lineHeight
    val labelHalf = with(LocalDensity.current) { (if (labelLine.isSp) labelLine else 16.sp).toDp() / 2 }
    val frame = remember { FieldFrame() }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    fun place() {
        val root = frame.root
        val container = frame.container
        if (root != null && container != null && root.isAttached && container.isAttached) {
            bounds = root.localBoundingBoxOf(container, clipBounds = false)
        }
    }
    CompositionLocalProvider(LocalTextSelectionColors provides colors.textSelectionColors) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier
                .semantics(mergeDescendants = true) {}
                .padding(top = labelHalf)
                .semantics { if (errorMessage != null) error(errorMessage) }
                .defaultMinSize(
                    minWidth = OutlinedTextFieldDefaults.MinWidth,
                    minHeight = OutlinedTextFieldDefaults.MinHeight,
                ),
            enabled = enabled,
            readOnly = readOnly,
            textStyle = textStyle,
            cursorBrush = SolidColor(colors.cursorColor(isError)),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            interactionSource = interactionSource,
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else Int.MAX_VALUE,
            decorationBox = { innerTextField ->
                Box(
                    Modifier
                        .onPlaced {
                            frame.root = it
                            place()
                        }
                        .drawBehind {
                            if (bounds.isEmpty) return@drawBehind
                            val outline =
                                channelShape.createOutline(bounds.size, layoutDirection, this)
                            translate(bounds.left, bounds.top) {
                                clipPath(Path().apply { addOutline(outline) }) {
                                    drawRect(face, size = bounds.size)
                                    if (lane.isUnspecified) return@clipPath
                                    val width =
                                        style.channelBandWidth.toPx().coerceAtMost(bounds.width)
                                    val start =
                                        if (layoutDirection == LayoutDirection.Rtl) {
                                            bounds.width - width
                                        } else 0f
                                    drawRect(lane, Offset(start, 0f), Size(width, bounds.height))
                                }
                            }
                        },
                    propagateMinConstraints = true,
                ) {
                    OutlinedTextFieldDefaults.DecorationBox(
                        value = value,
                        innerTextField = innerTextField,
                        enabled = enabled,
                        singleLine = singleLine,
                        visualTransformation = visualTransformation,
                        interactionSource = interactionSource,
                        isError = isError,
                        label = label,
                        placeholder = placeholder,
                        trailingIcon = trailingIcon,
                        supportingText = supportingText,
                        colors = colors,
                        container = {
                            OutlinedTextFieldDefaults.Container(
                                enabled = enabled,
                                isError = isError,
                                interactionSource = interactionSource,
                                modifier = Modifier.onPlaced {
                                    frame.container = it
                                    place()
                                },
                                colors = edgeOnly,
                                shape = channelShape,
                            )
                        },
                    )
                }
            },
        )
    }
}
