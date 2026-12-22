package com.maditrade.app.data.repo

import com.maditrade.app.data.db.ApiKeyEntity
import com.maditrade.app.data.db.CalendarEntity
import com.maditrade.app.data.db.CandleEntity
import com.maditrade.app.data.db.JobEntity
import com.maditrade.app.data.db.JournalEntity
import com.maditrade.app.data.db.MadiDatabase
import com.maditrade.app.data.db.Mt5Entity
import com.maditrade.app.data.db.NewsEntity
import com.maditrade.app.data.db.SignalEntity
import com.maditrade.app.data.db.WatchlistEntity
import com.maditrade.app.data.keys.KeyVault
import com.maditrade.app.data.keys.PreferencesStore
import com.maditrade.app.data.net.RateLimiter
import com.maditrade.app.data.provider.BinanceProvider
import com.maditrade.app.data.provider.DemoDataGenerator
import com.maditrade.app.data.provider.FearGreedProvider
import com.maditrade.app.data.provider.FinnhubProvider
import com.maditrade.app.data.provider.ForexFactoryProvider
import com.maditrade.app.data.provider.FredProvider
import com.maditrade.app.data.provider.GdeltProvider
import com.maditrade.app.data.provider.Mt5Client
import com.maditrade.app.data.provider.RssProvider
import com.maditrade.app.data.provider.TwelveDataProvider
import com.maditrade.app.domain.model.Candle
import com.maditrade.app.domain.model.FearGreedSnapshot
import com.maditrade.app.domain.model.FeedMode
import com.maditrade.app.domain.model.FeedStatus
import com.maditrade.app.domain.model.FredObservation
import com.maditrade.app.domain.model.Mt5HistoryTrade
import com.maditrade.app.domain.model.Mt5Position
import com.maditrade.app.domain.model.QuotaStatus
import com.maditrade.app.domain.model.SymbolMapper
import com.maditrade.app.domain.model.Timeframe
import com.maditrade.app.engine.smc.SmcAnalyzer
import com.maditrade.app.engine.smc.SmcSnapshot
import com.maditrade.app.engine.strategy.GeneratedSignal
import com.maditrade.app.engine.strategy.GlobalFilterConfig
import com.maditrade.app.engine.strategy.StrategyEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class MarketRepository(
    private val db: MadiDatabase,
    val keyVault: KeyVault,
    val prefs: PreferencesStore,
    val rateLimiter: RateLimiter,
    val binance: BinanceProvider,
    val twelveData: TwelveDataProvider,
    private val finnhub: FinnhubProvider,
    private val forexFactory: ForexFactoryProvider,
    private val rss: RssProvider,
    private val gdelt: GdeltProvider,
    private val fred: FredProvider,
    private val fearGreed: FearGreedProvider,
    val mt5Client: Mt5Client
) {
    val watchlist: Flow<List<WatchlistEntity>> = db.watchlistDao().observeAll()
    val signals: Flow<List<SignalEntity>> = db.signalDao().observeAll()
    val news: Flow<List<NewsEntity>> = db.newsDao().observeAll()
    val calendar: Flow<List<CalendarEntity>> = db.calendarDao().observeAll()
    val apiKeys: Flow<List<ApiKeyEntity>> = db.apiKeyDao().observeAll()
    val jobs: Flow<List<JobEntity>> = db.jobDao().observeAll()
    val mt5Accounts: Flow<List<Mt5Entity>> = db.mt5Dao().observeAll()
    val journal: Flow<List<JournalEntity>> = db.journalDao().observeAll()

    private val _feedStatus = MutableStateFlow(FeedStatus())
    val feedStatus: StateFlow<FeedStatus> = _feedStatus

    private val _tickerPrices = MutableStateFlow<Map<String, Pair<Double, Double>>>(emptyMap())
    val tickerPrices: StateFlow<Map<String, Pair<Double, Double>>> = _tickerPrices

    private val _fredData = MutableStateFlow<List<FredObservation>>(emptyList())
    val fredData: StateFlow<List<FredObservation>> = _fredData

    private val _fearGreed = MutableStateFlow<FearGreedSnapshot?>(null)
    val fearGreedData: StateFlow<FearGreedSnapshot?> = _fearGreed

    private val _fundingRate = MutableStateFlow<Double?>(null)
    val fundingRate: StateFlow<Double?> = _fundingRate

    private val _lastFilterReason = MutableStateFlow<String?>(null)
    val lastFilterReason: StateFlow<String?> = _lastFilterReason

    private val _liveCandle = MutableStateFlow<Triple<String, Timeframe, Candle>?>(null)
    val liveCandle: StateFlow<Triple<String, Timeframe, Candle>?> = _liveCandle

    suspend fun ensureDefaultWatchlist() {
        val current = db.watchlistDao().getAll()
        if (current.isEmpty()) {
            val now = System.currentTimeMillis()
            val defaults = listOf(
                WatchlistEntity("BTCUSDT", "BTC/USDT", "binance", "crypto", 1.0, 1.0, 1, now),
                WatchlistEntity("ETHUSDT", "ETH/USDT", "binance", "crypto", 0.1, 1.0, 2, now),
                WatchlistEntity("SOLUSDT", "SOL/USDT", "binance", "crypto", 0.01, 1.0, 3, now),
                WatchlistEntity("EUR/USD", "EUR/USD", "twelvedata", "forex", 0.0001, 100_000.0, 4, now),
                WatchlistEntity("GBP/USD", "GBP/USD", "twelvedata", "forex", 0.0001, 100_000.0, 5, now),
                WatchlistEntity("XAU/USD", "XAU/USD", "twelvedata", "metal", 0.1, 100.0, 6, now),
                WatchlistEntity("USD/JPY", "USD/JPY", "twelvedata", "forex", 0.01, 100_000.0, 7, now),
                WatchlistEntity("QQQ", "QQQ (Proksi NAS100)", "twelvedata", "etf", 0.01, 1.0, 8, now),
                WatchlistEntity("SPY", "SPY (Proksi SPX)", "twelvedata", "etf", 0.01, 1.0, 9, now),
                WatchlistEntity("DIA", "DIA (Proksi US30)", "twelvedata", "etf", 0.01, 1.0, 10, now)
            )
            db.watchlistDao().upsertAll(defaults)
        }
    }

    fun observeCandles(symbol: String, tf: Timeframe): Flow<List<Candle>> =
        db.candleDao().observeCandles(symbol, tf.code).map { list ->
            list.map { Candle(it.t, it.open, it.high, it.low, it.close, it.volume, it.closed) }
        }

    suspend fun getCandles(symbol: String, tf: Timeframe): List<Candle> =
        db.candleDao().getCandles(symbol, tf.code).map {
            Candle(it.t, it.open, it.high, it.low, it.close, it.volume, it.closed)
        }

    suspend fun loadCandles(symbol: String, tf: Timeframe, demoMode: Boolean): Result<List<Candle>> =
        withContext(Dispatchers.IO) {
            if (demoMode) {
                val candles = DemoDataGenerator.generateCandles(symbol, tf, 260)
                saveCandles(symbol, tf, candles)
                updateTickerFromCandles(symbol, candles)
                _feedStatus.value = FeedStatus(
                    mode = FeedMode.DEMO,
                    lastUpdatedMs = System.currentTimeMillis(),
                    latencyMs = 2,
                    activeProvider = "Simulasi Lokal"
                )
                return@withContext Result.success(candles)
            }

            val isBinance = symbol.uppercase().endsWith("USDT")
            val result = if (isBinance) {
                binance.fetchCandles(symbol, tf, 300)
            } else {
                twelveData.fetchCandles(symbol, tf, 300)
            }

            result.fold(
                onSuccess = { (candles, latency) ->
                    saveCandles(symbol, tf, candles)
                    updateTickerFromCandles(symbol, candles)
                    _feedStatus.value = FeedStatus(
                        mode = if (isBinance) FeedMode.REALTIME_WS else FeedMode.POLLING,
                        lastUpdatedMs = System.currentTimeMillis(),
                        latencyMs = latency,
                        pollIntervalSec = if (isBinance) 0 else (tf.millis / 1000L).toInt().coerceAtLeast(60),
                        activeProvider = if (isBinance) "Binance" else "Twelve Data"
                    )
                    if (isBinance) {
                        binance.startKlineStream(symbol, tf) { live ->
                            _feedStatus.value = binance.wsStatus.value
                            _liveCandle.value = Triple(symbol, tf, live)
                            val prevMap = _tickerPrices.value.toMutableMap()
                            val old = prevMap[symbol]
                            val pct = if (old != null && old.first > 0) ((live.close - old.first) / old.first) * 100.0 else 0.0
                            prevMap[symbol] = live.close to pct
                            _tickerPrices.value = prevMap
                        }
                    } else {
                        binance.stopStream()
                    }
                    Result.success(candles)
                },
                onFailure = { err ->
                    val cached = getCandles(symbol, tf)
                    _feedStatus.value = FeedStatus(
                        mode = if (cached.isNotEmpty()) FeedMode.DELAYED else FeedMode.OFFLINE,
                        lastUpdatedMs = cached.lastOrNull()?.t ?: 0L,
                        lastError = err.message ?: "Gagal mengambil data",
                        activeProvider = if (isBinance) "Binance" else "Twelve Data"
                    )
                    if (cached.isNotEmpty()) Result.success(cached) else Result.failure(err)
                }
            )
        }

    suspend fun upsertLiveCandle(symbol: String, tf: Timeframe, candle: Candle) {
        db.candleDao().upsert(
            CandleEntity(symbol, tf.code, candle.t, candle.open, candle.high, candle.low, candle.close, candle.volume, candle.closed)
        )
        val prevMap = _tickerPrices.value.toMutableMap()
        val old = prevMap[symbol]
        val pct = if (old != null && old.first > 0) ((candle.close - old.first) / old.first) * 100.0 else 0.0
        prevMap[symbol] = candle.close to pct
        _tickerPrices.value = prevMap
    }

    private suspend fun saveCandles(symbol: String, tf: Timeframe, candles: List<Candle>) {
        if (candles.isEmpty()) return
        val entities = candles.map {
            CandleEntity(symbol, tf.code, it.t, it.open, it.high, it.low, it.close, it.volume, it.closed)
        }
        db.candleDao().upsertAll(entities)
        db.candleDao().trimRetention(symbol, tf.code, MadiDatabase.retentionLimit(tf.code))
    }

    private fun updateTickerFromCandles(symbol: String, candles: List<Candle>) {
        if (candles.size < 2) return
        val last = candles.last().close
        val ref = candles[(candles.size - 24).coerceAtLeast(0)].close
        val pct = if (ref > 0) ((last - ref) / ref) * 100.0 else 0.0
        val map = _tickerPrices.value.toMutableMap()
        map[symbol] = last to pct
        _tickerPrices.value = map
    }

    suspend fun runStrategyScan(
        symbol: String,
        tf: Timeframe,
        candles: List<Candle>,
        smc: SmcSnapshot,
        persist: Boolean = true
    ): List<GeneratedSignal> = withContext(Dispatchers.Default) {
        val p = prefs.preferences.first()
        val now = System.currentTimeMillis()
        val currencies = SymbolMapper.currenciesForNewsBlackout(symbol)
        val highNews = db.calendarDao().getHighImpactBetween(now - 30 * 60_000L, now + 30 * 60_000L)
        val blackout = highNews.any { it.currency.uppercase() in currencies }
        val dayAgo = now - 86_400_000L
        val countToday = db.signalDao().countSince(symbol, dayAgo)

        val (generated, filterReason) = StrategyEngine.evaluateAll(
            symbol = symbol,
            tf = tf,
            rawCandles = candles,
            smc = smc,
            activeIds = p.activeStrategies,
            filters = GlobalFilterConfig(
                minRr = p.minRr,
                maxSignalsPerDay = p.maxSignalsPerDay,
                newsBlackoutActive = blackout,
                nowMs = now,
                checkStaleness = !p.demoMode
            ),
            todaySignalCount = countToday
        )
        _lastFilterReason.value = filterReason
        if (persist && generated.isNotEmpty()) {
            val active = db.signalDao().getActiveBySymbol(symbol)
            for (sig in generated) {
                val duplicate = active.any {
                    it.strategy == sig.strategy.code &&
                        it.direction == sig.direction.name &&
                        kotlin.math.abs(it.entry - sig.entry) / sig.entry.coerceAtLeast(1e-9) < 0.002
                }
                if (!duplicate) {
                    db.signalDao().insert(sig.toEntity(now))
                }
            }
        }
        generated
    }

    suspend fun refreshNews(): Result<Int> = withContext(Dispatchers.IO) {
        val p = prefs.preferences.first()
        val collected = mutableListOf<NewsEntity>()
        var anyError: Throwable? = null

        finnhub.fetchNews("forex").onSuccess { collected.addAll(it) }.onFailure { anyError = it }
        finnhub.fetchNews("crypto").onSuccess { collected.addAll(it) }
        for (feed in p.customRssUrls) {
            val label = if (feed.contains("federalreserve")) "Fed RSS" else "RSS"
            rss.fetchFeed(feed, label).onSuccess { collected.addAll(it) }.onFailure { if (anyError == null) anyError = it }
        }
        gdelt.fetchMacroHeadlines().onSuccess { collected.addAll(it) }

        if (collected.isNotEmpty()) {
            db.newsDao().insertAll(collected)
            db.newsDao().pruneOlderThan(System.currentTimeMillis() - 7 * 86_400_000L)
            db.jobDao().upsert(JobEntity("news_sync", System.currentTimeMillis(), "OK (${collected.size} berita)"))
            Result.success(collected.size)
        } else {
            db.jobDao().upsert(JobEntity("news_sync", System.currentTimeMillis(), "Gagal: ${anyError?.message ?: "Kosong"}"))
            Result.failure(anyError ?: IllegalStateException("Tidak ada berita baru"))
        }
    }

    suspend fun refreshCalendar(force: Boolean = false): Result<Int> = withContext(Dispatchers.IO) {
        val last = db.calendarDao().getLastFetchedAt() ?: 0L
        val now = System.currentTimeMillis()
        if (!force && now - last < 30 * 60_000L) {
            return@withContext Result.success(0)
        }
        forexFactory.fetchWeeklyCalendar().fold(
            onSuccess = { events ->
                if (events.isNotEmpty()) {
                    db.calendarDao().upsertAll(events)
                }
                db.jobDao().upsert(JobEntity("calendar_sync", now, "OK (${events.size} event)"))
                Result.success(events.size)
            },
            onFailure = { err ->
                db.jobDao().upsert(JobEntity("calendar_sync", now, "Cache digunakan (${err.message})"))
                Result.failure(err)
            }
        )
    }

    suspend fun refreshFundamentals() = withContext(Dispatchers.IO) {
        _fredData.value = fred.fetchAllSeries()
        fearGreed.fetchLatest().onSuccess { _fearGreed.value = it }
        binance.fetchFundingRate("BTCUSDT").onSuccess { _fundingRate.value = it }.onFailure { _fundingRate.value = null }
        db.jobDao().upsert(JobEntity("fundamental_sync", System.currentTimeMillis(), "Selesai"))
    }

    suspend fun addApiKey(provider: String, label: String, rawKey: String) {
        val clean = rawKey.trim()
        if (clean.isEmpty()) return
        val encrypted = keyVault.encrypt(clean)
        db.apiKeyDao().insert(
            ApiKeyEntity(
                provider = provider.lowercase(),
                label = label.ifBlank { "${provider.uppercase()} Key" },
                encryptedKey = encrypted,
                maskedPreview = KeyVault.maskKey(clean),
                status = "active"
            )
        )
    }

    suspend fun deleteApiKey(id: Long) {
        db.apiKeyDao().deleteById(id)
    }

    suspend fun getQuotaStatuses(): List<QuotaStatus> = withContext(Dispatchers.IO) {
        val keys = db.apiKeyDao().observeAll().first()
        val now = System.currentTimeMillis()
        keys.map { k ->
            val (limMin, limDay) = when (k.provider) {
                "twelvedata" -> 8 to 800
                "finnhub" -> 60 to 5000
                "fred" -> 120 to 10000
                else -> 60 to 1000
            }
            val bucket = rateLimiter.bucketFor(k.provider, k.id, limMin, limDay)
            QuotaStatus(
                provider = k.provider,
                keyLabel = k.label,
                maskedKey = k.maskedPreview,
                usedMinute = maxOf(k.usedMinute, bucket.usedMinute(now)),
                limitMinute = limMin,
                usedDay = maxOf(k.usedToday, bucket.usedDay(now)),
                limitDay = limDay,
                status = if (now < k.cooldownUntil) "cooling" else k.status,
                cooldownUntil = k.cooldownUntil,
                lastError = k.lastError
            )
        }
    }

    suspend fun addWatchlistItem(symbol: String, provider: String, assetClass: String) {
        val clean = symbol.trim().uppercase()
        if (clean.isEmpty()) return
        val nextSort = (db.watchlistDao().getAll().maxOfOrNull { it.sort } ?: 0) + 1
        db.watchlistDao().upsert(
            WatchlistEntity(
                symbol = clean,
                displayName = clean,
                provider = provider,
                assetClass = assetClass,
                pipSize = if (clean.contains("JPY")) 0.01 else if (assetClass == "forex") 0.0001 else 0.1,
                contractSize = if (assetClass == "forex") 100_000.0 else 1.0,
                sort = nextSort,
                addedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun removeWatchlistItem(symbol: String) = db.watchlistDao().delete(symbol)

    suspend fun updateSignalStatus(id: Long, status: String) {
        val resolved = if (status in setOf("TP1", "TP2", "TP3", "SL", "CANCELLED")) System.currentTimeMillis() else null
        db.signalDao().updateStatus(id, status, resolved)
    }

    suspend fun addJournalEntry(entry: JournalEntity) = db.journalDao().insert(entry)
    suspend fun deleteJournalEntry(entry: JournalEntity) = db.journalDao().delete(entry)

    suspend fun saveAndTestMt5(
        label: String,
        provider: String,
        token: String,
        accountId: String,
        bridgeUrl: String
    ): Result<String> {
        val testResult = if (provider == "metaapi") {
            mt5Client.testMetaApi(token, accountId)
        } else {
            mt5Client.testBridge(bridgeUrl, token)
        }
        val status = if (testResult.isSuccess) "connected" else "error"
        db.mt5Dao().upsert(
            Mt5Entity(
                label = label.ifBlank { if (provider == "metaapi") "MetaAPI" else "Bridge" },
                provider = provider,
                encryptedToken = keyVault.encrypt(token),
                accountId = accountId.trim(),
                bridgeUrl = bridgeUrl.trim(),
                status = status
            )
        )
        return testResult
    }

    suspend fun loadMt5Positions(): Result<List<Mt5Position>> {
        val acc = db.mt5Dao().getPrimary() ?: return Result.failure(IllegalStateException("Akun MT5 belum dikonfigurasi"))
        val token = keyVault.decrypt(acc.encryptedToken).orEmpty()
        return mt5Client.fetchPositions(acc.provider, token, acc.accountId, acc.bridgeUrl)
    }

    suspend fun loadMt5History(): Result<List<Mt5HistoryTrade>> {
        val acc = db.mt5Dao().getPrimary() ?: return Result.failure(IllegalStateException("Akun MT5 belum dikonfigurasi"))
        val token = keyVault.decrypt(acc.encryptedToken).orEmpty()
        return mt5Client.fetchHistory(acc.provider, token, acc.accountId, acc.bridgeUrl)
    }

    suspend fun recordJob(name: String, status: String) {
        db.jobDao().upsert(JobEntity(name, System.currentTimeMillis(), status))
    }

    private fun GeneratedSignal.toEntity(now: Long): SignalEntity {
        val arr = JSONArray()
        checklist.forEach {
            arr.put(
                JSONObject()
                    .put("label", it.label)
                    .put("passed", it.passed)
                    .put("points", it.points)
            )
        }
        return SignalEntity(
            symbol = symbol,
            tf = tf,
            strategy = strategy.code,
            direction = direction.name,
            entry = entry,
            sl = sl,
            tp1 = tp1,
            tp2 = tp2,
            tp3 = tp3,
            rr = rr,
            score = score,
            grade = grade.letter,
            model = model,
            reasonsJson = arr.toString(),
            status = "PENDING",
            createdAt = now
        )
    }

    companion object {
        fun computeSmc(candles: List<Candle>): SmcSnapshot = SmcAnalyzer.analyze(candles)
    }
}
