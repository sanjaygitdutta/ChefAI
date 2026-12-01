package com.chefai.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.chefai.app.domain.scanner.OfflineVisionMapper
import com.chefai.app.ui.theme.ChefPalette
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions

private enum class ScanMode { INGREDIENTS, BARCODE }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScannerScreen(
    onBack: () -> Unit,
    onConfirmIngredients: (List<String>) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var scanMode by remember { mutableStateOf(ScanMode.INGREDIENTS) }
    var statusText by remember { mutableStateOf("Point at groceries or pick a fridge photo — 100% offline ML Kit") }
    var isScanning by remember { mutableStateOf(false) }
    var detectedItems by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedItems by remember { mutableStateOf<Set<String>>(emptySet()) }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    val labeler = remember {
        ImageLabeling.getClient(
            ImageLabelerOptions.Builder().setConfidenceThreshold(0.55f).build()
        )
    }
    val barcodeScanner = remember { BarcodeScanning.getClient() }

    DisposableEffect(Unit) {
        onDispose {
            labeler.close()
            barcodeScanner.close()
        }
    }

    fun mergeDetections(newItems: List<String>, emptyMessage: String) {
        isScanning = false
        if (newItems.isEmpty()) {
            statusText = emptyMessage
            return
        }
        val combined = OfflineVisionMapper.deduplicateWithPantry(detectedItems + newItems)
        detectedItems = combined
        selectedItems = selectedItems + newItems
        statusText = "Detected ${newItems.size} item(s). Tap chips below to select and add!"
    }

    fun analyzeInputImage(image: InputImage, onFinally: () -> Unit = {}) {
        if (scanMode == ScanMode.BARCODE) {
            barcodeScanner.process(image)
                .addOnSuccessListener { barcodes ->
                    val found = barcodes.mapNotNull { it.rawValue }
                        .map { OfflineVisionMapper.describeBarcode(it) }
                    mergeDetections(found, "No barcode spotted — hold steady in good light.")
                }
                .addOnFailureListener {
                    isScanning = false
                    statusText = "Barcode scan failed. Try another angle."
                }
                .addOnCompleteListener { onFinally() }
        } else {
            labeler.process(image)
                .addOnSuccessListener { labels ->
                    val pairs = labels.map { it.text to it.confidence }
                    val mapped = OfflineVisionMapper.mapImageLabels(pairs)
                    mergeDetections(
                        mapped,
                        "Couldn't spot specific ingredients clearly. Move closer or try Gallery photo."
                    )
                }
                .addOnFailureListener {
                    isScanning = false
                    statusText = "On-device scan error. Try again."
                }
                .addOnCompleteListener { onFinally() }
        }
    }

    fun captureFromCamera() {
        isScanning = true
        statusText = if (scanMode == ScanMode.BARCODE) "Reading barcode offline..." else "Analyzing frame on-device..."
        val executor = ContextCompat.getMainExecutor(context)
        imageCapture.takePicture(
            executor,
            object : ImageCapture.OnImageCapturedCallback() {
                @androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
                override fun onCaptureSuccess(proxy: ImageProxy) {
                    val mediaImage = proxy.image
                    if (mediaImage == null) {
                        proxy.close()
                        isScanning = false
                        statusText = "Frame empty — please try again."
                        return
                    }
                    val input = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
                    analyzeInputImage(input) { proxy.close() }
                }

                override fun onError(exception: ImageCaptureException) {
                    isScanning = false
                    statusText = "Camera capture failed: ${exception.message ?: "unknown"}"
                }
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            statusText = "Camera denied — you can still scan photos from your Gallery!"
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isScanning = true
            statusText = "Scanning selected photo on-device..."
            runCatching {
                InputImage.fromFilePath(context, uri)
            }.onSuccess { input ->
                analyzeInputImage(input)
            }.onFailure {
                isScanning = false
                statusText = "Could not load selected image."
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChefPalette.EspressoBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ChefPalette.Cream)
            }
            Text("Offline Fridge Scanner", style = MaterialTheme.typography.headlineSmall, color = ChefPalette.GoldLight)
            Spacer(Modifier.width(40.dp))
        }

        // Mode switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = scanMode == ScanMode.INGREDIENTS,
                onClick = { scanMode = ScanMode.INGREDIENTS },
                leadingIcon = { Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Ingredients") },
                modifier = Modifier.weight(1f),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ChefPalette.Gold,
                    selectedLabelColor = ChefPalette.EspressoBg
                )
            )
            FilterChip(
                selected = scanMode == ScanMode.BARCODE,
                onClick = { scanMode = ScanMode.BARCODE },
                leadingIcon = { Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Barcode") },
                modifier = Modifier.weight(1f),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ChefPalette.Gold,
                    selectedLabelColor = ChefPalette.EspressoBg
                )
            )
        }

        // Camera Viewport or Permission Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ChefPalette.WarmCard),
            contentAlignment = Alignment.Center
        ) {
            if (hasCameraPermission) {
                CameraPreviewBox(
                    context = context,
                    lifecycleOwner = lifecycleOwner,
                    imageCapture = imageCapture,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("📷", fontSize = 38.sp)
                    Text(
                        "Camera access stays 100% on-device",
                        style = MaterialTheme.typography.titleMedium,
                        color = ChefPalette.GoldLight
                    )
                    Text(
                        "Chef AI scans food and barcodes locally with ML Kit. No photos are ever uploaded.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChefPalette.MutedSand
                    )
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChefPalette.Gold,
                            contentColor = ChefPalette.EspressoBg
                        )
                    ) {
                        Text("Allow Camera", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = ChefPalette.MutedSand
        )

        // Capture + Gallery Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { captureFromCamera() },
                enabled = hasCameraPermission && !isScanning,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ChefPalette.Gold,
                    contentColor = ChefPalette.EspressoBg
                )
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (isScanning) "Scanning..." else "Scan Now", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = {
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = !isScanning,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ChefPalette.WarmBorder)
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = ChefPalette.GoldLight)
                Spacer(Modifier.width(6.dp))
                Text("Gallery Photo", color = ChefPalette.GoldLight)
            }
        }

        // Detected Chips Tray
        if (detectedItems.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
                border = BorderStroke(1.dp, ChefPalette.Gold)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Tap items to keep (${selectedItems.size} selected)",
                        style = MaterialTheme.typography.titleMedium,
                        color = ChefPalette.GoldLight
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        detectedItems.forEach { item ->
                            val picked = item in selectedItems
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    selectedItems = if (picked) selectedItems - item else selectedItems + item
                                },
                                label = { Text(item) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChefPalette.SageGreen,
                                    selectedLabelColor = ChefPalette.EspressoBg
                                )
                            )
                        }
                    }

                    Button(
                        onClick = { onConfirmIngredients(selectedItems.toList()) },
                        enabled = selectedItems.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChefPalette.SageGreen,
                            contentColor = ChefPalette.EspressoBg
                        )
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add ${selectedItems.size} Item(s) to Fridge", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraPreviewBox(
    context: Context,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    imageCapture: ImageCapture,
    modifier: Modifier = Modifier
) {
    val previewView = remember { PreviewView(context) }

    DisposableEffect(lifecycleOwner, imageCapture) {
        val future = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            runCatching {
                val provider = future.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture
                )
            }
        }
        future.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose {
            runCatching { future.get().unbindAll() }
        }
    }

    AndroidView(factory = { previewView }, modifier = modifier)
}
