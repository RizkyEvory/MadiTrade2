package com.maditrade.app.domain.model

data class Candle(
    val t: Long,       // open time in epoch millis
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val closed: Boolean = true
)

enum class FeedMode(val labelId: String) {
    REALTIME_WS("Realtime (WS)"),
    POLLING("Polling"),
    DELAYED("Tertunda"),
    OFFLINE("Offline"),
    DEMO("DEMO (Simulasi Lokal)")
}

data class FeedStatus(
    val mode: FeedMode = FeedMode.OFFLINE,
    val lastUpdatedMs: Long = 0L,
    val latencyMs: Long = 0L,
    val pollIntervalSec: Int = 0,
    val lastError: String? = null,
    val activeProvider: String = "-"
) {
    fun displayLabel(): String = when (mode) {
        FeedMode.REALTIME_WS -> "Realtime (WS)"
        FeedMode.POLLING -> if (pollIntervalSec > 0) "Polling tiap ${pollIntervalSec} dtk" else "Polling"
        FeedMode.DELAYED -> "Tertunda"
        FeedMode.OFFLINE -> "Offline"
        FeedMode.DEMO -> "DEMO (Simulasi)"
    }
}

data class QuotaStatus(
    val provider: String,
    val keyLabel: String,
    val maskedKey: String,
    val usedMinute: Int,
    val limitMinute: Int,
    val usedDay: Int,
    val limitDay: Int,
    val status: String,
    val cooldownUntil: Long,
    val lastError: String
)

data class FredObservation(
    val seriesId: String,
    val title: String,
    val value: String,
    val date: String,
    val unit: String,
    val delta: String? = null,
    val error: String? = null
)

data class FearGreedSnapshot(
    val value: Int,
    val classification: String,
    val timestampMs: Long
)

data class Mt5Position(
    val id: String,
    val symbol: String,
    val direction: String,
    val volume: Double,
    val openPrice: Double,
    val currentPrice: Double,
    val profit: Double,
    val openTime: String
)

data class Mt5HistoryTrade(
    val id: String,
    val symbol: String,
    val direction: String,
    val volume: Double,
    val closePrice: Double,
    val profit: Double,
    val closeTime: String
)

enum class Timeframe(val code: String, val label: String, val binance: String, val twelveData: String, val millis: Long) {
    M1("1m", "M1", "1m", "1min", 60_000L),
    M5("5m", "M5", "5m", "5min", 300_000L),
    M15("15m", "M15", "15m", "15min", 900_000L),
    H1("1h", "H1", "1h", "1h", 3_600_000L),
    H4("4h", "H4", "4h", "4h", 14_400_000L),
    D1("1d", "D1", "1d", "1day", 86_400_000L),
    W1("1w", "W1", "1w", "1week", 604_800_000L);

    companion object {
        fun fromCode(code: String): Timeframe =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) || it.label.equals(code, ignoreCase = true) } ?: M15
    }
}

object SymbolMapper {
    private val mt5ToTwelve = mapOf(
        "XAUUSD" to "XAU/USD",
        "XAGUSD" to "XAG/USD",
        "EURUSD" to "EUR/USD",
        "GBPUSD" to "GBP/USD",
        "USDJPY" to "USD/JPY",
        "AUDUSD" to "AUD/USD",
        "USDCHF" to "USD/CHF",
        "USDCAD" to "USD/CAD",
        "NZDUSD" to "NZD/USD",
        "NAS100" to "QQQ",
        "US100" to "QQQ",
        "USTEC" to "QQQ",
        "US30" to "DIA",
        "DJ30" to "DIA",
        "SPX500" to "SPY",
        "US500" to "SPY"
    )

    fun mt5ToChartSymbol(mt5Symbol: String): String {
        val upper = mt5Symbol.uppercase().replace("/", "")
        return mt5ToTwelve[upper] ?: if (upper.endsWith("USDT")) upper else mt5Symbol
    }

    fun currenciesForNewsBlackout(symbol: String): Set<String> {
        val clean = symbol.uppercase().replace("/", "")
        return when {
            clean.contains("EUR") && clean.contains("USD") -> setOf("EUR", "USD")
            clean.contains("GBP") && clean.contains("USD") -> setOf("GBP", "USD")
            clean.contains("USD") && clean.contains("JPY") -> setOf("USD", "JPY")
            clean.contains("AUD") && clean.contains("USD") -> setOf("AUD", "USD")
            clean.contains("XAU") || clean.contains("XAG") -> setOf("USD")
            clean.endsWith("USDT") || clean in setOf("SPY", "QQQ", "DIA") -> setOf("USD")
            clean.length == 6 -> setOf(clean.substring(0, 3), clean.substring(3, 6))
            else -> setOf("USD")
        }
    }

    fun priceDecimals(symbol: String): Int = when {
        symbol.contains("JPY", ignoreCase = true) -> 3
        symbol.contains("EUR", ignoreCase = true) ||
            symbol.contains("GBP", ignoreCase = true) ||
            symbol.contains("AUD", ignoreCase = true) ||
            symbol.contains("NZD", ignoreCase = true) ||
            symbol.contains("CHF", ignoreCase = true) ||
            symbol.contains("CAD", ignoreCase = true) -> 5
        symbol.contains("XAU", ignoreCase = true) || symbol.contains("XAG", ignoreCase = true) -> 2
        symbol.contains("DOGE", ignoreCase = true) || symbol.contains("XRP", ignoreCase = true) -> 4
        else -> 2
    }
}
