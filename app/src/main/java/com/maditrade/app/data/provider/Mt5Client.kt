package com.maditrade.app.data.provider

import com.maditrade.app.domain.model.Mt5HistoryTrade
import com.maditrade.app.domain.model.Mt5Position
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

class Mt5Client(private val client: OkHttpClient) {

    suspend fun testMetaApi(token: String, accountId: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (token.isBlank() || accountId.isBlank()) error("Token dan Account ID wajib diisi")
            val url = "https://mt-client-api-v1.agiliumtrade.ai/v2/users/current/accounts/$accountId"
            val req = Request.Builder()
                .url(url)
                .header("auth-token", token.trim())
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) error("MetaAPI HTTP ${res.code}")
                val obj = JSONObject(res.body?.string().orEmpty())
                val name = obj.optString("name", accountId)
                val state = obj.optString("state", "UNKNOWN")
                "$name ($state)"
            }
        }
    }

    suspend fun testBridge(baseUrl: String, token: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = baseUrl.trim().trimEnd('/')
            if (!clean.startsWith("https://")) error("URL Bridge wajib menggunakan HTTPS")
            val builder = Request.Builder().url("$clean/health")
            if (token.isNotBlank()) builder.header("Authorization", "Bearer ${token.trim()}")
            client.newCall(builder.build()).execute().use { res ->
                if (!res.isSuccessful) error("Bridge /health HTTP ${res.code}")
                "Bridge aktif (HTTP ${res.code})"
            }
        }
    }

    suspend fun fetchPositions(provider: String, token: String, accountId: String, bridgeUrl: String): Result<List<Mt5Position>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = if (provider == "metaapi") {
                    val url = "https://mt-client-api-v1.agiliumtrade.ai/users/current/accounts/$accountId/positions"
                    Request.Builder().url(url).header("auth-token", token.trim()).build()
                } else {
                    val clean = bridgeUrl.trim().trimEnd('/')
                    if (!clean.startsWith("https://")) error("URL Bridge wajib HTTPS")
                    Request.Builder().url("$clean/positions").apply {
                        if (token.isNotBlank()) header("Authorization", "Bearer ${token.trim()}")
                    }.build()
                }
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) error("MT5 Positions HTTP ${res.code}")
                    val arr = JSONArray(res.body?.string().orEmpty())
                    val out = mutableListOf<Mt5Position>()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        out.add(
                            Mt5Position(
                                id = o.optString("id", "$i"),
                                symbol = o.optString("symbol", "-"),
                                direction = if (o.optString("type").contains("SELL", true)) "SHORT" else "LONG",
                                volume = o.optDouble("volume", 0.0),
                                openPrice = o.optDouble("openPrice", 0.0),
                                currentPrice = o.optDouble("currentPrice", 0.0),
                                profit = o.optDouble("profit", 0.0),
                                openTime = o.optString("time", "-")
                            )
                        )
                    }
                    out
                }
            }
        }

    suspend fun fetchHistory(provider: String, token: String, accountId: String, bridgeUrl: String): Result<List<Mt5HistoryTrade>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = if (provider == "metaapi") {
                    val url = "https://mt-client-api-v1.agiliumtrade.ai/users/current/accounts/$accountId/history-deals/time/1970-01-01T00:00:00.000Z/2099-01-01T00:00:00.000Z?limit=10"
                    Request.Builder().url(url).header("auth-token", token.trim()).build()
                } else {
                    val clean = bridgeUrl.trim().trimEnd('/')
                    if (!clean.startsWith("https://")) error("URL Bridge wajib HTTPS")
                    Request.Builder().url("$clean/history?limit=10").apply {
                        if (token.isNotBlank()) header("Authorization", "Bearer ${token.trim()}")
                    }.build()
                }
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) error("MT5 History HTTP ${res.code}")
                    val body = res.body?.string().orEmpty()
                    val arr = if (body.trimStart().startsWith("[")) {
                        JSONArray(body)
                    } else {
                        JSONObject(body).optJSONArray("deals") ?: JSONArray()
                    }
                    val out = mutableListOf<Mt5HistoryTrade>()
                    for (i in 0 until minOf(arr.length(), 10)) {
                        val o = arr.getJSONObject(i)
                        out.add(
                            Mt5HistoryTrade(
                                id = o.optString("id", "$i"),
                                symbol = o.optString("symbol", "-"),
                                direction = if (o.optString("type").contains("SELL", true)) "SHORT" else "LONG",
                                volume = o.optDouble("volume", 0.0),
                                closePrice = o.optDouble("price", 0.0),
                                profit = o.optDouble("profit", 0.0),
                                closeTime = o.optString("time", "-")
                            )
                        )
                    }
                    out
                }
            }
        }
}
