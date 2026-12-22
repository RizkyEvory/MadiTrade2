package com.maditrade.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.maditrade.app.data.db.SignalEntity
import com.maditrade.app.domain.model.FeedMode
import com.maditrade.app.domain.model.FeedStatus
import com.maditrade.app.domain.model.SymbolMapper
import com.maditrade.app.ui.theme.JetBrainsMonoFamily
import com.maditrade.app.ui.theme.MadiTheme
import org.json.JSONArray
import java.util.Locale

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    accentBorder: Boolean = false,
    padding: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = MadiTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val borderBrush = if (accentBorder) {
        Brush.linearGradient(listOf(c.amber.copy(alpha = 0.65f), c.line1.copy(alpha = 0.6f)))
    } else {
        Brush.linearGradient(listOf(c.line1.copy(alpha = 0.85f), c.line0.copy(alpha = 0.45f)))
    }
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(c.bg2.copy(alpha = 0.94f), c.bg1.copy(alpha = 0.96f)))
            )
            .border(1.dp, borderBrush, shape)
            .padding(padding),
        content = content
    )
}

@Composable
fun GradeBadge(grade: String, modifier: Modifier = Modifier) {
    val c = MadiTheme.colors
    val color = when (grade.uppercase()) {
        "A" -> c.amber
        "B" -> c.cyan
        else -> c.text2
    }
    Box(
        modifier = modifier
            .shadow(elevation = 8.dp, shape = RoundedCornerShape(6.dp), ambientColor = color, spotColor = color)
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = grade.uppercase(),
            color = color,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp
        )
    }
}

@Composable
fun StatusPill(status: FeedStatus, modifier: Modifier = Modifier) {
    val c = MadiTheme.colors
    val dotColor = when (status.mode) {
        FeedMode.REALTIME_WS -> c.up
        FeedMode.POLLING -> c.amber
        FeedMode.DELAYED -> c.amberHi
        FeedMode.DEMO -> c.purple
        FeedMode.OFFLINE -> c.down
    }
    val inf = rememberInfiniteTransition(label = "live_pulse")
    val pulse by inf.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse_alpha"
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(c.bg3)
            .border(1.dp, c.line0, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor.copy(alpha = if (status.mode == FeedMode.REALTIME_WS) pulse else 1f))
        )
        Text(
            text = buildString {
                append(status.displayLabel())
                if (status.latencyMs > 0) append(" · ${status.latencyMs}ms")
            },
            style = MaterialTheme.typography.labelSmall,
            color = c.text1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ShimmerBox(modifier: Modifier = Modifier) {
    val c = MadiTheme.colors
    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing)),
        label = "shimmer_x"
    )
    val brush = Brush.linearGradient(
        colors = listOf(c.bg2, c.bg3, c.line0.copy(alpha = 0.45f), c.bg2),
        start = Offset(x, 0f),
        end = Offset(x + 280f, 120f)
    )
    Box(modifier = modifier.clip(RoundedCornerShape(10.dp)).background(brush))
}

@Composable
fun EmptyStateView(
    title: String,
    subtitle: String,
    iconRes: Int = R.drawable.ic_scanner,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val c = MadiTheme.colors
    GlassPanel(modifier = modifier.fillMaxWidth(), padding = 24.dp) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(c.amber.copy(alpha = 0.12f))
                    .border(1.dp, c.amber.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = title,
                    tint = c.amber,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(title, style = MaterialTheme.typography.titleMedium, color = c.text1)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = c.text2)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.bg0),
                    modifier = Modifier.testTag("empty_state_action")
                ) {
                    Text(actionLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun ErrorBanner(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val c = MadiTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.downBg)
            .border(1.dp, c.down.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(painterResource(R.drawable.ic_alert), contentDescription = "Error", tint = c.down, modifier = Modifier.size(18.dp))
        Text(message, style = MaterialTheme.typography.bodySmall, color = c.text1, modifier = Modifier.weight(1f))
        OutlinedButton(
            onClick = onRetry,
            border = BorderStroke(1.dp, c.down),
            modifier = Modifier.testTag("retry_button")
        ) {
            Text("Coba Lagi", color = c.text1, fontSize = 11.sp)
        }
    }
}

@Composable
fun OfflineBanner(visible: Boolean, modifier: Modifier = Modifier) {
    val c = MadiTheme.colors
    AnimatedVisibility(visible = visible, modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.bg3)
                .border(1.dp, c.line1)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(c.text3))
            Text(
                "Offline — menampilkan cache lokal",
                style = MaterialTheme.typography.labelSmall,
                color = c.text2
            )
        }
    }
}

@Composable
fun DemoStickyBanner(visible: Boolean, modifier: Modifier = Modifier) {
    val c = MadiTheme.colors
    AnimatedVisibility(visible = visible, modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.purple.copy(alpha = 0.22f))
                .border(1.dp, c.purple.copy(alpha = 0.65f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painterResource(R.drawable.ic_alert),
                contentDescription = "Mode Demo",
                tint = c.purple,
                modifier = Modifier.size(14.dp)
            )
            Text(
                "DEMO — Simulasi lokal aktif. Matikan di Pengaturan (konfirmasi 2 langkah).",
                style = MaterialTheme.typography.labelSmall,
                color = c.text1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SignalCard(
    signal: SignalEntity,
    onViewChart: () -> Unit,
    onCopyLevels: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MadiTheme.colors
    val isLong = signal.direction == "LONG"
    val dirColor = if (isLong) c.up else c.down
    val dec = SymbolMapper.priceDecimals(signal.symbol)
    val fmt: (Double) -> String = { String.format(Locale.US, "%.${dec}f", it) }

    GlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onViewChart() }
            .testTag("signal_card_${signal.id}"),
        accentBorder = signal.grade == "A",
        padding = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(signal.symbol, style = MaterialTheme.typography.titleMedium, color = c.text1)
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = dirColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (isLong) "BUY" else "SELL",
                        color = dirColor,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(signal.tf.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.text3)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Skor ${signal.score}/100",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.text2
                )
                GradeBadge(signal.grade)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "${signal.strategy} · ${signal.model} · Status: ${signal.status}",
            style = MaterialTheme.typography.bodySmall,
            color = c.text2
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PriceMiniStat("ENTRY", fmt(signal.entry), c.text1)
            PriceMiniStat("SL", fmt(signal.sl), c.down)
            PriceMiniStat("TP1", fmt(signal.tp1), c.up)
            PriceMiniStat("TP2", fmt(signal.tp2), c.up)
            PriceMiniStat("R:R", "1:${String.format(Locale.US, "%.1f", signal.rr)}", c.amber)
        }
        Spacer(Modifier.height(8.dp))
        // Checklist preview
        val items = runCatching {
            val arr = JSONArray(signal.reasonsJson)
            (0 until minOf(arr.length(), 4)).map { i ->
                val o = arr.getJSONObject(i)
                o.optString("label") to o.optBoolean("passed", false)
            }
        }.getOrDefault(emptyList())
        items.forEach { (label, passed) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(vertical = 1.dp)
            ) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (passed) c.up else c.text3)
                )
                Text(label, style = MaterialTheme.typography.bodySmall, color = if (passed) c.text1 else c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Skor checklist aturan teknis — bukan probabilitas keuntungan.",
            style = MaterialTheme.typography.bodySmall,
            color = c.text3,
            fontSize = 10.sp
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onViewChart,
                border = BorderStroke(1.dp, c.amber.copy(alpha = 0.6f)),
                modifier = Modifier.weight(1f).testTag("view_on_chart_button")
            ) {
                Icon(painterResource(R.drawable.ic_chart), contentDescription = null, tint = c.amber, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Lihat di chart", color = c.amber, fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = {
                    val json = """{"symbol":"${signal.symbol}","dir":"${signal.direction}","entry":${fmt(signal.entry)},"sl":${fmt(signal.sl)},"tp1":${fmt(signal.tp1)},"tp2":${fmt(signal.tp2)},"tp3":${fmt(signal.tp3)}}"""
                    onCopyLevels(json)
                },
                border = BorderStroke(1.dp, c.line1),
                modifier = Modifier.testTag("copy_level_button")
            ) {
                Icon(painterResource(R.drawable.ic_copy), contentDescription = "Copy level", tint = c.text1, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy JSON", color = c.text1, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun PriceMiniStat(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MadiTheme.colors.text3, fontSize = 9.sp)
        Text(value, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, color = color)
    }
}
