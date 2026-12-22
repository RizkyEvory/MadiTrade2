package com.maditrade.app.di

import android.content.Context
import com.maditrade.app.data.db.MadiDatabase
import com.maditrade.app.data.keys.KeyVault
import com.maditrade.app.data.keys.PreferencesStore
import com.maditrade.app.data.net.HttpClientFactory
import com.maditrade.app.data.net.RateLimiter
import com.maditrade.app.data.provider.BinanceProvider
import com.maditrade.app.data.provider.FearGreedProvider
import com.maditrade.app.data.provider.FinnhubProvider
import com.maditrade.app.data.provider.ForexFactoryProvider
import com.maditrade.app.data.provider.FredProvider
import com.maditrade.app.data.provider.GdeltProvider
import com.maditrade.app.data.provider.Mt5Client
import com.maditrade.app.data.provider.RssProvider
import com.maditrade.app.data.provider.TwelveDataProvider
import com.maditrade.app.data.repo.MarketRepository

/**
 * Manual dependency injection container (no Hilt overhead).
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: MadiDatabase = MadiDatabase.getInstance(appContext)
    val keyVault: KeyVault = KeyVault(appContext)
    val prefs: PreferencesStore = PreferencesStore(appContext)
    val okHttpClient = HttpClientFactory.create()
    val rateLimiter = RateLimiter()

    val binanceProvider = BinanceProvider(okHttpClient)
    val twelveDataProvider = TwelveDataProvider(okHttpClient, database.apiKeyDao(), keyVault, rateLimiter)
    private val finnhubProvider = FinnhubProvider(okHttpClient, database.apiKeyDao(), keyVault, rateLimiter)
    private val forexFactoryProvider = ForexFactoryProvider(okHttpClient)
    private val rssProvider = RssProvider(okHttpClient)
    private val gdeltProvider = GdeltProvider(okHttpClient)
    private val fredProvider = FredProvider(okHttpClient, database.apiKeyDao(), keyVault)
    private val fearGreedProvider = FearGreedProvider(okHttpClient)
    val mt5Client = Mt5Client(okHttpClient)

    val repository: MarketRepository = MarketRepository(
        db = database,
        keyVault = keyVault,
        prefs = prefs,
        rateLimiter = rateLimiter,
        binance = binanceProvider,
        twelveData = twelveDataProvider,
        finnhub = finnhubProvider,
        forexFactory = forexFactoryProvider,
        rss = rssProvider,
        gdelt = gdeltProvider,
        fred = fredProvider,
        fearGreed = fearGreedProvider,
        mt5Client = mt5Client
    )
}
