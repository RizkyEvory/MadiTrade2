package com.maditrade.app.ui.chart

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maditrade.app.data.db.SignalEntity
import com.maditrade.app.domain.model.Candle
import com.maditrade.app.domain.model.SymbolMapper
import com.maditrade.app.domain.model.Timeframe
import com.maditrade.app.engine.smc.Direction
import com.maditrade.app.engine.smc.SmcSnapshot
import com.maditrade.app.ui.theme.JetBrainsMonoFamily
import com.maditrade.app.ui.theme.MadiTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

data class ChartOverlayFlags(
    val showVolume: Boolean = true,
    val showStructure: Boolean = true,
    val showOb: Boolean = true,
    val showFvg: Boolean = true,
    val showLiquidity: Boolean = true,
    val showPd: Boolean = false,
    val showOte: Boolean = false,
    val showSessions: Boolean = false
)

/**
 * Pure Jetpack Compose Canvas candlestick chart engine — NO WebView, NO third-party chart library.
 * Supports drag scroll, pinch zoom, double-tap reset, long-press crosshair OHLC, SMC overlays,
 * Entry/SL/TP risk-reward box, last price amber pill, and close countdown.
 */
@Composable
fun CandleChart(
    symbol: String,
    tf: Timeframe,
    candles: List<Candle>,
    smc: SmcSnapshot,
    overlays: ChartOverlayFlags,
    activeSignal: SignalEntity? = null,
    timezoneId: String = "Asia/Jakarta",
    modifier: Modifier = Modifier
) {
    val c = MadiTheme.colors
    val dec = SymbolMapper.priceDecimals(symbol)
    val fmtPrice: (Double) -> String = remember(dec) { { p -> String.format(Locale.US, "%.${dec}f", p) } }

    var visibleCount by remember(symbol, tf) { mutableFloatStateOf(72f) }
    var scrollOffset by remember(symbol, tf) { mutableFloatStateOf(0f) } // candles from right edge
    var crosshairX by remember { mutableStateOf<Float?>(null) }
    var crosshairIdx by remember { mutableIntStateOf(-1) }
    var countdownText by remember { mutableStateOf("--:--") }

    val timeFmt = remember(timezoneId, tf) {
        val pattern = if (tf == Timeframe.D1 || tf == Timeframe.W1) "dd MMM" else "HH:mm"
        SimpleDateFormat(pattern, Locale.US).apply {
            timeZone = TimeZone.getTimeZone(timezoneId)
        }
    }

    LaunchedEffect(candles.lastOrNull()?.t, tf) {
        while (true) {
            val last = candles.lastOrNull()
            if (last != null) {
                val closeAt = last.t + tf.millis
                val remSec = ((closeAt - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                countdownText = String.format(Locale.US, "%02d:%02d", (remSec / 60) % 60, remSec % 60)
            }
            delay(1000L)
        }
    }

    val upColor = c.up
    val downColor = c.down
    val amberColor = c.amber
    val blueColor = c.blue
    val purpleColor = c.purple
    val cyanColor = c.cyan
    val gridColor = c.line0.copy(alpha = 0.55f)
    val text2Argb = c.text2.toArgb()
    val text1Argb = c.text1.toArgb()
    val bg0Color = c.bg0

    val labelPaint = remember(text2Argb) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = text2Argb
            textSize = 24f
            typeface = Typeface.MONOSPACE
        }
    }
    val badgePaint = remember(text1Argb) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = text1Argb
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg0Color)
            .testTag("candle_chart_canvas")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(candles.size) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (candles.isEmpty()) return@detectTransformGestures
                        if (abs(zoom - 1f) > 0.01f) {
                            visibleCount = (visibleCount / zoom).coerceIn(20f, 220f)
                        }
                        if (abs(pan.x) > 1f) {
                            val step = size.width / visibleCount.coerceAtLeast(20f)
                            scrollOffset = (scrollOffset + pan.x / step)
                                .coerceIn(0f, (candles.size - 15).coerceAtLeast(0).toFloat())
                        }
                    }
                }
                .pointerInput(candles.size) {
                    detectDragGestures(
                        onDragStart = { offset -> crosshairX = offset.x },
                        onDrag = { change, _ ->
                            if (crosshairX != null) {
                                crosshairX = change.position.x
                            }
                        },
                        onDragEnd = { crosshairX = null }
                    )
                }
                .pointerInput(candles.size) {
                    detectTapGestures(
                        onDoubleTap = {
                            scrollOffset = 0f
                            visibleCount = 72f
                            crosshairX = null
                        },
                        onLongPress = { offset -> crosshairX = offset.x },
                        onTap = { crosshairX = null }
                    )
                }
        ) {
            if (candles.isEmpty()) return@Canvas

            val rightPad = 128f
            val bottomPad = 48f
            val topPad = 24f
            val plotW = (size.width - rightPad).coerceAtLeast(100f)
            val plotH = (size.height - bottomPad - topPad).coerceAtLeast(100f)

            val showN = visibleCount.roundToInt().coerceIn(20, minOf(500, candles.size))
            val endIdx = (candles.size - scrollOffset.roundToInt()).coerceIn(showN.coerceAtMost(candles.size), candles.size)
            val startIdx = (endIdx - showN).coerceAtLeast(0)
            val slice = candles.subList(startIdx, endIdx)
            if (slice.isEmpty()) return@Canvas

            val rawMin = slice.minOf { it.low }
            val rawMax = slice.maxOf { it.high }
            val span = (rawMax - rawMin).coerceAtLeast(1e-6)
            val minPrice = rawMin - span * 0.10
            val maxPrice = rawMax + span * 0.10
            val priceRange = maxPrice - minPrice
            val maxVol = slice.maxOf { it.volume }.coerceAtLeast(1.0)

            fun xOf(localIdx: Int): Float = (localIdx + 0.5f) * (plotW / slice.size)
            fun yOf(price: Double): Float = topPad + ((maxPrice - price) / priceRange).toFloat() * plotH

            // Horizontal price grid + right axis
            val gridSteps = 5
            for (g in 0..gridSteps) {
                val frac = g.toFloat() / gridSteps
                val y = topPad + frac * plotH
                val price = maxPrice - frac * priceRange
                drawLine(gridColor, Offset(0f, y), Offset(plotW, y), strokeWidth = 1f)
                drawContext.canvas.nativeCanvas.drawText(fmtPrice(price), plotW + 10f, y + 8f, labelPaint)
            }

            // Sessions overlay (London/NY vertical shading based on UTC hour)
            if (overlays.showSessions) {
                val cal = java.util.Calendar.getInstance(TimeZone.getTimeZone("UTC"))
                val barW = plotW / slice.size
                slice.forEachIndexed { idx, cd ->
                    cal.timeInMillis = cd.t
                    val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
                    val sessColor = when (hour) {
                        in 7..12 -> blueColor.copy(alpha = 0.05f)
                        in 13..20 -> amberColor.copy(alpha = 0.06f)
                        else -> null
                    }
                    if (sessColor != null) {
                        drawRect(sessColor, Offset(idx * barW, topPad), Size(barW + 0.5f, plotH))
                    }
                }
            }

            // Premium / Discount shading
            if (overlays.showPd) {
                smc.premiumDiscount?.let { pd ->
                    val eqY = yOf(pd.equilibrium)
                    val hiY = yOf(pd.rangeHigh).coerceIn(topPad, topPad + plotH)
                    val loY = yOf(pd.rangeLow).coerceIn(topPad, topPad + plotH)
                    if (eqY > hiY) {
                        drawRect(downColor.copy(alpha = 0.07f), Offset(0f, hiY), Size(plotW, eqY - hiY))
                    }
                    if (loY > eqY) {
                        drawRect(upColor.copy(alpha = 0.07f), Offset(0f, eqY), Size(plotW, loY - eqY))
                    }
                    drawLine(
                        amberColor.copy(alpha = 0.45f),
                        Offset(0f, eqY),
                        Offset(plotW, eqY),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                    )
                }
            }

            // OTE zone (0.618 - 0.786)
            if (overlays.showOte) {
                smc.ote?.let { ote ->
                    val tY = yOf(ote.top).coerceIn(topPad, topPad + plotH)
                    val bY = yOf(ote.bottom).coerceIn(topPad, topPad + plotH)
                    drawRect(purpleColor.copy(alpha = 0.12f), Offset(0f, tY), Size(plotW, (bY - tY).coerceAtLeast(2f)))
                    drawLine(purpleColor.copy(alpha = 0.6f), Offset(0f, yOf(ote.fib705)), Offset(plotW, yOf(ote.fib705)), 1.5f)
                }
            }

            // Order Blocks overlay
            if (overlays.showOb) {
                smc.orderBlocks.filter { !it.mitigated }.forEach { ob ->
                    val localStart = (ob.index - startIdx).coerceAtLeast(0)
                    if (ob.index < endIdx) {
                        val sx = xOf(localStart)
                        val tY = yOf(ob.top).coerceIn(topPad, topPad + plotH)
                        val bY = yOf(ob.bottom).coerceIn(topPad, topPad + plotH)
                        val obColor = if (ob.direction == Direction.BULLISH) upColor else downColor
                        drawRect(obColor.copy(alpha = 0.14f), Offset(sx, tY), Size(plotW - sx, (bY - tY).coerceAtLeast(3f)))
                        drawRect(obColor.copy(alpha = 0.45f), Offset(sx, tY), Size(plotW - sx, (bY - tY).coerceAtLeast(3f)), style = Stroke(1f))
                    }
                }
            }

            // FVG overlay
            if (overlays.showFvg) {
                smc.fvgs.filter { !it.filled }.forEach { fvg ->
                    if (fvg.index in startIdx until endIdx) {
                        val sx = xOf(fvg.index - startIdx)
                        val tY = yOf(fvg.top).coerceIn(topPad, topPad + plotH)
                        val bY = yOf(fvg.bottom).coerceIn(topPad, topPad + plotH)
                        val fvgColor = if (fvg.direction == Direction.BULLISH) cyanColor else amberColor
                        drawRect(fvgColor.copy(alpha = 0.11f), Offset(sx, tY), Size(plotW - sx, (bY - tY).coerceAtLeast(2f)))
                    }
                }
            }

            // Liquidity levels overlay
            if (overlays.showLiquidity) {
                smc.liquidity.forEach { liq ->
                    val y = yOf(liq.price)
                    if (y in topPad..(topPad + plotH)) {
                        val sx = xOf((liq.startIndex - startIdx).coerceAtLeast(0))
                        drawLine(
                            amberColor.copy(alpha = if (liq.swept) 0.35f else 0.72f),
                            Offset(sx, y),
                            Offset(plotW, y),
                            strokeWidth = 1.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                        )
                        drawContext.canvas.nativeCanvas.drawText(liq.label, sx + 4f, y - 4f, labelPaint)
                    }
                }
            }

            // Volume histogram
            val barSpacing = plotW / slice.size
            val bodyW = (barSpacing * 0.68f).coerceIn(2f, 22f)
            if (overlays.showVolume) {
                val volZoneH = plotH * 0.20f
                slice.forEachIndexed { idx, cd ->
                    val vH = ((cd.volume / maxVol) * volZoneH).toFloat()
                    val vColor = (if (cd.close >= cd.open) upColor else downColor).copy(alpha = 0.26f)
                    val cx = xOf(idx)
                    drawRect(vColor, Offset(cx - bodyW / 2f, topPad + plotH - vH), Size(bodyW, vH))
                }
            }

            // Candlesticks (wick + body)
            slice.forEachIndexed { idx, cd ->
                val cx = xOf(idx)
                val isUp = cd.close >= cd.open
                val col = if (isUp) upColor else downColor
                val yHigh = yOf(cd.high)
                val yLow = yOf(cd.low)
                val yOpen = yOf(cd.open)
                val yClose = yOf(cd.close)
                drawLine(col, Offset(cx, yHigh), Offset(cx, yLow), strokeWidth = 1.8f)
                val topY = minOf(yOpen, yClose)
                val h = abs(yClose - yOpen).coerceAtLeast(2f)
                drawRect(col, Offset(cx - bodyW / 2f, topY), Size(bodyW, h))
            }

            // Structure HH/HL/LH/LL + BOS/CHoCH labels
            if (overlays.showStructure) {
                smc.breaks.filter { it.index in startIdx until endIdx }.takeLast(8).forEach { brk ->
                    val fromLocal = (brk.fromIndex - startIdx).coerceAtLeast(0)
                    val toLocal = brk.index - startIdx
                    val y = yOf(brk.price)
                    val bCol = if (brk.direction == Direction.BULLISH) upColor else downColor
                    drawLine(
                        bCol,
                        Offset(xOf(fromLocal), y),
                        Offset(xOf(toLocal), y),
                        strokeWidth = 2f,
                        pathEffect = if (brk.isChoch) PathEffect.dashPathEffect(floatArrayOf(5f, 4f)) else null
                    )
                    drawContext.canvas.nativeCanvas.drawText(
                        if (brk.isChoch) "CHoCH" else "BOS",
                        (xOf(fromLocal) + xOf(toLocal)) * 0.5f - 18f,
                        y - 6f,
                        badgePaint.apply { color = bCol.toArgb() }
                    )
                }
            }

            // Active signal Entry / SL / TP risk-reward box
            activeSignal?.let { sig ->
                val yEntry = yOf(sig.entry).coerceIn(topPad, topPad + plotH)
                val ySl = yOf(sig.sl).coerceIn(topPad, topPad + plotH)
                val yTp = yOf(sig.tp2).coerceIn(topPad, topPad + plotH)
                val boxStart = plotW * 0.62f
                drawRect(
                    upColor.copy(alpha = 0.14f),
                    Offset(boxStart, minOf(yEntry, yTp)),
                    Size(plotW - boxStart, abs(yTp - yEntry).coerceAtLeast(2f))
                )
                drawRect(
                    downColor.copy(alpha = 0.16f),
                    Offset(boxStart, minOf(yEntry, ySl)),
                    Size(plotW - boxStart, abs(ySl - yEntry).coerceAtLeast(2f))
                )
                drawLine(amberColor, Offset(boxStart, yEntry), Offset(plotW, yEntry), 2f)
                drawContext.canvas.nativeCanvas.drawText(
                    "R:R 1:${String.format(Locale.US, "%.1f", sig.rr)}",
                    boxStart + 8f,
                    yEntry - 8f,
                    badgePaint.apply { color = amberColor.toArgb() }
                )
            }

            // Time axis labels
            val tickEvery = (slice.size / 4).coerceAtLeast(1)
            for (idx in slice.indices step tickEvery) {
                val cx = xOf(idx)
                val ts = timeFmt.format(Date(slice[idx].t))
                drawContext.canvas.nativeCanvas.drawText(ts, (cx - 24f).coerceIn(4f, plotW - 64f), size.height - 12f, labelPaint)
            }

            // Last price line + amber pill
            val last = candles.last()
            val lastY = yOf(last.close).coerceIn(topPad, topPad + plotH)
            drawLine(
                amberColor.copy(alpha = 0.8f),
                Offset(0f, lastY),
                Offset(plotW, lastY),
                strokeWidth = 1.4f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))
            )
            drawRoundRect(
                color = amberColor,
                topLeft = Offset(plotW + 2f, lastY - 18f),
                size = Size(rightPad - 6f, 36f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
            )
            drawContext.canvas.nativeCanvas.drawText(
                fmtPrice(last.close),
                plotW + 10f,
                lastY + 6f,
                badgePaint.apply { color = bg0Color.toArgb() }
            )

            // Crosshair
            val cxTap = crosshairX
            if (cxTap != null && cxTap in 0f..plotW) {
                val localIdx = ((cxTap / plotW) * slice.size).toInt().coerceIn(0, slice.lastIndex)
                crosshairIdx = startIdx + localIdx
                val snapX = xOf(localIdx)
                val snapY = yOf(slice[localIdx].close).coerceIn(topPad, topPad + plotH)
                drawLine(c.text2.copy(alpha = 0.7f), Offset(snapX, topPad), Offset(snapX, topPad + plotH), 1.2f)
                drawLine(c.text2.copy(alpha = 0.7f), Offset(0f, snapY), Offset(plotW, snapY), 1.2f)
                drawCircle(amberColor, radius = 5f, center = Offset(snapX, snapY))
            }
        }

        // Top-left OHLC & Countdown HUD
        val hovered = if (crosshairX != null && crosshairIdx in candles.indices) candles[crosshairIdx] else candles.lastOrNull()
        if (hovered != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(c.bg1.copy(alpha = 0.86f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HudOhlc("O", fmtPrice(hovered.open), c.text1)
                HudOhlc("H", fmtPrice(hovered.high), c.up)
                HudOhlc("L", fmtPrice(hovered.low), c.down)
                HudOhlc("C", fmtPrice(hovered.close), if (hovered.close >= hovered.open) c.up else c.down)
                Text(
                    "⏱ $countdownText",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = c.amber
                )
            }
        }
    }
}

@Composable
private fun HudOhlc(label: String, valText: String, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = MadiTheme.colors.text3)
        Text(valText, fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = color)
    }
}
