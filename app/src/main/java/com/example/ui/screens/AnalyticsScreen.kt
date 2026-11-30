package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AnalyticsSummary
import com.example.data.model.DailyProductivityStat
import com.example.data.model.EmployeePerformanceStat
import com.example.data.model.ZoneStat
import com.example.ui.components.SyncStatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.CoralOverdue
import com.example.ui.theme.Forest700
import com.example.ui.theme.Forest800
import com.example.ui.theme.LimeAccent
import com.example.ui.theme.Mint100
import com.example.ui.theme.Sage500

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyticsScreen(
    summary: AnalyticsSummary,
    isOnline: Boolean,
    pendingSyncCount: Int,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Analitik Produktivitas Harian",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "Laporan performa pengecekan, kepatuhan jadwal & kesehatan zona",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    SyncStatusPill(isOnline = isOnline, pendingSyncCount = pendingSyncCount)
                }
            }

            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "Cek Hari Ini",
                        value = "${summary.todayChecks}",
                        subtitle = "Pengecekan selesai",
                        icon = Icons.Rounded.FactCheck,
                        containerColor = Mint100,
                        accentColor = Forest800,
                        modifier = Modifier.fillMaxWidth(0.48f)
                    )
                    KpiCard(
                        title = "Ketepatan Jadwal",
                        value = "${summary.todayOnTimePercent}%",
                        subtitle = "Tepat waktu hari ini",
                        icon = Icons.Rounded.TrendingUp,
                        containerColor = Color(0xFFECFCCB),
                        accentColor = Color(0xFF3F6212),
                        modifier = Modifier.fillMaxWidth(0.48f)
                    )
                    KpiCard(
                        title = "Jadwal Terlewat",
                        value = "${summary.overduePlantsCount}",
                        subtitle = "Butuh penanganan",
                        icon = Icons.Rounded.WarningAmber,
                        containerColor = if (summary.overduePlantsCount > 0) CoralContainer else Mint100,
                        accentColor = if (summary.overduePlantsCount > 0) CoralOnContainer else Forest800,
                        modifier = Modifier.fillMaxWidth(0.48f)
                    )
                    KpiCard(
                        title = "Kelengkapan Tugas",
                        value = "${summary.averageTaskCompletionPercent}%",
                        subtitle = "Rata-rata item ceklist",
                        icon = Icons.Rounded.CheckCircle,
                        containerColor = AmberContainer,
                        accentColor = AmberOnContainer,
                        modifier = Modifier.fillMaxWidth(0.48f)
                    )
                }
            }

            item {
                DailyBarChartCard(stats = summary.last7Days)
            }

            item {
                PlantHealthDistributionCard(
                    healthy = summary.healthyPlantsCount,
                    dueSoon = summary.dueSoonPlantsCount,
                    overdue = summary.overduePlantsCount
                )
            }

            item {
                EmployeeProductivityCard(employees = summary.employeeStats)
            }

            if (summary.zoneStats.isNotEmpty()) {
                item {
                    ZoneBreakdownCard(zones = summary.zoneStats)
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(containerColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DailyBarChartCard(stats: List<DailyProductivityStat>) {
    val maxVal = (stats.maxOfOrNull { it.total } ?: 0).coerceAtLeast(4)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Tren Produktivitas 7 Hari Terakhir",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Perbandingan ceklist tepat waktu vs terlambat",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendDot(color = Forest700, label = "Tepat Waktu")
                LegendDot(color = CoralOverdue, label = "Terlewat")
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .padding(top = 6.dp)
            ) {
                if (stats.isEmpty()) return@Canvas
                val barSlotWidth = size.width / stats.size
                val barWidth = (barSlotWidth * 0.44f).coerceAtMost(38.dp.toPx())
                val chartHeight = size.height - 8.dp.toPx()

                // Horizontal guide lines
                for (step in 0..2) {
                    val y = chartHeight * (step / 2f)
                    drawLine(
                        color = Color.Gray.copy(alpha = 0.16f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                stats.forEachIndexed { index, stat ->
                    val centerX = barSlotWidth * index + barSlotWidth / 2f
                    val left = centerX - barWidth / 2f
                    val totalH = (stat.total.toFloat() / maxVal) * chartHeight
                    val onTimeH = (stat.onTimeCount.toFloat() / maxVal) * chartHeight
                    val overdueH = (stat.overdueCount.toFloat() / maxVal) * chartHeight

                    // Background track
                    drawRoundRect(
                        color = Color.Gray.copy(alpha = 0.08f),
                        topLeft = Offset(left, 0f),
                        size = Size(barWidth, chartHeight),
                        cornerRadius = CornerRadius(10f, 10f)
                    )

                    if (totalH > 0f) {
                        if (onTimeH > 0f) {
                            drawRoundRect(
                                color = Forest700,
                                topLeft = Offset(left, chartHeight - onTimeH),
                                size = Size(barWidth, onTimeH),
                                cornerRadius = CornerRadius(10f, 10f)
                            )
                        }
                        if (overdueH > 0f) {
                            drawRoundRect(
                                color = CoralOverdue,
                                topLeft = Offset(left, chartHeight - onTimeH - overdueH),
                                size = Size(barWidth, overdueH),
                                cornerRadius = CornerRadius(10f, 10f)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                stats.forEach { stat ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${stat.total}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stat.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlantHealthDistributionCard(
    healthy: Int,
    dueSoon: Int,
    overdue: Int
) {
    val total = (healthy + dueSoon + overdue).coerceAtLeast(1)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(116.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 16.dp.toPx()
                    val diameter = size.minDimension - strokeWidth
                    val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                    val arcSize = Size(diameter, diameter)

                    if (healthy + dueSoon + overdue == 0) {
                        drawArc(
                            color = Color.Gray.copy(alpha = 0.2f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    } else {
                        var startAngle = -90f
                        val segments = listOf(
                            healthy to Sage500,
                            dueSoon to AmberWarn,
                            overdue to CoralOverdue
                        )
                        segments.forEach { (count, color) ->
                            if (count > 0) {
                                val sweep = (count.toFloat() / total) * 360f
                                drawArc(
                                    color = color,
                                    startAngle = startAngle,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                )
                                startAngle += sweep
                            }
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${healthy + dueSoon + overdue}",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Tanaman",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(20.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Status Kesehatan Kebun",
                    style = MaterialTheme.typography.titleMedium
                )
                DistributionRow("Sehat & Terawat", healthy, Sage500)
                DistributionRow("Mendekati Jadwal", dueSoon, AmberWarn)
                DistributionRow("Terlewat Jadwal", overdue, CoralOverdue)
            }
        }
    }
}

@Composable
private fun DistributionRow(label: String, count: Int, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        LegendDot(color = color, label = label)
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmployeeProductivityCard(employees: List<EmployeePerformanceStat>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Produktivitas Karyawan",
                style = MaterialTheme.typography.titleLarge
            )
            if (employees.isEmpty()) {
                Text(
                    text = "Belum ada aktivitas pengecekan yang tercatat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                employees.forEach { emp ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = emp.displayName,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${emp.todayChecks} cek hari ini · ${emp.totalChecks} total · ${emp.zone}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Mint100
                            ) {
                                Text(
                                    text = "${emp.compliancePercent}% tepat",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Forest800,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { emp.compliancePercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = Forest700,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoneBreakdownCard(zones: List<ZoneStat>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Ringkasan Per Zona",
                style = MaterialTheme.typography.titleLarge
            )
            zones.forEach { z ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = z.zone, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${z.plantCount} tanaman · ${z.todayChecks} cek hari ini",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (z.overdueCount > 0) {
                        Surface(shape = RoundedCornerShape(8.dp), color = CoralContainer) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = CoralOnContainer,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${z.overdueCount} terlewat",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CoralOnContainer
                                )
                            }
                        }
                    } else {
                        Surface(shape = RoundedCornerShape(8.dp), color = Mint100) {
                            Text(
                                text = "Aman",
                                style = MaterialTheme.typography.labelSmall,
                                color = Forest800,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
