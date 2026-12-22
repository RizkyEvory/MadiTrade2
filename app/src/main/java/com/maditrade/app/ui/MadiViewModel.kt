package com.maditrade.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.maditrade.app.data.db.ApiKeyEntity
import com.maditrade.app.data.db.CalendarEntity
import com.maditrade.app.data.db.JobEntity
import com.maditrade.app.data.db.JournalEntity
import com.maditrade.app.data.db.Mt5Entity
import com.maditrade.app.data.db.NewsEntity
import com.maditrade.app.data.db.SignalEntity
import com.maditrade.app.data.db.WatchlistEntity
import com.maditrade.app.data.keys.AppPreferences
import com.maditrade.app.data.repo.MarketRepository
import com.maditrade.app.domain.model.Candle
import com.maditrade.app.domain.model.FearGreedSnapshot
import com.maditrade.app.domain.model.FeedStatus
import com.maditrade.app.domain.model.FredObservation
import com.maditrade.app.domain.model.Mt5HistoryTrade
import com.maditrade.app.domain.model.Mt5Position
import com.maditrade.app.domain.model.QuotaStatus
import com.maditrade.app.domain.model.Timeframe
import com.maditrade.app.engine.backtest.BacktestResult
import com.maditrade.app.engine.backtest.Backtester
import com.maditrade.app.engine.smc.SmcSnapshot
import com.maditrade.app.engine.strategy.StrategyId
import com.maditrade.app.service.MonitorService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MainTab(val label: String) {
    MARKET("Pasar"),
    CHART("Chart"),
    SIGNALS("Sinyal"),
    NEWS("Berita"),
    CALENDAR("Kalender")
}

enum class SecondaryPage {
    NONE, SCANNER, FUNDAMENTAL, BACKTEST, JOURNAL, API_KEYS, MT5, SETTINGS, ABOUT
}

class MadiViewModel(private val repo: MarketRepository) : ViewModel() {

    val prefs: StateFlow<AppPreferences> = repo.prefs.preferences.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences()
    )
    val watchlist: StateFlow<List<WatchlistEntity>> = repo.watchlist.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val signals: StateFlow<List<SignalEntity>> = repo.signals.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val news: StateFlow<List<NewsEntity>> = repo.news.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val calendar: StateFlow<List<CalendarEntity>> = repo.calendar.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val apiKeys: StateFlow<List<ApiKeyEntity>> = repo.apiKeys.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val jobs: StateFlow<List<JobEntity>> = repo.jobs.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val mt5Accounts: StateFlow<List<Mt5Entity>> = repo.mt5Accounts.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val journal: StateFlow<List<JournalEntity>> = repo.journal.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val feedStatus: StateFlow<FeedStatus> = repo.feedStatus
    val tickerPrices: StateFlow<Map<String, Pair<Double, Double>>> = repo.tickerPrices
    val fredData: StateFlow<List<FredObservation>> = repo.fredData
    val fearGreedData: StateFlow<FearGreedSnapshot?> = repo.fearGreedData
    val fundingRate: StateFlow<Double?> = repo.fundingRate
    val lastFilterReason: StateFlow<String?> = repo.lastFilterReason

    private val _selectedSymbol = MutableStateFlow("BTCUSDT")
    val selectedSymbol: StateFlow<String> = _selectedSymbol

    private val _selectedTf = MutableStateFlow(Timeframe.M15)
    val selectedTf: StateFlow<Timeframe> = _selectedTf

    private val _candles = MutableStateFlow<List<Candle>>(emptyList())
    val candles: StateFlow<List<Candle>> = _candles

    private val _smc = MutableStateFlow(SmcSnapshot.EMPTY)
    val smc: StateFlow<SmcSnapshot> = _smc

    private val _isLoadingChart = MutableStateFlow(false)
    val isLoadingChart: StateFlow<Boolean> = _isLoadingChart

    private val _chartError = MutableStateFlow<String?>(null)
    val chartError: StateFlow<String?> = _chartError

    private val _quotas = MutableStateFlow<List<QuotaStatus>>(emptyList())
    val quotas: StateFlow<List<QuotaStatus>> = _quotas

    private val _mt5Message = MutableStateFlow<String?>(null)
    val mt5Message: StateFlow<String?> = _mt5Message

    private val _mt5Positions = MutableStateFlow<List<Mt5Position>>(emptyList())
    val mt5Positions: StateFlow<List<Mt5Position>> = _mt5Positions

    private val _mt5History = MutableStateFlow<List<Mt5HistoryTrade>>(emptyList())
    val mt5History: StateFlow<List<Mt5HistoryTrade>> = _mt5History

    private val _backtestResult = MutableStateFlow<BacktestResult?>(null)
    val backtestResult: StateFlow<BacktestResult?> = _backtestResult

    private val _isRunningBacktest = MutableStateFlow(false)
    val isRunningBacktest: StateFlow<Boolean> = _isRunningBacktest

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning

    private val _scanSummary = MutableStateFlow<String?>(null)
    val scanSummary: StateFlow<String?> = _scanSummary

    private val _currentTab = MutableStateFlow(MainTab.CHART)
    val currentTab: StateFlow<MainTab> = _currentTab

    private val _secondaryPage = MutableStateFlow(SecondaryPage.NONE)
    val secondaryPage: StateFlow<SecondaryPage> = _secondaryPage

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    init {
        viewModelScope.launch {
            repo.ensureDefaultWatchlist()
            refreshChart()
            refreshQuotas()
            launch { repo.refreshCalendar(false) }
            launch { repo.refreshFundamentals() }
            launch {
                repo.liveCandle.collect { triple ->
                    val (sym, tf, live) = triple ?: return@collect
                    if (sym != _selectedSymbol.value || tf != _selectedTf.value) return@collect
                    val current = _candles.value.toMutableList()
                    val lastIdx = current.indexOfLast { it.t == live.t }
                    if (lastIdx >= 0) {
                        current[lastIdx] = live
                    } else {
                        current.add(live)
                        if (current.size > 500) current.removeAt(0)
                    }
                    _candles.value = current
                    if (live.closed) {
                        repo.upsertLiveCandle(sym, tf, live)
                        val snap = withContext(Dispatchers.Default) { MarketRepository.computeSmc(current) }
                        _smc.value = snap
                        repo.runStrategyScan(sym, tf, current, snap, persist = true)
                    }
                }
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _secondaryPage.value = SecondaryPage.NONE
        _currentTab.value = tab
    }

    fun openSecondary(page: SecondaryPage) {
        _secondaryPage.value = page
        if (page == SecondaryPage.API_KEYS) refreshQuotas()
        if (page == SecondaryPage.FUNDAMENTAL) {
            viewModelScope.launch { repo.refreshFundamentals() }
        }
    }

    fun closeSecondary() {
        _secondaryPage.value = SecondaryPage.NONE
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun selectSymbol(symbol: String, switchToChart: Boolean = true) {
        _selectedSymbol.value = symbol
        if (switchToChart) {
            _secondaryPage.value = SecondaryPage.NONE
            _currentTab.value = MainTab.CHART
        }
        refreshChart()
    }

    fun selectTimeframe(tf: Timeframe) {
        _selectedTf.value = tf
        refreshChart()
    }

    fun refreshChart() {
        viewModelScope.launch {
            _isLoadingChart.value = true
            _chartError.value = null
            val symbol = _selectedSymbol.value
            val tf = _selectedTf.value
            val demo = repo.prefs.preferences.first().demoMode
            val res = repo.loadCandles(symbol, tf, demo)
            res.fold(
                onSuccess = { list ->
                    _candles.value = list
                    val snapshot = withContext(Dispatchers.Default) {
                        MarketRepository.computeSmc(list)
                    }
                    _smc.value = snapshot
                    repo.runStrategyScan(symbol, tf, list, snapshot, persist = true)
                },
                onFailure = { err ->
                    _chartError.value = err.message ?: "Gagal memuat candle"
                }
            )
            _isLoadingChart.value = false
            refreshQuotas()
        }
    }

    fun scanAllWatchlist() {
        viewModelScope.launch {
            _isScanning.value = true
            _scanSummary.value = null
            val demo = repo.prefs.preferences.first().demoMode
            val items = watchlist.value.take(6)
            var found = 0
            for (item in items) {
                val res = repo.loadCandles(item.symbol, _selectedTf.value, demo)
                res.onSuccess { list ->
                    val smcSnap = withContext(Dispatchers.Default) { MarketRepository.computeSmc(list) }
                    val sigs = repo.runStrategyScan(item.symbol, _selectedTf.value, list, smcSnap, persist = true)
                    found += sigs.size
                }
            }
            _scanSummary.value = "Selesai memindai ${items.size} simbol · $found sinyal memenuhi aturan."
            _isScanning.value = false
            refreshQuotas()
        }
    }

    fun refreshNews() {
        viewModelScope.launch { repo.refreshNews() }
    }

    fun refreshCalendar(force: Boolean = true) {
        viewModelScope.launch { repo.refreshCalendar(force) }
    }

    fun refreshFundamentals() {
        viewModelScope.launch { repo.refreshFundamentals() }
    }

    fun refreshQuotas() {
        viewModelScope.launch { _quotas.value = repo.getQuotaStatuses() }
    }

    fun runBacktest(strategyId: StrategyId) {
        viewModelScope.launch {
            _isRunningBacktest.value = true
            val current = _candles.value
            val minRr = prefs.value.minRr
            val result = withContext(Dispatchers.Default) {
                Backtester.run(_selectedSymbol.value, _selectedTf.value, current, strategyId, minRr)
            }
            _backtestResult.value = result
            _isRunningBacktest.value = false
        }
    }

    fun acceptDisclaimer() = viewModelScope.launch { repo.prefs.setDisclaimerAccepted(true) }
    fun setColorblind(enabled: Boolean) = viewModelScope.launch { repo.prefs.setColorblindPalette(enabled) }
    fun toggleStrategy(code: String) = viewModelScope.launch { repo.prefs.toggleStrategy(code) }
    fun setOverlay(key: String, enabled: Boolean) = viewModelScope.launch { repo.prefs.setOverlay(key, enabled) }
    fun setTimezone(tz: String) = viewModelScope.launch { repo.prefs.setTimezone(tz) }
    fun setMultiKey(enabled: Boolean) = viewModelScope.launch { repo.prefs.setMultiKeyEnabled(enabled) }
    fun addRssUrl(url: String) = viewModelScope.launch { repo.prefs.addRssUrl(url) }
    fun removeRssUrl(url: String) = viewModelScope.launch { repo.prefs.removeRssUrl(url) }

    fun setDemoMode(enabled: Boolean) {
        viewModelScope.launch {
            repo.prefs.setDemoMode(enabled)
            refreshChart()
        }
    }

    fun setMonitorService(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            repo.prefs.setMonitorServiceEnabled(enabled)
            if (enabled) MonitorService.start(context) else MonitorService.stop(context)
        }
    }

    fun addApiKey(provider: String, label: String, raw: String) {
        viewModelScope.launch {
            repo.addApiKey(provider, label, raw)
            refreshQuotas()
        }
    }

    fun deleteApiKey(id: Long) {
        viewModelScope.launch {
            repo.deleteApiKey(id)
            refreshQuotas()
        }
    }

    fun addWatchlist(symbol: String, provider: String, assetClass: String) {
        viewModelScope.launch { repo.addWatchlistItem(symbol, provider, assetClass) }
    }

    fun removeWatchlist(symbol: String) {
        viewModelScope.launch { repo.removeWatchlistItem(symbol) }
    }

    fun addJournal(entry: JournalEntity) {
        viewModelScope.launch { repo.addJournalEntry(entry) }
    }

    fun deleteJournal(entry: JournalEntity) {
        viewModelScope.launch { repo.deleteJournalEntry(entry) }
    }

    fun connectMt5(label: String, provider: String, token: String, accountId: String, bridgeUrl: String) {
        viewModelScope.launch {
            _mt5Message.value = "Menguji koneksi..."
            val res = repo.saveAndTestMt5(label, provider, token, accountId, bridgeUrl)
            _mt5Message.value = res.fold(
                onSuccess = { "Terhubung: $it" },
                onFailure = { "Gagal: ${it.message}" }
            )
            if (res.isSuccess) refreshMt5Data()
        }
    }

    fun refreshMt5Data() {
        viewModelScope.launch {
            repo.loadMt5Positions().onSuccess { _mt5Positions.value = it }
            repo.loadMt5History().onSuccess { _mt5History.value = it }
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(ClipboardManager::class.java)
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "$label disalin ke clipboard", Toast.LENGTH_SHORT).show()
    }

    fun exportJournalCsv(): String {
        val sb = StringBuilder("id,symbol,direction,entry,sl,tp,exit,result,notes,createdAt\n")
        journal.value.forEach {
            val safeNotes = it.notes.replace("\"", "\"\"")
            sb.append("${it.id},${it.symbol},${it.direction},${it.entry},${it.sl},${it.tp},${it.exit ?: ""},${it.result},\"$safeNotes\",${it.createdAt}\n")
        }
        return sb.toString()
    }

    class Factory(private val repo: MarketRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MadiViewModel(repo) as T
    }
}
