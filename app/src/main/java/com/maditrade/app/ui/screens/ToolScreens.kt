package com.maditrade.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.maditrade.app.data.db.JournalEntity
import com.maditrade.app.domain.model.FearGreedSnapshot
import com.maditrade.app.domain.model.FredObservation
import com.maditrade.app.engine.backtest.BacktestResult
import com.maditrade.app.engine.backtest.PositionCalculator
import com.maditrade.app.engine.strategy.StrategyId
import com.maditrade.app.ui.components.EmptyStateView
import com.maditrade.app.ui.components.GlassPanel
import com.maditrade.app.ui.theme.JetBrainsMonoFamily
import com.maditrade.app.ui.theme.MadiTheme
import java.util.Locale

@Composable
fun ScannerScreen(
    isScanning: Boolean,
    scanSummary: String?,
    activeStrategies: Set<String>,
    onStartScan: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MadiTheme.colors
    Column(modifier = modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenHeader("Pemindai Multi-Simbol", onBack)
        GlassPanel(accentBorder = true) {
            Text("Strategi aktif: ${activeStrategies.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium, color = c.text1)
            Spacer(Modifier.height(4.dp))
            Text(
                "Memindai hingga 6 simbol teratas watchlist sesuai prioritas kuota. Hanya candle closed=true yang dievaluasi.",
                style = MaterialTheme.typography.bodySmall,
                color = c.text2
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onStartScan,
                enabled = !isScanning,
                colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.bg0),
                modifier = Modifier.fillMaxWidth().testTag("start_scan_button")
            ) {
                if (isScanning) {
                    CircularProgressIndicator(color = c.bg0, strokeWidth = 2.dp, modifier = Modifier.height(18.dp).width(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Memindai...")
                } else {
                    Text("Jalankan Pemindaian Sekarang", fontWeight = FontWeight.SemiBold)
                }
            }
            if (scanSummary != null) {
                Spacer(Modifier.height(8.dp))
                Text(scanSummary, style = MaterialTheme.typography.labelMedium, color = c.amber)
            }
        }
    }
}

@Composable
fun FundamentalScreen(
    fredData: List<FredObservation>,
    fearGreed: FearGreedSnapshot?,
    fundingRate: Double?,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MadiTheme.colors
    Column(modifier = modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ScreenHeader("Fundamental & Makro AS", onBack)
        OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) {
            Text("Perbarui FRED & Sentimen Kripto", color = c.amber)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    GlassPanel(modifier = Modifier.weight(1f)) {
                        Text("Fear & Greed", style = MaterialTheme.typography.labelSmall, color = c.text3)
                        Text(
                            fearGreed?.let { "${it.value}/100" } ?: "-",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.amber
                        )
                        Text(fearGreed?.classification ?: "Memuat", style = MaterialTheme.typography.bodySmall, color = c.text2)
                    }
                    if (fundingRate != null) {
                        GlassPanel(modifier = Modifier.weight(1f)) {
                            Text("BTC Funding Rate", style = MaterialTheme.typography.labelSmall, color = c.text3)
                            Text(
                                String.format(Locale.US, "%+.4f%%", fundingRate * 100.0),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (fundingRate >= 0) c.up else c.down
                            )
                            Text("Binance Futures", style = MaterialTheme.typography.bodySmall, color = c.text2)
                        }
                    }
                }
            }
            items(fredData, key = { it.seriesId }) { obs ->
                GlassPanel(padding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(obs.title, style = MaterialTheme.typography.labelLarge, color = c.text1)
                            Text("${obs.seriesId} · ${obs.date}", style = MaterialTheme.typography.labelSmall, color = c.text3)
                            if (obs.error != null) {
                                Text(obs.error, style = MaterialTheme.typography.bodySmall, color = c.down)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${obs.value} ${obs.unit}", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = c.text1)
                            if (obs.delta != null) {
                                Text(obs.delta, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = c.amber)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BacktestScreen(
    symbol: String,
    result: BacktestResult?,
    isRunning: Boolean,
    onRun: (StrategyId) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MadiTheme.colors
    var picked by remember { mutableStateOf(StrategyId.SMC) }
    var balance by remember { mutableStateOf("10000") }
    var riskPct by remember { mutableStateOf("1.0") }
    var entryStr by remember { mutableStateOf("100.0") }
    var slStr by remember { mutableStateOf("98.5") }

    val calc = remember(balance, riskPct, entryStr, slStr) {
        PositionCalculator.calculate(
            balance.toDoubleOrNull() ?: 0.0,
            riskPct.toDoubleOrNull() ?: 0.0,
            entryStr.toDoubleOrNull() ?: 0.0,
            slStr.toDoubleOrNull() ?: 0.0,
            contractSize = if (symbol.contains("/")) 100_000.0 else 1.0
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 40.dp)
    ) {
        item { ScreenHeader("Backtest & Kalkulator Risiko", onBack) }
        item {
            GlassPanel {
                Text("Simulasi walk-forward (resolusi SL-first) pada $symbol", style = MaterialTheme.typography.bodySmall, color = c.text2)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StrategyId.entries.forEach { s ->
                        FilterChip(selected = s == picked, onClick = { picked = s }, label = { Text(s.shortLabel, fontSize = 11.sp) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { onRun(picked) },
                    enabled = !isRunning,
                    colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.bg0),
                    modifier = Modifier.fillMaxWidth().testTag("run_backtest_button")
                ) {
                    Text(if (isRunning) "Menghitung..." else "Jalankan Backtest ${picked.shortLabel}")
                }
                result?.let { r ->
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatMini("Transaksi", "${r.totalTrades}")
                        StatMini("TP / SL", "${r.tpCount} / ${r.slCount}")
                        StatMini("Total R", String.format(Locale.US, "%+.2fR", r.totalR))
                        StatMini("Max DD", String.format(Locale.US, "%.2fR", r.maxDrawdownR))
                    }
                    Spacer(Modifier.height(8.dp))
                    EquityCurveCanvas(r.equityCurve, Modifier.fillMaxWidth().height(120.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Hasil historis masa lalu bukan jaminan kinerja masa depan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.text3
                    )
                }
            }
        }
        item {
            GlassPanel {
                Text("Kalkulator Ukuran Posisi", style = MaterialTheme.typography.titleMedium, color = c.text1)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(balance, { balance = it }, label = { Text("Saldo ($)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(riskPct, { riskPct = it }, label = { Text("Risiko (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(entryStr, { entryStr = it }, label = { Text("Entry") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(slStr, { slStr = it }, label = { Text("Stop Loss") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatMini("Risiko $", String.format(Locale.US, "$%.2f", calc.riskAmount))
                    StatMini("Jarak SL", String.format(Locale.US, "%.4f", calc.stopDistance))
                    StatMini("Unit", String.format(Locale.US, "%.2f", calc.units))
                    StatMini("Lot", String.format(Locale.US, "%.3f", calc.lots))
                }
            }
        }
    }
}

@Composable
private fun EquityCurveCanvas(points: List<Double>, modifier: Modifier = Modifier) {
    val c = MadiTheme.colors
    Canvas(modifier = modifier) {
        if (points.size < 2) return@Canvas
        val minV = points.minOrNull() ?: 0.0
        val maxV = points.maxOrNull() ?: 1.0
        val span = (maxV - minV).coerceAtLeast(0.5)
        val path = Path()
        points.forEachIndexed { idx, v ->
            val x = (idx.toFloat() / (points.size - 1)) * size.width
            val y = size.height - ((v - minV) / span).toFloat() * size.height
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val zeroY = size.height - ((0.0 - minV) / span).toFloat() * size.height
        drawLine(c.line1, Offset(0f, zeroY), Offset(size.width, zeroY), 1.5f)
        drawPath(path, color = c.amber, style = Stroke(width = 3f))
    }
}

@Composable
fun JournalScreen(
    entries: List<JournalEntity>,
    defaultSymbol: String,
    onAdd: (JournalEntity) -> Unit,
    onDelete: (JournalEntity) -> Unit,
    onExportCsv: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MadiTheme.colors
    var symbol by remember { mutableStateOf(defaultSymbol) }
    var dir by remember { mutableStateOf("LONG") }
    var entry by remember { mutableStateOf("") }
    var sl by remember { mutableStateOf("") }
    var tp by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 40.dp)
    ) {
        item { ScreenHeader("Jurnal Trading Manual", onBack) }
        item {
            GlassPanel {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(symbol, { symbol = it.uppercase() }, label = { Text("Simbol") }, modifier = Modifier.weight(1f))
                    FilterChip(selected = dir == "LONG", onClick = { dir = "LONG" }, label = { Text("LONG") })
                    FilterChip(selected = dir == "SHORT", onClick = { dir = "SHORT" }, label = { Text("SHORT") })
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(entry, { entry = it }, label = { Text("Entry") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(sl, { sl = it }, label = { Text("SL") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(tp, { tp = it }, label = { Text("TP") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(notes, { notes = it }, label = { Text("Catatan setup / emosi") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val e = entry.toDoubleOrNull() ?: return@Button
                            val s = sl.toDoubleOrNull() ?: return@Button
                            val t = tp.toDoubleOrNull() ?: return@Button
                            onAdd(JournalEntity(symbol = symbol, direction = dir, entry = e, sl = s, tp = t, result = "OPEN", notes = notes))
                            entry = ""; sl = ""; tp = ""; notes = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.bg0),
                        modifier = Modifier.weight(1f)
                    ) { Text("Simpan Jurnal") }
                    OutlinedButton(onClick = onExportCsv) { Text("Ekspor CSV", color = c.text1) }
                }
            }
        }
        if (entries.isEmpty()) {
            item { EmptyStateView("Jurnal masih kosong", "Catat eksekusi dan evaluasi aturan Anda di sini.", R.drawable.ic_journal) }
        } else {
            items(entries, key = { it.id }) { j ->
                GlassPanel(padding = 12.dp) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${j.symbol} · ${j.direction} (${j.result})", style = MaterialTheme.typography.labelLarge, color = c.text1)
                            Text("E: ${j.entry}  SL: ${j.sl}  TP: ${j.tp}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = c.text2)
                            if (j.notes.isNotBlank()) Text(j.notes, style = MaterialTheme.typography.bodySmall, color = c.text3)
                        }
                        IconButton(onClick = { onDelete(j) }) {
                            Icon(painterResource(R.drawable.ic_close), contentDescription = "Hapus", tint = c.text3)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScreenHeader(title: String, onBack: () -> Unit) {
    val c = MadiTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = "Tutup", tint = c.text1)
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = c.text1)
    }
}

@Composable
private fun StatMini(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MadiTheme.colors.text3)
        Text(value, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MadiTheme.colors.text1)
    }
}
