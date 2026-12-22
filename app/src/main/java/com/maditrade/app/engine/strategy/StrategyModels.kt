package com.maditrade.app.engine.strategy

import com.maditrade.app.domain.model.Candle
import com.maditrade.app.domain.model.Timeframe
import com.maditrade.app.engine.smc.SmcSnapshot

enum class StrategyId(val code: String, val displayName: String, val shortLabel: String) {
    SMC("SMC", "Smart Money Concept", "SMC"),
    WYCKOFF("WYCKOFF", "Wyckoff Phase", "Wyckoff"),
    SUPPLY_DEMAND("SND", "Supply & Demand Zones", "S&D"),
    VOLUME_PROFILE("VP", "Volume Profile", "VP"),
    MOMENTUM("MOMENTUM", "Momentum Divergence", "MomDiv"),
    VCP("VCP", "Volatility Breakout (VCP)", "VCP"),
    FIB_CONFLUENCE("FIB", "Fibonacci Confluence", "Fib")
}

enum class SignalDirection { LONG, SHORT }

enum class SignalGrade(val letter: String) {
    A("A"), B("B"), C("C");

    companion object {
        fun fromScore(score: Int): SignalGrade? = when {
            score >= 80 -> A
            score >= 65 -> B
            score >= 50 -> C
            else -> null
        }
    }
}

data class ChecklistItem(
    val label: String,
    val passed: Boolean,
    val points: Int
)

/**
 * Unique blueprint required for every strategy engine.
 */
data class StrategyBlueprint(
    val id: StrategyId,
    val edgeDefinition: String,
    val entryQualification: String,
    val entryRejection: String,
    val cooldownBars: Int,
    val resetLogic: String
)

data class GeneratedSignal(
    val symbol: String,
    val tf: String,
    val strategy: StrategyId,
    val direction: SignalDirection,
    val entry: Double,
    val sl: Double,
    val tp1: Double,
    val tp2: Double,
    val tp3: Double,
    val rr: Double,
    val score: Int,
    val grade: SignalGrade,
    val model: String,
    val checklist: List<ChecklistItem>,
    val candleIndex: Int,
    val candleTime: Long
)

data class GlobalFilterConfig(
    val minRr: Double = 1.8,
    val maxSignalsPerDay: Int = 5,
    val newsBlackoutActive: Boolean = false,
    val staleDataThresholdMs: Long = 0L,
    val nowMs: Long = System.currentTimeMillis(),
    val checkStaleness: Boolean = true
)

interface TradingStrategy {
    val blueprint: StrategyBlueprint
    fun evaluate(
        symbol: String,
        tf: Timeframe,
        candles: List<Candle>,
        smc: SmcSnapshot,
        lastSignalBarIndex: Int?
    ): GeneratedSignal?
}

object StrategyEngine {

    val allStrategies: List<TradingStrategy> = listOf(
        SmcStrategy(),
        WyckoffStrategy(),
        SupplyDemandStrategy(),
        VolumeProfileStrategy(),
        MomentumDivergenceStrategy(),
        VolatilityBreakoutStrategy(),
        FibonacciConfluenceStrategy()
    )

    fun evaluateAll(
        symbol: String,
        tf: Timeframe,
        rawCandles: List<Candle>,
        smc: SmcSnapshot,
        activeIds: Set<String>,
        filters: GlobalFilterConfig,
        lastBarByStrategy: Map<StrategyId, Int> = emptyMap(),
        todaySignalCount: Int = 0
    ): Pair<List<GeneratedSignal>, String?> {
        val candles = rawCandles.filter { it.closed }
        if (candles.size < 60) return emptyList<GeneratedSignal>() to "Data candle kurang (< 60 closed)"

        if (filters.newsBlackoutActive) {
            return emptyList<GeneratedSignal>() to "Filter aktif: Blackout berita High-impact"
        }
        if (todaySignalCount >= filters.maxSignalsPerDay) {
            return emptyList<GeneratedSignal>() to "Filter aktif: Batas sinyal/hari tercapai"
        }
        if (filters.checkStaleness) {
            val staleLimit = tf.millis * 2
            val age = filters.nowMs - candles.last().t
            if (staleLimit > 0 && age > staleLimit * 2) {
                return emptyList<GeneratedSignal>() to "Filter aktif: Data basi (> 2 interval)"
            }
        }
        // Extreme volatility filter: ATR percentile < 10 or > 95 over up to 200 candles
        val atrSeries = Indicators.atr(candles.takeLast(200), 14)
        val currentAtr = atrSeries.lastOrNull { !it.isNaN() }
        if (currentAtr != null) {
            val p10 = Indicators.percentile(atrSeries, 10.0)
            val p95 = Indicators.percentile(atrSeries, 95.0)
            if (p95 > p10 && (currentAtr < p10 || currentAtr > p95)) {
                return emptyList<GeneratedSignal>() to "Filter aktif: Volatilitas ATR ekstrem (p10/p95)"
            }
        }

        val out = mutableListOf<GeneratedSignal>()
        for (strat in allStrategies) {
            if (strat.blueprint.id.code !in activeIds) continue
            val sig = strat.evaluate(
                symbol = symbol,
                tf = tf,
                candles = candles,
                smc = smc,
                lastSignalBarIndex = lastBarByStrategy[strat.blueprint.id]
            ) ?: continue
            if (sig.rr >= filters.minRr) {
                out.add(sig)
            }
        }
        return out.sortedByDescending { it.score } to null
    }
}
