package com.maditrade.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.maditrade.app.data.db.ApiKeyEntity
import com.maditrade.app.data.db.JobEntity
import com.maditrade.app.data.keys.AppPreferences
import com.maditrade.app.domain.model.Mt5HistoryTrade
import com.maditrade.app.domain.model.Mt5Position
import com.maditrade.app.domain.model.QuotaStatus
import com.maditrade.app.engine.strategy.StrategyId
import com.maditrade.app.ui.components.EmptyStateView
import com.maditrade.app.ui.components.GlassPanel
import com.maditrade.app.ui.theme.JetBrainsMonoFamily
import com.maditrade.app.ui.theme.MadiTheme

@Composable
fun ApiKeysScreen(
    apiKeys: List<ApiKeyEntity>,
    quotas: List<QuotaStatus>,
    jobs: List<JobEntity>,
    multiKeyEnabled: Boolean,
    onToggleMultiKey: (Boolean) -> Unit,
    onAddKey: (String, String, String) -> Unit,
    onDeleteKey: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MadiTheme.colors
    var provider by remember { mutableStateOf("twelvedata") }
    var label by remember { mutableStateOf("") }
    var rawKey by remember { mutableStateOf("") }
    var reveal by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 40.dp)
    ) {
        item { ScreenHeader("Kunci API & Status Data", onBack) }
        item {
            GlassPanel(accentBorder = true) {
                Text("Disimpan terenkripsi dengan Android Keystore AES-256-GCM. Kunci tidak pernah masuk log atau URL.", style = MaterialTheme.typography.bodySmall, color = c.text2)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("twelvedata", "finnhub", "fred").forEach { p ->
                        FilterChip(selected = provider == p, onClick = { provider = p }, label = { Text(p.uppercase(), fontSize = 11.sp) })
                    }
                }
                OutlinedTextField(label, { label = it }, label = { Text("Label Kunci") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = rawKey,
                    onValueChange = { rawKey = it },
                    label = { Text("Nilai API Key") },
                    visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { reveal = !reveal }) {
                            Icon(painterResource(if (reveal) R.drawable.ic_eye_off else R.drawable.ic_eye), contentDescription = "Toggle kunci", tint = c.text2)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("api_key_input")
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (rawKey.isNotBlank()) {
                            onAddKey(provider, label, rawKey)
                            rawKey = ""
                            label = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.bg0),
                    modifier = Modifier.fillMaxWidth().testTag("save_api_key_button")
                ) { Text("Simpan Terenkripsi") }
            }
        }
        item {
            GlassPanel {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Rotasi Multi-Key (Opsional)", style = MaterialTheme.typography.labelLarge, color = c.text1)
                    Switch(checked = multiKeyEnabled, onCheckedChange = onToggleMultiKey)
                }
                Text(stringResource(R.string.multi_key_warning), style = MaterialTheme.typography.bodySmall, color = c.amberHi)
            }
        }
        item { Text("Kuota Tersisa", style = MaterialTheme.typography.titleMedium, color = c.text1) }
        if (quotas.isEmpty()) {
            item { EmptyStateView("Belum ada kunci tersimpan", "Binance kripto aktif tanpa kunci. Tambahkan kunci Twelve Data untuk Forex/XAU.", R.drawable.ic_key) }
        } else {
            items(quotas.zip(apiKeys)) { (q, entity) ->
                GlassPanel(padding = 12.dp) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${q.provider.uppercase()} · ${q.keyLabel}", style = MaterialTheme.typography.labelLarge, color = c.text1)
                            Text("${q.maskedKey} · status: ${q.status}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = c.text3)
                        }
                        IconButton(onClick = { onDeleteKey(entity.id) }) {
                            Icon(painterResource(R.drawable.ic_close), contentDescription = "Hapus kunci", tint = c.down)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Menit: ${q.usedMinute}/${q.limitMinute}  ·  Hari: ${q.usedDay}/${q.limitDay}", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = c.text2)
                    LinearProgressIndicator(
                        progress = { (q.usedDay.toFloat() / q.limitDay.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        color = if (q.status == "cooling") c.down else c.amber,
                        trackColor = c.line0,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    )
                    if (q.lastError.isNotBlank()) Text(q.lastError, style = MaterialTheme.typography.bodySmall, color = c.down)
                }
            }
        }
        if (jobs.isNotEmpty()) {
            item { Text("Riwayat Pekerjaan Latar", style = MaterialTheme.typography.titleMedium, color = c.text1) }
            items(jobs, key = { it.name }) { j ->
                GlassPanel(padding = 10.dp) {
                    Text("${j.name}: ${j.lastStatus}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = c.text2)
                }
            }
        }
    }
}

@Composable
fun Mt5PanelScreen(
    statusMessage: String?,
    positions: List<Mt5Position>,
    history: List<Mt5HistoryTrade>,
    onConnect: (String, String, String, String, String) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MadiTheme.colors
    var mode by remember { mutableStateOf("metaapi") }
    var token by remember { mutableStateOf("") }
    var accountId by remember { mutableStateOf("") }
    var bridgeUrl by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf("positions") }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 40.dp)
    ) {
        item { ScreenHeader("Koneksi MT5", onBack) }
        item {
            GlassPanel(accentBorder = true) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_alert), contentDescription = "Peringatan", tint = c.down, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.mt5_warning), style = MaterialTheme.typography.bodySmall, color = c.text1)
                }
            }
        }
        item {
            GlassPanel {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = mode == "metaapi", onClick = { mode = "metaapi" }, label = { Text("MetaAPI (Rekomendasi)") })
                    FilterChip(selected = mode == "bridge", onClick = { mode = "bridge" }, label = { Text("Bridge Sendiri") })
                }
                Spacer(Modifier.height(6.dp))
                if (mode == "metaapi") {
                    OutlinedTextField(accountId, { accountId = it }, label = { Text("MetaAPI Account ID") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                } else {
                    OutlinedTextField(bridgeUrl, { bridgeUrl = it }, label = { Text("URL Bridge HTTPS") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                }
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("Token (Keystore Terenkripsi)") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onConnect(mode.uppercase(), mode, token, accountId, bridgeUrl) },
                        colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.bg0),
                        modifier = Modifier.weight(1f).testTag("mt5_test_button")
                    ) { Text("Uji Koneksi") }
                    OutlinedButton(onClick = onRefresh) { Text("Refresh", color = c.text1) }
                }
                if (statusMessage != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(statusMessage, style = MaterialTheme.typography.labelSmall, color = c.amber)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = activeTab == "positions", onClick = { activeTab = "positions" }, label = { Text("Posisi (${positions.size})") })
                FilterChip(selected = activeTab == "history", onClick = { activeTab = "history" }, label = { Text("Histori (${history.size})") })
            }
        }
        if (activeTab == "positions") {
            if (positions.isEmpty()) {
                item { EmptyStateView("Tidak ada posisi terbuka", "Hubungkan akun MetaAPI atau Bridge HTTPS untuk melihat posisi aktif. Tidak ada auto-trade dari MadiTrade.", R.drawable.ic_mt5) }
            } else {
                items(positions, key = { it.id }) { p ->
                    GlassPanel(padding = 10.dp) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${p.symbol} · ${p.direction} ${p.volume}", fontFamily = JetBrainsMonoFamily, color = c.text1)
                            Text(String.format("%+.2f", p.profit), fontFamily = JetBrainsMonoFamily, color = if (p.profit >= 0) c.up else c.down)
                        }
                        Text("Buka: ${p.openPrice} · Kini: ${p.currentPrice}", style = MaterialTheme.typography.bodySmall, color = c.text3)
                    }
                }
            }
        } else {
            items(history, key = { it.id }) { h ->
                GlassPanel(padding = 10.dp) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${h.symbol} · ${h.direction} ${h.volume}", fontFamily = JetBrainsMonoFamily, color = c.text1)
                        Text(String.format("%+.2f", h.profit), fontFamily = JetBrainsMonoFamily, color = if (h.profit >= 0) c.up else c.down)
                    }
                    Text("Harga: ${h.closePrice} · ${h.closeTime}", style = MaterialTheme.typography.bodySmall, color = c.text3)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    prefs: AppPreferences,
    onSetColorblind: (Boolean) -> Unit,
    onToggleStrategy: (String) -> Unit,
    onSetDemoMode: (Boolean) -> Unit,
    onSetMonitor: (Boolean) -> Unit,
    onSetTimezone: (String) -> Unit,
    onAddRss: (String) -> Unit,
    onOpenApiKeys: () -> Unit,
    onOpenMt5: () -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MadiTheme.colors
    var demoConfirmStep by remember { mutableStateOf(0) }
    var newRss by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 40.dp)
    ) {
        item { ScreenHeader("Pengaturan Terminal", onBack) }
        item {
            GlassPanel {
                Text("Akses Cepat", style = MaterialTheme.typography.labelLarge, color = c.amber)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenApiKeys, modifier = Modifier.weight(1f)) { Text("Kunci API", color = c.text1) }
                    OutlinedButton(onClick = onOpenMt5, modifier = Modifier.weight(1f)) { Text("Panel MT5", color = c.text1) }
                    OutlinedButton(onClick = onOpenAbout, modifier = Modifier.weight(1f)) { Text("Tentang", color = c.text1) }
                }
            }
        }
        item {
            GlassPanel {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("Palet Ramah Buta Warna", style = MaterialTheme.typography.labelLarge, color = c.text1)
                        Text("Tukar warna naik/turun menjadi Biru / Oranye", style = MaterialTheme.typography.bodySmall, color = c.text3)
                    }
                    Switch(checked = prefs.colorblindPalette, onCheckedChange = onSetColorblind)
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("Mode DEMO (Simulasi Lokal)", style = MaterialTheme.typography.labelLarge, color = c.purple)
                        Text("Memerlukan konfirmasi 2 langkah untuk mematikan", style = MaterialTheme.typography.bodySmall, color = c.text3)
                    }
                    Switch(
                        checked = prefs.demoMode,
                        onCheckedChange = { target ->
                            if (target) onSetDemoMode(true) else demoConfirmStep = 1
                        },
                        modifier = Modifier.testTag("demo_mode_switch")
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("Pemantau Latar (Foreground Service)", style = MaterialTheme.typography.labelLarge, color = c.text1)
                        Text("Menjaga WebSocket dan sinkronisasi berkala", style = MaterialTheme.typography.bodySmall, color = c.text3)
                    }
                    Switch(checked = prefs.monitorServiceEnabled, onCheckedChange = onSetMonitor)
                }
            }
        }
        item {
            GlassPanel {
                Text("Strategi Aktif (Min 1)", style = MaterialTheme.typography.labelLarge, color = c.amber)
                Spacer(Modifier.height(6.dp))
                StrategyId.entries.forEach { s ->
                    val on = s.code in prefs.activeStrategies
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.displayName, style = MaterialTheme.typography.bodyMedium, color = c.text1)
                        Switch(checked = on, onCheckedChange = { onToggleStrategy(s.code) })
                    }
                }
            }
        }
        item {
            GlassPanel {
                Text("Zona Waktu Chart", style = MaterialTheme.typography.labelLarge, color = c.text1)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                    listOf("Asia/Jakarta" to "WIB", "UTC" to "UTC", "America/New_York" to "NY").forEach { (id, lbl) ->
                        FilterChip(selected = prefs.timezoneId == id, onClick = { onSetTimezone(id) }, label = { Text(lbl) })
                    }
                }
            }
        }
        item {
            GlassPanel {
                Text("Sumber RSS Kustom (HTTPS)", style = MaterialTheme.typography.labelLarge, color = c.text1)
                prefs.customRssUrls.forEach { u ->
                    Text("• $u", style = MaterialTheme.typography.bodySmall, color = c.text2)
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(newRss, { newRss = it }, label = { Text("https://.../rss.xml") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { if (newRss.startsWith("https://")) { onAddRss(newRss); newRss = "" } }) {
                    Text("Tambah RSS", color = c.amber)
                }
            }
        }
    }

    if (demoConfirmStep == 1) {
        AlertDialog(
            onDismissRequest = { demoConfirmStep = 0 },
            containerColor = c.bg2,
            title = { Text("Langkah 1/2: Matikan Mode DEMO?", color = c.text1) },
            text = { Text("Data akan kembali ke feed langsung Binance / Twelve Data.", color = c.text2) },
            confirmButton = { Button(onClick = { demoConfirmStep = 2 }) { Text("Lanjutkan") } },
            dismissButton = { TextButton(onClick = { demoConfirmStep = 0 }) { Text("Batal") } }
        )
    }
    if (demoConfirmStep == 2) {
        AlertDialog(
            onDismissRequest = { demoConfirmStep = 0 },
            containerColor = c.bg2,
            title = { Text("Langkah 2/2: Konfirmasi Akhir", color = c.amber) },
            text = { Text("Pastikan Anda memahami bahwa tidak ada jaminan profit dan kunci Twelve Data diperlukan untuk Forex/XAU.", color = c.text2) },
            confirmButton = {
                Button(
                    onClick = { onSetDemoMode(false); demoConfirmStep = 0 },
                    colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.bg0)
                ) { Text("Matikan DEMO") }
            },
            dismissButton = { TextButton(onClick = { demoConfirmStep = 0 }) { Text("Batal") } }
        )
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = MadiTheme.colors
    Column(modifier = modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenHeader("Tentang MadiTrade", onBack)
        GlassPanel(accentBorder = true) {
            Text("MadiTrade v1.0", style = MaterialTheme.typography.titleMedium, color = c.amber)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.disclaimer_body), style = MaterialTheme.typography.bodyMedium, color = c.text1)
            Spacer(Modifier.height(8.dp))
            Text(
                "• Tanpa analitik, tanpa iklan, tanpa pelacak.\n" +
                    "• cleartextTrafficPermitted = false (HTTPS/WSS wajib).\n" +
                    "• Chart digambar murni dengan Jetpack Compose Canvas.\n" +
                    "• 7 strategi deterministik non-ML berbasis aturan.\n" +
                    "• Kunci API dilindungi Android Keystore AES-256-GCM.",
                style = MaterialTheme.typography.bodySmall,
                color = c.text2
            )
        }
    }
}
