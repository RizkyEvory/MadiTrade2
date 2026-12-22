package com.maditrade.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CandleEntity::class,
        SignalEntity::class,
        WatchlistEntity::class,
        NewsEntity::class,
        CalendarEntity::class,
        ApiKeyEntity::class,
        TokenEntity::class,
        SettingsEntity::class,
        JobEntity::class,
        Mt5Entity::class,
        JournalEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MadiDatabase : RoomDatabase() {
    abstract fun candleDao(): CandleDao
    abstract fun signalDao(): SignalDao
    abstract fun watchlistDao(): WatchlistDao
    abstract fun newsDao(): NewsDao
    abstract fun calendarDao(): CalendarDao
    abstract fun apiKeyDao(): ApiKeyDao
    abstract fun tokenDao(): TokenDao
    abstract fun settingsDao(): SettingsDao
    abstract fun jobDao(): JobDao
    abstract fun mt5Dao(): Mt5Dao
    abstract fun journalDao(): JournalDao

    companion object {
        @Volatile
        private var instance: MadiDatabase? = null

        fun getInstance(context: Context): MadiDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MadiDatabase::class.java,
                    "maditrade.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also {
                    instance = it
                }
            }
        }

        fun retentionLimit(tf: String): Int = when (tf.lowercase()) {
            "1m", "m1" -> 5000
            "5m", "m5" -> 5000
            "15m", "m15" -> 3000
            "1h", "h1" -> 2000
            else -> 1000
        }
    }
}
