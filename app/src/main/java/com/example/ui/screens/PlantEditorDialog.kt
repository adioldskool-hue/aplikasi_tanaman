package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Plant
import kotlin.random.Random

@Composable
fun PlantEditorDialog(
    initialPlant: Plant? = null,
    prefilledBarcode: String? = null,
    defaultAssigneeUid: String,
    defaultAssigneeName: String,
    onDismiss: () -> Unit,
    onSave: (
        barcode: String,
        name: String,
        species: String,
        zone: String,
        careIntervalHours: Long,
        checklistTemplates: List<String>,
        assignedUserId: String,
        assignedUserName: String,
        notes: String?
    ) -> Unit
) {
    var barcode by remember(initialPlant, prefilledBarcode) {
        mutableStateOf(
            initialPlant?.barcode ?: prefilledBarcode ?: "PLT-${Random.nextInt(1000, 9999)}"
        )
    }
    var name by remember(initialPlant) { mutableStateOf(initialPlant?.name ?: "") }
    var species by remember(initialPlant) { mutableStateOf(initialPlant?.species ?: "") }
    var zone by remember(initialPlant) { mutableStateOf(initialPlant?.zone ?: "Greenhouse A") }
    var intervalHoursText by remember(initialPlant) {
        mutableStateOf((initialPlant?.careIntervalHours ?: 24L).toString())
    }
    var tasksText by remember(initialPlant) {
        mutableStateOf(
            initialPlant?.checklistTemplates?.joinToString("\n")
                ?: "Cek kelembaban media tanam\nSiram air secukupnya\nPeriksa hama pada daun"
        )
    }
    var notes by remember(initialPlant) { mutableStateOf(initialPlant?.notes ?: "") }

    val parsedTasks = tasksText
        .lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .take(15)
    val intervalHours = intervalHoursText.toLongOrNull()?.coerceIn(1L, 720L) ?: 24L
    val canSave = barcode.isNotBlank() && name.isNotBlank() && zone.isNotBlank() && parsedTasks.isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialPlant == null) "Tambah Tanaman & Barcode" else "Edit Data Tanaman",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = barcode,
                    onValueChange = { barcode = it.take(64) },
                    label = { Text("Kode Barcode / QR *") },
                    trailingIcon = {
                        IconButton(
                            onClick = { barcode = "PLT-${Random.nextInt(10000, 99999)}" }
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Buat kode otomatis")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_barcode_input")
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text("Nama Tanaman *") },
                    placeholder = { Text("Contoh: Monstera Variegata A2") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_name_input")
                )
                OutlinedTextField(
                    value = species,
                    onValueChange = { species = it.take(100) },
                    label = { Text("Spesies (opsional)") },
                    placeholder = { Text("Contoh: Monstera deliciosa") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = zone,
                        onValueChange = { zone = it.take(60) },
                        label = { Text("Zona / Rak *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("editor_zone_input")
                    )
                    OutlinedTextField(
                        value = intervalHoursText,
                        onValueChange = { input ->
                            intervalHoursText = input.filter { it.isDigit() }.take(3)
                        },
                        label = { Text("Interval (Jam)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = tasksText,
                    onValueChange = { tasksText = it },
                    label = { Text("Item Ceklist (1 per baris) *") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_tasks_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    label = { Text("Catatan Perawatan (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        barcode.trim(),
                        name.trim(),
                        species.trim(),
                        zone.trim(),
                        intervalHours,
                        parsedTasks,
                        initialPlant?.assignedUserId ?: defaultAssigneeUid,
                        initialPlant?.assignedUserName ?: defaultAssigneeName,
                        notes.trim().takeIf { it.isNotEmpty() }
                    )
                },
                enabled = canSave,
                modifier = Modifier.testTag("editor_save_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
