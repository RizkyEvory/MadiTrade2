package com.maditrade.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.maditrade.app.domain.model.FeedMode
import com.maditrade.app.ui.components.DemoStickyBanner
import com.maditrade.app.ui.components.OfflineBanner
import com.maditrade.app.ui.screens.AboutScreen
import com.maditrade.app.ui.screens.ApiKeysScreen
import com.maditrade.app.ui.screens.BacktestScreen
import com.maditrade.app.ui.screens.CalendarScreen
import com.maditrade.app.ui.screens.ChartScreen
import com.maditrade.app.ui.screens.FundamentalScreen
import com.maditrade.app.ui.screens.JournalScreen
import com.maditrade.app.ui.screens.MarketWatchlistScreen
import com.maditrade.app.ui.screens.Mt5PanelScreen
import com.maditrade.app.ui.screens.NewsScreen
import com.maditrade.app.ui.screens.ScannerScreen
import com.maditrade.app.ui.screens.SettingsScreen
import com.maditrade.app.ui.screens.SignalsScreen
import com.maditrade.app.ui.theme.JetBrainsMonoFamily
import com.maditrade.app.ui.theme.MadiTheme
import com.maditrade.app.ui.theme.MadiTradeTheme
import kotlinx.coroutines.delay

@Composable
fun MadiTradeApp(viewModel: MadiViewModel) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val watchlist by viewModel.watchlist.collectAsStateWithLifecycle()
    val signals by viewModel.signals.collectAsStateWithLifecycle()
    val news by viewModel.news.collectAsStateWithLifecycle()
    val calendar by viewModel.calendar.collectAsStateWithLifecycle()
    val apiKeys by viewModel.apiKeys.collectAsStateWithLifecycle()
    val jobs by viewModel.jobs.collectAsStateWithLifecycle()
    val mt5Accounts by viewModel.mt5Accounts.collectAsStateWithLifecycle()
    val journal by viewModel.journal.collectAsStateWithLifecycle()
    val feedStatus by viewModel.feedStatus.collectAsStateWithLifecycle()
    val tickerPrices by viewModel.tickerPrices.collectAsStateWithLifecycle()
    val fredData by viewModel.fredData.collectAsStateWithLifecycle()
    val fearGreed by viewModel.fearGreedData.collectAsStateWithLifecycle()
    val fundingRate by viewModel.fundingRate.collectAsStateWithLifecycle()
    val filterReason by viewModel.lastFilterReason.collectAsStateWithLifecycle()
    val selectedSymbol by viewModel.selectedSymbol.collectAsStateWithLifecycle()
    val selectedTf by viewModel.selectedTf.collectAsStateWithLifecycle()
    val candles by viewModel.candles.collectAsStateWithLifecycle()
    val smc by viewModel.smc.collectAsStateWithLifecycle()
    val isLoadingChart by viewModel.isLoadingChart.collectAsStateWithLifecycle()
    val chartError by viewModel.chartError.collectAsStateWithLifecycle()
    val quotas by viewModel.quotas.collectAsStateWithLifecycle()
    val mt5Msg by viewModel.mt5Message.collectAsStateWithLifecycle()
    val mt5Positions by viewModel.mt5Positions.collectAsStateWithLifecycle()
    val mt5History by viewModel.mt5History.collectAsStateWithLifecycle()
    val backtestResult by viewModel.backtestResult.collectAsStateWithLifecycle()
    val isRunningBt by viewModel.isRunningBacktest.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val scanSummary by viewModel.scanSummary.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val secondaryPage by viewModel.secondaryPage.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()

    val ctx = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.setMonitorService(ctx, true)
    }

    BackHandler(enabled = secondaryPage != SecondaryPage.NONE) {
        viewModel.closeSecondary()
    }

    MadiTradeTheme(colorblindPalette = prefs.colorblindPalette) {
        val c = MadiTheme.colors
        val mt5Status = mt5Accounts.firstOrNull()?.status ?: "disconnected"

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bg0)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val isExpanded = maxWidth >= 840.dp

            Scaffold(
                containerColor = c.bg0,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    Column {
                        DemoStickyBanner(visible = prefs.demoMode)
                        OfflineBanner(visible = feedStatus.mode == FeedMode.OFFLINE && candles.isNotEmpty())
                        TerminalTopBar(
                            selectedSymbol = selectedSymbol,
                            mt5Status = mt5Status,
                            onOpenMt5 = { viewModel.openSecondary(SecondaryPage.MT5) },
                            onOpenTool = { viewModel.openSecondary(it) }
                        )
                    }
                },
                bottomBar = {
                    if (!isExpanded && secondaryPage == SecondaryPage.NONE) {
                        NavigationBar(
                            containerColor = c.bg1,
                            windowInsets = WindowInsets.navigationBars,
                            modifier = Modifier.border(1.dp, c.line0)
                        ) {
                            MainTab.entries.forEach { tab ->
                                val iconRes = when (tab) {
                                    MainTab.MARKET -> R.drawable.ic_watchlist
                                    MainTab.CHART -> R.drawable.ic_chart
                                    MainTab.SIGNALS -> R.drawable.ic_signal
                                    MainTab.NEWS -> R.drawable.ic_news
                                    MainTab.CALENDAR -> R.drawable.ic_calendar
                                }
                                NavigationBarItem(
                                    selected = currentTab == tab,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = { Icon(painterResource(iconRes), contentDescription = tab.label, modifier = Modifier.size(20.dp)) },
                                    label = { Text(tab.label, fontSize = 10.sp) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = c.amber,
                                        selectedTextColor = c.amber,
                                        indicatorColor = c.amber.copy(alpha = 0.16f),
                                        unselectedIconColor = c.text2,
                                        unselectedTextColor = c.text2
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                )
                            }
                        }
                    } else if (isExpanded && news.isNotEmpty()) {
                        NewsMarqueeStrip(headlines = news.take(12).map { "${it.source}: ${it.title}" })
                    }
                },
                floatingActionButton = {
                    if (!isExpanded && secondaryPage == SecondaryPage.NONE) {
                        FloatingActionButton(
                            onClick = { viewModel.openSecondary(SecondaryPage.SCANNER) },
                            containerColor = c.amber,
                            contentColor = c.bg0,
                            modifier = Modifier.testTag("fab_scanner")
                        ) {
                            Icon(painterResource(R.drawable.ic_scanner), contentDescription = "Scanner", modifier = Modifier.size(22.dp))
                        }
                    }
                }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    when (secondaryPage) {
                        SecondaryPage.SCANNER -> ScannerScreen(
                            isScanning = isScanning,
                            scanSummary = scanSummary,
                            activeStrategies = prefs.activeStrategies,
                            onStartScan = viewModel::scanAllWatchlist,
                            onBack = viewModel::closeSecondary
                        )
                        SecondaryPage.FUNDAMENTAL -> FundamentalScreen(
                            fredData = fredData,
                            fearGreed = fearGreed,
                            fundingRate = fundingRate,
                            onRefresh = viewModel::refreshFundamentals,
                            onBack = viewModel::closeSecondary
                        )
                        SecondaryPage.BACKTEST -> BacktestScreen(
                            symbol = selectedSymbol,
                            result = backtestResult,
                            isRunning = isRunningBt,
                            onRun = viewModel::runBacktest,
                            onBack = viewModel::closeSecondary
                        )
                        SecondaryPage.JOURNAL -> JournalScreen(
                            entries = journal,
                            defaultSymbol = selectedSymbol,
                            onAdd = viewModel::addJournal,
                            onDelete = viewModel::deleteJournal,
                            onExportCsv = { viewModel.copyToClipboard(ctx, "Jurnal CSV", viewModel.exportJournalCsv()) },
                            onBack = viewModel::closeSecondary
                        )
                        SecondaryPage.API_KEYS -> ApiKeysScreen(
                            apiKeys = apiKeys,
                            quotas = quotas,
                            jobs = jobs,
                            multiKeyEnabled = prefs.multiKeyEnabled,
                            onToggleMultiKey = viewModel::setMultiKey,
                            onAddKey = viewModel::addApiKey,
                            onDeleteKey = viewModel::deleteApiKey,
                            onBack = viewModel::closeSecondary
                        )
                        SecondaryPage.MT5 -> Mt5PanelScreen(
                            statusMessage = mt5Msg,
                            positions = mt5Positions,
                            history = mt5History,
                            onConnect = viewModel::connectMt5,
                            onRefresh = viewModel::refreshMt5Data,
                            onBack = viewModel::closeSecondary
                        )
                        SecondaryPage.SETTINGS -> SettingsScreen(
                            prefs = prefs,
                            onSetColorblind = viewModel::setColorblind,
                            onToggleStrategy = viewModel::toggleStrategy,
                            onSetDemoMode = viewModel::setDemoMode,
                            onSetMonitor = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.setMonitorService(ctx, enable)
                                }
                            },
                            onSetTimezone = viewModel::setTimezone,
                            onAddRss = viewModel::addRssUrl,
                            onOpenApiKeys = { viewModel.openSecondary(SecondaryPage.API_KEYS) },
                            onOpenMt5 = { viewModel.openSecondary(SecondaryPage.MT5) },
                            onOpenAbout = { viewModel.openSecondary(SecondaryPage.ABOUT) },
                            onBack = viewModel::closeSecondary
                        )
                        SecondaryPage.ABOUT -> AboutScreen(onBack = viewModel::closeSecondary)
                        SecondaryPage.NONE -> {
                            if (isExpanded) {
                                // EXPANDED 3-column terminal: Watchlist 280dp | Chart flex | Right Panel 360dp
                                Row(modifier = Modifier.fillMaxSize()) {
                                    MarketWatchlistScreen(
                                        watchlist = watchlist,
                                        tickerPrices = tickerPrices,
                                        selectedSymbol = selectedSymbol,
                                        searchQuery = searchQuery,
                                        onSelectSymbol = { viewModel.selectSymbol(it, false) },
                                        onAddSymbol = viewModel::addWatchlist,
                                        onRemoveSymbol = viewModel::removeWatchlist,
                                        modifier = Modifier.width(280.dp).fillMaxHeight().border(1.dp, c.line0)
                                    )
                                    ChartScreen(
                                        symbol = selectedSymbol,
                                        tf = selectedTf,
                                        candles = candles,
                                        smc = smc,
                                        prefs = prefs,
                                        feedStatus = feedStatus,
                                        signals = signals,
                                        filterReason = filterReason,
                                        isLoading = isLoadingChart,
                                        error = chartError,
                                        onSelectTf = viewModel::selectTimeframe,
                                        onToggleOverlay = viewModel::setOverlay,
                                        onRetry = viewModel::refreshChart,
                                        onCopyLevels = { viewModel.copyToClipboard(ctx, "Level Sinyal JSON", it) },
                                        modifier = Modifier.weight(1f).fillMaxHeight()
                                    )
                                    ExpandedRightPanel(
                                        signals = signals,
                                        news = news,
                                        calendar = calendar,
                                        timezoneId = prefs.timezoneId,
                                        onViewOnChart = { viewModel.selectSymbol(it.symbol, false) },
                                        onCopyLevels = { viewModel.copyToClipboard(ctx, "Level Sinyal JSON", it) },
                                        onOpenScanner = { viewModel.openSecondary(SecondaryPage.SCANNER) },
                                        onRefreshNews = viewModel::refreshNews,
                                        onRefreshCalendar = { viewModel.refreshCalendar(true) },
                                        modifier = Modifier.width(360.dp).fillMaxHeight().border(1.dp, c.line0)
                                    )
                                }
                            } else {
                                when (currentTab) {
                                    MainTab.MARKET -> MarketWatchlistScreen(
                                        watchlist = watchlist,
                                        tickerPrices = tickerPrices,
                                        selectedSymbol = selectedSymbol,
                                        searchQuery = searchQuery,
                                        onSelectSymbol = { viewModel.selectSymbol(it, true) },
                                        onAddSymbol = viewModel::addWatchlist,
                                        onRemoveSymbol = viewModel::removeWatchlist
                                    )
                                    MainTab.CHART -> ChartScreen(
                                        symbol = selectedSymbol,
                                        tf = selectedTf,
                                        candles = candles,
                                        smc = smc,
                                        prefs = prefs,
                                        feedStatus = feedStatus,
                                        signals = signals,
                                        filterReason = filterReason,
                                        isLoading = isLoadingChart,
                                        error = chartError,
                                        onSelectTf = viewModel::selectTimeframe,
                                        onToggleOverlay = viewModel::setOverlay,
                                        onRetry = viewModel::refreshChart,
                                        onCopyLevels = { viewModel.copyToClipboard(ctx, "Level Sinyal JSON", it) }
                                    )
                                    MainTab.SIGNALS -> SignalsScreen(
                                        signals = signals,
                                        onViewOnChart = { viewModel.selectSymbol(it.symbol, true) },
                                        onCopyLevels = { viewModel.copyToClipboard(ctx, "Level Sinyal JSON", it) },
                                        onOpenScanner = { viewModel.openSecondary(SecondaryPage.SCANNER) }
                                    )
                                    MainTab.NEWS -> NewsScreen(news = news, onRefresh = viewModel::refreshNews)
                                    MainTab.CALENDAR -> CalendarScreen(
                                        events = calendar,
                                        timezoneId = prefs.timezoneId,
                                        onRefresh = { viewModel.refreshCalendar(true) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // First-launch honesty / risk disclaimer
            if (!prefs.disclaimerAccepted) {
                AlertDialog(
                    onDismissRequest = {},
                    containerColor = c.bg2,
                    title = { Text(stringResource(R.string.disclaimer_title), color = c.amber, fontWeight = FontWeight.Bold) },
                    text = { Text(stringResource(R.string.disclaimer_body), color = c.text1, style = MaterialTheme.typography.bodyMedium) },
                    confirmButton = {
                        Button(
                            onClick = { viewModel.acceptDisclaimer() },
                            colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.bg0),
                            modifier = Modifier.testTag("accept_disclaimer_button")
                        ) { Text("Saya Mengerti") }
                    },
                    dismissButton = {
                        OutlinedButton(onClick = {
                            viewModel.setDemoMode(true)
                            viewModel.acceptDisclaimer()
                        }) { Text("Coba Mode DEMO", color = c.text1) }
                    }
                )
            }
        }
    }
}

@Composable
private fun TerminalTopBar(
    selectedSymbol: String,
    mt5Status: String,
    onOpenMt5: () -> Unit,
    onOpenTool: (SecondaryPage) -> Unit
) {
    val c = MadiTheme.colors
    var menuExpanded by remember { mutableStateOf(false) }
    val mt5Dot = when (mt5Status) {
        "connected" -> c.up
        "error" -> c.down
        else -> c.text3
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.bg1)
            .border(1.dp, c.line0)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(
                painter = painterResource(R.drawable.ic_maditrade_logo_1797942831702),
                contentDescription = "MadiTrade Logo",
                modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp))
            )
            Column {
                Text("MadiTrade", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.amber)
                Text(selectedSymbol, fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = c.text2)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.bg3)
                    .border(1.dp, c.line1, RoundedCornerShape(999.dp))
                    .clickable { onOpenMt5() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("mt5_status_chip"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(mt5Dot))
                Text("MT5", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = c.text1)
            }
            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.testTag("tools_menu_button")) {
                    Icon(painterResource(R.drawable.ic_settings), contentDescription = "Menu Alat", tint = c.text1, modifier = Modifier.size(20.dp))
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }, containerColor = c.bg2) {
                    DropdownMenuItem(text = { Text("Pemindai") }, onClick = { menuExpanded = false; onOpenTool(SecondaryPage.SCANNER) })
                    DropdownMenuItem(text = { Text("Fundamental FRED") }, onClick = { menuExpanded = false; onOpenTool(SecondaryPage.FUNDAMENTAL) })
                    DropdownMenuItem(text = { Text("Backtest & Risiko") }, onClick = { menuExpanded = false; onOpenTool(SecondaryPage.BACKTEST) })
                    DropdownMenuItem(text = { Text("Jurnal Trading") }, onClick = { menuExpanded = false; onOpenTool(SecondaryPage.JOURNAL) })
                    DropdownMenuItem(text = { Text("Kunci API & Kuota") }, onClick = { menuExpanded = false; onOpenTool(SecondaryPage.API_KEYS) })
                    DropdownMenuItem(text = { Text("Koneksi MT5") }, onClick = { menuExpanded = false; onOpenTool(SecondaryPage.MT5) })
                    DropdownMenuItem(text = { Text("Pengaturan") }, onClick = { menuExpanded = false; onOpenTool(SecondaryPage.SETTINGS) })
                    DropdownMenuItem(text = { Text("Tentang & Risiko") }, onClick = { menuExpanded = false; onOpenTool(SecondaryPage.ABOUT) })
                }
            }
        }
    }
}

@Composable
private fun ExpandedRightPanel(
    signals: List<com.maditrade.app.data.db.SignalEntity>,
    news: List<com.maditrade.app.data.db.NewsEntity>,
    calendar: List<com.maditrade.app.data.db.CalendarEntity>,
    timezoneId: String,
    onViewOnChart: (com.maditrade.app.data.db.SignalEntity) -> Unit,
    onCopyLevels: (String) -> Unit,
    onOpenScanner: () -> Unit,
    onRefreshNews: () -> Unit,
    onRefreshCalendar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MadiTheme.colors
    var selected by remember { mutableIntStateOf(0) }
    val titles = listOf("Sinyal", "Berita", "Kalender")
    Column(modifier = modifier.background(c.bg1)) {
        TabRow(selectedTabIndex = selected, containerColor = c.bg1, contentColor = c.amber) {
            titles.forEachIndexed { idx, t ->
                Tab(selected = selected == idx, onClick = { selected = idx }, text = { Text(t, fontSize = 12.sp) })
            }
        }
        when (selected) {
            0 -> SignalsScreen(signals, onViewOnChart, onCopyLevels, onOpenScanner)
            1 -> NewsScreen(news, onRefreshNews)
            else -> CalendarScreen(calendar, timezoneId, onRefreshCalendar)
        }
    }
}

@Composable
private fun NewsMarqueeStrip(headlines: List<String>) {
    val c = MadiTheme.colors
    val listState = rememberLazyListState()
    LaunchedEffect(headlines) {
        if (headlines.isEmpty()) return@LaunchedEffect
        var idx = 0
        while (true) {
            delay(3200L)
            idx = (idx + 1) % headlines.size
            listState.animateScrollToItem(idx)
        }
    }
    LazyRow(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .background(c.bg1)
            .border(1.dp, c.line0)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        items(headlines) { h ->
            Text("• $h", style = MaterialTheme.typography.labelSmall, color = c.text2, maxLines = 1)
        }
    }
}
