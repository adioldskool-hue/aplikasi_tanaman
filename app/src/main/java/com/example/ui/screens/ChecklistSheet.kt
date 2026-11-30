package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ConditionStatus
import com.example.data.model.Plant
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.CoralOverdue
import com.example.ui.theme.Forest700
import com.example.ui.theme.Forest800
import com.example.ui.theme.Mint100

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChecklistBottomSheet(
    plant: Plant,
    isOnline: Boolean,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (completedTasks: List<String>, condition: ConditionStatus, notes: String?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val checkedMap = remember(plant.id) {
        mutableStateMapOf<String, Boolean>().apply {
            plant.checklistTemplates.forEach { put(it, false) }
        }
    }
    var selectedCondition by remember(plant.id) { mutableStateOf(ConditionStatus.HEALTHY) }
    var notes by remember(plant.id) { mutableStateOf("") }

    val totalCount = plant.checklistTemplates.size.coerceAtLeast(1)
    val completedList = plant.checklistTemplates.filter { checkedMap[it] == true }
    val progress = completedList.size.toFloat() / totalCount.toFloat()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plant.name,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "${plant.zone} · Interval ${plant.careIntervalHours} jam",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Mint100
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = "Barcode terverifikasi",
                            tint = Forest800,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = plant.barcode,
                            style = MaterialTheme.typography.labelMedium,
                            color = Forest800
                        )
                    }
                }
            }

            if (!isOnline) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = AmberContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = AmberOnContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Anda sedang offline. Ceklist tetap tersimpan di perangkat & otomatis sinkron saat terhubung.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberOnContainer
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Ceklist Perawatan",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${completedList.size} / $totalCount selesai",
                        style = MaterialTheme.typography.labelMedium,
                        color = Forest700
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    color = Forest700,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                plant.checklistTemplates.forEachIndexed { index, task ->
                    val checked = checkedMap[task] == true
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { checkedMap[task] = !checked }
                            .testTag("checklist_task_$index"),
                        shape = MaterialTheme.shapes.small,
                        color = if (checked) Mint100.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            1.dp,
                            if (checked) Forest700 else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (checked) "Selesai" else "Belum selesai",
                                tint = if (checked) Forest800 else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = task,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Kondisi Tanaman Saat Ini",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConditionStatus.entries.forEach { condition ->
                        val selected = selectedCondition == condition
                        val selectedColor = when (condition) {
                            ConditionStatus.HEALTHY -> Forest800
                            ConditionStatus.NEEDS_ATTENTION -> AmberOnContainer
                            ConditionStatus.CRITICAL -> CoralOverdue
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { selectedCondition = condition },
                            label = { Text(condition.label, maxLines = 1) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("condition_${condition.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = selectedColor,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(500) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checklist_notes_input"),
                label = { Text("Catatan lapangan (opsional)") },
                placeholder = { Text("Misal: daun muda tumbuh baik, perlu pemupukan minggu depan") },
                minLines = 2,
                maxLines = 4,
                shape = MaterialTheme.shapes.medium
            )

            Button(
                onClick = { onSubmit(completedList, selectedCondition, notes) },
                enabled = !isMutating && completedList.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_checklist_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                if (isMutating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = if (completedList.isEmpty()) {
                            "Centang Minimal 1 Tugas Perawatan"
                        } else {
                            "Simpan Ceklist (${completedList.size}/$totalCount)"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            if (selectedCondition == ConditionStatus.CRITICAL) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = CoralContainer
                ) {
                    Text(
                        text = "Status Kritis akan langsung menandai tanaman untuk tindak lanjut supervisor di Dashboard Admin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CoralOnContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}
