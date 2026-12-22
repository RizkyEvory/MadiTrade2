package com.maditrade.app.data.provider

import com.maditrade.app.data.db.ApiKeyDao
import com.maditrade.app.data.keys.KeyVault
import com.maditrade.app.data.net.RateLimiter
import com.maditrade.app.domain.model.Candle
import com.maditrade.app.domain.model.Timeframe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class TwelveDataProvider(
    private val client: OkHttpClient,
    private val apiKeyDao: ApiKeyDao,
    private val keyVault: KeyVault,
    private val rateLimiter: RateLimiter
) : MarketDataProvider {

    override val name: String = "TwelveData"

    private val limitPerMinute = 8
    private val limitPerDay = 800

    override suspend fun fetchCandles(symbol: String, tf: Timeframe, limit: Int): Result<Pair<List<Candle>, Long>> =
        withContext(Dispatchers.IO) {
            val keys = apiKeyDao.getByProvider("twelvedata")
            if (keys.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("Kunci API Twelve Data belum diatur (Pengaturan → Kunci API)")
                )
            }
            val now = System.currentTimeMillis()
            val outputSize = limit.coerceIn(20, 500)
            var lastErr = "Semua kunci Twelve Data sedang cooling/batas kuota"

            for (keyEntity in keys) {
                if (now < keyEntity.cooldownUntil) continue
                val rawKey = keyVault.decrypt(keyEntity.encryptedKey) ?: continue
                if (!rateLimiter.acquire("twelvedata", keyEntity.id, limitPerMinute, limitPerDay, now)) {
                    lastErr = "Batas kuota Twelve Data (8/mnt atau 800/hari) tercapai"
                    continue
                }
                val start = System.currentTimeMillis()
                val url = "https://api.twelvedata.com/time_series?symbol=$symbol&interval=${tf.twelveData}&outputsize=$outputSize&timezone=UTC"
                val req = Request.Builder()
                    .url(url)
                    .header("Authorization", "apikey $rawKey")
                    .build()

                try {
                    client.newCall(req).execute().use { res ->
                        val latency = System.currentTimeMillis() - start
                        val bucket = rateLimiter.bucketFor("twelvedata", keyEntity.id, limitPerMinute, limitPerDay)
                        apiKeyDao.updateUsage(
                            keyEntity.id,
                            bucket.usedMinute(System.currentTimeMillis()),
                            bucket.usedDay(System.currentTimeMillis())
                        )

                        if (res.code == 429) {
                            val retryAfter = res.header("Retry-After")?.toLongOrNull() ?: 60L
                            rateLimiter.mark429("twelvedata", keyEntity.id, limitPerMinute, limitPerDay, retryAfter)
                            apiKeyDao.updateStatus(
                                keyEntity.id,
                                "cooling",
                                System.currentTimeMillis() + retryAfter * 1000L,
                                "HTTP 429 Too Many Requests"
                            )
                            lastErr = "Rate limit 429, merotasi kunci..."
                            return@use
                        }
                        if (!res.isSuccessful) {
                            lastErr = "Twelve Data HTTP ${res.code}"
                            apiKeyDao.updateStatus(keyEntity.id, "error", 0L, lastErr)
                            return@use
                        }
                        val body = res.body?.string().orEmpty()
                        val root = JSONObject(body)
                        if (root.optString("status") == "error") {
                            lastErr = root.optString("message", "Error dari Twelve Data")
                            apiKeyDao.updateStatus(keyEntity.id, "error", 0L, lastErr)
                            return@use
                        }
                        val values = root.optJSONArray("values")
                        if (values == null || values.length() == 0) {
                            lastErr = "Data candle kosong dari Twelve Data"
                            return@use
                        }
                        val candles = ArrayList<Candle>(values.length())
                        for (i in values.length() - 1 downTo 0) {
                            val row = values.getJSONObject(i)
                            val ts = parseUtcTime(row.getString("datetime"))
                            candles.add(
                                Candle(
                                    t = ts,
                                    open = row.getString("open").toDouble(),
                                    high = row.getString("high").toDouble(),
                                    low = row.getString("low").toDouble(),
                                    close = row.getString("close").toDouble(),
                                    volume = row.optString("volume", "0").toDoubleOrNull() ?: 0.0,
                                    closed = i > 0
                                )
                            )
                        }
                        apiKeyDao.updateStatus(keyEntity.id, "active", 0L, "")
                        return@withContext Result.success(candles to latency)
                    }
                } catch (t: Throwable) {
                    lastErr = t.message ?: "Koneksi Twelve Data gagal"
                }
            }
            Result.failure(IllegalStateException(lastErr))
        }

    private fun parseUtcTime(dt: String): Long {
        val patterns = listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd")
        for (p in patterns) {
            runCatching {
                val fmt = SimpleDateFormat(p, Locale.US)
                fmt.timeZone = TimeZone.getTimeZone("UTC")
                return fmt.parse(dt)?.time ?: System.currentTimeMillis()
            }
        }
        return System.currentTimeMillis()
    }
}
