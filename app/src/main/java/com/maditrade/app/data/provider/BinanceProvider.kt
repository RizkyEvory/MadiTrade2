package com.maditrade.app.data.provider

import com.maditrade.app.domain.model.Candle
import com.maditrade.app.domain.model.FeedMode
import com.maditrade.app.domain.model.FeedStatus
import com.maditrade.app.domain.model.Timeframe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject

interface MarketDataProvider {
    val name: String
    suspend fun fetchCandles(symbol: String, tf: Timeframe, limit: Int = 300): Result<Pair<List<Candle>, Long>>
}

class BinanceProvider(
    private val client: OkHttpClient
) : MarketDataProvider {

    override val name: String = "Binance"

    private val restHosts = listOf(
        "https://api.binance.com",
        "https://data-api.binance.vision"
    )
    private val wsHosts = listOf(
        "wss://stream.binance.com:9443",
        "wss://data-stream.binance.vision"
    )

    private var activeWs: WebSocket? = null
    private var activeHostIdx = 0
    private var wsOpenedAtMs = 0L

    private val _wsStatus = MutableStateFlow(FeedStatus(mode = FeedMode.OFFLINE, activeProvider = name))
    val wsStatus: StateFlow<FeedStatus> = _wsStatus

    override suspend fun fetchCandles(symbol: String, tf: Timeframe, limit: Int): Result<Pair<List<Candle>, Long>> =
        withContext(Dispatchers.IO) {
            val clean = symbol.uppercase().replace("/", "")
            val safeLimit = limit.coerceIn(10, 1000)
            var lastError: Throwable? = null
            for (host in restHosts) {
                val start = System.currentTimeMillis()
                val url = "$host/api/v3/klines?symbol=$clean&interval=${tf.binance}&limit=$safeLimit"
                try {
                    val req = Request.Builder().url(url).build()
                    client.newCall(req).execute().use { res ->
                        if (!res.isSuccessful) {
                            lastError = IllegalStateException("Binance HTTP ${res.code}")
                            return@use
                        }
                        val body = res.body?.string().orEmpty()
                        val latency = System.currentTimeMillis() - start
                        val arr = JSONArray(body)
                        val now = System.currentTimeMillis()
                        val list = ArrayList<Candle>(arr.length())
                        for (i in 0 until arr.length()) {
                            val row = arr.getJSONArray(i)
                            val openTime = row.getLong(0)
                            val closeTime = row.getLong(6)
                            list.add(
                                Candle(
                                    t = openTime,
                                    open = row.getString(1).toDouble(),
                                    high = row.getString(2).toDouble(),
                                    low = row.getString(3).toDouble(),
                                    close = row.getString(4).toDouble(),
                                    volume = row.getString(5).toDouble(),
                                    closed = closeTime < now
                                )
                            )
                        }
                        return@withContext Result.success(list to latency)
                    }
                } catch (t: Throwable) {
                    lastError = t
                }
            }
            Result.failure(lastError ?: IllegalStateException("Gagal menghubungi Binance"))
        }

    fun startKlineStream(
        symbol: String,
        tf: Timeframe,
        onCandle: (Candle) -> Unit
    ) {
        stopStream()
        val stream = "${symbol.lowercase().replace("/", "")}@kline_${tf.binance}"
        val host = wsHosts[activeHostIdx % wsHosts.size]
        val url = "$host/stream?streams=$stream"
        val connectStart = System.currentTimeMillis()
        wsOpenedAtMs = connectStart

        val req = Request.Builder().url(url).build()
        activeWs = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val latency = System.currentTimeMillis() - connectStart
                _wsStatus.value = FeedStatus(
                    mode = FeedMode.REALTIME_WS,
                    lastUpdatedMs = System.currentTimeMillis(),
                    latencyMs = latency,
                    activeProvider = name
                )
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    val root = JSONObject(text)
                    val data = root.optJSONObject("data") ?: return
                    val k = data.optJSONObject("k") ?: return
                    val candle = Candle(
                        t = k.getLong("t"),
                        open = k.getString("o").toDouble(),
                        high = k.getString("h").toDouble(),
                        low = k.getString("l").toDouble(),
                        close = k.getString("c").toDouble(),
                        volume = k.getString("v").toDouble(),
                        closed = k.optBoolean("x", false)
                    )
                    val eventTime = data.optLong("E", System.currentTimeMillis())
                    val latency = (System.currentTimeMillis() - eventTime).coerceAtLeast(1L)
                    _wsStatus.value = FeedStatus(
                        mode = FeedMode.REALTIME_WS,
                        lastUpdatedMs = System.currentTimeMillis(),
                        latencyMs = latency,
                        activeProvider = name
                    )
                    onCandle(candle)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                activeHostIdx = (activeHostIdx + 1) % wsHosts.size
                _wsStatus.value = FeedStatus(
                    mode = FeedMode.OFFLINE,
                    lastUpdatedMs = _wsStatus.value.lastUpdatedMs,
                    lastError = t.message ?: "WebSocket terputus",
                    activeProvider = name
                )
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _wsStatus.value = _wsStatus.value.copy(mode = FeedMode.OFFLINE)
            }
        })
    }

    fun needsReconnect24h(nowMs: Long = System.currentTimeMillis()): Boolean {
        return wsOpenedAtMs > 0 && (nowMs - wsOpenedAtMs) > 23 * 3600_000L
    }

    fun stopStream() {
        activeWs?.close(1000, "switch")
        activeWs = null
    }

    suspend fun fetchFundingRate(symbol: String): Result<Double> = withContext(Dispatchers.IO) {
        val clean = symbol.uppercase().replace("/", "")
        runCatching {
            val req = Request.Builder()
                .url("https://fapi.binance.com/fapi/v1/premiumIndex?symbol=$clean")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) error("Funding HTTP ${res.code}")
                val obj = JSONObject(res.body?.string().orEmpty())
                obj.getString("lastFundingRate").toDouble()
            }
        }
    }
}
