package com.chefai.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.chefai.app.data.model.RecipeDetail
import com.chefai.app.domain.scanner.DetectedGrocery
import com.chefai.app.domain.scanner.DetectionSource
import com.chefai.app.domain.scanner.DishRecognitionResult
import com.chefai.app.domain.scanner.FoodLabelResolver
import com.chefai.app.domain.scanner.ImageMemoryHelper
import com.chefai.app.domain.scanner.OfflineDishRecognizer
import com.chefai.app.domain.scanner.OfflineVisionMapper
import com.chefai.app.ui.components.CuisineArtHeader
import com.chefai.app.ui.theme.ChefPalette
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.model.LocalModel
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeler
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.custom.CustomImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ScanMode { SMART_AUTO, IDENTIFY_DISH, BARCODE }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScannerScreen(
    initialDishMode: Boolean = false,
    recipeCatalog: List<RecipeDetail> = emptyList(),
    userAllergies: Set<String> = emptySet(),
    onBack: () -> Unit,
    onLookupBarcode: suspend (String) -> String? = { null },
    onRememberBarcode: (barcode: String, name: String) -> Unit = { _, _ -> },
    onConfirmIngredients: (List<String>) -> Unit,
    onOpenRecipe: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var scanMode by remember {
        mutableStateOf(if (initialDishMode) ScanMode.IDENTIFY_DISH else ScanMode.SMART_AUTO)
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var isCameraBound by remember { mutableStateOf(false) }
    var activeImageCapture by remember {
        mutableStateOf(
            runCatching {
                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(1280, 720),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()
                ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setResolutionSelector(resolutionSelector)
                    .build()
            }.getOrElse {
                ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
            }
        )
    }

    var statusText by remember(scanMode) {
        mutableStateOf(
            when (scanMode) {
                ScanMode.SMART_AUTO -> "Point at a printed grocery label, receipt, or fresh produce — 100% offline."
                ScanMode.IDENTIFY_DISH -> "Center a finished meal or menu title to match against 2,000+ dishes offline."
                ScanMode.BARCODE -> "Personal Barcode Memory: name a barcode once and Chef Aika recognizes it every time after."
            }
        )
    }
    var isScanning by remember { mutableStateOf(false) }
    var detectedItems by remember { mutableStateOf<List<DetectedGrocery>>(emptyList()) }
    var selectedNames by remember { mutableStateOf<Set<String>>(emptySet()) }
    var possibleMatches by remember { mutableStateOf<List<DetectedGrocery>>(emptyList()) }
    var dishResult by remember { mutableStateOf<DishRecognitionResult?>(null) }
    var manualDraft by remember { mutableStateOf("") }

    var pendingBarcodeToName by remember { mutableStateOf<String?>(null) }
    var barcodeLabelDraft by remember { mutableStateOf("") }

    // Lazy, mode-scoped, lifecycle-released ML Kit & TFLite engines to keep Anonymous RSS low
    var foodLabelResolver by remember { mutableStateOf(FoodLabelResolver(emptyList())) }
    LaunchedEffect(Unit) {
        foodLabelResolver = withContext(Dispatchers.IO) {
            FoodLabelResolver.fromAssets(context)
        }
    }
    val visionPool = remember { LazyVisionPool() }

    // Immediately release inactive heavy TFLite models when user switches scan mode
    LaunchedEffect(scanMode) {
        visionPool.trimForMode(scanMode)
    }

    // Release all native ML Kit / TFLite memory whenever UI is hidden (ON_STOP) or screen exits
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                visionPool.releaseAll()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            visionPool.releaseAll()
        }
    }

    fun mergeNewDetections(newItems: List<DetectedGrocery>, emptyMessage: String) {
        isScanning = false
        if (newItems.isEmpty()) {
            statusText = emptyMessage
            return
        }
        val merged = OfflineVisionMapper.mergeDetections(detectedItems, newItems)
        detectedItems = merged
        selectedNames = selectedNames + newItems.map { it.name }

        val ocrCount = newItems.count { it.source == DetectionSource.LABEL_OCR }
        val visCount = newItems.count { it.source == DetectionSource.VISUAL_AI }
        val bcCount = newItems.count { it.source == DetectionSource.BARCODE_MEMORY }
        val summaryParts = buildList {
            if (ocrCount > 0) add("$ocrCount from label OCR")
            if (visCount > 0) add("$visCount from Produce AI")
            if (bcCount > 0) add("$bcCount from saved barcode")
        }
        statusText = "Spotted ${newItems.size} item(s)" +
            if (summaryParts.isNotEmpty()) " (${summaryParts.joinToString(", ")})." else "."
    }

    fun addManualItem() {
        val cleaned = manualDraft.trim()
        if (cleaned.isEmpty()) return
        val formatted = cleaned.split(Regex("\\s+")).joinToString(" ") { word ->
            word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
        val entry = DetectedGrocery(formatted, DetectionSource.MANUAL, 1.0f)
        detectedItems = OfflineVisionMapper.mergeDetections(detectedItems, listOf(entry))
        selectedNames = selectedNames + formatted
        manualDraft = ""
        statusText = "Added $formatted to your scan list."
    }

    fun analyzeDecodedBitmap(decoded: ImageMemoryHelper.DecodedScanBitmap) {
        visionPool.beginScan()
        var finalized = false
        val finishScan: () -> Unit = {
            if (!finalized) {
                finalized = true
                runCatching { decoded.recycle() }
                visionPool.endScan()
            }
        }

        runCatching {
            when (scanMode) {
                ScanMode.BARCODE -> {
                    val barcodeImage = decoded.createInputImage()
                    visionPool.barcodeScanner().process(barcodeImage)
                        .addOnSuccessListener { barcodes ->
                            val rawCodes = barcodes.mapNotNull { it.rawValue?.trim() }.filter { it.isNotEmpty() }
                            if (rawCodes.isEmpty()) {
                                isScanning = false
                                statusText = "No barcode spotted — hold barcode horizontally inside the box or turn on Flash."
                                return@addOnSuccessListener
                            }
                            scope.launch {
                                val remembered = mutableListOf<DetectedGrocery>()
                                var firstUnknown: String? = null
                                for (code in rawCodes) {
                                    val savedName = onLookupBarcode(code)
                                    if (savedName != null) {
                                        remembered += DetectedGrocery(
                                            name = savedName,
                                            source = DetectionSource.BARCODE_MEMORY,
                                            barcode = code
                                        )
                                    } else if (firstUnknown == null) {
                                        firstUnknown = code
                                    }
                                }
                                if (remembered.isNotEmpty()) mergeNewDetections(remembered, "") else isScanning = false
                                if (firstUnknown != null) {
                                    pendingBarcodeToName = firstUnknown
                                    barcodeLabelDraft = ""
                                    statusText = "New barcode ($firstUnknown) — name it once to remember it offline forever!"
                                }
                            }
                        }
                        .addOnFailureListener { err ->
                            isScanning = false
                            statusText = "Barcode scan failed (${err.localizedMessage ?: "try again"}). Try better light."
                        }
                        .addOnCompleteListener { finishScan() }
                }

                ScanMode.IDENTIFY_DISH -> {
                    // Separate InputImage wrappers per ML Kit engine prevent buffer/state conflicts
                    val ocrTask = visionPool.textRecognizer().process(decoded.createInputImage())
                    val dishTask = visionPool.foodDishLabeler().process(decoded.createInputImage())
                    Tasks.whenAllComplete(ocrTask, dishTask)
                        .addOnCompleteListener {
                            val rawText = if (ocrTask.isSuccessful) ocrTask.result?.text.orEmpty() else ""
                            val resolvedLabels = if (dishTask.isSuccessful) {
                                dishTask.result.orEmpty().mapNotNull { label ->
                                    val cleanName = foodLabelResolver.resolve(label.index, label.text)
                                    if (cleanName != null) cleanName to label.confidence else null
                                }
                            } else emptyList()
                            val bothFailed = !ocrTask.isSuccessful && !dishTask.isSuccessful
                            val errReason = dishTask.exception?.localizedMessage ?: ocrTask.exception?.localizedMessage
                            finishScan()

                            if (bothFailed) {
                                isScanning = false
                                statusText = "Dish AI error: ${errReason ?: "could not analyze photo"} — try Gallery or tap a dish style below."
                                return@addOnCompleteListener
                            }

                            scope.launch {
                                val identified = withContext(Dispatchers.Default) {
                                    OfflineDishRecognizer.identifyDish(
                                        visualLabels = resolvedLabels,
                                        ocrText = rawText,
                                        catalog = recipeCatalog,
                                        allergies = userAllergies
                                    )
                                }
                                isScanning = false
                                dishResult = identified
                                statusText = when {
                                    identified == null ->
                                        "Couldn't identify this dish clearly — center 1 plated meal in good light, try Flash, or tap a dish style below."
                                    identified.isHighConfidence ->
                                        "Identified: ${identified.detectedLabel} (${identified.confidencePercent}% confidence)."
                                    else ->
                                        "Not 100% sure — top guess is ${identified.detectedLabel} (${identified.confidencePercent}%). Tap the right dish below!"
                                }
                            }
                        }
                }

                ScanMode.SMART_AUTO -> {
                    val ocrTask = visionPool.textRecognizer().process(decoded.createInputImage())
                    val produceTask = visionPool.produceLabeler().process(decoded.createInputImage())
                    Tasks.whenAllComplete(ocrTask, produceTask)
                        .addOnCompleteListener {
                            val rawText = if (ocrTask.isSuccessful) ocrTask.result?.text.orEmpty() else ""
                            val rawProduceLabels = if (produceTask.isSuccessful) {
                                produceTask.result.orEmpty().map { it.text to it.confidence }
                            } else emptyList()
                            val bothFailed = !ocrTask.isSuccessful && !produceTask.isSuccessful
                            val errReason = produceTask.exception?.localizedMessage ?: ocrTask.exception?.localizedMessage
                            finishScan()

                            if (bothFailed) {
                                isScanning = false
                                statusText = "Scanner error: ${errReason ?: "could not read frame"} — try Gallery or type below."
                                return@addOnCompleteListener
                            }

                            scope.launch {
                                val outcome = withContext(Dispatchers.Default) {
                                    OfflineVisionMapper.analyzeFridgeScan(
                                        rawOcrText = rawText,
                                        visualLabels = rawProduceLabels
                                    )
                                }
                                possibleMatches = outcome.possibleMatches

                                when {
                                    outcome.confidentItems.isNotEmpty() -> {
                                        mergeNewDetections(outcome.confidentItems, "")
                                    }
                                    outcome.possibleMatches.isNotEmpty() -> {
                                        isScanning = false
                                        statusText = "Not 100% sure — tap a possible match below to confirm, or scan the printed label."
                                    }
                                    outcome.sawUnreadablePackage -> {
                                        isScanning = false
                                        statusText = "Looks like a package — turn the printed front label toward the camera, try Flash, or use Barcode mode."
                                    }
                                    else -> {
                                        isScanning = false
                                        val snippet = rawText.lines().firstOrNull { it.trim().length >= 3 }?.trim()?.take(28)
                                        statusText = if (snippet != null) {
                                            "Read \"$snippet\" (no pantry match) — point at the food name or type it below."
                                        } else {
                                            "No label or exact produce spotted — try Flash, hold 1 item closer inside the box, or type it below."
                                        }
                                    }
                                }
                            }
                        }
                }
            }
        }.onFailure { err ->
            isScanning = false
            statusText = "Scanner error (${err.localizedMessage ?: "unknown"}) — try Gallery or type the item below."
            finishScan()
        }
    }

    fun captureFromCamera() {
        if (!isCameraBound) {
            statusText = "Camera is still starting — wait 1 second or tap Gallery / Receipt."
            return
        }
        isScanning = true
        statusText = when (scanMode) {
            ScanMode.BARCODE -> "Reading barcode offline..."
            ScanMode.IDENTIFY_DISH -> "Running 2,024-class offline Food AI + menu OCR..."
            ScanMode.SMART_AUTO -> "Running offline Label OCR + Produce AI..."
        }
        val executor = ContextCompat.getMainExecutor(context)
        runCatching {
            activeImageCapture.takePicture(
                executor,
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(proxy: ImageProxy) {
                        // Copy JPEG/YUV bytes and close ImageProxy immediately so camera never locks up
                        val frame = ImageMemoryHelper.extractFrameFromProxy(proxy)
                        scope.launch {
                            val decoded = withContext(Dispatchers.IO) {
                                ImageMemoryHelper.decodeCapturedFrame(frame, maxDimension = 1280)
                            }
                            if (decoded != null) {
                                analyzeDecodedBitmap(decoded)
                            } else {
                                isScanning = false
                                statusText = "Could not decode camera frame — please hold steady and try again."
                            }
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        isScanning = false
                        statusText = "Camera capture failed: ${exception.message ?: "try again"}"
                    }
                }
            )
        }.onFailure { err ->
            isScanning = false
            statusText = "Camera unavailable (${err.localizedMessage ?: "error"}) — use Gallery / Meal Photo."
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            statusText = "Camera denied — you can still scan photos from your Gallery or type items below!"
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isScanning = true
            statusText = if (scanMode == ScanMode.IDENTIFY_DISH) {
                "Analyzing dish photo with 2,024-class Food AI..."
            } else {
                "Scanning photo offline..."
            }
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    ImageMemoryHelper.loadDownsampledForMlKit(context, uri, maxDimension = 1280)
                }
                if (decoded != null) {
                    analyzeDecodedBitmap(decoded)
                } else {
                    isScanning = false
                    statusText = "Could not load selected image."
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChefPalette.EspressoBg)
            .imePadding()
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
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Chef Aika Scanner", style = MaterialTheme.typography.headlineSmall, color = ChefPalette.GoldLight)
                Text("Label OCR • 2,024-Dish AI • Barcode Memory", fontSize = 11.sp, color = ChefPalette.MutedSand)
            }
            Spacer(Modifier.width(40.dp))
        }

        // 3 Honest Mode Switcher Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = scanMode == ScanMode.SMART_AUTO,
                onClick = { scanMode = ScanMode.SMART_AUTO },
                leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp)) },
                label = { Text("Label / Food", fontSize = 11.5.sp, maxLines = 1) },
                modifier = Modifier.weight(1f),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ChefPalette.Gold,
                    selectedLabelColor = ChefPalette.EspressoBg
                )
            )
            FilterChip(
                selected = scanMode == ScanMode.IDENTIFY_DISH,
                onClick = { scanMode = ScanMode.IDENTIFY_DISH },
                leadingIcon = { Icon(Icons.Rounded.Restaurant, contentDescription = null, modifier = Modifier.size(15.dp)) },
                label = { Text("Dish AI", fontSize = 11.5.sp, maxLines = 1) },
                modifier = Modifier.weight(1f),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ChefPalette.Amber,
                    selectedLabelColor = ChefPalette.EspressoBg
                )
            )
            FilterChip(
                selected = scanMode == ScanMode.BARCODE,
                onClick = { scanMode = ScanMode.BARCODE },
                leadingIcon = { Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(15.dp)) },
                label = { Text("Barcode", fontSize = 11.5.sp, maxLines = 1) },
                modifier = Modifier.weight(1f),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ChefPalette.Gold,
                    selectedLabelColor = ChefPalette.EspressoBg
                )
            )
        }

        // Camera Viewport with Framing Guide & Flash Toggle
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(272.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(ChefPalette.WarmCard)
                .border(1.dp, ChefPalette.SubtleBorder, RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (hasCameraPermission) {
                CameraPreviewBox(
                    context = context,
                    lifecycleOwner = lifecycleOwner,
                    imageCapture = activeImageCapture,
                    torchEnabled = torchEnabled,
                    onFlashAvailabilityChanged = { hasFlashUnit = it },
                    onCameraBound = { boundCapture ->
                        activeImageCapture = boundCapture
                        isCameraBound = true
                    },
                    onCameraError = { errMsg ->
                        isCameraBound = false
                        statusText = "Camera preview issue ($errMsg) — you can still use Gallery / Meal Photo."
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Top-left engine badge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(ChefPalette.EspressoBg.copy(alpha = 0.76f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = when (scanMode) {
                            ScanMode.SMART_AUTO -> "OFFLINE OCR + PRODUCE AI"
                            ScanMode.IDENTIFY_DISH -> "OFFLINE 2,024-DISH FOOD AI"
                            ScanMode.BARCODE -> "OFFLINE BARCODE MEMORY"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (scanMode == ScanMode.IDENTIFY_DISH) ChefPalette.GoldLight else ChefPalette.SageGreen
                    )
                }

                // Top-right Flash / Torch toggle (crucial for dim kitchens & fridges!)
                if (hasFlashUnit) {
                    IconButton(
                        onClick = { torchEnabled = !torchEnabled },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (torchEnabled) ChefPalette.Gold else ChefPalette.EspressoBg.copy(alpha = 0.76f)
                            )
                    ) {
                        Icon(
                            imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = if (torchEnabled) "Turn Flash Off" else "Turn Flash On",
                            tint = if (torchEnabled) ChefPalette.EspressoBg else ChefPalette.GoldLight,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // Centered framing box to guide clean single-item / dish shots
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .height(if (scanMode == ScanMode.BARCODE) 110.dp else 155.dp)
                        .border(
                            width = 1.8.dp,
                            color = (if (scanMode == ScanMode.IDENTIFY_DISH) ChefPalette.Amber else ChefPalette.Gold)
                                .copy(alpha = 0.8f),
                            shape = RoundedCornerShape(16.dp)
                        )
                )

                // Bottom framing hint strip
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp, start = 14.dp, end = 14.dp)
                        .clip(RoundedCornerShape(50))
                        .background(ChefPalette.EspressoBg.copy(alpha = 0.78f))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = when (scanMode) {
                            ScanMode.SMART_AUTO -> "Center 1 printed label or fresh item inside box"
                            ScanMode.IDENTIFY_DISH -> "Center 1 plated dish or menu title inside box"
                            ScanMode.BARCODE -> "Align barcode horizontally inside box"
                        },
                        fontSize = 10.5.sp,
                        color = ChefPalette.Cream,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("📷", fontSize = 36.sp)
                    Text(
                        "Camera stays 100% on-device",
                        style = MaterialTheme.typography.titleMedium,
                        color = ChefPalette.GoldLight
                    )
                    Text(
                        "Scan grocery labels, fresh produce, plated meals, or barcodes locally. No photos ever leave your phone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChefPalette.MutedSand,
                        textAlign = TextAlign.Center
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
                    containerColor = if (scanMode == ScanMode.IDENTIFY_DISH) ChefPalette.Amber else ChefPalette.Gold,
                    contentColor = ChefPalette.EspressoBg
                )
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = when {
                        isScanning -> "Analyzing..."
                        scanMode == ScanMode.IDENTIFY_DISH -> "Identify Dish"
                        else -> "Scan Now"
                    },
                    fontWeight = FontWeight.Bold
                )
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
                Text(
                    if (scanMode == ScanMode.IDENTIFY_DISH) "Meal Photo" else "Gallery / Receipt",
                    color = ChefPalette.GoldLight
                )
            }
        }

        // === IDENTIFY DISH MODE RESULTS ===
        if (scanMode == ScanMode.IDENTIFY_DISH) {
            dishResult?.let { result ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCardElevated),
                    border = BorderStroke(
                        1.dp,
                        if (result.isHighConfidence) ChefPalette.SageGreen else ChefPalette.Amber
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    result.sourceHint.uppercase(),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (result.isHighConfidence) ChefPalette.SageGreen else ChefPalette.Amber
                                )
                                Text(
                                    result.detectedLabel,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = ChefPalette.GoldLight
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        (if (result.isHighConfidence) ChefPalette.SageGreen else ChefPalette.Amber)
                                            .copy(alpha = 0.2f)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    "${result.confidencePercent}%",
                                    color = if (result.isHighConfidence) ChefPalette.SageGreen else ChefPalette.GoldLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        // Honest Top-3 candidate switcher whenever alternatives exist
                        if (result.topCandidates.size > 1) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    if (result.isHighConfidence) "Other close matches (tap to switch):"
                                    else "Not 100% sure — tap the right dish:",
                                    fontSize = 11.5.sp,
                                    color = ChefPalette.MutedSand
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    result.topCandidates.forEach { cand ->
                                        val isCurrent = cand.label.equals(result.detectedLabel, ignoreCase = true)
                                        FilterChip(
                                            selected = isCurrent,
                                            onClick = {
                                                dishResult = OfflineDishRecognizer.selectCandidate(
                                                    candidateLabel = cand.label,
                                                    confidencePercent = cand.confidencePercent,
                                                    existingCandidates = result.topCandidates,
                                                    catalog = recipeCatalog,
                                                    allergies = userAllergies
                                                )
                                                statusText = "Switched to ${cand.label}."
                                            },
                                            label = { Text("${cand.label} (${cand.confidencePercent}%)", fontSize = 11.5.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = ChefPalette.Gold,
                                                selectedLabelColor = ChefPalette.EspressoBg
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        if (result.matchingRecipes.isEmpty()) {
                            Text(
                                "Spotted \"${result.detectedLabel}\", though we don't have an exact match in our 412 offline recipes yet (or your allergy guard hid it). Pick a similar dish style below!",
                                fontSize = 12.5.sp,
                                color = ChefPalette.MutedSand
                            )
                        } else {
                            Text(
                                "Tap a matching recipe to see full ingredients, calories & step-by-step instructions:",
                                fontSize = 12.sp,
                                color = ChefPalette.MutedSand
                            )

                            result.matchingRecipes.forEach { recipe ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenRecipe(recipe.id) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
                                    border = BorderStroke(1.dp, ChefPalette.SubtleBorder)
                                ) {
                                    Column {
                                        CuisineArtHeader(
                                            cuisine = recipe.cuisine,
                                            badgeText = "${recipe.caloriesPerServing} KCAL • ${recipe.proteinGrams}G PROTEIN",
                                            badgeColor = ChefPalette.GoldLight,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(54.dp)
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(recipe.name, style = MaterialTheme.typography.titleSmall, color = ChefPalette.Cream, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${recipe.totalMinutes}m • ${recipe.ingredients.size} ingredients", fontSize = 12.sp, color = ChefPalette.MutedSand)
                                            }
                                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Open recipe", tint = ChefPalette.Gold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quick-Pick Dish Style Browser
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ChefPalette.RoastSurface),
                border = BorderStroke(1.dp, ChefPalette.SubtleBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Or Tap What Kind of Dish You See", style = MaterialTheme.typography.titleSmall, color = ChefPalette.GoldLight)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OfflineDishRecognizer.quickDishCategories.forEach { (label, key) ->
                            FilterChip(
                                selected = dishResult?.detectedLabel?.contains(label, ignoreCase = true) == true,
                                onClick = {
                                    dishResult = OfflineDishRecognizer.matchByCategoryKey(
                                        categoryKey = key,
                                        catalog = recipeCatalog,
                                        allergies = userAllergies
                                    )
                                    statusText = "Showing closest $label recipes & nutrition!"
                                },
                                label = { Text(label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChefPalette.Amber,
                                    selectedLabelColor = ChefPalette.EspressoBg
                                )
                            )
                        }
                    }
                }
            }
        } else {
            // === POSSIBLE (MEDIUM-CONFIDENCE) MATCHES — UNSELECTED BY DEFAULT ===
            if (possibleMatches.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = ChefPalette.RoastSurface),
                    border = BorderStroke(1.dp, ChefPalette.Amber.copy(alpha = 0.6f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Not 100% Sure — Tap If This Is Right",
                            style = MaterialTheme.typography.titleSmall,
                            color = ChefPalette.GoldLight
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            possibleMatches.forEach { candidate ->
                                val alreadyAdded = candidate.name in selectedNames
                                FilterChip(
                                    selected = alreadyAdded,
                                    onClick = {
                                        detectedItems = OfflineVisionMapper.mergeDetections(detectedItems, listOf(candidate))
                                        selectedNames = selectedNames + candidate.name
                                        possibleMatches = possibleMatches.filterNot { it.name == candidate.name }
                                    },
                                    label = { Text("+ ${candidate.name} (${candidate.confidencePercent}%)") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ChefPalette.SageGreen,
                                        selectedLabelColor = ChefPalette.EspressoBg
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // === CONFIRMED DETECTED ITEMS ===
            if (detectedItems.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
                    border = BorderStroke(1.dp, ChefPalette.Gold)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Confirmed Items (${selectedNames.size} selected — tap to uncheck)",
                            style = MaterialTheme.typography.titleSmall,
                            color = ChefPalette.GoldLight
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            detectedItems.forEach { item ->
                                val picked = item.name in selectedNames
                                FilterChip(
                                    selected = picked,
                                    onClick = {
                                        selectedNames = if (picked) selectedNames - item.name else selectedNames + item.name
                                    },
                                    label = {
                                        val suffix = if (item.source == DetectionSource.MANUAL || item.source == DetectionSource.BARCODE_MEMORY) {
                                            item.source.badge
                                        } else {
                                            "${item.source.badge} ${item.confidencePercent}%"
                                        }
                                        Text("${item.name} • $suffix", fontSize = 12.sp)
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ChefPalette.SageGreen,
                                        selectedLabelColor = ChefPalette.EspressoBg
                                    )
                                )
                            }
                        }

                        Button(
                            onClick = { onConfirmIngredients(selectedNames.toList()) },
                            enabled = selectedNames.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChefPalette.SageGreen,
                                contentColor = ChefPalette.EspressoBg
                            )
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Add ${selectedNames.size} Item(s) to Fridge", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // === ZERO-FRICTION INLINE MANUAL ADD (NEVER LEAVE USERS STUCK!) ===
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ChefPalette.RoastSurface),
                border = BorderStroke(1.dp, ChefPalette.SubtleBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Missed an unpackaged item? Add it in 1 second",
                        fontSize = 12.sp,
                        color = ChefPalette.MutedSand
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = manualDraft,
                            onValueChange = { manualDraft = it },
                            placeholder = { Text("e.g. Onion, Eggs, Paneer, Tomato...", fontSize = 13.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { addManualItem() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ChefPalette.Gold,
                                unfocusedBorderColor = ChefPalette.WarmBorder
                            )
                        )
                        Button(
                            onClick = { addManualItem() },
                            enabled = manualDraft.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChefPalette.Gold,
                                contentColor = ChefPalette.EspressoBg
                            )
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add item")
                        }
                    }
                }
            }
        }
    }

    pendingBarcodeToName?.let { code ->
        AlertDialog(
            onDismissRequest = { pendingBarcodeToName = null },
            containerColor = ChefPalette.WarmCardElevated,
            title = { Text("Save to Barcode Memory", color = ChefPalette.GoldLight) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Because Chef Aika runs 100% offline, name barcode $code once — it will be recognized automatically every time you scan it again.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChefPalette.Cream
                    )
                    OutlinedTextField(
                        value = barcodeLabelDraft,
                        onValueChange = { barcodeLabelDraft = it },
                        placeholder = { Text("e.g. Paneer, Greek Yogurt, Oats") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ChefPalette.Gold,
                            unfocusedBorderColor = ChefPalette.WarmBorder
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = barcodeLabelDraft.trim()
                        if (cleaned.isNotEmpty()) {
                            onRememberBarcode(code, cleaned)
                            val entry = DetectedGrocery(
                                name = cleaned.replaceFirstChar { it.uppercase() },
                                source = DetectionSource.BARCODE_MEMORY,
                                barcode = code
                            )
                            mergeNewDetections(listOf(entry), "")
                        }
                        pendingBarcodeToName = null
                    }
                ) {
                    Text("Save & Add", color = ChefPalette.Gold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingBarcodeToName = null }) {
                    Text("Cancel", color = ChefPalette.MutedSand)
                }
            }
        )
    }
}

@Composable
private fun CameraPreviewBox(
    context: Context,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    imageCapture: ImageCapture,
    torchEnabled: Boolean,
    onFlashAvailabilityChanged: (Boolean) -> Unit,
    onCameraBound: (ImageCapture) -> Unit,
    onCameraError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // TextureView (COMPATIBLE) renders reliably inside scrollable Compose screens across all OEMs
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    LaunchedEffect(boundCamera, torchEnabled) {
        boundCamera?.let { cam ->
            if (cam.cameraInfo.hasFlashUnit()) {
                cam.cameraControl.enableTorch(torchEnabled)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            runCatching {
                val provider = future.get()
                cameraProvider = provider
                val selector = if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }

                fun bindWithCapture(captureUseCase: ImageCapture): Camera {
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    provider.unbindAll()
                    return provider.bindToLifecycle(lifecycleOwner, selector, preview, captureUseCase)
                }

                // Try capped 1280x720 capture first; fallback to plain ImageCapture if OEM HAL rejects selector
                val (camera, finalCapture) = runCatching {
                    bindWithCapture(imageCapture) to imageCapture
                }.getOrElse {
                    val plainCapture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    bindWithCapture(plainCapture) to plainCapture
                }

                boundCamera = camera
                onFlashAvailabilityChanged(camera.cameraInfo.hasFlashUnit())
                onCameraBound(finalCapture)
            }.onFailure { err ->
                onCameraError(err.localizedMessage ?: "camera bind failed")
            }
        }
        future.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose {
            runCatching {
                boundCamera?.cameraControl?.enableTorch(false)
                cameraProvider?.unbindAll()
            }
        }
    }

    AndroidView(factory = { previewView }, modifier = modifier)
}

/**
 * Mode-scoped, lazy, lifecycle-safe pool for heavy native ML Kit & TFLite engines.
 *
 * Ensures food_v1.tflite (21 MB) and produce_v1.tflite (5.4 MB) are never loaded simultaneously,
 * defers allocation until an actual scan runs, and releases all native interpreters when the app
 * backgrounds (ON_STOP) or closes — safely waiting for any in-flight scan to complete first.
 */
private class LazyVisionPool {
    private var foodDish: ImageLabeler? = null
    private var produce: ImageLabeler? = null
    private var textRec: TextRecognizer? = null
    private var barcode: BarcodeScanner? = null

    private var inFlightScans = 0
    private var pendingReleaseAll = false

    @Synchronized
    fun beginScan() {
        inFlightScans += 1
        pendingReleaseAll = false
    }

    @Synchronized
    fun endScan() {
        inFlightScans = (inFlightScans - 1).coerceAtLeast(0)
        if (inFlightScans == 0 && pendingReleaseAll) {
            pendingReleaseAll = false
            closeAllInternal()
        }
    }

    @Synchronized
    fun foodDishLabeler(): ImageLabeler {
        if (foodDish == null) {
            val model = LocalModel.Builder().setAssetFilePath("food_v1.tflite").build()
            val options = CustomImageLabelerOptions.Builder(model)
                .setConfidenceThreshold(0.15f)
                .setMaxResultCount(5)
                .build()
            foodDish = ImageLabeling.getClient(options)
        }
        return foodDish!!
    }

    @Synchronized
    fun produceLabeler(): ImageLabeler {
        if (produce == null) {
            val model = LocalModel.Builder().setAssetFilePath("produce_v1.tflite").build()
            val options = CustomImageLabelerOptions.Builder(model)
                .setConfidenceThreshold(0.30f)
                .setMaxResultCount(5)
                .build()
            produce = ImageLabeling.getClient(options)
        }
        return produce!!
    }

    @Synchronized
    fun textRecognizer(): TextRecognizer {
        if (textRec == null) {
            textRec = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        }
        return textRec!!
    }

    @Synchronized
    fun barcodeScanner(): BarcodeScanner {
        if (barcode == null) {
            barcode = BarcodeScanning.getClient()
        }
        return barcode!!
    }

    @Synchronized
    fun trimForMode(activeMode: ScanMode) {
        if (inFlightScans > 0) return
        when (activeMode) {
            ScanMode.SMART_AUTO -> {
                runCatching { foodDish?.close() }; foodDish = null
                runCatching { barcode?.close() }; barcode = null
            }
            ScanMode.IDENTIFY_DISH -> {
                runCatching { produce?.close() }; produce = null
                runCatching { barcode?.close() }; barcode = null
            }
            ScanMode.BARCODE -> {
                runCatching { foodDish?.close() }; foodDish = null
                runCatching { produce?.close() }; produce = null
                runCatching { textRec?.close() }; textRec = null
            }
        }
    }

    @Synchronized
    fun releaseAll() {
        if (inFlightScans > 0) {
            pendingReleaseAll = true
            return
        }
        closeAllInternal()
    }

    private fun closeAllInternal() {
        runCatching { foodDish?.close() }; foodDish = null
        runCatching { produce?.close() }; produce = null
        runCatching { textRec?.close() }; textRec = null
        runCatching { barcode?.close() }; barcode = null
    }
}
