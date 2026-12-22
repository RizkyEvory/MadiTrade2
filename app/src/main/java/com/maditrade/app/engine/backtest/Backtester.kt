package com.maditrade.app.engine.backtest

import com.maditrade.app.domain.model.Candle
import com.maditrade.app.domain.model.Timeframe
import com.maditrade.app.engine.smc.SmcAnalyzer
import com.maditrade.app.engine.strategy.GlobalFilterConfig
import com.maditrade.app.engine.strategy.SignalDirection
import com.maditrade.app.engine.strategy.StrategyEngine
import com.maditrade.app.engine.strategy.StrategyId
import kotlin.math.abs

data class BacktestTrade(
    val symbol: String,
    val strategy: StrategyId,
    val direction: SignalDirection,
    val entry: Double,
    val sl: Double,
    val tp: Double,
    val exit: Double,
    val rResult: Double,
    val entryTime: Long,
    val exitTime: Long,
    val outcome: String // "TP" | "SL" | "OPEN"
)

data class BacktestResult(
    val totalTrades: Int,
    val tpCount: Int,
    val slCount: Int,
    val openCount: Int,
    val totalR: Double,
    val maxDrawdownR: Double,
    val profitFactor: Double,
    val equityCurve: List<Double>,
    val trades: List<BacktestTrade>
)

/**
 * Deterministic walk-forward backtester with strict SL-first intra-bar resolution.
 * Never claims win probability or future performance.
 */
object Backtester {

    fun run(
        symbol: String,
        tf: Timeframe,
        candles: List<Candle>,
        strategyId: StrategyId,
        minRr: Double = 1.8,
        stepSize: Int = 2
    ): BacktestResult {
        val closed = candles.filter { it.closed }
        if (closed.size < 80) {
            return BacktestResult(0, 0, 0, 0, 0.0, 0.0, 0.0, listOf(0.0), emptyList())
        }
        val trades = mutableListOf<BacktestTrade>()
        var lastBar: Int? = null
        var i = 65
        while (i < closed.size - 2) {
            val prefix = closed.subList(0, i + 1)
            val smc = SmcAnalyzer.analyze(prefix)
            val (signals, _) = StrategyEngine.evaluateAll(
                symbol = symbol,
                tf = tf,
                rawCandles = prefix,
                smc = smc,
                activeIds = setOf(strategyId.code),
                filters = GlobalFilterConfig(minRr = minRr, maxSignalsPerDay = 999, checkStaleness = false),
                lastBarByStrategy = if (lastBar != null) mapOf(strategyId to lastBar) else emptyMap()
            )
            val sig = signals.firstOrNull()
            if (sig != null) {
                lastBar = i
                val risk = abs(sig.entry - sig.sl).coerceAtLeast(1e-9)
                var exitIdx = closed.lastIndex
                var exitPrice = closed.last().close
                var outcome = "OPEN"
                var rRes = 0.0
                for (k in (i + 1) until closed.size) {
                    val c = closed[k]
                    // Strict SL-first conservative resolution
                    val hitSl = if (sig.direction == SignalDirection.LONG) c.low <= sig.sl else c.high >= sig.sl
                    val hitTp = if (sig.direction == SignalDirection.LONG) c.high >= sig.tp2 else c.low <= sig.tp2
                    if (hitSl) {
                        exitIdx = k
                        exitPrice = sig.sl
                        outcome = "SL"
                        rRes = -1.0
                        break
                    } else if (hitTp) {
                        exitIdx = k
                        exitPrice = sig.tp2
                        outcome = "TP"
                        rRes = abs(sig.tp2 - sig.entry) / risk
                        break
                    }
                }
                trades.add(
                    BacktestTrade(
                        symbol = symbol,
                        strategy = strategyId,
                        direction = sig.direction,
                        entry = sig.entry,
                        sl = sig.sl,
                        tp = sig.tp2,
                        exit = exitPrice,
                        rResult = rRes,
                        entryTime = sig.candleTime,
                        exitTime = closed[exitIdx].t,
                        outcome = outcome
                    )
                )
                i = exitIdx + 1
                continue
            }
            i += stepSize
        }

        val equity = mutableListOf(0.0)
        var peak = 0.0
        var maxDd = 0.0
        var grossWin = 0.0
        var grossLoss = 0.0
        var cum = 0.0
        for (t in trades) {
            cum += t.rResult
            equity.add(cum)
            if (cum > peak) peak = cum
            val dd = peak - cum
            if (dd > maxDd) maxDd = dd
            if (t.rResult > 0) grossWin += t.rResult else if (t.rResult < 0) grossLoss += abs(t.rResult)
        }
        val pf = if (grossLoss > 0) grossWin / grossLoss else if (grossWin > 0) grossWin else 0.0
        return BacktestResult(
            totalTrades = trades.size,
            tpCount = trades.count { it.outcome == "TP" },
            slCount = trades.count { it.outcome == "SL" },
            openCount = trades.count { it.outcome == "OPEN" },
            totalR = cum,
            maxDrawdownR = maxDd,
            profitFactor = pf,
            equityCurve = equity,
            trades = trades
        )
    }
}

object PositionCalculator {
    data class CalcResult(
        val riskAmount: Double,
        val stopDistance: Double,
        val units: Double,
        val lots: Double
    )

    fun calculate(
        balance: Double,
        riskPercent: Double,
        entry: Double,
        sl: Double,
        contractSize: Double = 100_000.0
    ): CalcResult {
        val riskAmt = (balance * (riskPercent / 100.0)).coerceAtLeast(0.0)
        val dist = abs(entry - sl)
        if (dist <= 1e-9 || contractSize <= 0.0) return CalcResult(riskAmt, dist, 0.0, 0.0)
        val units = riskAmt / dist
        val lots = units / contractSize
        return CalcResult(riskAmt, dist, units, lots)
    }
}
