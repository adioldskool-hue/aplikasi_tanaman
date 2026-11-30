package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CheckLogUiItem
import com.example.data.model.ConditionStatus
import com.example.data.model.EmployeePerformanceStat
import com.example.data.model.Plant
import com.example.data.model.PlantUiItem
import com.example.data.model.UiState
import com.example.notifications.NotificationHelper
import com.example.ui.components.PlantStatusBadge
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.formatEpochShort
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.CoralOverdue
import com.example.ui.theme.Forest800
import com.example.ui.theme.Mint100

@Composable
fun AdminDashboardScreen(
    userName: String,
    userEmail: String,
    isAdmin: Boolean,
    isOnline: Boolean,
    pendingSyncCount: Int,
    nowMs: Long,
    plantsState: UiState<List<PlantUiItem>>,
    logsState: UiState<List<CheckLogUiItem>>,
    employeeStats: List<EmployeePerformanceStat>,
    onAddPlant: () -> Unit,
    onEditPlant: (Plant) -> Unit,
    onDeletePlant: (String) -> Unit,
    onCheckOverdueNotifications: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasNotifPermission by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) onCheckOverdueNotifications()
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Karyawan", "Kelola Tanaman", "Log Real-Time")

    val plants = (plantsState as? UiState.Success)?.data.orEmpty()
    val logs = (logsState as? UiState.Success)?.data.orEmpty()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Mint100),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = Forest800
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isAdmin) "Dashboard Admin" else "Panel Kontrol Pribadi",
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                Text(
                                    text = "$userName · $userEmail",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Keluar akun",
                                tint = CoralOverdue
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SyncStatusPill(isOnline = isOnline, pendingSyncCount = pendingSyncCount)
                        Spacer(modifier = Modifier.weight(1f))
                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onCheckOverdueNotifications()
                                }
                            },
                            modifier = Modifier.testTag("admin_check_notifications_button"),
                            shape = RoundedCornerShape(50)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (hasNotifPermission) "Cek Pengingat" else "Aktifkan Notif")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    TabRow(selectedTabIndex = selectedTab) {
                        tabs.forEachIndexed { index, title ->
                            Tab(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                text = { Text(title, maxLines = 1) },
                                modifier = Modifier.testTag("admin_tab_$index")
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        if (employeeStats.isEmpty()) {
                            item {
                                Text(
                                    text = "Belum ada data kinerja karyawan.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(employeeStats, key = { it.userId }) { emp ->
                                AdminEmployeeRowCard(emp = emp)
                            }
                        }
                    }

                    1 -> {
                        item {
                            Button(
                                onClick = onAddPlant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_add_plant_button"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Tambah Tanaman & Barcode Baru")
                            }
                        }
                        items(plants, key = { it.plant.id }) { item ->
                            AdminPlantManageCard(
                                item = item,
                                nowMs = nowMs,
                                onEdit = { onEditPlant(item.plant) },
                                onDelete = { onDeletePlant(item.plant.id) }
                            )
                        }
                    }

                    2 -> {
                        if (logs.isEmpty()) {
                            item {
                                Text(
                                    text = "Belum ada log pengecekan tanaman.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(logs, key = { it.log.id }) { item ->
                                AdminCheckLogCard(item = item)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminEmployeeRowCard(emp: EmployeePerformanceStat) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Mint100),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Person, contentDescription = null, tint = Forest800)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = emp.displayName, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${emp.role.uppercase()} · ${emp.zone}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Hari ini: ${emp.todayChecks} | Tepat: ${emp.onTimeChecks} | Terlewat: ${emp.overdueChecks}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Forest800
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (emp.compliancePercent >= 80) Mint100 else AmberContainer
            ) {
                Text(
                    text = "${emp.compliancePercent}%",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (emp.compliancePercent >= 80) Forest800 else AmberOnContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun AdminPlantManageCard(
    item: PlantUiItem,
    nowMs: Long,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val plant = item.plant
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = plant.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    PlantStatusBadge(status = plant.effectiveStatus(nowMs))
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Barcode: ${plant.barcode} · ${plant.zone}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Petugas: ${plant.assignedUserName} · ${plant.checklistTemplates.size} tugas / ${plant.careIntervalHours}j",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit tanaman", tint = Forest800)
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Hapus tanaman",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun AdminCheckLogCard(item: CheckLogUiItem) {
    val log = item.log
    val cond = ConditionStatus.fromRaw(log.conditionStatus)
    val (condBg, condFg) = when (cond) {
        ConditionStatus.HEALTHY -> Mint100 to Forest800
        ConditionStatus.NEEDS_ATTENTION -> AmberContainer to AmberOnContainer
        ConditionStatus.CRITICAL -> CoralContainer to CoralOnContainer
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = log.plantName,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(shape = RoundedCornerShape(50), color = condBg) {
                    Text(
                        text = cond.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = condFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = "Oleh ${log.employeeName} · ${log.completedTasksCount}/${log.totalTasksCount} tugas · ${formatEpochShort(log.checkedAtEpochMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${log.plantBarcode} · ${log.plantZone}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Forest800
                )
                if (log.wasOverdue) {
                    Text(
                        text = "• Terlambat",
                        style = MaterialTheme.typography.labelSmall,
                        color = CoralOverdue
                    )
                }
                if (item.hasPendingSync) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = "Menunggu sinkronisasi",
                            tint = AmberOnContainer,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "Antrean Offline",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberOnContainer
                        )
                    }
                }
            }
            if (!log.notes.isNullOrBlank()) {
                Text(
                    text = "Catatan: ${log.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
