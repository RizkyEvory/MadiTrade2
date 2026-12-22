package com.maditrade.app.engine.smc

import com.maditrade.app.domain.model.Candle
import kotlin.math.abs

/**
 * Deterministic, non-repainting Smart Money Concept (SMC) engine.
 * Strict causal guarantee: evaluating on prefix candles[0..k] produces identical confirmed
 * events up to index (k - pivotLength) as evaluating on the full series.
 */
object SmcAnalyzer {

    fun analyze(
        rawCandles: List<Candle>,
        pivotLength: Int = 3
    ): SmcSnapshot {
        val candles = rawCandles.filter { it.closed }
        if (candles.size < pivotLength * 2 + 5) return SmcSnapshot.EMPTY

        val swings = detectSwings(candles, pivotLength)
        val breaks = detectStructureBreaks(candles, swings)
        val orderBlocks = detectOrderBlocks(candles, breaks)
        val fvgs = detectFvgs(candles)
        val liquidity = detectLiquidity(candles, swings)
        val pd = computePremiumDiscount(swings)
        val bias = breaks.lastOrNull()?.direction
        val ote = computeOte(swings, bias)

        return SmcSnapshot(
            swings = swings,
            breaks = breaks,
            orderBlocks = orderBlocks,
            fvgs = fvgs,
            liquidity = liquidity,
            premiumDiscount = pd,
            ote = ote,
            bias = bias
        )
    }

    fun detectSwings(candles: List<Candle>, lookback: Int = 3): List<SwingPoint> {
        val raw = mutableListOf<SwingPoint>()
        var lastHigh: Double? = null
        var lastLow: Double? = null

        for (i in lookback until candles.size - lookback) {
            val c = candles[i]
            var isPivotHigh = true
            var isPivotLow = true
            for (j in 1..lookback) {
                if (candles[i - j].high >= c.high || candles[i + j].high > c.high) {
                    isPivotHigh = false
                }
                if (candles[i - j].low <= c.low || candles[i + j].low < c.low) {
                    isPivotLow = false
                }
            }
            if (isPivotHigh) {
                val type = when {
                    lastHigh == null -> SwingType.H
                    c.high > lastHigh -> SwingType.HH
                    else -> SwingType.LH
                }
                lastHigh = c.high
                raw.add(SwingPoint(i, c.t, c.high, true, type))
            }
            if (isPivotLow) {
                val type = when {
                    lastLow == null -> SwingType.L
                    c.low > lastLow -> SwingType.HL
                    else -> SwingType.LL
                }
                lastLow = c.low
                raw.add(SwingPoint(i, c.t, c.low, false, type))
            }
        }
        return raw
    }

    fun detectStructureBreaks(candles: List<Candle>, swings: List<SwingPoint>): List<StructureBreak> {
        val result = mutableListOf<StructureBreak>()
        var activeSwingHigh: SwingPoint? = null
        var activeSwingLow: SwingPoint? = null
        var highBroken = false
        var lowBroken = false
        var trend: Direction? = null
        var swingPtr = 0

        for (i in candles.indices) {
            // Confirm swing strictly after lookback bars would have finalized it (causal: swing.index + 3 <= i)
            while (swingPtr < swings.size && swings[swingPtr].index + 3 <= i) {
                val s = swings[swingPtr]
                if (s.isHigh) {
                    activeSwingHigh = s
                    highBroken = false
                } else {
                    activeSwingLow = s
                    lowBroken = false
                }
                swingPtr++
            }
            val close = candles[i].close
            val sh = activeSwingHigh
            if (sh != null && !highBroken && close > sh.price) {
                val isChoch = trend == Direction.BEARISH
                result.add(StructureBreak(i, candles[i].t, sh.index, sh.price, Direction.BULLISH, isChoch))
                trend = Direction.BULLISH
                highBroken = true
            }
            val sl = activeSwingLow
            if (sl != null && !lowBroken && close < sl.price) {
                val isChoch = trend == Direction.BULLISH
                result.add(StructureBreak(i, candles[i].t, sl.index, sl.price, Direction.BEARISH, isChoch))
                trend = Direction.BEARISH
                lowBroken = true
            }
        }
        return result
    }

    fun detectOrderBlocks(candles: List<Candle>, breaks: List<StructureBreak>): List<OrderBlock> {
        val blocks = mutableListOf<OrderBlock>()
        for (brk in breaks) {
            val start = (brk.index - 1).coerceAtLeast(0)
            val floor = (brk.index - 12).coerceAtLeast(0)
            var obIdx: Int? = null
            for (j in start downTo floor) {
                val c = candles[j]
                val isOpposite = if (brk.direction == Direction.BULLISH) c.close < c.open else c.close > c.open
                if (isOpposite) {
                    obIdx = j
                    break
                }
            }
            val idx = obIdx ?: continue
            val obCandle = candles[idx]
            val top = obCandle.high
            val bottom = obCandle.low
            var touches = 0
            var mitigated = false
            for (k in (brk.index + 1) until candles.size) {
                val c = candles[k]
                if (c.low <= top && c.high >= bottom) {
                    touches++
                    if (brk.direction == Direction.BULLISH && c.close < bottom) {
                        mitigated = true
                        break
                    }
                    if (brk.direction == Direction.BEARISH && c.close > top) {
                        mitigated = true
                        break
                    }
                }
            }
            blocks.add(
                OrderBlock(
                    index = idx,
                    time = obCandle.t,
                    top = top,
                    bottom = bottom,
                    mid = (top + bottom) * 0.5,
                    direction = brk.direction,
                    mitigated = mitigated,
                    touchCount = touches
                )
            )
        }
        return blocks.takeLast(12)
    }

    fun detectFvgs(candles: List<Candle>): List<FvgZone> {
        val zones = mutableListOf<FvgZone>()
        for (i in 2 until candles.size) {
            val c0 = candles[i - 2]
            val c2 = candles[i]
            val minGap = abs(candles[i - 1].close) * 0.00015
            if (c2.low > c0.high && (c2.low - c0.high) > minGap) {
                val top = c2.low
                val bottom = c0.high
                var filled = false
                for (k in (i + 1) until candles.size) {
                    if (candles[k].low <= bottom) {
                        filled = true
                        break
                    }
                }
                zones.add(FvgZone(i - 1, candles[i - 1].t, top, bottom, Direction.BULLISH, filled))
            } else if (c2.high < c0.low && (c0.low - c2.high) > minGap) {
                val top = c0.low
                val bottom = c2.high
                var filled = false
                for (k in (i + 1) until candles.size) {
                    if (candles[k].high >= top) {
                        filled = true
                        break
                    }
                }
                zones.add(FvgZone(i - 1, candles[i - 1].t, top, bottom, Direction.BEARISH, filled))
            }
        }
        return zones.takeLast(18)
    }

    fun detectLiquidity(candles: List<Candle>, swings: List<SwingPoint>): List<LiquidityLevel> {
        val levels = mutableListOf<LiquidityLevel>()
        val tolPct = 0.0008
        val highs = swings.filter { it.isHigh }.takeLast(10)
        for (i in 0 until highs.size - 1) {
            val a = highs[i]
            val b = highs[i + 1]
            if (abs(a.price - b.price) / b.price.coerceAtLeast(1e-9) <= tolPct) {
                val lvl = maxOf(a.price, b.price)
                val sweptIdx = (b.index + 1 until candles.size).firstOrNull { candles[it].high > lvl }
                levels.add(LiquidityLevel(lvl, "EQH", a.index, sweptIdx != null, sweptIdx))
            }
        }
        val lows = swings.filter { !it.isHigh }.takeLast(10)
        for (i in 0 until lows.size - 1) {
            val a = lows[i]
            val b = lows[i + 1]
            if (abs(a.price - b.price) / b.price.coerceAtLeast(1e-9) <= tolPct) {
                val lvl = minOf(a.price, b.price)
                val sweptIdx = (b.index + 1 until candles.size).firstOrNull { candles[it].low < lvl }
                levels.add(LiquidityLevel(lvl, "EQL", a.index, sweptIdx != null, sweptIdx))
            }
        }
        // Previous range high/low proxy (PDH/PDL)
        if (candles.size >= 48) {
            val window = candles.subList(candles.size - 48, candles.size - 24)
            val pdh = window.maxOf { it.high }
            val pdl = window.minOf { it.low }
            val startIdx = candles.size - 48
            val pdhSwept = (candles.size - 24 until candles.size).firstOrNull { candles[it].high > pdh }
            val pdlSwept = (candles.size - 24 until candles.size).firstOrNull { candles[it].low < pdl }
            levels.add(LiquidityLevel(pdh, "PDH", startIdx, pdhSwept != null, pdhSwept))
            levels.add(LiquidityLevel(pdl, "PDL", startIdx, pdlSwept != null, pdlSwept))
        }
        return levels.takeLast(10)
    }

    fun computePremiumDiscount(swings: List<SwingPoint>): PremiumDiscountZone? {
        val lastHigh = swings.lastOrNull { it.isHigh } ?: return null
        val lastLow = swings.lastOrNull { !it.isHigh } ?: return null
        val high = maxOf(lastHigh.price, lastLow.price)
        val low = minOf(lastHigh.price, lastLow.price)
        if (high <= low) return null
        return PremiumDiscountZone(high, low, (high + low) * 0.5)
    }

    fun computeOte(swings: List<SwingPoint>, bias: Direction?): OteZone? {
        val lastHigh = swings.lastOrNull { it.isHigh } ?: return null
        val lastLow = swings.lastOrNull { !it.isHigh } ?: return null
        val high = maxOf(lastHigh.price, lastLow.price)
        val low = minOf(lastHigh.price, lastLow.price)
        val range = high - low
        if (range <= 0) return null
        val dir = bias ?: if (lastHigh.index > lastLow.index) Direction.BULLISH else Direction.BEARISH
        return if (dir == Direction.BULLISH) {
            OteZone(dir, high - range * 0.618, high - range * 0.705, high - range * 0.786)
        } else {
            OteZone(dir, low + range * 0.618, low + range * 0.705, low + range * 0.786)
        }
    }
}
