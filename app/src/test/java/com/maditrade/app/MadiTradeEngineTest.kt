package com.maditrade.app

import com.maditrade.app.data.net.TokenBucket
import com.maditrade.app.data.provider.DemoDataGenerator
import com.maditrade.app.domain.model.Candle
import com.maditrade.app.domain.model.Timeframe
import com.maditrade.app.engine.backtest.Backtester
import com.maditrade.app.engine.backtest.PositionCalculator
import com.maditrade.app.engine.smc.SmcAnalyzer
import com.maditrade.app.engine.strategy.Indicators
import com.maditrade.app.engine.strategy.StrategyEngine
import com.maditrade.app.engine.strategy.StrategyId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MadiTradeEngineTest {

    @Test
    fun allSevenStrategiesHaveUniqueBlueprints() {
        val strategies = StrategyEngine.allStrategies
        assertEquals(7, strategies.size)
        val ids = strategies.map { it.blueprint.id }.toSet()
        assertEquals(7, ids.size)
        val edges = strategies.map { it.blueprint.edgeDefinition }.toSet()
        assertEquals(7, edges.size)
        val quals = strategies.map { it.blueprint.entryQualification }.toSet()
        assertEquals(7, quals.size)
        val rejects = strategies.map { it.blueprint.entryRejection }.toSet()
        assertEquals(7, rejects.size)
        val resets = strategies.map { it.blueprint.resetLogic }.toSet()
        assertEquals(7, resets.size)
    }

    @Test
    fun smcNoRepaintPrefixMatchesFullSeries() {
        val full = DemoDataGenerator.generateCandles("BTCUSDT", Timeframe.M15, count = 200, nowMs = 1_750_000_000_000L)
            .map { it.copy(closed = true) }
        val cutoff = 140
        val prefix = full.subList(0, cutoff)

        val smcFull = SmcAnalyzer.analyze(full, pivotLength = 3)
        val smcPrefix = SmcAnalyzer.analyze(prefix, pivotLength = 3)

        val safeIndex = cutoff - 4
        val fullSwingsUpTo = smcFull.swings.filter { it.index <= safeIndex }
        val prefixSwingsUpTo = smcPrefix.swings.filter { it.index <= safeIndex }
        assertEquals(prefixSwingsUpTo, fullSwingsUpTo)

        val fullBreaksUpTo = smcFull.breaks.filter { it.index <= safeIndex }
        val prefixBreaksUpTo = smcPrefix.breaks.filter { it.index <= safeIndex }
        assertEquals(prefixBreaksUpTo, fullBreaksUpTo)
    }

    @Test
    fun tokenBucketEnforcesMinuteDayAndCooldown() {
        val bucket = TokenBucket(limitPerMinute = 2, limitPerDay = 3)
        val t0 = 1_700_000_000_000L
        assertTrue(bucket.tryAcquire(t0))
        assertTrue(bucket.tryAcquire(t0 + 1000))
        assertFalse(bucket.tryAcquire(t0 + 2000)) // minute limit hit
        assertEquals(0, bucket.remainingMinute(t0 + 2000))

        // After 61 seconds, minute resets, 1 daily slot left
        assertTrue(bucket.tryAcquire(t0 + 61_000))
        assertFalse(bucket.tryAcquire(t0 + 122_000)) // daily limit hit

        // 429 cooldown blocks even with free slots
        val coolBucket = TokenBucket(10, 100)
        coolBucket.markCooling(t0 + 30_000)
        assertFalse(coolBucket.tryAcquire(t0 + 5_000))
        assertTrue(coolBucket.tryAcquire(t0 + 31_000))
    }

    @Test
    fun positionCalculatorProducesExactUnitsAndLots() {
        val res = PositionCalculator.calculate(
            balance = 10_000.0,
            riskPercent = 1.0,
            entry = 1.1000,
            sl = 1.0950,
            contractSize = 100_000.0
        )
        assertEquals(100.0, res.riskAmount, 0.001)
        assertEquals(0.0050, res.stopDistance, 0.00001)
        assertEquals(20_000.0, res.units, 0.1)
        assertEquals(0.20, res.lots, 0.001)
    }

    @Test
    fun resamplingAggregatesOhlcvProperly() {
        val candles = listOf(
            Candle(1000, 10.0, 12.0, 9.0, 11.0, 100.0, true),
            Candle(2000, 11.0, 15.0, 10.0, 14.0, 200.0, true),
            Candle(3000, 14.0, 14.5, 8.5, 9.0, 150.0, true),
            Candle(4000, 9.0, 13.0, 8.0, 12.0, 50.0, true)
        )
        val res = Indicators.resample(candles, 2)
        assertEquals(2, res.size)
        assertEquals(10.0, res[0].open, 0.001)
        assertEquals(15.0, res[0].high, 0.001)
        assertEquals(9.0, res[0].low, 0.001)
        assertEquals(14.0, res[0].close, 0.001)
        assertEquals(300.0, res[0].volume, 0.001)
    }

    @Test
    fun volumeProfileFindsPocAndValueArea() {
        val candles = DemoDataGenerator.generateCandles("XAU/USD", Timeframe.H1, 80, 1_750_000_000_000L)
        val vp = Indicators.volumeProfile(candles, 50, 20)
        assertNotNull(vp)
        assertEquals(20, vp!!.bins.size)
        assertTrue(vp.vah >= vp.poc)
        assertTrue(vp.poc >= vp.valPrice)
    }

    @Test
    fun backtesterProducesConsistentEquityCurve() {
        val candles = DemoDataGenerator.generateCandles("BTCUSDT", Timeframe.M15, 220, 1_750_000_000_000L)
            .map { it.copy(closed = true) }
        val result = Backtester.run("BTCUSDT", Timeframe.M15, candles, StrategyId.SMC, minRr = 1.5, stepSize = 3)
        assertEquals(result.trades.size + 1, result.equityCurve.size)
        assertTrue(result.maxDrawdownR >= 0.0)
    }
}
