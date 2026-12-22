package com.maditrade.app.data.provider

import com.maditrade.app.domain.model.Candle
import com.maditrade.app.domain.model.Timeframe
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates deterministic local candles ONLY when user explicitly activates DEMO mode.
 * Never used during normal live operation.
 */
object DemoDataGenerator {
    fun generateCandles(symbol: String, tf: Timeframe, count: Int = 240, nowMs: Long = System.currentTimeMillis()): List<Candle> {
        val basePrice = when {
            symbol.contains("BTC") -> 94500.0
            symbol.contains("ETH") -> 3250.0
            symbol.contains("SOL") -> 185.0
            symbol.contains("XAU") -> 2710.0
            symbol.contains("XAG") -> 31.2
            symbol.contains("EUR") -> 1.0840
            symbol.contains("GBP") -> 1.2680
            symbol.contains("JPY") -> 153.40
            symbol == "SPY" -> 588.0
            symbol == "QQQ" -> 504.0
            symbol == "DIA" -> 428.0
            else -> 100.0
        }
        val volatility = basePrice * when {
            symbol.contains("EUR") || symbol.contains("GBP") -> 0.0011
            symbol.contains("XAU") -> 0.0020
            else -> 0.0045
        }
        val seed = (symbol.hashCode() * 31 + tf.code.hashCode()).toLong()
        val rng = Random(seed)
        val alignedEnd = (nowMs / tf.millis) * tf.millis
        var price = basePrice * 0.96
        val list = ArrayList<Candle>(count)
        for (i in 0 until count) {
            val t = alignedEnd - (count - 1 - i) * tf.millis
            val wave = sin(i / 11.0) * volatility * 1.4 + sin(i / 29.0) * volatility * 2.1
            val impulse = if (i % 37 == 0) volatility * 3.8 * if (rng.nextBoolean()) 1 else -1 else 0.0
            val drift = (rng.nextDouble() - 0.48) * volatility * 1.8 + wave * 0.25 + impulse * 0.4
            val open = price
            val close = (open + drift).coerceAtLeast(basePrice * 0.2)
            val bodyHigh = maxOf(open, close)
            val bodyLow = minOf(open, close)
            val wickUp = abs(rng.nextDouble()) * volatility * 0.95
            val wickDown = abs(rng.nextDouble()) * volatility * 0.95
            val volume = (1000.0 + abs(drift / volatility) * 2400.0 + rng.nextDouble() * 900.0)
            list.add(
                Candle(
                    t = t,
                    open = open,
                    high = bodyHigh + wickUp,
                    low = (bodyLow - wickDown).coerceAtLeast(basePrice * 0.1),
                    close = close,
                    volume = volume,
                    closed = i < count - 1
                )
            )
            price = close
        }
        return list
    }
}
