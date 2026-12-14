/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.settingslib.spa.widget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.settingslib.spa.framework.theme.AlloyBevel
import com.android.settingslib.spa.framework.theme.LocalSettingsStyle
import com.android.settingslib.spa.framework.theme.SettingsStyle
import com.android.settingslib.spa.framework.theme.groupLedge
import com.android.settingslib.spa.framework.theme.VariationSurface
import com.android.settingslib.spa.framework.theme.hasVariationSurfaces
import com.android.settingslib.spa.framework.theme.variationGroupCard
import com.android.settingslib.spa.framework.theme.variationOverOwnBody

/** Shared by eager and lazy categories. The style recipe is independent of palette selection. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CategoryTab(title: String) {
    val style = LocalSettingsStyle.current
    val flowing = style.categoryTab == 1
    val folder = style.categoryTab == 2
    // A Folder cap continues its group. Alloy's group is the inset tray, whose fill and
    // edge the overlay already gives this cap. Atmos's group fill is the glass.
    val capsGroup = folder && style.categoryTabEdge.alpha > 0f && style.groupBorder > 0.dp
        && !style.alloy
    val fill = if (capsGroup) style.groupFill.takeOrElse { MaterialTheme.colorScheme.surfaceBright }
        else style.categoryTabFill.takeOrElse { MaterialTheme.colorScheme.primary }
    val label = style.categoryTabLabel.takeOrElse { MaterialTheme.colorScheme.onPrimary }
    val edge = if (capsGroup) style.groupLine.takeOrElse { MaterialTheme.colorScheme.outlineVariant }
        else style.categoryTabEdge
    val capRadius = (style.groupRadius - style.categoryTabRadiusInset).coerceAtLeast(0.dp)
    val cap = if (flowing) RoundedCornerShape(
        topStart = halfSideCapped(capRadius), topEnd = CornerSize(0.dp),
        bottomEnd = halfSideCapped(capRadius), bottomStart = CornerSize(0.dp),
    ) else RoundedCornerShape(
        topStart = capRadius, topEnd = capRadius,
        bottomEnd = style.categoryTabJoint, bottomStart = style.categoryTabJoint,
    )
    val header = if (flowing) {
        categoryFace(first = true, last = false, hasTitle = false, rows = false)
    } else Modifier
    BoxWithConstraints(Modifier.fillMaxWidth().then(header)) {
        Text(title,
            modifier = Modifier.widthIn(max = (maxWidth - style.groupRadius * 2).coerceAtLeast(0.dp))
                .clip(cap).background(fill)
                .then(
                    // Terrace's accent cap stays solid.
                    if (capsGroup) Modifier.border(style.groupBorder, edge, cap) else Modifier
                )
                .padding(horizontal = style.categoryTabPaddingHorizontal,
                    vertical = style.categoryTabPaddingVertical)
                .semantics { heading() },
            color = label, style = MaterialTheme.typography.labelLargeEmphasized)
    }
    if (style.categoryTabGap > 0.dp) Spacer(Modifier.height(style.categoryTabGap))
}

@Composable
internal fun CategoryPanel(
    first: Boolean, last: Boolean, hasTitle: Boolean,
    content: @Composable BoxScope.() -> Unit,
) {
    val style = LocalSettingsStyle.current
    val flowingJoin = first && hasTitle && style.categoryTab == 1
    Box(
        Modifier.fillMaxWidth()
            .groupLedge(style, last && style.groupLedge > 0.dp, style.groupRadius)
            .padding(bottom = if (last) style.groupLedge else 0.dp)
            .then(categoryFace(first, last, hasTitle))
            .then(
                if (style.alloy && !style.hasVariationSurfaces) {
                    Modifier.padding(
                        start = AlloyBevel.RowInset,
                        end = AlloyBevel.RowInset,
                        top = if (first && !flowingJoin) AlloyBevel.RowInset else AlloyBevel.RowJoint,
                        bottom = if (last) AlloyBevel.RowInset else AlloyBevel.RowJoint,
                    )
                } else Modifier
            ),
        content = content,
    )
}

/**
 * Each segment owns its fill/outline; open edges meet without an extra horizontal rule. [rows] is
 * false for a flowing tab's header, which holds the tab, not rows.
 */
@Composable
private fun categoryFace(
    first: Boolean,
    last: Boolean,
    hasTitle: Boolean,
    rows: Boolean = true,
): Modifier {
    val style = LocalSettingsStyle.current
    val flowingJoin = first && hasTitle && style.categoryTab == 1
    val topStart = when {
        !first || flowingJoin -> 0.dp
        hasTitle -> style.categoryTabJoint
        else -> style.groupRadius
    }
    val topEnd = if (first && !flowingJoin) style.groupRadius else 0.dp
    val bottom = if (last) style.groupRadius else 0.dp
    val shape = RoundedCornerShape(
        halfSideCapped(topStart), halfSideCapped(topEnd),
        halfSideCapped(bottom), halfSideCapped(bottom),
    )
    if (style.hasVariationSurfaces) {
        // The variation's card is the panel's face and its edge; glass keeps its own under it.
        val place = when {
            first && last -> android.R.attr.state_single
            first -> android.R.attr.state_first
            last -> android.R.attr.state_last
            else -> android.R.attr.state_middle
        }
        val own = if (style.glass && style.variationOverOwnBody) {
            Modifier.glassPane(style, cut = first, lit = false, topStart, topEnd)
        } else Modifier
        return Modifier.clip(shape).then(own).variationGroupCard(
            if (first && hasTitle) VariationSurface.CardTab else VariationSurface.Card,
            place,
            firstRow = first && rows,
        )
    }
    val fill = if (style.alloy) style.alloyTray
        else style.groupFill.takeOrElse { MaterialTheme.colorScheme.surfaceBright }
    val line = if (style.alloy) style.alloyTrayEdge
        else style.groupEdge.takeOrElse {
            style.groupLine.takeOrElse { MaterialTheme.colorScheme.outlineVariant }
        }
    // Glass rows paint their own coat, so the panel must not paint a second one.
    val face = if (style.glass) Modifier.clip(shape) else Modifier.clip(shape).background(fill)
    return face.drawWithContent {
        drawContent()
        // BaseLayout draws a divider above every row. A joined first row has no divider
        // between the header and body. The next rows keep their ordinary inset dividers.
        if (!style.glass && first && hasTitle && style.groupDivider > 0.dp) {
            drawRect(fill, size = Size(size.width, style.groupDivider.toPx()))
        }
        val border = style.groupBorder.toPx()
        if (border <= 0f) return@drawWithContent
        val b = border / 2
        val w = size.width - b
        val h = size.height - b
        val rtl = layoutDirection == LayoutDirection.Rtl
        val tl = (if (rtl) topEnd else topStart).toPx().coerceAtMost(size.height / 2)
        val tr = (if (rtl) topStart else topEnd).toPx().coerceAtMost(size.height / 2)
        val br = bottom.toPx().coerceAtMost(size.height / 2)
        val path = Path().apply {
            moveTo(b, if (first && !flowingJoin) tl.coerceAtLeast(b) else 0f)
            if (first && !flowingJoin) {
                quadraticBezierTo(b, b, tl.coerceAtLeast(b), b)
                lineTo(w - tr, b)
                quadraticBezierTo(w, b, w, tr.coerceAtLeast(b))
            } else moveTo(w, 0f)
            if (last) {
                lineTo(w, h - br)
                quadraticBezierTo(w, h, w - br, h)
                lineTo(b + br, h)
                quadraticBezierTo(b, h, b, h - br)
                lineTo(b, if (first && !flowingJoin) tl.coerceAtLeast(b) else 0f)
            } else {
                lineTo(w, size.height)
                moveTo(b, size.height)
                lineTo(b, if (first && !flowingJoin) tl.coerceAtLeast(b) else 0f)
            }
        }
        if (style.glass && first && !flowingJoin && style.groupHighlight.isSpecified) {
            val top = style.groupHighlight.compositeOver(line)
            drawPath(
                path,
                brush = Brush.verticalGradient(0f to top, 0.5f to line, 1f to line),
                style = Stroke(border),
            )
        } else {
            drawPath(path, line, style = Stroke(border))
        }
    }.then(
        if (style.glass) {
            Modifier.glassPane(style, cut = first, lit = false, topStart, topEnd)
        } else Modifier
    )
}

/**
 * Caps a corner at half the shorter side, as the panel's edge does. A flowing tab and its header
 * are short enough to reach that cap: a larger clip cuts the edge away, and a larger tab corner
 * leaves a gap inside it.
 */
private fun halfSideCapped(radius: Dp) = object : CornerSize {
    override fun toPx(shapeSize: Size, density: Density) =
        minOf(with(density) { radius.toPx() }, shapeSize.minDimension / 2f)
}

/**
 * Atmos's pane over rows that paint its coat. A translucent coat can't cover the divider
 * BaseLayout draws above the first row, so that divider is cut out and the coat repainted.
 */
internal fun Modifier.glassPane(
    style: SettingsStyle,
    cut: Boolean,
    lit: Boolean,
    topStart: Dp,
    topEnd: Dp,
): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val divider = style.groupDivider.toPx()
        if (cut && divider > 0f) {
            drawRect(Color.Black, size = Size(size.width, divider), blendMode = BlendMode.Clear)
            drawRect(style.groupFill, size = Size(size.width, divider))
        }
    }
