package com.maditrade.app.engine.strategy

import com.maditrade.app.domain.model.Candle
import com.maditrade.app.domain.model.Timeframe
import com.maditrade.app.engine.smc.Direction
import com.maditrade.app.engine.smc.SmcSnapshot
import kotlin.math.abs

private fun buildSignal(
    symbol: String,
    tf: Timeframe,
    strategyId: StrategyId,
    direction: SignalDirection,
    entry: Double,
    sl: Double,
    model: String,
    checklist: List<ChecklistItem>,
    candleIndex: Int,
    candleTime: Long
): GeneratedSignal? {
    val risk = abs(entry - sl)
    if (risk <= 1e-9) return null
    val score = checklist.filter { it.passed }.sumOf { it.points }.coerceIn(0, 100)
    val grade = SignalGrade.fromScore(score) ?: return null
    val mult = if (direction == SignalDirection.LONG) 1.0 else -1.0
    val tp1 = entry + mult * risk * 1.5
    val tp2 = entry + mult * risk * 2.5
    val tp3 = entry + mult * risk * 3.8
    return GeneratedSignal(
        symbol = symbol,
        tf = tf.code,
        strategy = strategyId,
        direction = direction,
        entry = entry,
        sl = sl,
        tp1 = tp1,
        tp2 = tp2,
        tp3 = tp3,
        rr = 2.5,
        score = score,
        grade = grade,
        model = model,
        checklist = checklist,
        candleIndex = candleIndex,
        candleTime = candleTime
    )
}

/** 1. SMC (Smart Money Concept) */
class SmcStrategy : TradingStrategy {
    override val blueprint = StrategyBlueprint(
        id = StrategyId.SMC,
        edgeDefinition = "Likuiditas yang tersapu lalu diikuti perubahan struktur (CHoCH/BOS) memberi ketidakseimbangan orderflow yang sering diretest di zona OB/FVG.",
        entryQualification = "Bias struktur terkonfirmasi + harga menyentuh OB/FVG unmitigated di Premium (short) atau Discount (long) + rejection close searah.",
        entryRejection = "Candle close menembus penuh batas distal Order Block (mitigated) atau jarak ke likuiditas berlawanan kurang dari 1.8R.",
        cooldownBars = 8,
        resetLogic = "Reset setelah terbentuk swing high/low terkonfirmasi baru dan struktur berikutnya melakukan break."
    )

    override fun evaluate(symbol: String, tf: Timeframe, candles: List<Candle>, smc: SmcSnapshot, lastSignalBarIndex: Int?): GeneratedSignal? {
        val idx = candles.lastIndex
        if (lastSignalBarIndex != null && idx - lastSignalBarIndex < blueprint.cooldownBars) return null
        val bias = smc.bias ?: return null
        val last = candles.last()
        val atr = Indicators.atr(candles, 14).lastOrNull { !it.isNaN() } ?: return null
        val pd = smc.premiumDiscount
        val inLong = bias == Direction.BULLISH

        val activeOb = smc.orderBlocks.lastOrNull { it.direction == bias && !it.mitigated }
        val activeFvg = smc.fvgs.lastOrNull { it.direction == bias && !it.filled }
        val sweptLiq = smc.liquidity.any { it.swept && (it.sweptIndex ?: 0) >= idx - 18 }
        val hasChoch = smc.breaks.takeLast(3).any { it.isChoch && it.direction == bias }
        val pdOk = if (pd == null) false else if (inLong) pd.isDiscount(last.close) else pd.isPremium(last.close)
        val touchPoi = (activeOb != null && last.low <= activeOb.top * 1.001 && last.high >= activeOb.bottom * 0.999) ||
            (activeFvg != null && last.low <= activeFvg.top && last.high >= activeFvg.bottom)
        val rejectCandle = if (inLong) last.close > last.open else last.close < last.open

        // Rejection: OB breached distantly
        if (activeOb != null && inLong && last.close < activeOb.bottom) return null
        if (activeOb != null && !inLong && last.close > activeOb.top) return null

        val checks = listOf(
            ChecklistItem("Struktur BOS/CHoCH searah (${if (inLong) "Bullish" else "Bearish"})", true, 22),
            ChecklistItem("Sapuan likuiditas EQH/EQL/PDH/PDL", sweptLiq, 20),
            ChecklistItem("Perubahan karakter (CHoCH) terdeteksi", hasChoch, 16),
            ChecklistItem("POI Order Block / FVG aktif disentuh", touchPoi || activeOb != null, 20),
            ChecklistItem("Zona ${if (inLong) "Discount (<50%)" else "Premium (>50%)"}", pdOk, 12),
            ChecklistItem("Candle konfirmasi rejection close", rejectCandle, 10)
        )
        val model = when {
            sweptLiq && hasChoch -> "Sapuan + CHoCH + POI"
            else -> "BOS searah bias"
        }
        val sl = if (inLong) {
            minOf(activeOb?.bottom ?: (last.low - atr * 1.2), last.low - atr * 0.4)
        } else {
            maxOf(activeOb?.top ?: (last.high + atr * 1.2), last.high + atr * 0.4)
        }
        return buildSignal(
            symbol, tf, blueprint.id,
            if (inLong) SignalDirection.LONG else SignalDirection.SHORT,
            last.close, sl, model, checks, idx, last.t
        )
    }
}

/** 2. Wyckoff Phase */
class WyckoffStrategy : TradingStrategy {
    override val blueprint = StrategyBlueprint(
        id = StrategyId.WYCKOFF,
        edgeDefinition = "Spring/Upthrust menembus batas trading range dengan penolakan cepat dan konfirmasi volume menunjukkan absorpsi institusi.",
        entryQualification = "Range 35 bar terbentuk, wick menembus support (spring) atau resistance (upthrust) lalu close kembali di dalam range + volume > 115% SMA20.",
        entryRejection = "Dua candle close berturut-turut bertahan di luar batas range (breakdown/breakout riil, bukan trap).",
        cooldownBars = 10,
        resetLogic = "Reset hanya saat harga membentuk rentang trading baru minimal 1.5x ATR setelah markup/markdown."
    )

    override fun evaluate(symbol: String, tf: Timeframe, candles: List<Candle>, smc: SmcSnapshot, lastSignalBarIndex: Int?): GeneratedSignal? {
        val idx = candles.lastIndex
        if (idx < 45 || (lastSignalBarIndex != null && idx - lastSignalBarIndex < blueprint.cooldownBars)) return null
        val rangeWindow = candles.subList(idx - 38, idx - 2)
        val rangeHigh = rangeWindow.maxOf { it.high }
        val rangeLow = rangeWindow.minOf { it.low }
        val rangeMid = (rangeHigh + rangeLow) * 0.5
        val atr = Indicators.atr(candles, 14).lastOrNull { !it.isNaN() } ?: return null
        val last = candles.last()
        val prev = candles[idx - 1]
        val avgVol = candles.subList(idx - 20, idx).map { it.volume }.average().coerceAtLeast(1.0)
        val volConfirm = last.volume >= avgVol * 1.15
        val isCompactRange = (rangeHigh - rangeLow) <= atr * 8.5

        val spring = (prev.low < rangeLow || last.low < rangeLow) && last.close > rangeLow && prev.close >= rangeLow - atr * 0.6
        val upthrust = (prev.high > rangeHigh || last.high > rangeHigh) && last.close < rangeHigh && prev.close <= rangeHigh + atr * 0.6
        if (!spring && !upthrust) return null

        // Rejection: 2 consecutive closes outside range
        if (spring && prev.close < rangeLow && last.close < rangeLow) return null
        if (upthrust && prev.close > rangeHigh && last.close > rangeHigh) return null

        val isLong = spring
        val checks = listOf(
            ChecklistItem(if (isLong) "Spring di bawah support range" else "Upthrust di atas resistance range", true, 30),
            ChecklistItem("Close kembali masuk ke dalam trading range", true, 22),
            ChecklistItem("Volume konfirmasi >= 115% rata-rata 20 bar", volConfirm, 20),
            ChecklistItem("Rentang akumulasi/distribusi proporsional (<=8.5 ATR)", isCompactRange, 15),
            ChecklistItem("Harga berada di separuh ${if (isLong) "bawah" else "atas"} range", if (isLong) last.close <= rangeMid else last.close >= rangeMid, 13)
        )
        val sl = if (isLong) minOf(last.low, prev.low) - atr * 0.35 else maxOf(last.high, prev.high) + atr * 0.35
        return buildSignal(
            symbol, tf, blueprint.id,
            if (isLong) SignalDirection.LONG else SignalDirection.SHORT,
            last.close, sl, if (isLong) "Spring (Akumulasi)" else "Upthrust (Distribusi)", checks, idx, last.t
        )
    }
}

/** 3. Supply & Demand Zones */
class SupplyDemandStrategy : TradingStrategy {
    override val blueprint = StrategyBlueprint(
        id = StrategyId.SUPPLY_DEMAND,
        edgeDefinition = "Zona base kecil yang diikuti candle impulsif besar (>1.8x ATR) menyimpan sisa order belum terisi saat retest pertama/kedua.",
        entryQualification = "Zona fresh/retest-1/retest-2 terdeteksi, harga menguji titik CE (50% zona) dan membentuk rejection wick >= 35% range candle.",
        entryRejection = "Zona telah diretest lebih dari 2 kali atau body candle menutup melewati batas distal zona.",
        cooldownBars = 7,
        resetLogic = "Reset setelah zona ditembus penuh atau impuls baru menciptakan base berbeda."
    )

    override fun evaluate(symbol: String, tf: Timeframe, candles: List<Candle>, smc: SmcSnapshot, lastSignalBarIndex: Int?): GeneratedSignal? {
        val idx = candles.lastIndex
        if (idx < 30 || (lastSignalBarIndex != null && idx - lastSignalBarIndex < blueprint.cooldownBars)) return null
        val atr = Indicators.atr(candles, 14).lastOrNull { !it.isNaN() } ?: return null
        val last = candles.last()

        var bestZone: Pair<Boolean, Triple<Double, Double, Int>>? = null // isDemand, (top, bottom, touches)
        for (j in (idx - 25) until (idx - 3)) {
            val base = candles[j]
            val imp = candles[j + 1]
            val impBody = abs(imp.close - imp.open)
            val baseBody = abs(base.close - base.open)
            if (impBody < atr * 1.6 || baseBody > impBody * 0.65) continue
            val isDemand = imp.close > imp.open
            val top = maxOf(base.high, base.open, base.close)
            val bottom = minOf(base.low, base.open, base.close)
            var touches = 0
            var broken = false
            for (k in (j + 2) until idx) {
                val c = candles[k]
                if (isDemand && c.close < bottom) { broken = true; break }
                if (!isDemand && c.close > top) { broken = true; break }
                if (c.low <= top && c.high >= bottom) touches++
            }
            if (!broken && touches <= 2 && last.low <= top && last.high >= bottom) {
                bestZone = isDemand to Triple(top, bottom, touches)
            }
        }
        val (isLong, info) = bestZone ?: return null
        val (top, bottom, touches) = info
        val ce = (top + bottom) * 0.5
        val candleRange = (last.high - last.low).coerceAtLeast(1e-9)
        val wickPct = if (isLong) (minOf(last.open, last.close) - last.low) / candleRange else (last.high - maxOf(last.open, last.close)) / candleRange
        val hasRejection = wickPct >= 0.30
        val nearCe = abs(last.close - ce) <= (top - bottom) * 0.8 + atr * 0.3
        val gradeLabel = when (touches) { 0 -> "Fresh"; 1 -> "Retest-1"; else -> "Retest-2" }

        val checks = listOf(
            ChecklistItem("Zona ${if (isLong) "Demand" else "Supply"} impulsif (>1.6 ATR)", true, 26),
            ChecklistItem("Grade zona valid ($gradeLabel)", touches <= 2, 22),
            ChecklistItem("Uji titik tengah CE zona", nearCe, 18),
            ChecklistItem("Wick rejection >= 30%", hasRejection, 20),
            ChecklistItem("Close searah pantulan zona", if (isLong) last.close >= last.open else last.close <= last.open, 14)
        )
        val sl = if (isLong) bottom - atr * 0.3 else top + atr * 0.3
        return buildSignal(
            symbol, tf, blueprint.id,
            if (isLong) SignalDirection.LONG else SignalDirection.SHORT,
            last.close, sl, "$gradeLabel CE Rejection", checks, idx, last.t
        )
    }
}

/** 4. Volume Profile */
class VolumeProfileStrategy : TradingStrategy {
    override val blueprint = StrategyBlueprint(
        id = StrategyId.VOLUME_PROFILE,
        edgeDefinition = "Harga di area LVN cenderung cepat kembali ke POC (reversion), sedangkan breakout melewati VAH/VAL dengan volume tinggi memulai distribusi baru.",
        entryQualification = "Volume profile 20 bin (50 candle): close kembali dari luar VAH/VAL menuju POC (reversion) atau breakout POC + volume > 125% avg.",
        entryRejection = "Harga terjebak di rentang sempit POC (±0.25 ATR) tanpa ekspansi volume.",
        cooldownBars = 6,
        resetLogic = "Reset saat POC bergeser lebih dari 1.0 ATR dari POC sinyal sebelumnya."
    )

    override fun evaluate(symbol: String, tf: Timeframe, candles: List<Candle>, smc: SmcSnapshot, lastSignalBarIndex: Int?): GeneratedSignal? {
        val idx = candles.lastIndex
        if (idx < 50 || (lastSignalBarIndex != null && idx - lastSignalBarIndex < blueprint.cooldownBars)) return null
        val vp = Indicators.volumeProfile(candles, 50, 20) ?: return null
        val atr = Indicators.atr(candles, 14).lastOrNull { !it.isNaN() } ?: return null
        val last = candles.last()
        val prev = candles[idx - 1]
        val avgVol = candles.subList(idx - 20, idx).map { it.volume }.average().coerceAtLeast(1.0)
        val volExpansion = last.volume >= avgVol * 1.25

        // Rejection: chop right on POC
        if (abs(last.close - vp.poc) < atr * 0.2 && !volExpansion) return null

        val lvnLong = last.close <= vp.valPrice + atr * 0.4 && last.close > last.open
        val lvnShort = last.close >= vp.vah - atr * 0.4 && last.close < last.open
        val breakLong = prev.close <= vp.poc && last.close > vp.poc && volExpansion
        val breakShort = prev.close >= vp.poc && last.close < vp.poc && volExpansion
        if (!lvnLong && !lvnShort && !breakLong && !breakShort) return null

        val isLong = lvnLong || breakLong
        val model = if (breakLong || breakShort) "Breakout POC + Vol" else "Reversion LVN→POC"
        val nearLvn = vp.lvnPrices.any { abs(last.close - it) <= atr * 0.8 }
        val checks = listOf(
            ChecklistItem("Profil Volume 20-bin / 50 candle terbentuk", true, 22),
            ChecklistItem("Skenario: $model", true, 26),
            ChecklistItem("Konfirmasi volume > 125% rata-rata", volExpansion, 22),
            ChecklistItem("Dekat area LVN/Value Area ekstrem", nearLvn || lvnLong || lvnShort, 16),
            ChecklistItem("Close searah momentum profil", if (isLong) last.close > last.open else last.close < last.open, 14)
        )
        val sl = if (isLong) last.low - atr * 1.1 else last.high + atr * 1.1
        return buildSignal(
            symbol, tf, blueprint.id,
            if (isLong) SignalDirection.LONG else SignalDirection.SHORT,
            last.close, sl, model, checks, idx, last.t
        )
    }
}

/** 5. Momentum Divergence */
class MomentumDivergenceStrategy : TradingStrategy {
    override val blueprint = StrategyBlueprint(
        id = StrategyId.MOMENTUM,
        edgeDefinition = "Divergensi RSI(14) dan histogram MACD di area ekstrem Premium/Discount menandakan pelemahan dorongan harga sebelum koreksi.",
        entryQualification = "Low/high harga mencetak ekstrem baru dibanding 8–20 bar lalu sementara RSI(14) dan/atau MACD histogram berbalik arah di Discount/Premium.",
        entryRejection = "RSI masih berada di zona netral sempit (42–58) atau struktur candle menembus agresif > 2x ATR searah tren lama.",
        cooldownBars = 8,
        resetLogic = "Reset setelah histogram MACD memotong garis nol ke arah sinyal lalu kembali."
    )

    override fun evaluate(symbol: String, tf: Timeframe, candles: List<Candle>, smc: SmcSnapshot, lastSignalBarIndex: Int?): GeneratedSignal? {
        val idx = candles.lastIndex
        if (idx < 40 || (lastSignalBarIndex != null && idx - lastSignalBarIndex < blueprint.cooldownBars)) return null
        val closes = candles.map { it.close }
        val rsi = Indicators.rsi(closes, 14)
        val macd = Indicators.macd(closes)
        val atr = Indicators.atr(candles, 14).lastOrNull { !it.isNaN() } ?: return null
        val last = candles.last()
        val rNow = rsi[idx]
        val hNow = macd.histogram[idx]
        if (rNow.isNaN() || hNow.isNaN()) return null
        if (rNow in 42.0..58.0) return null

        val lookStart = idx - 22
        val lookEnd = idx - 6
        val priorLowIdx = (lookStart..lookEnd).minByOrNull { candles[it].low } ?: return null
        val priorHighIdx = (lookStart..lookEnd).maxByOrNull { candles[it].high } ?: return null

        val bullDiv = last.low <= candles[priorLowIdx].low && rNow > rsi[priorLowIdx] && rNow < 42.0
        val bearDiv = last.high >= candles[priorHighIdx].high && rNow < rsi[priorHighIdx] && rNow > 58.0
        if (!bullDiv && !bearDiv) return null

        val isLong = bullDiv
        val macdDiv = if (isLong) hNow > macd.histogram[priorLowIdx] else hNow < macd.histogram[priorHighIdx]
        val pdOk = smc.premiumDiscount?.let {
            if (isLong) it.isDiscount(last.close) else it.isPremium(last.close)
        } ?: false
        val bodySize = abs(last.close - last.open)
        if (bodySize > atr * 2.1 && ((isLong && last.close < last.open) || (!isLong && last.close > last.open))) return null

        val checks = listOf(
            ChecklistItem("Divergensi RSI(14) terkonfirmasi", true, 28),
            ChecklistItem("Divergensi histogram MACD mendukung", macdDiv, 24),
            ChecklistItem("Lokasi zona ${if (isLong) "Discount" else "Premium"}", pdOk, 20),
            ChecklistItem("RSI di zona ekstrem (${"%.1f".format(rNow)})", rNow <= 35.0 || rNow >= 65.0, 16),
            ChecklistItem("Candle mulai berbalik searah", if (isLong) last.close >= last.open else last.close <= last.open, 12)
        )
        val sl = if (isLong) minOf(last.low, candles[idx - 1].low) - atr * 0.5 else maxOf(last.high, candles[idx - 1].high) + atr * 0.5
        return buildSignal(
            symbol, tf, blueprint.id,
            if (isLong) SignalDirection.LONG else SignalDirection.SHORT,
            last.close, sl, "RSI + MACD Divergence", checks, idx, last.t
        )
    }
}

/** 6. Volatility Breakout (VCP - Minervini Style) */
class VolatilityBreakoutStrategy : TradingStrategy {
    override val blueprint = StrategyBlueprint(
        id = StrategyId.VCP,
        edgeDefinition = "Kontraksi beruntun lebar Bollinger Bands dan ATR yang diikuti breakout close dengan volume >150% menandakan pelepasan energi konsolidasi.",
        entryQualification = "BB width(20) menyempit dibanding 5–10 bar lalu + ATR turun + close menembus band luar/pivot + volume > 150% SMA20.",
        entryRejection = "Breakout hanya berupa wick (close kembali masuk ke dalam BB) atau volume di bawah 120% rata-rata.",
        cooldownBars = 12,
        resetLogic = "Reset setelah lebar Bollinger Bands kembali mengembang di atas persentil 60."
    )

    override fun evaluate(symbol: String, tf: Timeframe, candles: List<Candle>, smc: SmcSnapshot, lastSignalBarIndex: Int?): GeneratedSignal? {
        val idx = candles.lastIndex
        if (idx < 35 || (lastSignalBarIndex != null && idx - lastSignalBarIndex < blueprint.cooldownBars)) return null
        val closes = candles.map { it.close }
        val bb = Indicators.bollingerBands(closes, 20, 2.0)
        val atrSeries = Indicators.atr(candles, 14)
        val last = candles.last()
        val wNow = bb.widthPct[idx - 1]
        val wPrev = bb.widthPct[idx - 6]
        val atrNow = atrSeries[idx - 1]
        val atrPrev = atrSeries[idx - 6]
        if (wNow.isNaN() || wPrev.isNaN() || atrNow.isNaN() || atrPrev.isNaN()) return null

        val avgVol = candles.subList(idx - 20, idx).map { it.volume }.average().coerceAtLeast(1.0)
        val volRatio = last.volume / avgVol
        if (volRatio < 1.2) return null

        val breakLong = last.close > bb.upper[idx - 1]
        val breakShort = last.close < bb.lower[idx - 1]
        if (!breakLong && !breakShort) return null

        val bbContracting = wNow < wPrev
        val atrContracting = atrNow < atrPrev
        val isLong = breakLong
        val checks = listOf(
            ChecklistItem("Breakout close menembus Bollinger Band", true, 24),
            ChecklistItem("BB width menyempit sebelum breakout", bbContracting, 24),
            ChecklistItem("ATR turun (kontraksi volatilitas)", atrContracting, 20),
            ChecklistItem("Volume breakout > 150% rata-rata (${(volRatio * 100).toInt()}%)", volRatio >= 1.5, 22),
            ChecklistItem("Body close kuat searah breakout", abs(last.close - last.open) >= atrNow * 0.6, 10)
        )
        val sl = if (isLong) bb.middle[idx - 1].coerceAtMost(last.low) else bb.middle[idx - 1].coerceAtLeast(last.high)
        return buildSignal(
            symbol, tf, blueprint.id,
            if (isLong) SignalDirection.LONG else SignalDirection.SHORT,
            last.close, sl, "VCP Squeeze Breakout", checks, idx, last.t
        )
    }
}

/** 7. Fibonacci Confluence */
class FibonacciConfluenceStrategy : TradingStrategy {
    override val blueprint = StrategyBlueprint(
        id = StrategyId.FIB_CONFLUENCE,
        edgeDefinition = "Retracement 50%–78.6% dari leg mayor yang bertumpuk dengan EMA50 serta OB/FVG selaras bias HTF meningkatkan rasio risiko-imbalan struktural.",
        entryQualification = "Harga berada di zona retracement 0.50–0.786 leg terakhir, selaras bias HTF (EMA50/200), dan menyentuh konfluensi EMA50/OB/FVG.",
        entryRejection = "Retracement menembus di bawah level 0.886 leg mayor atau berlawanan dengan kemiringan EMA50 HTF.",
        cooldownBars = 9,
        resetLogic = "Reset setelah leg impulsif mayor mencetak titik high/low baru."
    )

    override fun evaluate(symbol: String, tf: Timeframe, candles: List<Candle>, smc: SmcSnapshot, lastSignalBarIndex: Int?): GeneratedSignal? {
        val idx = candles.lastIndex
        if (idx < 60 || (lastSignalBarIndex != null && idx - lastSignalBarIndex < blueprint.cooldownBars)) return null
        val closes = candles.map { it.close }
        val ema50 = Indicators.ema(closes, 50)
        val ema200 = Indicators.ema(closes, 120)
        val atr = Indicators.atr(candles, 14).lastOrNull { !it.isNaN() } ?: return null
        val last = candles.last()

        val lastHigh = smc.swings.lastOrNull { it.isHigh } ?: return null
        val lastLow = smc.swings.lastOrNull { !it.isHigh } ?: return null
        val range = abs(lastHigh.price - lastLow.price)
        if (range < atr * 2.0) return null

        val htfBull = ema50[idx] >= ema200[idx]
        val isLong = lastHigh.index > lastLow.index
        // Rejection: fighting strong HTF slope
        if (isLong != htfBull && abs(ema50[idx] - ema200[idx]) > atr * 1.5) return null

        val retraceRatio = if (isLong) {
            (lastHigh.price - last.close) / range
        } else {
            (last.close - lastLow.price) / range
        }
        if (retraceRatio !in 0.48..0.82) return null

        val nearEma50 = abs(last.close - ema50[idx]) <= atr * 1.1
        val hasOb = smc.orderBlocks.any { !it.mitigated && last.close in (it.bottom - atr * 0.4)..(it.top + atr * 0.4) }
        val hasFvg = smc.fvgs.any { !it.filled && last.close in (it.bottom - atr * 0.4)..(it.top + atr * 0.4) }
        val checks = listOf(
            ChecklistItem("Retracement zona 50%–78.6% (${(retraceRatio * 100).toInt()}%)", retraceRatio in 0.50..0.786, 26),
            ChecklistItem("Bias HTF EMA50/120 searah", isLong == htfBull, 22),
            ChecklistItem("Konfluensi EMA50 disentuh", nearEma50, 18),
            ChecklistItem("Konfluensi Order Block atau FVG", hasOb || hasFvg, 22),
            ChecklistItem("Candle konfirmasi arah leg", if (isLong) last.close > last.open else last.close < last.open, 12)
        )
        val sl = if (isLong) lastLow.price - atr * 0.35 else lastHigh.price + atr * 0.35
        return buildSignal(
            symbol, tf, blueprint.id,
            if (isLong) SignalDirection.LONG else SignalDirection.SHORT,
            last.close, sl, "Fib 50–78.6% Konfluensi", checks, idx, last.t
        )
    }
}
