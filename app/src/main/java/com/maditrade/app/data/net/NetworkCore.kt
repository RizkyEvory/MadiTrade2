package com.maditrade.app.data.net

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.pow

object HttpClientFactory {
    fun create(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor { chain ->
            val request: Request = chain.request().newBuilder()
                .header("User-Agent", "MadiTrade-Android/1.0")
                .build()
            chain.proceed(request)
        }
        .build()
}

/**
 * Pure Kotlin token bucket rate limiter (minute & daily windows).
 * Designed to be testable directly on JVM without Android dependencies.
 */
class TokenBucket(
    val limitPerMinute: Int,
    val limitPerDay: Int
) {
    private val minuteHits = ArrayDeque<Long>()
    private val dayHits = ArrayDeque<Long>()
    private var coolingUntilMs: Long = 0L

    @Synchronized
    fun tryAcquire(nowMs: Long): Boolean {
        prune(nowMs)
        if (nowMs < coolingUntilMs) return false
        if (minuteHits.size >= limitPerMinute) return false
        if (dayHits.size >= limitPerDay) return false
        minuteHits.addLast(nowMs)
        dayHits.addLast(nowMs)
        return true
    }

    @Synchronized
    fun markCooling(untilMs: Long) {
        coolingUntilMs = maxOf(coolingUntilMs, untilMs)
    }

    @Synchronized
    fun isCooling(nowMs: Long): Boolean = nowMs < coolingUntilMs

    @Synchronized
    fun coolingUntil(): Long = coolingUntilMs

    @Synchronized
    fun usedMinute(nowMs: Long): Int {
        prune(nowMs)
        return minuteHits.size
    }

    @Synchronized
    fun usedDay(nowMs: Long): Int {
        prune(nowMs)
        return dayHits.size
    }

    @Synchronized
    fun remainingMinute(nowMs: Long): Int = (limitPerMinute - usedMinute(nowMs)).coerceAtLeast(0)

    @Synchronized
    fun remainingDay(nowMs: Long): Int = (limitPerDay - usedDay(nowMs)).coerceAtLeast(0)

    private fun prune(nowMs: Long) {
        val minuteCutoff = nowMs - 60_000L
        while (minuteHits.isNotEmpty() && minuteHits.first() <= minuteCutoff) {
            minuteHits.removeFirst()
        }
        val dayCutoff = nowMs - 86_400_000L
        while (dayHits.isNotEmpty() && dayHits.first() <= dayCutoff) {
            dayHits.removeFirst()
        }
    }
}

class RateLimiter {
    private val buckets = mutableMapOf<String, TokenBucket>()

    @Synchronized
    fun bucketFor(provider: String, keyId: Long, limitPerMinute: Int, limitPerDay: Int): TokenBucket {
        val id = "$provider:$keyId"
        return buckets.getOrPut(id) { TokenBucket(limitPerMinute, limitPerDay) }
    }

    @Synchronized
    fun acquire(provider: String, keyId: Long, limitPerMinute: Int, limitPerDay: Int, nowMs: Long = System.currentTimeMillis()): Boolean {
        return bucketFor(provider, keyId, limitPerMinute, limitPerDay).tryAcquire(nowMs)
    }

    @Synchronized
    fun mark429(provider: String, keyId: Long, limitPerMinute: Int, limitPerDay: Int, retryAfterSec: Long, nowMs: Long = System.currentTimeMillis()) {
        val waitMs = (retryAfterSec.coerceAtLeast(30L)) * 1000L
        bucketFor(provider, keyId, limitPerMinute, limitPerDay).markCooling(nowMs + waitMs)
    }

    fun executeWithBackoff(client: OkHttpClient, request: Request, maxRetries: Int = 2): Response {
        var lastEx: IOException? = null
        for (attempt in 0..maxRetries) {
            try {
                val response = client.newCall(request).execute()
                if (response.code in 500..599 && attempt < maxRetries) {
                    response.close()
                    Thread.sleep((500.0 * 2.0.pow(attempt)).toLong())
                    continue
                }
                return response
            } catch (e: IOException) {
                lastEx = e
                if (attempt < maxRetries) {
                    Thread.sleep((400.0 * 2.0.pow(attempt)).toLong())
                }
            }
        }
        throw lastEx ?: IOException("Koneksi gagal")
    }
}
