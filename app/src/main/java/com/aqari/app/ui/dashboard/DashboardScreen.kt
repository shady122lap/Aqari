package com.aqari.app.ui.dashboard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aqari.app.data.DashboardSummary
import com.aqari.app.ui.common.formatCount
import com.aqari.app.ui.common.formatDate
import com.aqari.app.ui.common.formatMoney
import com.aqari.app.ui.common.todayUtcMillis
import com.aqari.app.ui.theme.Danger
import com.aqari.app.ui.theme.Gold
import com.aqari.app.ui.theme.GoldLight
import com.aqari.app.ui.theme.Navy
import com.aqari.app.ui.theme.NavyLight
import com.aqari.app.ui.theme.NavyMid
import com.aqari.app.ui.theme.PremiumBorder

private data class Stat(val icon: ImageVector, val label: String, val value: String, val accent: Color = Gold)

@Composable
fun DashboardScreen(vm: DashboardViewModel = hiltViewModel()) {
    val s by vm.summary.collectAsStateWithLifecycle()
    val totalUnits = s.apartments + s.shops
    val rentedUnits = s.rented + s.shopsRented

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Header()

        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            NetIncomeCard(s)
            OccupancyCard(rentedUnits, totalUnits)

            SectionTitle("العقارات والوحدات")
            StatGrid(
                listOf(
                    Stat(Icons.Filled.Apartment, "العمارات", formatCount(s.buildings)),
                    Stat(Icons.Filled.MeetingRoom, "إجمالي الشقق", formatCount(s.apartments)),
                    Stat(Icons.Filled.Key, "شقق مؤجرة", formatCount(s.rented)),
                    Stat(Icons.Filled.MeetingRoom, "شقق فارغة", formatCount(s.vacant), GoldLight)
                )
            )

            if (s.shops > 0) {
                SectionTitle("المحلات")
                StatGrid(
                    listOf(
                        Stat(Icons.Filled.Storefront, "إجمالي المحلات", formatCount(s.shops)),
                        Stat(Icons.Filled.Key, "محلات مؤجرة", formatCount(s.shopsRented)),
                        Stat(Icons.Filled.Storefront, "محلات فارغة", formatCount(s.shopsVacant), GoldLight)
                    )
                )
            }

            SectionTitle("الوضع المالي")
            StatGrid(
                listOf(
                    Stat(Icons.Filled.Payments, "الإيجارات الشهرية", formatMoney(s.monthlyRent)),
                    Stat(Icons.Filled.AccountBalanceWallet, "المبالغ المحصلة", formatMoney(s.collected)),
                    Stat(Icons.Filled.Warning, "المتأخرات", formatMoney(s.overdue), Danger),
                    Stat(Icons.Filled.HourglassTop, "دفعات جزئية", formatMoney(s.partial), GoldLight),
                    Stat(Icons.Filled.ReceiptLong, "مصروفات العمارة", formatMoney(s.expenses), GoldLight)
                )
            )

            SectionTitle("التنبيهات")
            AlertsCard(s.alerts)
        }
    }
}

@Composable
private fun Header() {
    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(NavyMid, Navy)))
            .padding(horizontal = 20.dp, vertical = 22.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Gold, GoldLight))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Apartment, contentDescription = null, tint = Navy, modifier = Modifier.size(28.dp))
            }
            Column {
                Text("عقاري", style = MaterialTheme.typography.headlineMedium, color = Gold)
                Text(formatDate(todayUtcMillis()), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .size(width = 4.dp, height = 18.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Gold)
        )
        Text(text, style = MaterialTheme.typography.titleMedium, color = GoldLight)
    }
}

@Composable
private fun NetIncomeCard(s: DashboardSummary) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Gold, GoldLight)))
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Icon(Icons.Filled.TrendingUp, contentDescription = null, tint = Navy, modifier = Modifier.size(34.dp))
                Column {
                    Text("صافي الدخل", color = Navy, fontSize = 14.sp)
                    Text(formatMoney(s.netIncome), color = Navy, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MiniStat("المحصّل", formatMoney(s.collected))
                MiniStat("المصروفات", formatMoney(s.expenses))
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column {
        Text(label, color = Navy.copy(alpha = 0.7f), fontSize = 12.sp)
        Text(value, color = Navy, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun OccupancyCard(rented: Int, total: Int) {
    val fraction = if (total > 0) rented.toFloat() / total else 0f
    val animated by animateFloatAsState(fraction, tween(900), label = "occupancy")

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = NavyLight),
        border = PremiumBorder
    ) {
        Row(
            Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val sw = 14.dp.toPx()
                    val arcSize = Size(size.width - sw, size.height - sw)
                    val topLeft = Offset(sw / 2, sw / 2)
                    drawArc(
                        color = NavyMid,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = sw)
                    )
                    if (animated > 0f) {
                        drawArc(
                            color = Gold,
                            startAngle = -90f,
                            sweepAngle = 360f * animated,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = sw, cap = StrokeCap.Round)
                        )
                    }
                }
                Text(
                    formatCount((fraction * 100).toInt()) + "٪",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Gold
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("نسبة الإشغال", style = MaterialTheme.typography.titleMedium)
                if (total == 0) {
                    Text("لا توجد وحدات بعد", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LegendRow(Gold, "مؤجرة", formatCount(rented))
                    LegendRow(NavyMid, "غير مؤجرة", formatCount(total - rented))
                    LegendRow(Color.Transparent, "الإجمالي", formatCount(total))
                }
            }
        }
    }
}

@Composable
private fun LegendRow(color: Color, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Text(value, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
private fun StatGrid(stats: List<Stat>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        stats.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { StatCard(it, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatCard(stat: Stat, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = NavyLight),
        border = PremiumBorder
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(stat.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(stat.icon, contentDescription = null, tint = stat.accent, modifier = Modifier.size(21.dp))
            }
            Text(stat.value, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(stat.label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AlertsCard(alerts: List<String>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = NavyLight),
        border = PremiumBorder
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (alerts.isEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.Notifications, contentDescription = null, tint = Gold)
                    Text(
                        "لا توجد تنبيهات حالياً. ستظهر هنا تنبيهات انتهاء العقود والإيجارات المتأخرة.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                alerts.forEach { alert ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = Danger)
                        Text(alert)
                    }
                }
            }
        }
    }
}
