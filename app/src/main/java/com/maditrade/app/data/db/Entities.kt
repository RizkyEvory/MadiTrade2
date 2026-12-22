package com.maditrade.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "candles",
    primaryKeys = ["symbol", "tf", "t"]
)
data class CandleEntity(
    val symbol: String,
    val tf: String,
    val t: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val closed: Boolean = true
)

@Entity(
    tableName = "signals",
    indices = [Index(value = ["symbol", "status"])]
)
data class SignalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val symbol: String,
    val tf: String,
    val strategy: String,
    val direction: String, // "LONG" | "SHORT"
    val entry: Double,
    val sl: Double,
    val tp1: Double,
    val tp2: Double,
    val tp3: Double,
    val rr: Double,
    val score: Int,
    val grade: String, // "A" | "B" | "C"
    val model: String,
    val reasonsJson: String,
    val status: String, // "PENDING" | "ACTIVE" | "TP1" | "TP2" | "TP3" | "SL" | "CANCELLED"
    val createdAt: Long,
    val resolvedAt: Long? = null
)

@Entity(tableName = "watchlist")
data class WatchlistEntity(
    @PrimaryKey val symbol: String,
    val displayName: String,
    val provider: String, // "binance" | "twelvedata"
    val assetClass: String, // "crypto" | "forex" | "metal" | "etf"
    val pipSize: Double,
    val contractSize: Double,
    val sort: Int,
    val addedAt: Long
)

@Entity(
    tableName = "news",
    indices = [Index(value = ["titleHash"], unique = true)]
)
data class NewsEntity(
    @PrimaryKey val id: String,
    val titleHash: String,
    val title: String,
    val summary: String,
    val source: String,
    val url: String,
    val publishedAt: Long,
    val impact: String, // "HIGH" | "MEDIUM" | "LOW"
    val category: String // "general" | "forex" | "crypto" | "central_bank"
)

@Entity(tableName = "calendar")
data class CalendarEntity(
    @PrimaryKey val id: String,
    val title: String,
    val currency: String,
    val datetimeUtc: Long,
    val impact: String, // "High" | "Medium" | "Low" | "Holiday"
    val forecast: String,
    val previous: String,
    val fetchedAt: Long
)

@Entity(tableName = "api_keys")
data class ApiKeyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val provider: String, // "twelvedata" | "finnhub" | "fred" | "metaapi"
    val label: String,
    @ColumnInfo(typeAffinity = ColumnInfo.BLOB)
    val encryptedKey: ByteArray,
    val maskedPreview: String,
    val status: String, // "active" | "cooling" | "error"
    val cooldownUntil: Long = 0L,
    val lastError: String = "",
    val usedToday: Int = 0,
    val usedMinute: Int = 0
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ApiKeyEntity) return false
        return id == other.id && provider == other.provider && label == other.label &&
            encryptedKey.contentEquals(other.encryptedKey) && maskedPreview == other.maskedPreview &&
            status == other.status && cooldownUntil == other.cooldownUntil &&
            lastError == other.lastError && usedToday == other.usedToday && usedMinute == other.usedMinute
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + provider.hashCode()
        result = 31 * result + encryptedKey.contentHashCode()
        return result
    }
}

@Entity(
    tableName = "tokens",
    primaryKeys = ["provider", "bucketTs"]
)
data class TokenEntity(
    val provider: String,
    val bucketTs: Long,
    val count: Int
)

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val key: String,
    val value: String
)

@Entity(tableName = "jobs")
data class JobEntity(
    @PrimaryKey val name: String,
    val lastRun: Long,
    val lastStatus: String
)

@Entity(tableName = "mt5_accounts")
data class Mt5Entity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val provider: String, // "metaapi" | "bridge"
    @ColumnInfo(typeAffinity = ColumnInfo.BLOB)
    val encryptedToken: ByteArray,
    val accountId: String,
    val bridgeUrl: String = "",
    val status: String = "disconnected" // "connected" | "disconnected" | "error"
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Mt5Entity) return false
        return id == other.id && label == other.label && provider == other.provider &&
            encryptedToken.contentEquals(other.encryptedToken) && accountId == other.accountId &&
            bridgeUrl == other.bridgeUrl && status == other.status
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + encryptedToken.contentHashCode()
        return result
    }
}

@Entity(tableName = "journal")
data class JournalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val symbol: String,
    val direction: String, // "LONG" | "SHORT"
    val entry: Double,
    val sl: Double,
    val tp: Double,
    val exit: Double? = null,
    val result: String, // "OPEN" | "WIN" | "LOSS" | "BE"
    val rMultiple: Double? = null,
    val notes: String = "",
    val screenshotPath: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
