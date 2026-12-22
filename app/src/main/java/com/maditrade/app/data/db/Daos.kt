package com.maditrade.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CandleDao {
    @Query("SELECT * FROM candles WHERE symbol = :symbol AND tf = :tf ORDER BY t ASC")
    fun observeCandles(symbol: String, tf: String): Flow<List<CandleEntity>>

    @Query("SELECT * FROM candles WHERE symbol = :symbol AND tf = :tf ORDER BY t ASC")
    suspend fun getCandles(symbol: String, tf: String): List<CandleEntity>

    @Query("SELECT * FROM candles WHERE symbol = :symbol AND tf = :tf ORDER BY t DESC LIMIT :limit")
    suspend fun getRecentCandles(symbol: String, tf: String, limit: Int): List<CandleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(candles: List<CandleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(candle: CandleEntity)

    @Query(
        "DELETE FROM candles WHERE symbol = :symbol AND tf = :tf AND t NOT IN " +
            "(SELECT t FROM candles WHERE symbol = :symbol AND tf = :tf ORDER BY t DESC LIMIT :keepCount)"
    )
    suspend fun trimRetention(symbol: String, tf: String, keepCount: Int)
}

@Dao
interface SignalDao {
    @Query("SELECT * FROM signals ORDER BY createdAt DESC LIMIT 200")
    fun observeAll(): Flow<List<SignalEntity>>

    @Query("SELECT * FROM signals WHERE symbol = :symbol ORDER BY createdAt DESC LIMIT 50")
    fun observeBySymbol(symbol: String): Flow<List<SignalEntity>>

    @Query("SELECT * FROM signals WHERE symbol = :symbol AND status IN ('PENDING','ACTIVE') ORDER BY createdAt DESC")
    suspend fun getActiveBySymbol(symbol: String): List<SignalEntity>

    @Query("SELECT COUNT(*) FROM signals WHERE symbol = :symbol AND createdAt >= :sinceTs")
    suspend fun countSince(symbol: String, sinceTs: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(signal: SignalEntity): Long

    @Query("UPDATE signals SET status = :status, resolvedAt = :resolvedAt WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, resolvedAt: Long?)

    @Query("DELETE FROM signals WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface WatchlistDao {
    @Query("SELECT * FROM watchlist ORDER BY sort ASC, addedAt ASC")
    fun observeAll(): Flow<List<WatchlistEntity>>

    @Query("SELECT * FROM watchlist ORDER BY sort ASC, addedAt ASC")
    suspend fun getAll(): List<WatchlistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<WatchlistEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: WatchlistEntity)

    @Query("DELETE FROM watchlist WHERE symbol = :symbol")
    suspend fun delete(symbol: String)
}

@Dao
interface NewsDao {
    @Query("SELECT * FROM news ORDER BY publishedAt DESC LIMIT 150")
    fun observeAll(): Flow<List<NewsEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<NewsEntity>)

    @Query("DELETE FROM news WHERE publishedAt < :cutoff")
    suspend fun pruneOlderThan(cutoff: Long)
}

@Dao
interface CalendarDao {
    @Query("SELECT * FROM calendar ORDER BY datetimeUtc ASC")
    fun observeAll(): Flow<List<CalendarEntity>>

    @Query("SELECT * FROM calendar WHERE impact = 'High' AND datetimeUtc BETWEEN :fromUtc AND :toUtc")
    suspend fun getHighImpactBetween(fromUtc: Long, toUtc: Long): List<CalendarEntity>

    @Query("SELECT MAX(fetchedAt) FROM calendar")
    suspend fun getLastFetchedAt(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(events: List<CalendarEntity>)

    @Query("DELETE FROM calendar")
    suspend fun clearAll()
}

@Dao
interface ApiKeyDao {
    @Query("SELECT * FROM api_keys ORDER BY provider ASC, id ASC")
    fun observeAll(): Flow<List<ApiKeyEntity>>

    @Query("SELECT * FROM api_keys WHERE provider = :provider ORDER BY id ASC")
    suspend fun getByProvider(provider: String): List<ApiKeyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ApiKeyEntity): Long

    @Update
    suspend fun update(entity: ApiKeyEntity)

    @Query("UPDATE api_keys SET status = :status, cooldownUntil = :cooldownUntil, lastError = :lastError WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, cooldownUntil: Long, lastError: String)

    @Query("UPDATE api_keys SET usedMinute = :usedMinute, usedToday = :usedToday WHERE id = :id")
    suspend fun updateUsage(id: Long, usedMinute: Int, usedToday: Int)

    @Query("DELETE FROM api_keys WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface TokenDao {
    @Query("SELECT * FROM tokens WHERE provider = :provider AND bucketTs = :bucketTs LIMIT 1")
    suspend fun getBucket(provider: String, bucketTs: Long): TokenEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(token: TokenEntity)

    @Query("DELETE FROM tokens WHERE bucketTs < :olderThan")
    suspend fun pruneOld(olderThan: Long)
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE key = :key LIMIT 1")
    suspend fun get(key: String): SettingsEntity?

    @Query("SELECT * FROM settings")
    fun observeAll(): Flow<List<SettingsEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun set(setting: SettingsEntity)
}

@Dao
interface JobDao {
    @Query("SELECT * FROM jobs ORDER BY lastRun DESC")
    fun observeAll(): Flow<List<JobEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(job: JobEntity)
}

@Dao
interface Mt5Dao {
    @Query("SELECT * FROM mt5_accounts ORDER BY id DESC")
    fun observeAll(): Flow<List<Mt5Entity>>

    @Query("SELECT * FROM mt5_accounts ORDER BY id DESC LIMIT 1")
    suspend fun getPrimary(): Mt5Entity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: Mt5Entity): Long

    @Query("UPDATE mt5_accounts SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("DELETE FROM mt5_accounts WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface JournalDao {
    @Query("SELECT * FROM journal ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<JournalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: JournalEntity): Long

    @Update
    suspend fun update(entry: JournalEntity)

    @Delete
    suspend fun delete(entry: JournalEntity)
}
