/*
 * Copyright 2025-2026 AlphaDroid
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.axdynamicbar.ui.compose

import kotlin.math.roundToInt
import androidx.compose.ui.draw.drawBehind
import android.content.res.Resources
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import java.text.DecimalFormatSymbols
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.systemui.alpha.theme.AlphaColors
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.shared.IslandActions
import com.android.systemui.axdynamicbar.shared.*
import com.android.systemui.res.R

/** The battery as one number, one bar, and how long it still takes. */
@Composable
internal fun ChargingExpanded(event: IslandEvent.Charging, interactor: IslandActions) {
    val accent = if (event.isPowerSave) OrangeAccent else batteryLevelColor(event.level)
    val resources = LocalContext.current.resources
    val separator = DecimalFormatSymbols.getInstance(resources.configuration.locales[0]).decimalSeparator
    val stats =
        listOf(event.power, event.current, event.temp).mapNotNull { statText(it, separator) }

    val fill by rememberCardFill()
    HeroCard(
        accent = accent,
        value = "${(event.level * fill).roundToInt()}",
        unit = "%",
        actions = { if (event.level < 100) TimeToFull(event, resources) },
        footer = {
            ChargeBar(event.level / 100f * fill, accent, shines = event.level < 100)
            if (stats.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    stats.forEach { Text(it, color = SubtleGray, style = CardSubtitle, maxLines = 1) }
                }
            }
        },
    )
}

@Composable
private fun TimeToFull(event: IslandEvent.Charging, resources: Resources) {
    val minutes = event.minutesToFull
    if (minutes == null) {
        // The system's own estimate is a sentence already.
        event.timeRemaining?.let {
            Text(
                it,
                color = SubtleGray,
                style = CardSubtitle,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 130.dp),
            )
        }
        return
    }
    Column(horizontalAlignment = Alignment.End) {
        Text(
            chargeDuration(resources, minutes),
            color = OnCardText,
            style = CardTitle.copy(fontFamily = IslandNumbers),
            maxLines = 1,
        )
        Text(
            stringResource(R.string.ax_dynamic_bar_until_full),
            color = SubtleGray,
            style = CardSubtitle,
            maxLines = 1,
        )
    }
}

private val ChargeBarHeight = 16.dp

/** A battery lying down: filled as far as it is charged, a light passing over it as it fills. */
@Composable
private fun ChargeBar(level: Float, accent: Color, shines: Boolean) {
    val shine = if (shines) rememberShine() else null
    val fill = Brush.horizontalGradient(listOf(lerp(accent, Color.Black, 0.35f), accent))
    Box(
        Modifier.fillMaxWidth()
            .height(ChargeBarHeight)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.18f)),
    ) {
        Box(
            Modifier.fillMaxHeight()
                .widthIn(min = ChargeBarHeight)
                .fillMaxWidth(level.coerceIn(0f, 1f))
                .clip(CircleShape)
                .background(fill)
                .drawBehind {
                    val at = shine?.value ?: return@drawBehind
                    if (at <= 0f || at >= 1f) return@drawBehind
                    val band = size.height * 3f
                    val left = -band + (size.width + band) * at
                    drawRect(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.38f), Color.Transparent),
                            startX = left,
                            endX = left + band,
                        ),
                        topLeft = Offset(left, 0f),
                        size = Size(band, size.height),
                    )
                },
            contentAlignment = Alignment.CenterEnd,
        ) {
            Icon(
                Icons.Filled.Bolt,
                contentDescription = null,
                tint = Color.Black.copy(alpha = 0.75f),
                modifier = Modifier.padding(end = 3.dp).size(11.dp),
            )
        }
    }
}

@Composable
internal fun RowScope.CompactChargingRow(event: IslandEvent.Charging) {
    val accent = if (event.isPowerSave) OrangeAccent else batteryLevelColor(event.level)

    Box(
        modifier = Modifier
            .size(SizeCompactIcon)
            .clip(ShapeCompact)
            .background(accent),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.BatteryChargingFull,
            null,
            tint = AlphaColors.onAccentColor,
            modifier = Modifier.size(18.dp),
        )
    }
    Spacer(Modifier.width(SpaceLg))
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SpaceXxs)) {
        Text(
            if (event.isWireless) stringResource(R.string.ax_dynamic_bar_wireless_charging)
            else stringResource(R.string.ax_dynamic_bar_charging),
            color = OnCardText,
            style = MaterialTheme.typography.bodySmall,
        )
        val saverLabel = if (event.isPowerSave) stringResource(R.string.ax_dynamic_bar_saver) else null
        Text(
            buildString {
                append("${event.level ?: 0}%")
                saverLabel?.let { append(" · $it") }
            },
            color = accent,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}
