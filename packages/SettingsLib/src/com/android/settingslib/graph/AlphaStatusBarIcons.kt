/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.graph

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Shared style IDs and procedural `android.graphics.Canvas` renderers for AlphaDroid's standalone
 * mobile signal and Wi-Fi status bar icons.
 *
 * Placed in `SettingsLib` beside [SignalDrawable] and [ThemedBatteryDrawable] so SystemUI and Alpha
 * Visuals share a single source of truth with zero duplicated drawing logic and zero `@hide` or
 * Compose dependencies.
 */
object AlphaStatusBarIcons {
    const val SETTING_SIGNAL_STYLE = "status_bar_signal_style"
    const val SETTING_WIFI_STYLE = "status_bar_wifi_style"

    const val SIGNAL_STYLE_DEFAULT = 0
    const val SIGNAL_STYLE_OUTLINE_STEPS = 1
    const val SIGNAL_STYLE_CLASSIC_WEDGE = 2
    const val SIGNAL_STYLE_STEPPED_BLOCKS = 3
    const val SIGNAL_STYLE_SIGNAL_DOTS = 4
    const val SIGNAL_STYLE_HAIRLINE_PEAKS = 5
    const val SIGNAL_STYLE_SLANTED_BARS = 6
    const val SIGNAL_STYLE_MATRIX_BRICKS = 7
    const val SIGNAL_STYLE_STEPPED_LINE = 8
    const val SIGNAL_STYLE_HORIZONTAL_BARS = 9
    const val SIGNAL_STYLE_DIAMONDS = 10
    const val SIGNAL_STYLE_IOS = 11
    const val SIGNAL_STYLE_AURORA = 12
    const val SIGNAL_STYLE_NOTHING_DOT = 13
    const val SIGNAL_STYLE_ZIGZAG = 14

    const val WIFI_STYLE_DEFAULT = 0
    const val WIFI_STYLE_CAPSULE_FAN = 1
    const val WIFI_STYLE_CLASSIC_SECTOR = 2
    const val WIFI_STYLE_STACKED_TIERS = 3
    const val WIFI_STYLE_CORNER_RADAR = 4
    const val WIFI_STYLE_THIN_WAVES = 5
    const val WIFI_STYLE_ANGULAR_CHEVRONS = 6
    const val WIFI_STYLE_DOT_MATRIX = 7
    const val WIFI_STYLE_BROADCAST = 8
    const val WIFI_STYLE_HEX_ARCHES = 9
    const val WIFI_STYLE_RIPPLE = 10
    const val WIFI_STYLE_IOS = 11
    const val WIFI_STYLE_AURORA = 12
    const val WIFI_STYLE_NOTHING_DOT = 13
    const val WIFI_STYLE_SHIELD_BARS = 14

    fun isCustomSignalStyle(style: Int): Boolean =
        style in SIGNAL_STYLE_OUTLINE_STEPS..SIGNAL_STYLE_ZIGZAG

    fun isCustomWifiStyle(style: Int): Boolean =
        style in WIFI_STYLE_CAPSULE_FAN..WIFI_STYLE_SHIELD_BARS
}

/** Reusable drawing scratch objects to avoid per-draw allocations in status bar rendering. */
class AlphaSignalCanvasHolder {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val clearPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.TRANSPARENT
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
    val path = Path()
    val scratchPath = Path()
    val rect = RectF()
    val scratchRect = RectF()
}

/**
 * Draws any mobile signal style (`0..14`) onto [canvas].
 *
 * SystemUI invokes this for custom styles (`1..14`), while Alpha Visuals also invokes it for
 * [AlphaStatusBarIcons.SIGNAL_STYLE_DEFAULT] (`0`) to render its live default preview cards.
 */
fun drawAlphaSignal(
    canvas: Canvas,
    width: Float,
    height: Float,
    style: Int,
    level: Int,
    numberOfBars: Int,
    showExclamation: Boolean,
    color: Int,
    rtl: Boolean,
    holder: AlphaSignalCanvasHolder,
    dualSimSecondaryLevel: Int? = null,
    useSaveLayer: Boolean = false,
) {
    if (width <= 0f || height <= 0f) return
    val nBars = numberOfBars.coerceIn(4, 5)
    val vw = if (nBars == 5) 18.5f else 17.0f
    val vh = 12.0f
    val scale = min(width / vw, height / vh)
    if (scale <= 0f) return

    val layerSave =
        if (useSaveLayer && showExclamation) {
            canvas.saveLayer(0f, 0f, width, height, null)
        } else {
            canvas.save()
        }

    val ox = (width - vw * scale) / 2f
    val oy = (height - vh * scale) / 2f
    canvas.translate(ox, oy)
    canvas.scale(scale, scale)
    if (rtl) {
        canvas.scale(-1f, 1f, vw / 2f, vh / 2f)
    }

    val fgAlpha = Color.alpha(color)
    val trackColor = withAlphaFactor(color, fgAlpha, 0.26f)
    val mutedStrokeColor = withAlphaFactor(color, fgAlpha, 0.52f)
    val activeLevel = level.coerceIn(0, nBars)
    val dual = dualSimSecondaryLevel != null
    val topBottom = if (dual) 8.6f else 11.8f
    val maxH = topBottom - 0.3f
    val minH = if (dual) 3.2f else 4.8f

    val paint = holder.paint
    val path = holder.path
    val rect = holder.rect
    paint.pathEffect = null

    if (dual) {
        val secLevel = dualSimSecondaryLevel!!.coerceIn(0, nBars)
        paint.style = Paint.Style.FILL
        if (
            style == AlphaStatusBarIcons.SIGNAL_STYLE_CLASSIC_WEDGE ||
                style == AlphaStatusBarIcons.SIGNAL_STYLE_STEPPED_LINE
        ) {
            val barLeft = 1.1f
            val barW = vw - 2.5f
            paint.color = trackColor
            rect.set(barLeft, 9.9f, barLeft + barW, 11.7f)
            canvas.drawRoundRect(rect, 0.9f, 0.9f, paint)
            if (secLevel > 0) {
                paint.color = color
                rect.set(barLeft, 9.9f, barLeft + barW * (secLevel.toFloat() / nBars), 11.7f)
                canvas.drawRoundRect(rect, 0.9f, 0.9f, paint)
            }
        } else {
            val pad = if (nBars == 5) 1.3f else 1.65f
            val bw = (vw - 1.2f - pad * (nBars - 1)) / nBars
            val radius =
                if (
                    style == AlphaStatusBarIcons.SIGNAL_STYLE_STEPPED_BLOCKS ||
                        style == AlphaStatusBarIcons.SIGNAL_STYLE_MATRIX_BRICKS
                ) {
                    0.45f
                } else {
                    0.9f
                }
            for (i in 0 until nBars) {
                val x = 0.6f + i * (bw + pad)
                paint.color = if (secLevel >= i + 1) color else trackColor
                rect.set(x, 9.85f, x + bw, 11.7f)
                canvas.drawRoundRect(rect, radius, radius, paint)
            }
        }
    }

    when (style) {
        AlphaStatusBarIcons.SIGNAL_STYLE_DEFAULT -> {
            val pad = if (nBars == 5) 1.6f else 2.0f
            val bw = (vw - pad * (nBars - 1)) / nBars
            paint.style = Paint.Style.FILL
            for (i in 0 until nBars) {
                val x = i * (bw + pad)
                val h = minH + ((maxH - minH) * i) / (nBars - 1)
                val y = topBottom - h
                paint.color = if (activeLevel >= i + 1) color else trackColor
                rect.set(x, y, x + bw, y + h)
                canvas.drawRoundRect(rect, bw / 2f, bw / 2f, paint)
            }
        }

        AlphaStatusBarIcons.SIGNAL_STYLE_OUTLINE_STEPS -> {
            val pad = if (nBars == 5) 1.3f else 1.65f
            val bw = (vw - 1.2f - pad * (nBars - 1)) / nBars
            for (i in 0 until nBars) {
                val x = 0.6f + i * (bw + pad)
                val h = minH + ((maxH - minH) * i) / (nBars - 1)
                val y = topBottom - h
                if (activeLevel >= i + 1) {
                    paint.style = Paint.Style.FILL
                    paint.color = color
                    rect.set(x, y, x + bw, y + h)
                    canvas.drawRoundRect(rect, bw / 2f, bw / 2f, paint)
                } else {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 1.05f
                    paint.color = mutedStrokeColor
                    rect.set(x + 0.525f, y + 0.525f, x + bw - 0.525f, y + h - 0.525f)
                    val cr = (bw - 1.05f) / 2f
                    canvas.drawRoundRect(rect, cr, cr, paint)
                }
            }
        }

        AlphaStatusBarIcons.SIGNAL_STYLE_CLASSIC_WEDGE -> {
            val x0 = 1.1f
            val x1 = vw - 1.4f
            val yBot = topBottom - 0.3f
            val yTop = 1.0f
            path.reset()
            path.moveTo(x0, yBot)
            path.lineTo(x1, yBot)
            path.lineTo(x1, yTop)
            path.close()

            if (activeLevel > 0) {
                val clipSave = canvas.save()
                canvas.clipRect(0f, 0f, x0 + (x1 - x0) * (activeLevel.toFloat() / nBars), vh)
                paint.style = Paint.Style.FILL
                paint.color = color
                canvas.drawPath(path, paint)
                canvas.restoreToCount(clipSave)
            }
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.15f
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = if (activeLevel >= nBars) color else mutedStrokeColor
            canvas.drawPath(path, paint)
        }

        AlphaStatusBarIcons.SIGNAL_STYLE_STEPPED_BLOCKS -> {
            val pad = if (nBars == 5) 1.1f else 1.35f
            val bw = (vw - 1.0f - pad * (nBars - 1)) / nBars
            paint.style = Paint.Style.FILL
            for (i in 0 until nBars) {
                val x = 0.5f + i * (bw + pad)
                val h = minH + ((maxH - minH) * i) / (nBars - 1)
                val y = topBottom - h
                if (activeLevel >= i + 1) {
                    paint.color = color
                    rect.set(x, y, x + bw, y + h)
                    canvas.drawRoundRect(rect, 0.65f, 0.65f, paint)
                } else {
                    paint.color = trackColor
                    rect.set(x, y, x + bw, y + h)
                    canvas.drawRoundRect(rect, 0.65f, 0.65f, paint)
                    paint.color = mutedStrokeColor
                    rect.set(x, topBottom - 1.2f, x + bw, topBottom)
                    canvas.drawRoundRect(rect, 0.4f, 0.4f, paint)
                }
            }
        }

        AlphaStatusBarIcons.SIGNAL_STYLE_SIGNAL_DOTS -> {
            val rStart = if (nBars == 5) 1.2f else 1.35f
            val rSpan = if (nBars == 5) 0.65f else 0.82f
            val yRise = if (dual) 2.6f else 4.0f
            for (i in 0 until nBars) {
                val t = i.toFloat() / (nBars - 1)
                val cx = 2.1f + t * (vw - 4.1f)
                val cy = (topBottom - 1.8f) - t * yRise
                val r = rStart + t * rSpan
                if (activeLevel >= i + 1) {
                    paint.style = Paint.Style.FILL
                    paint.color = color
                    canvas.drawCircle(cx, cy, r, paint)
                } else {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 1.05f
                    paint.color = mutedStrokeColor
                    canvas.drawCircle(cx, cy, (r - 0.5f).coerceAtLeast(0.6f), paint)
                }
            }
        }

        AlphaStatusBarIcons.SIGNAL_STYLE_HAIRLINE_PEAKS -> {
            val baseY = topBottom - 0.4f
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 0.95f
            paint.color = trackColor
            canvas.drawLine(1.0f, baseY, vw - 1.0f, baseY, paint)

            for (i in 0 until nBars) {
                val t = i.toFloat() / (nBars - 1)
                val x = 2.1f + t * (vw - 4.2f)
                val h = minH + t * (maxH - minH - 0.5f)
                if (activeLevel >= i + 1) {
                    paint.color = color
                    paint.strokeWidth = 1.45f
                    canvas.drawLine(x, baseY, x, baseY - h, paint)
                } else {
                    paint.color = mutedStrokeColor
                    paint.strokeWidth = 1.25f
                    canvas.drawLine(x, baseY, x, baseY - 1.7f, paint)
                }
            }
        }

        AlphaStatusBarIcons.SIGNAL_STYLE_SLANTED_BARS -> {
            val tan = 0.25f
            val pad = if (nBars == 5) 1.15f else 1.45f
            val bw = (vw - 3.6f - pad * (nBars - 1)) / nBars
            paint.style = Paint.Style.FILL
            for (i in 0 until nBars) {
                val t = i.toFloat() / (nBars - 1)
                val h = minH + t * (maxH - minH)
                val yBot = topBottom - 0.1f
                val yTop = yBot - h
                val xBot = 0.5f + i * (bw + pad)
                val dx = h * tan
                path.reset()
                path.moveTo(xBot, yBot)
                path.lineTo(xBot + bw, yBot)
                path.lineTo(xBot + bw + dx, yTop)
                path.lineTo(xBot + dx, yTop)
                path.close()
                paint.color = if (activeLevel >= i + 1) color else trackColor
                canvas.drawPath(path, paint)
            }
        }

        AlphaStatusBarIcons.SIGNAL_STYLE_MATRIX_BRICKS -> {
            val gx = if (nBars == 5) 1.0f else 1.35f
            val bw = (vw - 0.8f - gx * (nBars - 1)) / nBars
            val gy = if (dual) 0.65f else if (nBars == 5) 0.78f else 1.0f
            val bh = (maxH - gy * (nBars - 1)) / nBars
            paint.style = Paint.Style.FILL
            for (c in 0 until nBars) {
                val x = 0.4f + c * (bw + gx)
                paint.color = if (activeLevel >= c + 1) color else trackColor
                for (r in 0..c) {
                    val y = topBottom - (r + 1) * bh - r * gy
                    rect.set(x, y, x + bw, y + bh)
                    canvas.drawRoundRect(rect, 0.55f, 0.55f, paint)
                }
            }
        }

        AlphaStatusBarIcons.SIGNAL_STYLE_STEPPED_LINE -> {
            val xStart = 0.7f
            val xEnd = vw - 0.7f
            val stepW = (xEnd - xStart) / nBars
            val yBot = topBottom - 0.4f
            val yLow = if (dual) 6.5f else 8.6f
            val yHigh = if (dual) 1.1f else 1.4f
            fun stepY(i: Int): Float = yLow - ((yLow - yHigh) * i) / (nBars - 1)

            if (activeLevel > 0) {
                path.reset()
                path.moveTo(xStart, yBot)
                for (i in 0 until activeLevel) {
                    val sy = stepY(i)
                    path.lineTo(xStart + i * stepW, sy)
                    path.lineTo(xStart + (i + 1) * stepW, sy)
                }
                path.lineTo(xStart + activeLevel * stepW, yBot)
                path.close()
                paint.style = Paint.Style.FILL
                paint.color = trackColor
                canvas.drawPath(path, paint)
            }

            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeWidth = 1.25f
            paint.color = mutedStrokeColor
            path.reset()
            for (i in 0 until nBars) {
                val sy = stepY(i)
                if (i == 0) path.moveTo(xStart, sy) else path.lineTo(xStart + i * stepW, sy)
                path.lineTo(xStart + (i + 1) * stepW, sy)
            }
            canvas.drawPath(path, paint)

            if (activeLevel > 0) {
                paint.color = color
                paint.strokeWidth = 1.7f
                path.reset()
                for (i in 0 until activeLevel) {
                    val sy = stepY(i)
                    if (i == 0) path.moveTo(xStart, sy) else path.lineTo(xStart + i * stepW, sy)
                    path.lineTo(xStart + (i + 1) * stepW, sy)
                }
                canvas.drawPath(path, paint)
            }
        }

        AlphaStatusBarIcons.SIGNAL_STYLE_HORIZONTAL_BARS -> {
            val topY = 0.8f
            val gap = if (dual) 0.62f else if (nBars == 5) 0.72f else 1.0f
            val bh = ((topBottom - 0.35f) - topY - gap * (nBars - 1)) / nBars
            val minW = 5.2f
            val maxW = vw - 1.4f
            paint.style = Paint.Style.FILL
            for (i in 0 until nBars) {
                val t = i.toFloat() / (nBars - 1)
                val w = minW + t * (maxW - minW)
                val y = (topBottom - 0.35f) - (i + 1) * bh - i * gap
                paint.color = if (activeLevel >= i + 1) color else trackColor
                rect.set(0.7f, y, 0.7f + w, y + bh)
                canvas.drawRoundRect(rect, bh / 2f, bh / 2f, paint)
            }
        }

        AlphaStatusBarIcons.SIGNAL_STYLE_DIAMONDS -> {
            val yRise = if (dual) 3.1f else 4.8f
            val rStart = if (nBars == 5) 1.2f else 1.4f
            val rSpan = if (nBars == 5) 0.68f else 0.85f
            for (i in 0 until nBars) {
                val t = i.toFloat() / (nBars - 1)
                val cx = 2.2f + t * (vw - 4.3f)
                val cy = (topBottom - 2.1f) - t * yRise
                val s = (rStart + t * rSpan) * 1.38f
                val ds = canvas.save()
                canvas.translate(cx, cy)
                canvas.rotate(45f)
                if (activeLevel >= i + 1) {
                    paint.style = Paint.Style.FILL
                    paint.color = color
                    rect.set(-s / 2f, -s / 2f, s / 2f, s / 2f)
                    canvas.drawRoundRect(rect, 0.45f, 0.45f, paint)
                } else {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 1.05f
                    paint.color = mutedStrokeColor
                    val si = (s - 0.9f).coerceAtLeast(0.8f)
                    rect.set(-si / 2f, -si / 2f, si / 2f, si / 2f)
                    canvas.drawRoundRect(rect, 0.35f, 0.35f, paint)
                }
                canvas.restoreToCount(ds)
            }
        }

        AlphaStatusBarIcons.SIGNAL_STYLE_IOS -> {
            val pad = if (nBars == 5) 1.45f else 1.85f
            val bw = (vw - 1.24f - pad * (nBars - 1)) / nBars
            val yBot = topBottom - 0.4f
            val hLow = if (dual) 3.1f else 4.0f
            val hHigh = yBot - 0.6f
            paint.style = Paint.Style.FILL
            for (i in 0 until nBars) {
                val x = 0.62f + i * (bw + pad)
                val t = i.toFloat() / (nBars - 1)
                val h = hLow + (hHigh - hLow) * (t * 0.85f + t * t * 0.15f)
                if (activeLevel >= i + 1) {
                    paint.color = color
                    rect.set(x, yBot - h, x + bw, yBot)
                    canvas.drawRoundRect(rect, bw / 2f, bw / 2f, paint)
                } else {
                    paint.color = mutedStrokeColor
                    canvas.drawCircle(x + bw / 2f, yBot - bw / 2f, bw / 2f, paint)
                }
            }
        }

        AlphaStatusBarIcons.SIGNAL_STYLE_AURORA -> {
            val xStart = 1.0f
            val colW = (vw - 2.0f) / nBars
            val r = colW / 2f
            val yBot = topBottom - 0.65f
            val yLow = if (dual) 6.2f else 8.1f
            val yHigh = 1.0f
            val cr = min(1.35f, r)

            fun drawPipe(i: Int) {
                val x0 = xStart + i * colW
                val x1 = x0 + colW
                val yt = yLow - ((yLow - yHigh) * i) / (nBars - 1)
                path.reset()
                when (i) {
                    0 -> {
                        path.moveTo(x1, yt)
                        path.lineTo(x0 + cr, yt)
                        path.quadTo(x0, yt, x0, yt + cr)
                        path.lineTo(x0, yBot - cr)
                        path.quadTo(x0, yBot, x0 + cr, yBot)
                        path.lineTo(x1, yBot)
                        path.close()
                    }
                    nBars - 1 -> {
                        path.moveTo(x0, yBot)
                        path.lineTo(x0, yt + r)
                        rect.set(x0, yt, x1, yt + r * 2f)
                        path.arcTo(rect, 180f, 180f, false)
                        path.lineTo(x1, yBot - cr)
                        path.quadTo(x1, yBot, x1 - cr, yBot)
                        path.close()
                    }
                    else -> {
                        path.moveTo(x0, yBot)
                        path.lineTo(x0, yt + r)
                        rect.set(x0, yt, x1, yt + r * 2f)
                        path.arcTo(rect, 180f, 180f, false)
                        path.lineTo(x1, yBot)
                        path.close()
                    }
                }
                canvas.drawPath(path, paint)
            }

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.15f
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = trackColor
            for (i in 0 until nBars) {
                if (activeLevel < i + 1) drawPipe(i)
            }
            paint.color = color
            for (i in 0 until nBars) {
                if (activeLevel >= i + 1) drawPipe(i)
            }
        }

        AlphaStatusBarIcons.SIGNAL_STYLE_NOTHING_DOT -> {
            val yBot = topBottom - 1.35f
            val yTop = if (dual) 1.3f else 1.6f
            val dotR = if (dual) 0.78f else if (nBars == 5) 0.9f else 1.12f
            val xStart = if (nBars == 5) 1.8f else 2.1f
            val xSpan = vw - xStart * 2f
            val rowStep = (yBot - yTop) / (nBars - 1)
            paint.style = Paint.Style.FILL
            for (c in 0 until nBars) {
                val cx = xStart + (xSpan * c) / (nBars - 1)
                paint.color = if (activeLevel >= c + 1) color else trackColor
                for (r in 0..c) {
                    canvas.drawCircle(cx, yBot - r * rowStep, dotR, paint)
                }
            }
        }

        AlphaStatusBarIcons.SIGNAL_STYLE_ZIGZAG -> {
            val xStart = 0.8f
            val xSpan = vw - 1.6f
            val yTrough = topBottom - 1.5f
            val yStart = yTrough - 0.9f
            val yLowPeak = if (dual) 5.2f else 6.8f
            val yHighPeak = 1.0f
            val segCount = nBars * 2 - 1

            fun buildZigZag(maxPeaks: Int) {
                path.reset()
                path.moveTo(xStart, yStart)
                for (p in 0 until maxPeaks) {
                    val peakX = xStart + xSpan * ((p * 2 + 1).toFloat() / segCount)
                    val peakY = yLowPeak - ((yLowPeak - yHighPeak) * p) / (nBars - 1)
                    path.lineTo(peakX, peakY)
                    if (p < nBars - 1) {
                        val troughX = xStart + xSpan * ((p * 2 + 2).toFloat() / segCount)
                        val troughY = if (p == nBars - 2) yTrough - 0.6f else yTrough
                        path.lineTo(troughX, troughY)
                    }
                }
            }

            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeWidth = 1.25f
            paint.color = trackColor
            buildZigZag(nBars)
            canvas.drawPath(path, paint)

            if (activeLevel > 0) {
                paint.strokeWidth = 1.65f
                paint.color = color
                buildZigZag(activeLevel)
                canvas.drawPath(path, paint)
            }
        }
    }

    if (showExclamation) {
        drawStatusBarExclamationCutout(canvas, vw, vh, color, holder)
    }

    canvas.restoreToCount(layerSave)
}

/**
 * Draws any Wi-Fi style (`0..14`) onto [canvas].
 *
 * SystemUI invokes this for custom styles (`1..14`), while Alpha Visuals also invokes it for
 * [AlphaStatusBarIcons.WIFI_STYLE_DEFAULT] (`0`) to render its live default preview cards.
 */
fun drawAlphaWifi(
    canvas: Canvas,
    width: Float,
    height: Float,
    style: Int,
    level: Int,
    showExclamation: Boolean,
    color: Int,
    holder: AlphaSignalCanvasHolder,
    useSaveLayer: Boolean = false,
) {
    if (width <= 0f || height <= 0f) return
    val vw = 16.5f
    val vh = 12.0f
    val scale = min(width / vw, height / vh)
    if (scale <= 0f) return

    val layerSave =
        if (useSaveLayer && showExclamation) {
            canvas.saveLayer(0f, 0f, width, height, null)
        } else {
            canvas.save()
        }

    val ox = (width - vw * scale) / 2f
    val oy = (height - vh * scale) / 2f
    canvas.translate(ox, oy)
    canvas.scale(scale, scale)

    val fgAlpha = Color.alpha(color)
    val trackColor = withAlphaFactor(color, fgAlpha, 0.26f)
    val mutedStrokeColor = withAlphaFactor(color, fgAlpha, 0.52f)
    val lvl = level.coerceIn(0, 4)

    val paint = holder.paint
    val path = holder.path
    val rect = holder.rect
    paint.pathEffect = null

    when (style) {
        AlphaStatusBarIcons.WIFI_STYLE_DEFAULT -> {
            val cx = vw / 2f
            val cy = 10.45f
            paint.style = Paint.Style.FILL
            paint.color = if (lvl >= 1) color else trackColor
            canvas.drawCircle(cx, cy, 1.5f, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 2.25f

            paint.color = if (lvl >= 2) color else trackColor
            rect.set(cx - 4.7f, cy - 4.7f, cx + 4.7f, cy + 4.7f)
            canvas.drawArc(rect, -133f, 86f, false, paint)

            paint.color = if (lvl >= 4) color else trackColor
            rect.set(cx - 8.7f, cy - 8.7f, cx + 8.7f, cy + 8.7f)
            canvas.drawArc(rect, -134f, 88f, false, paint)
        }

        AlphaStatusBarIcons.WIFI_STYLE_CAPSULE_FAN -> {
            val cx = vw / 2f
            val cy = 11.1f
            val maxR = 10.1f
            val startDeg = -133.2f
            val sweepDeg = 86.4f

            path.reset()
            path.moveTo(cx, cy)
            rect.set(cx - maxR, cy - maxR, cx + maxR, cy + maxR)
            path.arcTo(rect, startDeg, sweepDeg)
            path.close()

            if (lvl > 0) {
                val clipSave = canvas.save()
                canvas.clipPath(path)
                paint.style = Paint.Style.FILL
                paint.color = color
                val bandPath = holder.scratchPath
                val arcRect = holder.scratchRect
                for (i in 0 until lvl) {
                    val r0 = CAPSULE_FAN_STARTS[i]
                    val r1 = CAPSULE_FAN_ENDS[i]
                    bandPath.reset()
                    arcRect.set(cx - r1, cy - r1, cx + r1, cy + r1)
                    bandPath.arcTo(arcRect, startDeg - 5f, sweepDeg + 10f, true)
                    if (r0 > 0f) {
                        arcRect.set(cx - r0, cy - r0, cx + r0, cy + r0)
                        bandPath.arcTo(arcRect, startDeg + sweepDeg + 5f, -(sweepDeg + 10f), false)
                    } else {
                        bandPath.lineTo(cx, cy)
                    }
                    bandPath.close()
                    canvas.drawPath(bandPath, paint)
                }
                canvas.restoreToCount(clipSave)
            }

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.2f
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = if (lvl >= 4) color else mutedStrokeColor
            canvas.drawPath(path, paint)
        }

        AlphaStatusBarIcons.WIFI_STYLE_CLASSIC_SECTOR -> {
            val cx = vw / 2f
            val cy = 11.15f
            val maxR = 10.2f
            val startDeg = -135f
            val sweepDeg = 90f

            path.reset()
            path.moveTo(cx, cy)
            rect.set(cx - maxR, cy - maxR, cx + maxR, cy + maxR)
            path.arcTo(rect, startDeg, sweepDeg)
            path.close()

            if (lvl > 0) {
                val clipSave = canvas.save()
                canvas.clipPath(path)
                val fillR = maxR * (lvl / 4f)
                rect.set(cx - fillR, cy - fillR, cx + fillR, cy + fillR)
                paint.style = Paint.Style.FILL
                paint.color = color
                canvas.drawArc(rect, startDeg - 3f, sweepDeg + 6f, true, paint)
                canvas.restoreToCount(clipSave)
            }

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.2f
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = if (lvl >= 4) color else mutedStrokeColor
            canvas.drawPath(path, paint)
        }

        AlphaStatusBarIcons.WIFI_STYLE_STACKED_TIERS -> {
            val cx = vw / 2f
            paint.style = Paint.Style.FILL
            for (i in STACKED_TIERS_YS.indices) {
                paint.color = if (lvl >= i + 1) color else trackColor
                val halfW = STACKED_TIERS_WS[i] / 2f
                val y = STACKED_TIERS_YS[i]
                rect.set(cx - halfW, y, cx + halfW, y + STACKED_TIERS_HS[i])
                canvas.drawRoundRect(rect, 0.9f, 0.9f, paint)
            }
        }

        AlphaStatusBarIcons.WIFI_STYLE_CORNER_RADAR -> {
            val oxCorner = 2.6f
            val oyCorner = 10.2f
            if (lvl >= 1) {
                paint.style = Paint.Style.FILL
                paint.color = color
                canvas.drawCircle(oxCorner, oyCorner, 1.35f, paint)
            } else {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.05f
                paint.color = mutedStrokeColor
                canvas.drawCircle(oxCorner, oyCorner, 1.0f, paint)
            }
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 1.45f
            for (i in CORNER_RADAR_RADII.indices) {
                paint.color = if (lvl >= i + 2) color else trackColor
                val r = CORNER_RADAR_RADII[i]
                rect.set(oxCorner - r, oyCorner - r, oxCorner + r, oyCorner + r)
                canvas.drawArc(rect, -90f, 90f, false, paint)
            }
        }

        AlphaStatusBarIcons.WIFI_STYLE_THIN_WAVES -> {
            val cx = vw / 2f
            val cy = 10.35f
            if (lvl >= 1) {
                paint.style = Paint.Style.FILL
                paint.color = color
                canvas.drawCircle(cx, cy, 1.2f, paint)
            } else {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.0f
                paint.color = mutedStrokeColor
                canvas.drawCircle(cx, cy, 0.95f, paint)
            }
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 1.25f
            for (i in THIN_WAVES_RADII.indices) {
                paint.color = if (lvl >= i + 2) color else trackColor
                val r = THIN_WAVES_RADII[i]
                rect.set(cx - r, cy - r, cx + r, cy + r)
                canvas.drawArc(rect, -133.2f, 86.4f, false, paint)
            }
        }

        AlphaStatusBarIcons.WIFI_STYLE_ANGULAR_CHEVRONS -> {
            val cx = vw / 2f
            val diamondSave = canvas.save()
            canvas.translate(cx, 10.2f)
            canvas.rotate(45f)
            paint.style = Paint.Style.FILL
            paint.color = if (lvl >= 1) color else trackColor
            rect.set(-1.15f, -1.15f, 1.15f, 1.15f)
            canvas.drawRoundRect(rect, 0.35f, 0.35f, paint)
            canvas.restoreToCount(diamondSave)

            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeWidth = 1.5f
            for (i in CHEVRON_PEAK_YS.indices) {
                paint.color = if (lvl >= i + 2) color else trackColor
                val py = CHEVRON_PEAK_YS[i]
                val dx = CHEVRON_DXS[i]
                val dy = CHEVRON_DYS[i]
                path.reset()
                path.moveTo(cx - dx, py + dy)
                path.lineTo(cx, py)
                path.lineTo(cx + dx, py + dy)
                canvas.drawPath(path, paint)
            }
        }

        AlphaStatusBarIcons.WIFI_STYLE_DOT_MATRIX -> {
            val cx = vw / 2f
            val cy = 10.55f
            paint.style = Paint.Style.FILL
            paint.color = if (lvl >= 1) color else trackColor
            canvas.drawCircle(cx, cy, 1.15f, paint)

            for (ringIdx in DOT_MATRIX_RADII.indices) {
                paint.color = if (lvl >= ringIdx + 2) color else trackColor
                val r = DOT_MATRIX_RADII[ringIdx]
                for (deg in DOT_MATRIX_ANGLES[ringIdx]) {
                    val rad = deg * (PI / 180.0)
                    canvas.drawCircle(
                        cx + (r * cos(rad)).toFloat(),
                        cy + (r * sin(rad)).toFloat(),
                        0.98f,
                        paint,
                    )
                }
            }
        }

        AlphaStatusBarIcons.WIFI_STYLE_BROADCAST -> {
            val cx = vw / 2f
            val cy = vh / 2f
            if (lvl >= 1) {
                paint.style = Paint.Style.FILL
                paint.color = color
                canvas.drawCircle(cx, cy, 1.4f, paint)
            } else {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.05f
                paint.color = mutedStrokeColor
                canvas.drawCircle(cx, cy, 1.05f, paint)
            }
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 1.3f
            for (i in BROADCAST_RADII.indices) {
                paint.color = if (lvl >= i + 2) color else trackColor
                val r = BROADCAST_RADII[i]
                rect.set(cx - r, cy - r, cx + r, cy + r)
                canvas.drawArc(rect, -48.6f, 97.2f, false, paint)
                canvas.drawArc(rect, 131.4f, 97.2f, false, paint)
            }
        }

        AlphaStatusBarIcons.WIFI_STYLE_HEX_ARCHES -> {
            val cx = vw / 2f
            paint.style = Paint.Style.FILL
            paint.color = if (lvl >= 1) color else trackColor
            rect.set(cx - 1.4f, 9.2f, cx + 1.4f, 11.2f)
            canvas.drawRoundRect(rect, 0.55f, 0.55f, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeWidth = 1.4f
            for (i in HEX_ARCH_TOPS.indices) {
                paint.color = if (lvl >= i + 2) color else trackColor
                path.reset()
                path.moveTo(cx - HEX_ARCH_HALF_BASES[i], HEX_ARCH_TOPS[i] + HEX_ARCH_DROPS[i])
                path.lineTo(cx - HEX_ARCH_HALF_FLATS[i], HEX_ARCH_TOPS[i])
                path.lineTo(cx + HEX_ARCH_HALF_FLATS[i], HEX_ARCH_TOPS[i])
                path.lineTo(cx + HEX_ARCH_HALF_BASES[i], HEX_ARCH_TOPS[i] + HEX_ARCH_DROPS[i])
                canvas.drawPath(path, paint)
            }
        }

        AlphaStatusBarIcons.WIFI_STYLE_RIPPLE -> {
            val cx = vw / 2f
            val cy = vh / 2f
            paint.style = Paint.Style.FILL
            paint.color = if (lvl >= 1) color else trackColor
            canvas.drawCircle(cx, cy, 1.25f, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.0f
            for (i in RIPPLE_RADII.indices) {
                paint.color = if (lvl >= i + 2) color else trackColor
                canvas.drawCircle(cx, cy, RIPPLE_RADII[i], paint)
            }
        }

        AlphaStatusBarIcons.WIFI_STYLE_IOS -> {
            val cx = vw / 2f
            val ay = 11.43f
            val tipR = 0.55f
            val tipCy = ay - tipR * sqrt(2f)
            paint.style = Paint.Style.FILL

            paint.color = if (lvl >= 1) color else trackColor
            path.reset()
            rect.set(cx - tipR, tipCy - tipR, cx + tipR, tipCy + tipR)
            path.arcTo(rect, 45f, 90f, true)
            rect.set(cx - 2.65f, ay - 2.65f, cx + 2.65f, ay + 2.65f)
            path.arcTo(rect, -135f, 90f, false)
            path.close()
            canvas.drawPath(path, paint)

            for (i in IOS_WIFI_R_INS.indices) {
                paint.color = if (lvl >= i + 2) color else trackColor
                path.reset()
                val rOut = IOS_WIFI_R_OUTS[i]
                val rIn = IOS_WIFI_R_INS[i]
                rect.set(cx - rOut, ay - rOut, cx + rOut, ay + rOut)
                path.arcTo(rect, -135f, 90f, true)
                rect.set(cx - rIn, ay - rIn, cx + rIn, ay + rIn)
                path.arcTo(rect, -45f, -90f, false)
                path.close()
                canvas.drawPath(path, paint)
            }
        }

        AlphaStatusBarIcons.WIFI_STYLE_AURORA -> {
            val cx = vw / 2f
            fun drawTier(t: Int) {
                path.reset()
                when (t) {
                    1 -> {
                        val hw = 1.65f
                        path.moveTo(cx - hw, 8.6f)
                        path.lineTo(cx - hw, 9.5f)
                        rect.set(cx - hw, 9.5f - hw, cx + hw, 9.5f + hw)
                        path.arcTo(rect, 180f, -180f, false)
                        path.lineTo(cx + hw, 8.6f)
                        path.close()
                    }
                    2 -> {
                        val hw = 3.5f
                        val yt = 6.1f
                        val yb = 8.6f
                        val cr = 1.35f
                        path.moveTo(cx - hw, yt)
                        path.lineTo(cx + hw, yt)
                        path.lineTo(cx + hw, yb - cr)
                        path.quadTo(cx + hw, yb, cx + hw - cr, yb)
                        path.lineTo(cx - hw + cr, yb)
                        path.quadTo(cx - hw, yb, cx - hw, yb - cr)
                        path.close()
                    }
                    3 -> {
                        val hw = 5.35f
                        val yt = 3.6f
                        val yb = 6.1f
                        val cr = 1.4f
                        path.moveTo(cx - hw, yt)
                        path.lineTo(cx + hw, yt)
                        path.lineTo(cx + hw, yb - cr)
                        path.quadTo(cx + hw, yb, cx + hw - cr, yb)
                        path.lineTo(cx - hw + cr, yb)
                        path.quadTo(cx - hw, yb, cx - hw, yb - cr)
                        path.close()
                    }
                    else -> {
                        val hw = 7.15f
                        rect.set(cx - hw, 1.1f, cx + hw, 3.6f)
                        path.addRoundRect(rect, 1.25f, 1.25f, Path.Direction.CW)
                    }
                }
                canvas.drawPath(path, paint)
            }

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.15f
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = trackColor
            for (t in 1..4) {
                if (lvl < t) drawTier(t)
            }
            paint.color = color
            for (t in 1..4) {
                if (lvl >= t) drawTier(t)
            }
        }

        AlphaStatusBarIcons.WIFI_STYLE_NOTHING_DOT -> {
            val cx = vw / 2f
            val r = 1.35f
            paint.style = Paint.Style.FILL

            paint.color = if (lvl >= 1) color else trackColor
            canvas.drawCircle(cx, 10.15f, r, paint)

            paint.color = if (lvl >= 2) color else trackColor
            canvas.drawCircle(cx - 2.45f, 6.25f, r, paint)
            canvas.drawCircle(cx + 2.45f, 6.25f, r, paint)

            paint.color =
                when {
                    lvl >= 4 -> color
                    lvl == 3 -> mutedStrokeColor
                    else -> trackColor
                }
            canvas.drawCircle(cx - 4.9f, 2.35f, r, paint)
            canvas.drawCircle(cx, 2.35f, r, paint)
            canvas.drawCircle(cx + 4.9f, 2.35f, r, paint)
        }

        AlphaStatusBarIcons.WIFI_STYLE_SHIELD_BARS -> {
            val cx = vw / 2f
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.15f
            paint.strokeJoin = Paint.Join.ROUND
            paint.color =
                if (lvl >= 1) withAlphaFactor(color, fgAlpha, 0.88f)
                else withAlphaFactor(color, fgAlpha, 0.48f)
            path.reset()
            path.moveTo(3.2f, 1.05f)
            path.lineTo(13.3f, 1.05f)
            path.quadTo(15.25f, 1.05f, 14.45f, 3.05f)
            path.lineTo(9.45f, 10.35f)
            path.quadTo(cx, 11.45f, 7.05f, 10.35f)
            path.lineTo(2.05f, 3.05f)
            path.quadTo(1.25f, 1.05f, 3.2f, 1.05f)
            path.close()
            canvas.drawPath(path, paint)

            paint.style = Paint.Style.FILL
            paint.color = if (lvl >= 1) color else trackColor
            canvas.drawCircle(cx, 9.0f, 0.85f, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 1.15f
            for (i in SHIELD_BAR_YS.indices) {
                paint.color = if (lvl >= i + 2) color else trackColor
                canvas.drawLine(
                    cx - SHIELD_BAR_HWS[i],
                    SHIELD_BAR_YS[i],
                    cx + SHIELD_BAR_HWS[i],
                    SHIELD_BAR_YS[i],
                    paint,
                )
            }
        }
    }

    if (showExclamation) {
        drawStatusBarExclamationCutout(canvas, vw, vh, color, holder)
    }

    canvas.restoreToCount(layerSave)
}

private fun drawStatusBarExclamationCutout(
    canvas: Canvas,
    vw: Float,
    vh: Float,
    color: Int,
    holder: AlphaSignalCanvasHolder,
) {
    val r = 0.725f
    val barH = 4.3f
    val gap = 0.95f
    val totH = barH + gap + r * 2f
    val cx = vw - 1.1f
    val dotY = vh - r

    canvas.drawCircle(cx, vh - totH / 2f, 4.3f, holder.clearPaint)

    val paint = holder.paint
    paint.style = Paint.Style.FILL
    paint.color = color
    holder.rect.set(cx - r, vh - totH, cx + r, vh - totH + barH)
    canvas.drawRoundRect(holder.rect, r, r, paint)
    canvas.drawCircle(cx, dotY, r, paint)
}

private fun withAlphaFactor(color: Int, baseAlpha: Int, factor: Float): Int {
    val a = (baseAlpha * factor).roundToInt().coerceIn(0, 255)
    return (color and 0x00FFFFFF) or (a shl 24)
}

private val CAPSULE_FAN_STARTS = floatArrayOf(0f, 3.7f, 6.6f, 8.6f)
private val CAPSULE_FAN_ENDS = floatArrayOf(2.9f, 5.8f, 8.6f, 10.3f)
private val STACKED_TIERS_YS = floatArrayOf(9.45f, 6.55f, 3.65f, 0.75f)
private val STACKED_TIERS_WS = floatArrayOf(3.1f, 6.9f, 10.8f, 14.7f)
private val STACKED_TIERS_HS = floatArrayOf(1.95f, 1.9f, 1.9f, 1.9f)
private val CORNER_RADAR_RADII = floatArrayOf(4.0f, 6.7f, 9.4f)
private val THIN_WAVES_RADII = floatArrayOf(3.7f, 6.5f, 9.3f)
private val CHEVRON_PEAK_YS = floatArrayOf(6.1f, 3.45f, 0.85f)
private val CHEVRON_DXS = floatArrayOf(3.1f, 5.2f, 7.3f)
private val CHEVRON_DYS = floatArrayOf(2.0f, 3.25f, 4.5f)
private val DOT_MATRIX_RADII = floatArrayOf(3.7f, 6.5f, 9.3f)
private val DOT_MATRIX_ANGLES =
    arrayOf(
        floatArrayOf(-124f, -90f, -56f),
        floatArrayOf(-129f, -103f, -77f, -51f),
        floatArrayOf(-132f, -111f, -90f, -69f, -48f),
    )
private val BROADCAST_RADII = floatArrayOf(3.15f, 5.25f, 7.35f)
private val HEX_ARCH_TOPS = floatArrayOf(6.4f, 3.7f, 1.0f)
private val HEX_ARCH_HALF_FLATS = floatArrayOf(1.5f, 2.8f, 4.1f)
private val HEX_ARCH_HALF_BASES = floatArrayOf(3.1f, 5.2f, 7.3f)
private val HEX_ARCH_DROPS = floatArrayOf(1.6f, 2.6f, 3.6f)
private val RIPPLE_RADII = floatArrayOf(2.55f, 3.95f, 5.35f)
private val IOS_WIFI_R_INS = floatArrayOf(3.65f, 6.30f, 8.95f)
private val IOS_WIFI_R_OUTS = floatArrayOf(5.30f, 7.95f, 10.65f)
private val SHIELD_BAR_YS = floatArrayOf(6.85f, 4.95f, 3.05f)
private val SHIELD_BAR_HWS = floatArrayOf(1.55f, 2.9f, 4.3f)
