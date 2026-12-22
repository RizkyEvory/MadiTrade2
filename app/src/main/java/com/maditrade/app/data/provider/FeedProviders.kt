package com.maditrade.app.data.provider

import com.maditrade.app.data.db.ApiKeyDao
import com.maditrade.app.data.db.CalendarEntity
import com.maditrade.app.data.db.NewsEntity
import com.maditrade.app.data.keys.KeyVault
import com.maditrade.app.data.net.RateLimiter
import com.maditrade.app.domain.model.FearGreedSnapshot
import com.maditrade.app.domain.model.FredObservation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object NewsImpactScorer {
    private val highKeywords = setOf(
        "fomc", "fed", "rate decision", "cpi", "nfp", "payroll", "inflation",
        "ecb", "boj", "boe", "powell", "war", "sanction", "bankruptcy",
        "sec", "etf approval", "default", "gdp", "emergency", "recession"
    )
    private val mediumKeywords = setOf(
        "pmi", "retail sales", "yield", "treasury", "dollar", "gold", "oil",
        "opec", "bitcoin", "ethereum", "tariff", "jobs", "unemployment", "ppi"
    )

    fun score(title: String, summary: String = ""): String {
        val lower = "$title $summary".lowercase()
        if (highKeywords.any { lower.contains(it) }) return "HIGH"
        if (mediumKeywords.any { lower.contains(it) }) return "MEDIUM"
        return "LOW"
    }

    fun hashTitle(title: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(title.trim().lowercase().toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }
}

class FinnhubProvider(
    private val client: OkHttpClient,
    private val apiKeyDao: ApiKeyDao,
    private val keyVault: KeyVault,
    private val rateLimiter: RateLimiter
) {
    suspend fun fetchNews(category: String = "forex"): Result<List<NewsEntity>> = withContext(Dispatchers.IO) {
        val keys = apiKeyDao.getByProvider("finnhub")
        if (keys.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Kunci Finnhub belum diatur"))
        }
        val keyEntity = keys.firstOrNull { System.currentTimeMillis() >= it.cooldownUntil }
            ?: return@withContext Result.failure(IllegalStateException("Semua kunci Finnhub cooling"))
        val raw = keyVault.decrypt(keyEntity.encryptedKey)
            ?: return@withContext Result.failure(IllegalStateException("Gagal dekripsi kunci Finnhub"))
        if (!rateLimiter.acquire("finnhub", keyEntity.id, 60, 5000)) {
            return@withContext Result.failure(IllegalStateException("Batas kuota Finnhub 60/mnt tercapai"))
        }
        runCatching {
            val req = Request.Builder()
                .url("https://finnhub.io/api/v1/news?category=$category")
                .header("X-Finnhub-Token", raw)
                .build()
            client.newCall(req).execute().use { res ->
                if (res.code == 429) {
                    rateLimiter.mark429("finnhub", keyEntity.id, 60, 5000, 60)
                    error("Finnhub HTTP 429")
                }
                if (!res.isSuccessful) error("Finnhub HTTP ${res.code}")
                val arr = JSONArray(res.body?.string().orEmpty())
                val out = mutableListOf<NewsEntity>()
                for (i in 0 until minOf(arr.length(), 40)) {
                    val obj = arr.getJSONObject(i)
                    val headline = obj.optString("headline").trim()
                    if (headline.isBlank()) continue
                    val summary = obj.optString("summary").trim()
                    val hash = NewsImpactScorer.hashTitle(headline)
                    out.add(
                        NewsEntity(
                            id = "fh_${obj.optLong("id", hash.hashCode().toLong())}",
                            titleHash = hash,
                            title = headline,
                            summary = summary,
                            source = obj.optString("source", "Finnhub"),
                            url = obj.optString("url", ""),
                            publishedAt = obj.optLong("datetime", 0L) * 1000L,
                            impact = NewsImpactScorer.score(headline, summary),
                            category = category
                        )
                    )
                }
                out
            }
        }
    }
}

class ForexFactoryProvider(private val client: OkHttpClient) {
    suspend fun fetchWeeklyCalendar(): Result<List<CalendarEntity>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://nfs.faireconomy.media/ff_calendar_thisweek.json")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) error("Kalender FF HTTP ${res.code}")
                val arr = JSONArray(res.body?.string().orEmpty())
                val now = System.currentTimeMillis()
                val events = ArrayList<CalendarEntity>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val title = obj.optString("title").trim()
                    val country = obj.optString("country").trim()
                    val dateStr = obj.optString("date").trim()
                    val impact = obj.optString("impact", "Low").trim()
                    val dt = parseIsoUtc(dateStr) ?: continue
                    val id = NewsImpactScorer.hashTitle("$country|$title|$dateStr")
                    events.add(
                        CalendarEntity(
                            id = id,
                            title = title,
                            currency = country,
                            datetimeUtc = dt,
                            impact = impact,
                            forecast = obj.optString("forecast", "-").ifBlank { "-" },
                            previous = obj.optString("previous", "-").ifBlank { "-" },
                            fetchedAt = now
                        )
                    )
                }
                events
            }
        }
    }

    private fun parseIsoUtc(raw: String): Long? {
        if (raw.isBlank()) return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss"
        )
        for (p in patterns) {
            runCatching {
                val sdf = SimpleDateFormat(p, Locale.US)
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                val parsed = sdf.parse(raw)
                if (parsed != null) return parsed.time
            }
        }
        return null
    }
}

class RssProvider(private val client: OkHttpClient) {
    suspend fun fetchFeed(feedUrl: String, sourceLabel: String = "RSS"): Result<List<NewsEntity>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!feedUrl.startsWith("https://")) error("Hanya URL HTTPS diizinkan")
                val req = Request.Builder().url(feedUrl).build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) error("RSS HTTP ${res.code}")
                    val xml = res.body?.string().orEmpty()
                    parseRss(xml, sourceLabel)
                }
            }
        }

    private fun parseRss(xml: String, sourceLabel: String): List<NewsEntity> {
        val list = mutableListOf<NewsEntity>()
        val factory = XmlPullParserFactory.newInstance()
        factory.isNamespaceAware = false
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var inItem = false
        var tag = ""
        var title = ""
        var desc = ""
        var link = ""
        var pubDate = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && list.size < 25) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    tag = parser.name.lowercase()
                    if (tag == "item" || tag == "entry") {
                        inItem = true
                        title = ""
                        desc = ""
                        link = ""
                        pubDate = ""
                    }
                    if (inItem && tag == "link") {
                        val href = parser.getAttributeValue(null, "href")
                        if (!href.isNullOrBlank()) link = href
                    }
                }
                XmlPullParser.TEXT -> if (inItem) {
                    val t = parser.text.orEmpty().trim()
                    when (tag) {
                        "title" -> title += t
                        "description", "summary" -> desc += t
                        "link" -> if (link.isBlank()) link = t
                        "pubdate", "updated" -> pubDate = t
                    }
                }
                XmlPullParser.END_TAG -> {
                    val endName = parser.name.lowercase()
                    if ((endName == "item" || endName == "entry") && inItem) {
                        inItem = false
                        val cleanTitle = title.replace(Regex("<[^>]*>"), "").trim()
                        val cleanDesc = desc.replace(Regex("<[^>]*>"), "").trim().take(240)
                        if (cleanTitle.isNotBlank()) {
                            val hash = NewsImpactScorer.hashTitle(cleanTitle)
                            list.add(
                                NewsEntity(
                                    id = "rss_$hash",
                                    titleHash = hash,
                                    title = cleanTitle,
                                    summary = cleanDesc,
                                    source = sourceLabel,
                                    url = link,
                                    publishedAt = parseRfcDate(pubDate),
                                    impact = NewsImpactScorer.score(cleanTitle, cleanDesc),
                                    category = "central_bank"
                                )
                            )
                        }
                    }
                    tag = ""
                }
            }
            eventType = parser.next()
        }
        return list
    }

    private fun parseRfcDate(raw: String): Long {
        val formats = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "yyyy-MM-dd'T'HH:mm:ssXXX"
        )
        for (f in formats) {
            runCatching {
                val sdf = SimpleDateFormat(f, Locale.US)
                sdf.parse(raw)?.let { return it.time }
            }
        }
        return System.currentTimeMillis()
    }
}

class GdeltProvider(private val client: OkHttpClient) {
    private var lastCallMs = 0L

    suspend fun fetchMacroHeadlines(query: String = "forex OR \"federal reserve\" OR bitcoin"): Result<List<NewsEntity>> =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            if (now - lastCallMs < 5_000L) {
                return@withContext Result.failure(IllegalStateException("GDELT dibatasi 1 req/5 dtk"))
            }
            lastCallMs = now
            runCatching {
                val encoded = URLEncoder.encode(query, "UTF-8")
                val url = "https://api.gdeltproject.org/api/v2/doc/doc?query=$encoded&mode=artlist&maxrecords=15&format=json"
                val req = Request.Builder().url(url).build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) error("GDELT HTTP ${res.code}")
                    val root = JSONObject(res.body?.string().orEmpty())
                    val articles = root.optJSONArray("articles") ?: return@use emptyList()
                    val out = mutableListOf<NewsEntity>()
                    for (i in 0 until articles.length()) {
                        val a = articles.getJSONObject(i)
                        val title = a.optString("title").trim()
                        if (title.isBlank()) continue
                        val hash = NewsImpactScorer.hashTitle(title)
                        out.add(
                            NewsEntity(
                                id = "gdelt_$hash",
                                titleHash = hash,
                                title = title,
                                summary = a.optString("domain", "GDELT"),
                                source = a.optString("domain", "GDELT"),
                                url = a.optString("url", ""),
                                publishedAt = now,
                                impact = NewsImpactScorer.score(title),
                                category = "general"
                            )
                        )
                    }
                    out
                }
            }
        }
}

class FredProvider(
    private val client: OkHttpClient,
    private val apiKeyDao: ApiKeyDao,
    private val keyVault: KeyVault
) {
    val defaultSeries = listOf(
        Triple("FEDFUNDS", "Suku Bunga Fed Funds", "%"),
        Triple("CPIAUCSL", "CPI AS (Indeks Harga)", "idx"),
        Triple("UNRATE", "Pengangguran AS", "%"),
        Triple("DGS10", "Yield Treasury 10Y", "%"),
        Triple("DGS2", "Yield Treasury 2Y", "%"),
        Triple("T10Y2Y", "Spread 10Y-2Y", "%"),
        Triple("VIXCLS", "VIX Volatilitas", "pts"),
        Triple("DTWEXBGS", "Indeks Dolar Luas", "idx")
    )

    suspend fun fetchAllSeries(): List<FredObservation> = withContext(Dispatchers.IO) {
        val keyEntity = apiKeyDao.getByProvider("fred").firstOrNull()
        if (keyEntity == null) {
            return@withContext defaultSeries.map { (id, title, unit) ->
                FredObservation(id, title, "-", "-", unit, error = "Kunci FRED belum diatur")
            }
        }
        val rawKey = keyVault.decrypt(keyEntity.encryptedKey) ?: return@withContext emptyList()
        defaultSeries.map { (id, title, unit) ->
            fetchSingle(id, title, unit, rawKey)
        }
    }

    private fun fetchSingle(seriesId: String, title: String, unit: String, apiKey: String): FredObservation {
        return runCatching {
            val url = "https://api.stlouisfed.org/fred/series/observations?series_id=$seriesId&api_key=$apiKey&file_type=json&sort_order=desc&limit=5"
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    return FredObservation(seriesId, title, "-", "-", unit, error = "HTTP ${res.code}")
                }
                val obs = JSONObject(res.body?.string().orEmpty()).optJSONArray("observations")
                    ?: return FredObservation(seriesId, title, "-", "-", unit, error = "Data kosong")
                val valid = mutableListOf<Pair<String, Double>>()
                for (i in 0 until obs.length()) {
                    val o = obs.getJSONObject(i)
                    val v = o.optString("value").toDoubleOrNull() ?: continue
                    valid.add(o.optString("date") to v)
                }
                if (valid.isEmpty()) {
                    FredObservation(seriesId, title, "-", "-", unit, error = "Tidak ada nilai valid")
                } else {
                    val latest = valid[0]
                    val deltaStr = if (valid.size >= 2) {
                        val d = latest.second - valid[1].second
                        String.format(Locale.US, "%+.2f", d)
                    } else null
                    FredObservation(
                        seriesId = seriesId,
                        title = title,
                        value = String.format(Locale.US, "%.2f", latest.second),
                        date = latest.first,
                        unit = unit,
                        delta = deltaStr
                    )
                }
            }
        }.getOrElse {
            FredObservation(seriesId, title, "-", "-", unit, error = it.message ?: "Gagal memuat")
        }
    }
}

class FearGreedProvider(private val client: OkHttpClient) {
    suspend fun fetchLatest(): Result<FearGreedSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://api.alternative.me/fng/?limit=1")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) error("F&G HTTP ${res.code}")
                val data = JSONObject(res.body?.string().orEmpty()).getJSONArray("data").getJSONObject(0)
                FearGreedSnapshot(
                    value = data.getString("value").toInt(),
                    classification = data.getString("value_classification"),
                    timestampMs = data.getString("timestamp").toLong() * 1000L
                )
            }
        }
    }
}
