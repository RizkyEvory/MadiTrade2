package com.maditrade.app.engine.strategy

import com.maditrade.app.domain.model.Candle
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

data class MacdResult(val macd: List<Double>, val signal: List<Double>, val histogram: List<Double>)
data class BbResult(val upper: List<Double>, val middle: List<Double>, val lower: List<Double>, val widthPct: List<Double>)

data class VolumeProfileBin(val priceLow: Double, val priceHigh: Double, val volume: Double) {
    val mid: Double get() = (priceLow + priceHigh) * 0.5
}

data class VolumeProfileResult(
    val bins: List<VolumeProfileBin>,
    val poc: Double,
    val vah: Double,
    val valPrice: Double,
    val hvnPrices: List<Double>,
    val lvnPrices: List<Double>
)

object Indicators {

    fun sma(values: List<Double>, period: Int): List<Double> {
        if (values.isEmpty() || period <= 0) return emptyList()
        val out = MutableList(values.size) { Double.NaN }
        var sum = 0.0
        for (i in values.indices) {
            sum += values[i]
            if (i >= period) sum -= values[i - period]
            if (i >= period - 1) out[i] = sum / period
        }
        return out
    }

    fun ema(values: List<Double>, period: Int): List<Double> {
        if (values.isEmpty() || period <= 0) return emptyList()
        val out = MutableList(values.size) { Double.NaN }
        val k = 2.0 / (period + 1)
        var prev = values[0]
        out[0] = prev
        for (i in 1 until values.size) {
            prev = values[i] * k + prev * (1.0 - k)
            out[i] = prev
        }
        return out
    }

    fun atr(candles: List<Candle>, period: Int = 14): List<Double> {
        if (candles.size < 2) return List(candles.size) { 0.0 }
        val tr = MutableList(candles.size) { 0.0 }
        tr[0] = candles[0].high - candles[0].low
        for (i in 1 until candles.size) {
            val h = candles[i].high
            val l = candles[i].low
            val pc = candles[i - 1].close
            tr[i] = maxOf(h - l, abs(h - pc), abs(l - pc))
        }
        val out = MutableList(candles.size) { Double.NaN }
        if (candles.size < period) return out
        var sum = 0.0
        for (i in 0 until period) sum += tr[i]
        var prev = sum / period
        out[period - 1] = prev
        for (i in period until candles.size) {
            prev = (prev * (period - 1) + tr[i]) / period
            out[i] = prev
        }
        return out
    }

    fun rsi(closes: List<Double>, period: Int = 14): List<Double> {
        val out = MutableList(closes.size) { Double.NaN }
        if (closes.size <= period) return out
        var gainSum = 0.0
        var lossSum = 0.0
        for (i in 1..period) {
            val diff = closes[i] - closes[i - 1]
            if (diff > 0) gainSum += diff else lossSum -= diff
        }
        var avgGain = gainSum / period
        var avgLoss = lossSum / period
        out[period] = if (avgLoss == 0.0) 100.0 else 100.0 - 100.0 / (1.0 + avgGain / avgLoss)
        for (i in (period + 1) until closes.size) {
            val diff = closes[i] - closes[i - 1]
            val gain = if (diff > 0) diff else 0.0
            val loss = if (diff < 0) -diff else 0.0
            avgGain = (avgGain * (period - 1) + gain) / period
            avgLoss = (avgLoss * (period - 1) + loss) / period
            out[i] = if (avgLoss == 0.0) 100.0 else 100.0 - 100.0 / (1.0 + avgGain / avgLoss)
        }
        return out
    }

    fun macd(closes: List<Double>, fast: Int = 12, slow: Int = 26, signalPeriod: Int = 9): MacdResult {
        if (closes.isEmpty()) return MacdResult(emptyList(), emptyList(), emptyList())
        val emaFast = ema(closes, fast)
        val emaSlow = ema(closes, slow)
        val line = closes.indices.map { emaFast[it] - emaSlow[it] }
        val sig = ema(line, signalPeriod)
        val hist = closes.indices.map { line[it] - sig[it] }
        return MacdResult(line, sig, hist)
    }

    fun bollingerBands(closes: List<Double>, period: Int = 20, mult: Double = 2.0): BbResult {
        val mid = sma(closes, period)
        val upper = MutableList(closes.size) { Double.NaN }
        val lower = MutableList(closes.size) { Double.NaN }
        val width = MutableList(closes.size) { Double.NaN }
        for (i in (period - 1) until closes.size) {
            val m = mid[i]
            var variance = 0.0
            for (j in (i - period + 1)..i) {
                variance += (closes[j] - m).pow(2)
            }
            val std = sqrt(variance / period)
            upper[i] = m + mult * std
            lower[i] = m - mult * std
            width[i] = if (m != 0.0) ((upper[i] - lower[i]) / m) * 100.0 else 0.0
        }
        return BbResult(upper, mid, lower, width)
    }

    fun volumeProfile(candles: List<Candle>, window: Int = 50, binCount: Int = 20): VolumeProfileResult? {
        if (candles.size < 10) return null
        val slice = candles.takeLast(window)
        val minLow = slice.minOf { it.low }
        val maxHigh = slice.maxOf { it.high }
        val span = maxHigh - minLow
        if (span <= 0) return null
        val step = span / binCount
        val volPerBin = DoubleArray(binCount)
        for (c in slice) {
            val typical = (c.high + c.low + c.close) / 3.0
            val idx = (((typical - minLow) / step).toInt()).coerceIn(0, binCount - 1)
            volPerBin[idx] += c.volume.coerceAtLeast(1.0)
        }
        val bins = (0 until binCount).map { idx ->
            VolumeProfileBin(minLow + idx * step, minLow + (idx + 1) * step, volPerBin[idx])
        }
        val pocIdx = volPerBin.indices.maxByOrNull { volPerBin[it] } ?: 0
        val totalVol = volPerBin.sum().coerceAtLeast(1.0)
        val targetVa = totalVol * 0.70
        var vaVol = volPerBin[pocIdx]
        var up = pocIdx
        var down = pocIdx
        while (vaVol < targetVa && (up < binCount - 1 || down > 0)) {
            val upVol = if (up < binCount - 1) volPerBin[up + 1] else -1.0
            val downVol = if (down > 0) volPerBin[down - 1] else -1.0
            if (upVol >= downVol && up < binCount - 1) {
                up++
                vaVol += volPerBin[up]
            } else if (down > 0) {
                down--
                vaVol += volPerBin[down]
            } else {
                break
            }
        }
        val avgBinVol = totalVol / binCount
        val hvn = bins.filter { it.volume >= avgBinVol * 1.35 }.map { it.mid }
        val lvn = bins.filter { it.volume <= avgBinVol * 0.55 }.map { it.mid }
        return VolumeProfileResult(
            bins = bins,
            poc = bins[pocIdx].mid,
            vah = bins[up].priceHigh,
            valPrice = bins[down].priceLow,
            hvnPrices = hvn,
            lvnPrices = lvn
        )
    }

    fun percentile(values: List<Double>, p: Double): Double {
        val valid = values.filter { !it.isNaN() && it.isFinite() }.sorted()
        if (valid.isEmpty()) return 0.0
        val idx = ((valid.size - 1) * (p / 100.0)).toInt().coerceIn(0, valid.size - 1)
        return valid[idx]
    }

    fun resample(candles: List<Candle>, factor: Int): List<Candle> {
        if (factor <= 1 || candles.size < factor) return candles
        return candles.chunked(factor).mapNotNull { chunk ->
            if (chunk.size < factor) null
            else Candle(
                t = chunk.first().t,
                open = chunk.first().open,
                high = chunk.maxOf { it.high },
                low = chunk.minOf { it.low },
                close = chunk.last().close,
                volume = chunk.sumOf { it.volume },
                closed = chunk.all { it.closed }
            )
        }
    }
}
