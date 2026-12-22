package com.maditrade.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.maditrade.app.data.db.CalendarEntity
import com.maditrade.app.data.db.NewsEntity
import com.maditrade.app.data.db.SignalEntity
import com.maditrade.app.data.db.WatchlistEntity
import com.maditrade.app.data.keys.AppPreferences
import com.maditrade.app.domain.model.Candle
import com.maditrade.app.domain.model.FeedStatus
import com.maditrade.app.domain.model.SymbolMapper
import com.maditrade.app.domain.model.Timeframe
import com.maditrade.app.engine.smc.SmcSnapshot
import com.maditrade.app.engine.strategy.StrategyEngine
import com.maditrade.app.ui.chart.CandleChart
import com.maditrade.app.ui.chart.ChartOverlayFlags
import com.maditrade.app.ui.components.EmptyStateView
import com.maditrade.app.ui.components.ErrorBanner
import com.maditrade.app.ui.components.GlassPanel
import com.maditrade.app.ui.components.ShimmerBox
import com.maditrade.app.ui.components.SignalCard
import com.maditrade.app.ui.components.StatusPill
import com.maditrade.app.ui.theme.JetBrainsMonoFamily
import com.maditrade.app.ui.theme.MadiTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun MarketWatchlistScreen(
    watchlist: List<WatchlistEntity>,
    tickerPrices: Map<String, Pair<Double, Double>>,
    selectedSymbol: String,
    searchQuery: String,
    onSelectSymbol: (String) -> Unit,
    onAddSymbol: (String, String, String) -> Unit,
    onRemoveSymbol: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MadiTheme.colors
    var showAdd by remember { mutableStateOf(false) }
    val filtered = remember(watchlist, searchQuery) {
        if (searchQuery.isBlank()) watchlist
        else watchlist.filter { it.symbol.contains(searchQuery, true) || it.displayName.contains(searchQuery, true) }
    }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Daftar Pantau", style = MaterialTheme.typography.titleMedium, color = c.text1)
            IconButton(
                onClick = { showAdd = true },
                modifier = Modifier.testTag("add_watchlist_button")
            ) {
                Icon(painterResource(R.drawable.ic_plus), contentDescription = "Tambah simbol", tint = c.amber, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 84.dp)
        ) {
            items(filtered, key = { it.symbol }) { item ->
                val isSelected = item.symbol == selectedSymbol
                val quote = tickerPrices[item.symbol]
                val dec = SymbolMapper.priceDecimals(item.symbol)
                val priceStr = quote?.first?.let { String.format(Locale.US, "%.${dec}f", it) } ?: "—"
                val pct = quote?.second ?: 0.0
                val pctColor = if (pct >= 0) c.up else c.down

                GlassPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectSymbol(item.symbol) }
                        .testTag("watchlist_item_${item.symbol}"),
                    accentBorder = isSelected,
                    padding = 12.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.displayName, style = MaterialTheme.typography.labelLarge, color = if (isSelected) c.amber else c.text1)
                            Text(
                                "${item.provider.uppercase()} · ${item.assetClass.uppercase()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.text3
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(priceStr, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = c.text1)
                            if (quote != null) {
                                Text(
                                    String.format(Locale.US, "%+.2f%%", pct),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    color = pctColor
                                )
                            }
                        }
                        if (watchlist.size > 1) {
                            IconButton(onClick = { onRemoveSymbol(item.symbol) }) {
                                Icon(painterResource(R.drawable.ic_close), contentDescription = "Hapus", tint = c.text3, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var sym by remember { mutableStateOf("") }
        var provider by remember { mutableStateOf("binance") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = c.bg2,
            title = { Text("Tambah Simbol", color = c.text1) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sym,
                        onValueChange = { sym = it.uppercase() },
                        label = { Text("Simbol (cth: XRPUSDT atau EUR/JPY)") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = provider == "binance", onClick = { provider = "binance" }, label = { Text("Binance") })
                        FilterChip(selected = provider == "twelvedata", onClick = { provider = "twelvedata" }, label = { Text("TwelveData") })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (sym.isNotBlank()) {
                            onAddSymbol(sym, provider, if (provider == "binance") "crypto" else "forex")
                            showAdd = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.bg0)
                ) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Batal") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChartScreen(
    symbol: String,
    tf: Timeframe,
    candles: List<Candle>,
    smc: SmcSnapshot,
    prefs: AppPreferences,
    feedStatus: FeedStatus,
    signals: List<SignalEntity>,
    filterReason: String?,
    isLoading: Boolean,
    error: String?,
    onSelectTf: (Timeframe) -> Unit,
    onToggleOverlay: (String, Boolean) -> Unit,
    onRetry: () -> Unit,
    onCopyLevels: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MadiTheme.colors
    val activeSig = remember(signals, symbol) { signals.firstOrNull { it.symbol == symbol } }
    var sheetSignal by remember { mutableStateOf<SignalEntity?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        // Symbol + Timeframe bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.bg1)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(symbol, style = MaterialTheme.typography.titleMedium, color = c.text1)
                StatusPill(feedStatus)
            }
            if (activeSig != null) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = c.amber.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, c.amber.copy(alpha = 0.6f)),
                    modifier = Modifier.clickable { sheetSignal = activeSig }.testTag("active_signal_chip")
                ) {
                    Text(
                        "Sinyal ${activeSig.grade} · ${activeSig.direction}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = c.amber,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Interval chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.bg1)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Timeframe.entries.forEach { item ->
                FilterChip(
                    selected = item == tf,
                    onClick = { onSelectTf(item) },
                    label = { Text(item.label, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = c.amber.copy(alpha = 0.2f),
                        selectedLabelColor = c.amber
                    ),
                    modifier = Modifier.testTag("tf_chip_${item.code}")
                )
            }
        }

        if (error != null) {
            ErrorBanner(error, onRetry = onRetry, modifier = Modifier.padding(8.dp))
        }
        if (filterReason != null) {
            Text(
                filterReason,
                style = MaterialTheme.typography.labelSmall,
                color = c.amberHi,
                modifier = Modifier.fillMaxWidth().background(c.bg2).padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        // Main Chart Canvas area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (isLoading && candles.isEmpty()) {
                Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ShimmerBox(Modifier.fillMaxWidth().height(260.dp))
                    ShimmerBox(Modifier.fillMaxWidth().height(48.dp))
                }
            } else if (candles.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    EmptyStateView(
                        title = "Belum ada data candle",
                        subtitle = "Atur kunci Twelve Data untuk Forex/Emas, gunakan simbol kripto Binance, atau aktifkan Mode DEMO di Pengaturan.",
                        iconRes = R.drawable.ic_chart,
                        actionLabel = "Muat Ulang",
                        onAction = onRetry
                    )
                }
            } else {
                CandleChart(
                    symbol = symbol,
                    tf = tf,
                    candles = candles,
                    smc = smc,
                    overlays = ChartOverlayFlags(
                        showVolume = prefs.showVolume,
                        showStructure = prefs.showStructure,
                        showOb = prefs.showOb,
                        showFvg = prefs.showFvg,
                        showLiquidity = prefs.showLiquidity,
                        showPd = prefs.showPd,
                        showOte = prefs.showOte,
                        showSessions = prefs.showSessions
                    ),
                    activeSignal = activeSig,
                    timezoneId = prefs.timezoneId
                )
            }
        }

        // SMC Overlay toggle pills below chart
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.bg1)
                .border(1.dp, c.line0)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OverlayToggleChip("Struktur", prefs.showStructure) { onToggleOverlay("structure", !prefs.showStructure) }
            OverlayToggleChip("OB", prefs.showOb) { onToggleOverlay("ob", !prefs.showOb) }
            OverlayToggleChip("FVG", prefs.showFvg) { onToggleOverlay("fvg", !prefs.showFvg) }
            OverlayToggleChip("Likuiditas", prefs.showLiquidity) { onToggleOverlay("liquidity", !prefs.showLiquidity) }
            OverlayToggleChip("P/D", prefs.showPd) { onToggleOverlay("pd", !prefs.showPd) }
            OverlayToggleChip("OTE", prefs.showOte) { onToggleOverlay("ote", !prefs.showOte) }
            OverlayToggleChip("Sesi", prefs.showSessions) { onToggleOverlay("sessions", !prefs.showSessions) }
            OverlayToggleChip("Vol", prefs.showVolume) { onToggleOverlay("volume", !prefs.showVolume) }
        }
    }

    sheetSignal?.let { sig ->
        ModalBottomSheet(
            onDismissRequest = { sheetSignal = null },
            containerColor = c.bg1
        ) {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                SignalCard(
                    signal = sig,
                    onViewChart = { sheetSignal = null },
                    onCopyLevels = onCopyLevels
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun OverlayToggleChip(label: String, active: Boolean, onClick: () -> Unit) {
    val c = MadiTheme.colors
    FilterChip(
        selected = active,
        onClick = onClick,
        label = { Text(label, fontSize = 11.sp) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = c.amber.copy(alpha = 0.2f),
            selectedLabelColor = c.amber
        )
    )
}

@Composable
fun SignalsScreen(
    signals: List<SignalEntity>,
    onViewOnChart: (SignalEntity) -> Unit,
    onCopyLevels: (String) -> Unit,
    onOpenScanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MadiTheme.colors
    var selectedGrade by remember { mutableStateOf("ALL") }
    var showBlueprints by remember { mutableStateOf(false) }
    val filtered = remember(signals, selectedGrade) {
        if (selectedGrade == "ALL") signals else signals.filter { it.grade == selectedGrade }
    }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Sinyal Berbasis Aturan", style = MaterialTheme.typography.titleMedium, color = c.text1)
                Text("Checklist deterministik — bukan probabilitas", style = MaterialTheme.typography.bodySmall, color = c.text3)
            }
            TextButton(onClick = { showBlueprints = !showBlueprints }) {
                Text(if (showBlueprints) "Tutup Blueprint" else "7 Blueprint", color = c.amber, fontSize = 12.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
            listOf("ALL", "A", "B", "C").forEach { g ->
                FilterChip(
                    selected = selectedGrade == g,
                    onClick = { selectedGrade = g },
                    label = { Text(if (g == "ALL") "Semua" else "Grade $g", fontSize = 11.sp) }
                )
            }
        }

        if (showBlueprints) {
            LazyColumn(modifier = Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StrategyEngine.allStrategies) { strat ->
                    GlassPanel(padding = 10.dp) {
                        Text(strat.blueprint.id.displayName, style = MaterialTheme.typography.labelLarge, color = c.amber)
                        Text("Edge: ${strat.blueprint.edgeDefinition}", style = MaterialTheme.typography.bodySmall, color = c.text1)
                        Text("Cooldown: ${strat.blueprint.cooldownBars} bar · Reset: ${strat.blueprint.resetLogic}", style = MaterialTheme.typography.bodySmall, color = c.text3)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (filtered.isEmpty()) {
            EmptyStateView(
                title = "Belum ada sinyal lolos filter",
                subtitle = "Jalankan pemindai multi-simbol atau buka simbol lain. Filter global menolak sinyal saat volatilitas ekstrem atau blackout berita.",
                iconRes = R.drawable.ic_signal,
                actionLabel = "Buka Scanner",
                onAction = onOpenScanner
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 84.dp)
            ) {
                items(filtered, key = { it.id }) { sig ->
                    SignalCard(
                        signal = sig,
                        onViewChart = { onViewOnChart(sig) },
                        onCopyLevels = onCopyLevels
                    )
                }
            }
        }
    }
}

@Composable
fun NewsScreen(
    news: List<NewsEntity>,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MadiTheme.colors
    val ctx = LocalContext.current
    val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.US) }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Berita Gabungan", style = MaterialTheme.typography.titleMedium, color = c.text1)
            TextButton(onClick = onRefresh) { Text("Muat Ulang", color = c.amber) }
        }
        if (news.isEmpty()) {
            EmptyStateView(
                title = "Belum ada berita tersimpan",
                subtitle = "Finnhub (dengan kunci), Fed RSS, dan GDELT akan digabung otomatis di sini.",
                iconRes = R.drawable.ic_news,
                actionLabel = "Ambil Berita",
                onAction = onRefresh
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 84.dp)) {
                items(news, key = { it.id }) { item ->
                    val impColor = when (item.impact) {
                        "HIGH" -> c.down
                        "MEDIUM" -> c.amber
                        else -> c.text3
                    }
                    GlassPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (item.url.startsWith("https://")) {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)))
                                }
                            },
                        padding = 12.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${item.source} · ${fmt.format(Date(item.publishedAt))}", style = MaterialTheme.typography.labelSmall, color = c.text3)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(impColor.copy(alpha = 0.16f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(item.impact, fontSize = 9.sp, fontFamily = JetBrainsMonoFamily, color = impColor)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(item.title, style = MaterialTheme.typography.bodyLarge, color = c.text1)
                        if (item.summary.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(item.summary, style = MaterialTheme.typography.bodySmall, color = c.text2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CalendarScreen(
    events: List<CalendarEntity>,
    timezoneId: String,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MadiTheme.colors
    val fmt = remember(timezoneId) {
        SimpleDateFormat("EEE dd MMM · HH:mm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone(timezoneId)
        }
    }
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Kalender Ekonomi", style = MaterialTheme.typography.titleMedium, color = c.text1)
                Text("Forex Factory (cache 30 mnt · tanpa data aktual)", style = MaterialTheme.typography.bodySmall, color = c.text3)
            }
            TextButton(onClick = onRefresh) { Text("Refresh", color = c.amber) }
        }
        if (events.isEmpty()) {
            EmptyStateView(
                title = "Kalender belum termuat",
                subtitle = "Feed publik Forex Factory akan disimpan di cache lokal agar tetap tampil saat offline.",
                iconRes = R.drawable.ic_calendar,
                actionLabel = "Muat Kalender",
                onAction = onRefresh
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 84.dp)) {
                items(events, key = { it.id }) { ev ->
                    val impCol = when {
                        ev.impact.equals("High", true) -> c.down
                        ev.impact.equals("Medium", true) -> c.amber
                        else -> c.text3
                    }
                    GlassPanel(padding = 12.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(ev.currency, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = c.amber, fontSize = 12.sp)
                                Text(fmt.format(Date(ev.datetimeUtc)), style = MaterialTheme.typography.labelSmall, color = c.text3)
                            }
                            Text(ev.impact.uppercase(), fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = impCol)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(ev.title, style = MaterialTheme.typography.bodyLarge, color = c.text1)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Prakiraan: ${ev.forecast}   ·   Sebelumnya: ${ev.previous}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            color = c.text2
                        )
                    }
                }
            }
        }
    }
}
