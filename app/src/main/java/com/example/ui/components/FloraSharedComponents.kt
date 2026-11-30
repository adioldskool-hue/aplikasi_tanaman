package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PlantStatus
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.CoralOverdue
import com.example.ui.theme.Forest700
import com.example.ui.theme.Forest800
import com.example.ui.theme.Mint100
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun SyncStatusPill(
    isOnline: Boolean,
    pendingSyncCount: Int,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            !isOnline -> AmberContainer
            pendingSyncCount > 0 -> AmberContainer
            else -> Mint100
        },
        label = "syncBg"
    )
    val contentColor = when {
        !isOnline || pendingSyncCount > 0 -> AmberOnContainer
        else -> Forest800
    }
    val icon = when {
        !isOnline -> Icons.Rounded.CloudOff
        pendingSyncCount > 0 -> Icons.Rounded.Sync
        else -> Icons.Rounded.CloudDone
    }
    val label = when {
        !isOnline && pendingSyncCount > 0 -> "Offline · $pendingSyncCount Antrean"
        !isOnline -> "Mode Offline"
        pendingSyncCount > 0 -> "Sinkronisasi ($pendingSyncCount)"
        else -> "Online · Tersinkron"
    }

    Surface(
        modifier = modifier.testTag("sync_status_pill"),
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PlantStatusBadge(
    status: PlantStatus,
    modifier: Modifier = Modifier
) {
    val (bg, fg, dot) = when (status) {
        PlantStatus.HEALTHY -> Triple(Mint100, Forest800, Forest700)
        PlantStatus.NEEDS_CARE -> Triple(AmberContainer, AmberOnContainer, AmberWarn)
        PlantStatus.OVERDUE -> Triple(CoralContainer, CoralOnContainer, CoralOverdue)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dot)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun OverdueAlertBanner(
    overdueCount: Int,
    onScanClick: () -> Unit,
    onCheckNotificationsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (overdueCount <= 0) return

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("overdue_alert_banner"),
        shape = MaterialTheme.shapes.medium,
        color = CoralContainer,
        border = BorderStroke(1.dp, CoralOverdue.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(CoralOverdue),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = "Peringatan jadwal terlewat",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$overdueCount Tanaman Melewati Jadwal!",
                        style = MaterialTheme.typography.titleSmall,
                        color = CoralOnContainer
                    )
                    Text(
                        text = "Segera scan barcode dan selesaikan ceklist perawatan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CoralOnContainer.copy(alpha = 0.85f)
                    )
                }
            }
            Spacer(modifier = Modifier.size(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onScanClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("banner_scan_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoralOverdue,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan Sekarang", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onCheckNotificationsClick,
                    modifier = Modifier.testTag("banner_notify_button"),
                    border = BorderStroke(1.dp, CoralOverdue.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralOnContainer),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = "Kirim pengingat notifikasi",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Notifikasi")
                }
            }
        }
    }
}

fun formatRelativeDueTime(dueEpochMs: Long, nowMs: Long): String {
    if (dueEpochMs <= 0L) return "Belum dijadwalkan"
    val diffMs = dueEpochMs - nowMs
    val absMinutes = abs(diffMs) / 60_000L
    val hours = absMinutes / 60L
    val mins = absMinutes % 60L
    return if (diffMs < 0L) {
        when {
            hours >= 24L -> "Terlewat ${hours / 24}h ${hours % 24}j"
            hours > 0L -> "Terlewat ${hours}j ${mins}m"
            else -> "Terlewat ${mins.coerceAtLeast(1)}m"
        }
    } else {
        when {
            hours >= 24L -> "Jadwal ${hours / 24}h ${hours % 24}j lagi"
            hours > 0L -> "Jadwal ${hours}j ${mins}m lagi"
            else -> "Jadwal ${mins.coerceAtLeast(1)}m lagi"
        }
    }
}

fun formatEpochShort(epochMs: Long): String {
    if (epochMs <= 0L) return "-"
    val fmt = SimpleDateFormat("dd MMM · HH:mm", Locale("id", "ID"))
    return fmt.format(Date(epochMs))
}
