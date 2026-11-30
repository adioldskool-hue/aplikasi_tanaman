package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.PlantUiItem
import com.example.data.model.UiState
import com.example.ui.theme.Forest800
import com.example.ui.theme.Forest900
import com.example.ui.theme.LimeAccent
import com.example.ui.theme.Mint100
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@Composable
fun BarcodeScannerScreen(
    plantsState: UiState<List<PlantUiItem>>,
    unregisteredBarcode: String?,
    onBarcodeDetected: (String) -> Boolean,
    onDismissUnregistered: () -> Unit,
    onRegisterNewPlantWithBarcode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var manualBarcode by remember { mutableStateOf("") }
    var torchEnabled by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var lastScanMs by remember { mutableLongStateOf(0L) }

    val plants = (plantsState as? UiState.Success)?.data?.map { it.plant }.orEmpty()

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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Scan Barcode Tanaman",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Arahkan kamera ke label barcode atau QR di pot tanaman",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(Forest900)
            ) {
                if (hasCameraPermission && cameraError == null) {
                    CameraBarcodePreview(
                        torchEnabled = torchEnabled,
                        onBarcodeRead = { code ->
                            val now = System.currentTimeMillis()
                            if (now - lastScanMs > 1800L) {
                                lastScanMs = now
                                onBarcodeDetected(code)
                            }
                        },
                        onCameraError = { err -> cameraError = err }
                    )
                    ScannerReticleOverlay()

                    IconButton(
                        onClick = { torchEnabled = !torchEnabled },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.5f))
                            .testTag("toggle_torch_button")
                    ) {
                        Icon(
                            imageVector = if (torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                            contentDescription = "Aktifkan lampu senter",
                            tint = if (torchEnabled) LimeAccent else Color.White
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = LimeAccent,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (!hasCameraPermission) {
                                "Izin Kamera Diperlukan"
                            } else {
                                "Kamera Tidak Tersedia di Perangkat Ini"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = cameraError
                                ?: "Izinkan akses kamera untuk scan barcode otomatis, atau masukkan kode secara manual di bawah.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Mint100
                        )
                        if (!hasCameraPermission) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                modifier = Modifier.testTag("grant_camera_button")
                            ) {
                                Text("Izinkan Kamera")
                            }
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Input Kode Barcode Manual",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = manualBarcode,
                            onValueChange = { manualBarcode = it.take(64) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_barcode_input"),
                            placeholder = { Text("Contoh: PLT-MON-001") },
                            leadingIcon = {
                                Icon(Icons.Rounded.QrCode2, contentDescription = null)
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium
                        )
                        Button(
                            onClick = {
                                if (manualBarcode.isNotBlank()) {
                                    onBarcodeDetected(manualBarcode.trim())
                                }
                            },
                            enabled = manualBarcode.isNotBlank(),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("manual_barcode_submit"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cek")
                        }
                    }

                    if (plants.isNotEmpty()) {
                        Text(
                            text = "Pintasan Barcode Terdaftar (Simulasi Cepat):",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            plants.take(8).forEach { plant ->
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onBarcodeDetected(plant.barcode) }
                                        .testTag("quick_barcode_${plant.barcode}"),
                                    shape = RoundedCornerShape(10.dp),
                                    color = Mint100,
                                    border = BorderStroke(1.dp, Forest800.copy(alpha = 0.2f))
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                        Text(
                                            text = plant.barcode,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Forest800
                                        )
                                        Text(
                                            text = plant.name,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Forest900
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (unregisteredBarcode != null) {
        AlertDialog(
            onDismissRequest = onDismissUnregistered,
            icon = {
                Icon(Icons.Rounded.AddCircleOutline, contentDescription = null, tint = Forest800)
            },
            title = { Text("Barcode Belum Terdaftar") },
            text = {
                Text(
                    "Kode barcode \"$unregisteredBarcode\" belum terdaftar di database tanaman. Apakah Anda ingin mendaftarkan tanaman baru dengan kode ini?"
                )
            },
            confirmButton = {
                Button(
                    onClick = { onRegisterNewPlantWithBarcode(unregisteredBarcode) },
                    modifier = Modifier.testTag("register_scanned_barcode_button")
                ) {
                    Text("Daftarkan Tanaman")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissUnregistered) {
                    Text("Tutup")
                }
            }
        )
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraBarcodePreview(
    torchEnabled: Boolean,
    onBarcodeRead: (String) -> Unit,
    onCameraError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val barcodeScanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            .build()
        BarcodeScanning.getClient(options)
    }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(torchEnabled, boundCamera) {
        try {
            boundCamera?.cameraControl?.enableTorch(torchEnabled)
        } catch (_: Exception) {
        }
    }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            try {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().apply {
                    surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage != null) {
                        val image = InputImage.fromMediaImage(
                            mediaImage,
                            imageProxy.imageInfo.rotationDegrees
                        )
                        barcodeScanner.process(image)
                            .addOnSuccessListener { barcodes ->
                                val raw = barcodes.firstOrNull()?.rawValue
                                if (!raw.isNullOrBlank()) {
                                    onBarcodeRead(raw)
                                }
                            }
                            .addOnCompleteListener {
                                imageProxy.close()
                            }
                    } else {
                        imageProxy.close()
                    }
                }

                cameraProvider.unbindAll()
                boundCamera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
            } catch (e: Exception) {
                onCameraError(e.localizedMessage ?: "Kamera tidak dapat dibuka.")
            }
        }
        cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))

        onDispose {
            try {
                cameraProviderFuture.get().unbindAll()
            } catch (_: Exception) {
            }
            barcodeScanner.close()
            cameraExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun ScannerReticleOverlay() {
    val transition = rememberInfiniteTransition(label = "scanLaser")
    val laserProgress by transition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laserY"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val boxWidth = size.width * 0.68f
        val boxHeight = size.height * 0.56f
        val left = (size.width - boxWidth) / 2f
        val top = (size.height - boxHeight) / 2f
        val right = left + boxWidth
        val bottom = top + boxHeight
        val corner = 28.dp.toPx()
        val stroke = 4.dp.toPx()

        // Top-left bracket
        drawLine(LimeAccent, Offset(left, top + corner), Offset(left, top), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(LimeAccent, Offset(left, top), Offset(left + corner, top), strokeWidth = stroke, cap = StrokeCap.Round)
        // Top-right bracket
        drawLine(LimeAccent, Offset(right - corner, top), Offset(right, top), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(LimeAccent, Offset(right, top), Offset(right, top + corner), strokeWidth = stroke, cap = StrokeCap.Round)
        // Bottom-left bracket
        drawLine(LimeAccent, Offset(left, bottom - corner), Offset(left, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(LimeAccent, Offset(left, bottom), Offset(left + corner, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
        // Bottom-right bracket
        drawLine(LimeAccent, Offset(right - corner, bottom), Offset(right, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(LimeAccent, Offset(right, bottom), Offset(right, bottom - corner), strokeWidth = stroke, cap = StrokeCap.Round)

        // Animated scan beam
        val y = size.height * laserProgress
        drawLine(
            color = LimeAccent.copy(alpha = 0.85f),
            start = Offset(left + 12f, y),
            end = Offset(right - 12f, y),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}
