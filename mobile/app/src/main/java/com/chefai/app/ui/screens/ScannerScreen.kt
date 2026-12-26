package com.chefai.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import com.chefai.app.data.monetization.BillingUiState
import com.chefai.app.data.monetization.ProPlanTier
import com.chefai.app.data.monetization.RewardedAdUiState
import com.chefai.app.domain.scanner.DetectedGrocery
import com.chefai.app.domain.scanner.DetectionSource
import com.chefai.app.domain.scanner.DishRecognitionResult
import com.chefai.app.domain.scanner.ImageMemoryHelper
import com.chefai.app.domain.scanner.OfflineDishRecognizer
import com.chefai.app.domain.scanner.OfflineVisionMapper
import com.chefai.app.domain.vision.ScanQuotaPolicy
import com.chefai.app.domain.vision.ScanQuotaState
import com.chefai.app.domain.vision.VisionDetailLevel
import com.chefai.app.domain.vision.VisionDishResult
import com.chefai.app.domain.vision.VisionScanApiOutcome
import com.chefai.app.domain.vision.VisionScanMode
import com.chefai.app.ui.components.ChefAikaProDialog
import com.chefai.app.ui.components.CuisineArtHeader
import com.chefai.app.ui.theme.ChefPalette
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private enum class ScanMode { AI_FRIDGE, AI_DISH, OFFLINE_OCR, BARCODE }

private val INSTANT_STAPLES = listOf(
    "Onion", "Tomato", "Potato", "Garlic", "Ginger", "Eggs", "Paneer", "Milk", "Spinach", "Green Chili"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScannerScreen(
    initialDishMode: Boolean = false,
    recipeCatalog: List<RecipeDetail> = emptyList(),
    userAllergies: Set<String> = emptySet(),
    todayEpochDay: Long = LocalDate.now().toEpochDay(),
    scanQuotaState: ScanQuotaState = ScanQuotaState(),
    billingState: BillingUiState = BillingUiState(),
    rewardedAdState: RewardedAdUiState = RewardedAdUiState(),
    onBack: () -> Unit,
    onPrepareRewardedAd: () -> Unit = {},
    onRunCloudAiScan: suspend (ByteArray, VisionScanMode, VisionDetailLevel) -> VisionScanApiOutcome = { _, _, _ ->
        VisionScanApiOutcome.OfflineOrUnreachable("Vision AI unavailable.")
    },
    onWatchRewardedAd: (Activity, () -> Unit, (String) -> Unit) -> Unit = { _, _, _ -> },
    onSelectProPlan: (Activity, ProPlanTier) -> Unit = { _, _ -> },
    onRestorePurchases: () -> Unit = {},
    onClearBillingMessage: () -> Unit = {},
    onLookupBarcode: suspend (String) -> String? = { null },
    onRememberBarcode: (barcode: String, name: String) -> Unit = { _, _ -> },
    onConfirmIngredients: (List<String>) -> Unit,
    onOpenRecipe: (String) -> Unit = {},
    onCraftDishRecipe: (VisionDishResult, (String) -> Unit) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val remainingAiScans = scanQuotaState.totalRemaining(todayEpochDay)
    val canWatchAd = scanQuotaState.canWatchRewardedAd(todayEpochDay)

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var scanMode by remember {
        mutableStateOf(if (initialDishMode) ScanMode.AI_DISH else ScanMode.AI_FRIDGE)
    }
    var detailLevel by remember { mutableStateOf(VisionDetailLevel.LOW) }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var isCameraBound by remember { mutableStateOf(false) }
    var showProDialog by remember { mutableStateOf(false) }
    var adFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var offerOfflineOcrShortcut by remember { mutableStateOf(false) }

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
                ScanMode.AI_FRIDGE -> "Point at fresh produce (onions, tomatoes, eggs) or an open fridge shelf — Chef Aika AI spots multiple items at once."
                ScanMode.AI_DISH -> "Point at any cooked Indian or global meal to get its dish name, key ingredients, macros & recipe."
                ScanMode.OFFLINE_OCR -> "100% Offline & Unlimited: scan grocery receipts, Blinkit/Zepto screenshots, or front package labels."
                ScanMode.BARCODE -> "100% Offline & Unlimited: name any barcode once and Chef Aika remembers it forever."
            }
        )
    }
    var isScanning by remember { mutableStateOf(false) }
    var detectedItems by remember { mutableStateOf<List<DetectedGrocery>>(emptyList()) }
    var selectedNames by remember { mutableStateOf<Set<String>>(emptySet()) }
    var cloudDishResult by remember { mutableStateOf<VisionDishResult?>(null) }
    var dishMatchResult by remember { mutableStateOf<DishRecognitionResult?>(null) }
    var manualDraft by remember { mutableStateOf("") }

    var pendingBarcodeToName by remember { mutableStateOf<String?>(null) }
    var barcodeLabelDraft by remember { mutableStateOf("") }

    val offlinePool = remember { OfflineMlKitPool() }

    // Preload rewarded ad lazily for free-tier users when entering Scanner
    LaunchedEffect(scanQuotaState.isPro) {
        if (!scanQuotaState.isPro) {
            onPrepareRewardedAd()
        }
    }

    LaunchedEffect(scanMode) {
        offerOfflineOcrShortcut = false
        offlinePool.trimForMode(scanMode)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                offlinePool.releaseAll()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            offlinePool.releaseAll()
        }
    }

    fun mergeNewDetections(newItems: List<DetectedGrocery>, summaryPrefix: String? = null) {
        isScanning = false
        if (newItems.isEmpty()) return
        val merged = OfflineVisionMapper.mergeDetections(detectedItems, newItems)
        detectedItems = merged
        selectedNames = selectedNames + newItems.map { it.name }
        statusText = summaryPrefix ?: "Spotted ${newItems.size} item(s) — uncheck anything you don't want, then add to Fridge."
    }

    fun addQuickItem(rawName: String) {
        val cleaned = rawName.trim()
        if (cleaned.isEmpty()) return
        val formatted = cleaned.split(Regex("\\s+")).joinToString(" ") { word ->
            word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
        val entry = DetectedGrocery(formatted, DetectionSource.MANUAL, 1.0f)
        detectedItems = OfflineVisionMapper.mergeDetections(detectedItems, listOf(entry))
        selectedNames = selectedNames + formatted
        statusText = "Added $formatted to your scan list."
    }

    fun analyzeDecodedBitmap(
        decoded: ImageMemoryHelper.DecodedScanBitmap,
        fromLiveCamera: Boolean
    ) {
        when (scanMode) {
            ScanMode.AI_FRIDGE, ScanMode.AI_DISH -> {
                val visionMode = if (scanMode == ScanMode.AI_DISH) VisionScanMode.DISH else VisionScanMode.INGREDIENTS
                val activeDetail = if (scanMode == ScanMode.AI_FRIDGE) detailLevel else VisionDetailLevel.LOW
                val shouldCrop = fromLiveCamera && (scanMode == ScanMode.AI_DISH || activeDetail == VisionDetailLevel.LOW)

                scope.launch {
                    val jpegBytes = withContext(Dispatchers.IO) {
                        try {
                            ImageMemoryHelper.encodeForVisionAi(
                                decoded = decoded,
                                cropToCenterBox = shouldCrop,
                                maxDimension = if (activeDetail == VisionDetailLevel.MEDIUM) 896 else 768,
                                jpegQuality = 82
                            )
                        } finally {
                            runCatching { decoded.recycle() }
                        }
                    }

                    if (jpegBytes == null || jpegBytes.isEmpty()) {
                        isScanning = false
                        statusText = "Could not compress image for Vision AI — please hold steady and try again."
                        return@launch
                    }

                    val outcome = onRunCloudAiScan(jpegBytes, visionMode, activeDetail)
                    when (outcome) {
                        is VisionScanApiOutcome.IngredientsSuccess -> {
                            offerOfflineOcrShortcut = false
                            if (!outcome.isFoodScene || outcome.items.isEmpty()) {
                                isScanning = false
                                statusText = outcome.sceneSummary.ifBlank {
                                    "No groceries clearly visible — center items in good light, try Flash, or switch to Whole Fridge mode."
                                }
                            } else {
                                val mapped = outcome.items.map { item ->
                                    DetectedGrocery(
                                        name = item.name.trim(),
                                        source = DetectionSource.VISION_AI,
                                        confidence = (item.confidence / 100f).coerceIn(0.6f, 1.0f),
                                        quantityHint = item.quantityHint
                                    )
                                }
                                val summary = outcome.sceneSummary.takeIf { it.isNotBlank() }
                                    ?.let { "Chef Aika AI spotted ${mapped.size} item(s): $it" }
                                mergeNewDetections(mapped, summary)
                            }
                        }

                        is VisionScanApiOutcome.DishSuccess -> {
                            offerOfflineOcrShortcut = false
                            val dish = outcome.dish
                            if (!dish.isFoodDish || dish.dishName.isBlank()) {
                                isScanning = false
                                cloudDishResult = null
                                dishMatchResult = null
                                statusText = dish.summary.ifBlank {
                                    "That doesn't look like a finished dish — switch to AI Fridge for raw groceries, or center 1 plated meal."
                                }
                            } else {
                                cloudDishResult = dish
                                val labelsForMatcher = buildList {
                                    add(dish.dishName to (dish.confidence / 100f).coerceIn(0.6f, 0.99f))
                                    dish.alternateNames.take(2).forEachIndexed { idx, alt ->
                                        if (alt.isNotBlank()) add(alt to (0.55f - idx * 0.1f))
                                    }
                                }
                                val matched = withContext(Dispatchers.Default) {
                                    OfflineDishRecognizer.identifyDish(
                                        visualLabels = labelsForMatcher,
                                        ocrText = dish.keyIngredients.joinToString(" "),
                                        catalog = recipeCatalog,
                                        allergies = userAllergies
                                    )
                                }
                                dishMatchResult = matched
                                isScanning = false
                                statusText = "Chef Aika AI identified: ${dish.dishName} (${dish.confidence}% confident)."
                            }
                        }

                        is VisionScanApiOutcome.DailyLimitReached -> {
                            isScanning = false
                            statusText = outcome.message
                            adFeedbackMessage = null
                            showProDialog = true
                        }

                        is VisionScanApiOutcome.OfflineOrUnreachable -> {
                            isScanning = false
                            offerOfflineOcrShortcut = true
                            statusText = outcome.message
                        }

                        is VisionScanApiOutcome.Error -> {
                            isScanning = false
                            offerOfflineOcrShortcut = true
                            statusText = outcome.message
                        }
                    }
                }
            }

            ScanMode.OFFLINE_OCR -> {
                offlinePool.beginScan()
                var finalized = false
                val finishScan: () -> Unit = {
                    if (!finalized) {
                        finalized = true
                        runCatching { decoded.recycle() }
                        offlinePool.endScan()
                    }
                }
                runCatching {
                    offlinePool.textRecognizer().process(decoded.createInputImage())
                        .addOnSuccessListener { result ->
                            val rawText = result.text.orEmpty()
                            scope.launch {
                                val ocrItems = withContext(Dispatchers.Default) {
                                    OfflineVisionMapper.extractIngredientsFromOcrText(rawText)
                                }
                                if (ocrItems.isNotEmpty()) {
                                    mergeNewDetections(
                                        ocrItems,
                                        "Offline OCR spotted ${ocrItems.size} item(s) — zero AI scan quota used!"
                                    )
                                } else {
                                    isScanning = false
                                    val snippet = rawText.lines().firstOrNull { it.trim().length >= 3 }?.trim()?.take(32)
                                    statusText = if (snippet != null) {
                                        "Read \"$snippet\" (no pantry match) — point clearly at the food name or grocery receipt."
                                    } else {
                                        "No printed label text found — hold label steady with Flash, or switch to AI Fridge for fresh produce."
                                    }
                                }
                            }
                        }
                        .addOnFailureListener { err ->
                            isScanning = false
                            statusText = "Offline OCR failed (${err.localizedMessage ?: "try again"})."
                        }
                        .addOnCompleteListener { finishScan() }
                }.onFailure { err ->
                    isScanning = false
                    statusText = "Offline OCR error (${err.localizedMessage ?: "try again"})."
                    finishScan()
                }
            }

            ScanMode.BARCODE -> {
                offlinePool.beginScan()
                var finalized = false
                val finishScan: () -> Unit = {
                    if (!finalized) {
                        finalized = true
                        runCatching { decoded.recycle() }
                        offlinePool.endScan()
                    }
                }
                runCatching {
                    offlinePool.barcodeScanner().process(decoded.createInputImage())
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
                                if (remembered.isNotEmpty()) {
                                    mergeNewDetections(remembered, "Recognized ${remembered.size} saved barcode(s) offline!")
                                } else {
                                    isScanning = false
                                }
                                if (firstUnknown != null) {
                                    pendingBarcodeToName = firstUnknown
                                    barcodeLabelDraft = ""
                                    statusText = "New barcode ($firstUnknown) — name it once to remember it offline forever!"
                                }
                            }
                        }
                        .addOnFailureListener { err ->
                            isScanning = false
                            statusText = "Barcode scan failed (${err.localizedMessage ?: "try again"})."
                        }
                        .addOnCompleteListener { finishScan() }
                }.onFailure { err ->
                    isScanning = false
                    statusText = "Barcode error (${err.localizedMessage ?: "try again"})."
                    finishScan()
                }
            }
        }
    }

    fun guardQuotaBeforeCloudScan(): Boolean {
        val isCloudMode = scanMode == ScanMode.AI_FRIDGE || scanMode == ScanMode.AI_DISH
        if (isCloudMode && !scanQuotaState.canRunAiScan(todayEpochDay)) {
            adFeedbackMessage = null
            showProDialog = true
            return false
        }
        return true
    }

    fun captureFromCamera() {
        if (!guardQuotaBeforeCloudScan()) return
        if (!isCameraBound) {
            statusText = "Camera is still starting — wait 1 second or tap Gallery."
            return
        }
        isScanning = true
        statusText = when (scanMode) {
            ScanMode.AI_FRIDGE -> "Analyzing groceries with Chef Aika Vision AI..."
            ScanMode.AI_DISH -> "Identifying dish & ingredients with Chef Aika AI..."
            ScanMode.OFFLINE_OCR -> "Reading printed label / receipt offline..."
            ScanMode.BARCODE -> "Reading barcode offline..."
        }
        val executor = ContextCompat.getMainExecutor(context)
        runCatching {
            activeImageCapture.takePicture(
                executor,
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(proxy: ImageProxy) {
                        val frame = ImageMemoryHelper.extractFrameFromProxy(proxy)
                        scope.launch {
                            val decoded = withContext(Dispatchers.IO) {
                                ImageMemoryHelper.decodeCapturedFrame(frame, maxDimension = 1280)
                            }
                            if (decoded != null) {
                                analyzeDecodedBitmap(decoded, fromLiveCamera = true)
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
            statusText = "Camera error (${err.localizedMessage ?: "retry"}) — try Gallery instead."
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            if (!guardQuotaBeforeCloudScan()) return@rememberLauncherForActivityResult
            isScanning = true
            statusText = when (scanMode) {
                ScanMode.AI_FRIDGE -> "Analyzing gallery photo with Chef Aika Vision AI..."
                ScanMode.AI_DISH -> "Identifying meal with Chef Aika Vision AI..."
                ScanMode.OFFLINE_OCR -> "Reading receipt / label offline..."
                ScanMode.BARCODE -> "Scanning barcode from gallery photo..."
            }
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    ImageMemoryHelper.loadDownsampledForMlKit(context, uri, maxDimension = 1280)
                }
                if (decoded != null) {
                    analyzeDecodedBitmap(decoded, fromLiveCamera = false)
                } else {
                    isScanning = false
                    statusText = "Could not open that image — please try another photo."
                }
            }
        }
    }

    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ChefPalette.EspressoBg),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .imePadding()
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        // Header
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
                Text(
                    "Vision AI (3 Free/Day) • Unlimited Offline OCR",
                    fontSize = 11.sp,
                    color = ChefPalette.MutedSand
                )
            }
            IconButton(onClick = {
                adFeedbackMessage = null
                showProDialog = true
            }) {
                Icon(
                    Icons.Rounded.WorkspacePremium,
                    contentDescription = "Chef Aika Pro",
                    tint = if (scanQuotaState.isPro) ChefPalette.SageGreen else ChefPalette.GoldLight
                )
            }
        }

        // 4 Clear Scan Mode Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ModePill(
                label = "AI Fridge",
                icon = Icons.Default.AutoAwesome,
                selected = scanMode == ScanMode.AI_FRIDGE,
                onClick = { scanMode = ScanMode.AI_FRIDGE },
                modifier = Modifier.weight(1f)
            )
            ModePill(
                label = "Dish AI",
                icon = Icons.Rounded.Restaurant,
                selected = scanMode == ScanMode.AI_DISH,
                onClick = { scanMode = ScanMode.AI_DISH },
                modifier = Modifier.weight(1f)
            )
            ModePill(
                label = "Receipt",
                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                selected = scanMode == ScanMode.OFFLINE_OCR,
                onClick = { scanMode = ScanMode.OFFLINE_OCR },
                modifier = Modifier.weight(1f)
            )
            ModePill(
                label = "Barcode",
                icon = Icons.Default.QrCodeScanner,
                selected = scanMode == ScanMode.BARCODE,
                onClick = { scanMode = ScanMode.BARCODE },
                modifier = Modifier.weight(1f)
            )
        }

        // Daily AI Quota Banner (visible on AI Fridge & Dish AI tabs)
        if (scanMode == ScanMode.AI_FRIDGE || scanMode == ScanMode.AI_DISH) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (scanQuotaState.isPro) {
                        ChefPalette.SageGreen.copy(alpha = 0.14f)
                    } else if (remainingAiScans > 0) {
                        ChefPalette.WarmCardElevated
                    } else {
                        ChefPalette.FieryRed.copy(alpha = 0.16f)
                    }
                ),
                border = BorderStroke(
                    1.dp,
                    when {
                        scanQuotaState.isPro -> ChefPalette.SageGreen
                        remainingAiScans > 0 -> ChefPalette.Gold.copy(alpha = 0.55f)
                        else -> ChefPalette.FieryRed
                    }
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                scanQuotaState.isPro -> "Chef Aika Pro • Unlimited AI Scans"
                                remainingAiScans > 0 -> "$remainingAiScans AI scan(s) left today (${ScanQuotaPolicy.DAILY_FREE_LIMIT} free/day)"
                                else -> "0 AI scans left today"
                            },
                            color = if (scanQuotaState.isPro) ChefPalette.SageGreen else ChefPalette.GoldLight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp
                        )
                        if (!scanQuotaState.isPro) {
                            Text(
                                text = if (remainingAiScans > 0) {
                                    "Need more? Watch 1 short ad (+3) or Go Pro"
                                } else {
                                    "Unlock +3 free via short ad, Go Pro, or use Offline Receipt OCR"
                                },
                                fontSize = 11.sp,
                                color = ChefPalette.MutedSand
                            )
                        }
                    }
                    if (!scanQuotaState.isPro) {
                        OutlinedButton(
                            onClick = {
                                adFeedbackMessage = null
                                showProDialog = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ChefPalette.Gold)
                        ) {
                            Text(
                                if (remainingAiScans > 0) "Go Pro" else "Unlock +3",
                                color = ChefPalette.GoldLight,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Single-Item vs Whole Fridge Shelf detail toggle (AI Fridge only)
        if (scanMode == ScanMode.AI_FRIDGE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VisionDetailLevel.entries.forEach { level ->
                    val selected = detailLevel == level
                    FilterChip(
                        selected = selected,
                        onClick = { detailLevel = level },
                        label = {
                            Text(
                                level.label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChefPalette.Gold,
                            selectedLabelColor = ChefPalette.EspressoBg,
                            containerColor = ChefPalette.WarmCard,
                            labelColor = ChefPalette.Cream
                        )
                    )
                }
            }
        }

        // Live Camera Preview Card with Framing Guide & Torch Toggle
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(245.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(ChefPalette.WarmCard)
                .border(1.dp, ChefPalette.WarmBorder, RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (hasCameraPermission) {
                CameraPreviewBox(
                    torchEnabled = torchEnabled,
                    onFlashAvailability = { hasFlashUnit = it },
                    onCameraBound = { bound, capture ->
                        isCameraBound = bound
                        if (capture != null) activeImageCapture = capture
                    },
                    onCameraError = { err ->
                        statusText = "Camera unavailable ($err) — tap Gallery to scan any photo."
                    }
                )

                // Framing box shown when single-item crop or barcode/OCR alignment helps
                if (!(scanMode == ScanMode.AI_FRIDGE && detailLevel == VisionDetailLevel.MEDIUM)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 36.dp, vertical = 34.dp)
                            .border(
                                width = 1.5.dp,
                                color = ChefPalette.Gold.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(16.dp)
                            )
                    )
                }

                // Mode badge (top-left)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(ChefPalette.EspressoBg.copy(alpha = 0.78f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = when (scanMode) {
                            ScanMode.AI_FRIDGE -> if (detailLevel == VisionDetailLevel.MEDIUM) "WHOLE FRIDGE AI" else "CHEF AIKA VISION AI"
                            ScanMode.AI_DISH -> "DISH VISION AI"
                            ScanMode.OFFLINE_OCR -> "100% OFFLINE OCR • FREE"
                            ScanMode.BARCODE -> "100% OFFLINE BARCODE • FREE"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (scanMode == ScanMode.OFFLINE_OCR || scanMode == ScanMode.BARCODE) {
                            ChefPalette.SageGreen
                        } else {
                            ChefPalette.GoldLight
                        }
                    )
                }

                // Flashlight toggle (top-right)
                if (hasFlashUnit) {
                    IconButton(
                        onClick = { torchEnabled = !torchEnabled },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(CircleShape)
                            .background(ChefPalette.EspressoBg.copy(alpha = 0.78f))
                    ) {
                        Icon(
                            imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = "Toggle Flash",
                            tint = if (torchEnabled) ChefPalette.Gold else ChefPalette.Cream
                        )
                    }
                }

                // Bottom helper caption
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(ChefPalette.EspressoBg.copy(alpha = 0.78f))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = when (scanMode) {
                            ScanMode.AI_FRIDGE -> if (detailLevel == VisionDetailLevel.MEDIUM) {
                                "Fit entire fridge shelf or counter in view"
                            } else {
                                "Center vegetables, eggs, or groceries in box"
                            }
                            ScanMode.AI_DISH -> "Center 1 cooked dish inside box"
                            ScanMode.OFFLINE_OCR -> "Hold grocery receipt or package label flat"
                            ScanMode.BARCODE -> "Align barcode horizontally inside box"
                        },
                        fontSize = 10.5.sp,
                        color = ChefPalette.Cream
                    )
                }
            } else {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = ChefPalette.Gold,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        "Camera Permission Needed",
                        style = MaterialTheme.typography.titleMedium,
                        color = ChefPalette.GoldLight
                    )
                    Text(
                        "Allow camera access to scan fresh groceries, open fridges, receipts, barcodes, or cooked dishes.",
                        color = ChefPalette.MutedSand,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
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

        // Status Feedback + optional Offline OCR fallback shortcut
        Text(text = statusText, fontSize = 13.sp, color = ChefPalette.Cream)

        if (offerOfflineOcrShortcut && scanMode != ScanMode.OFFLINE_OCR) {
            OutlinedButton(
                onClick = { scanMode = ScanMode.OFFLINE_OCR },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ChefPalette.SageGreen)
            ) {
                Text(
                    "Switch to Free Offline Receipt / Label OCR",
                    color = ChefPalette.SageGreen,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp
                )
            }
        }

        // Primary Action Buttons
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
                if (isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = ChefPalette.EspressoBg
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Scanning...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Scan Now", fontWeight = FontWeight.Bold)
                }
            }

            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = !isScanning,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ChefPalette.Gold)
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = ChefPalette.GoldLight, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Gallery", color = ChefPalette.GoldLight, fontWeight = FontWeight.SemiBold)
            }
        }

        // ============================================================
        // DISH AI RESULTS SECTION
        // ============================================================
        if (scanMode == ScanMode.AI_DISH) {
            val aiDish = cloudDishResult
            val matched = dishMatchResult

            if (aiDish != null && aiDish.isFoodDish && aiDish.dishName.isNotBlank()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCardElevated),
                    border = BorderStroke(1.dp, ChefPalette.Gold)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CHEF AIKA DISH AI • ${aiDish.confidence}%",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ChefPalette.SageGreen
                                )
                                Text(
                                    text = aiDish.dishName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = ChefPalette.GoldLight
                                )
                                if (aiDish.cuisine.isNotBlank() || aiDish.estimatedCalories > 0) {
                                    Text(
                                        text = buildList {
                                            if (aiDish.cuisine.isNotBlank()) add(aiDish.cuisine)
                                            if (aiDish.estimatedCalories > 0) add("~${aiDish.estimatedCalories} kcal")
                                            if (aiDish.estimatedProteinGrams > 0) add("~${aiDish.estimatedProteinGrams}g protein")
                                        }.joinToString(" • "),
                                        fontSize = 12.sp,
                                        color = ChefPalette.MutedSand
                                    )
                                }
                            }
                        }

                        if (aiDish.summary.isNotBlank()) {
                            Text(text = aiDish.summary, fontSize = 12.5.sp, color = ChefPalette.Cream)
                        }

                        if (aiDish.keyIngredients.isNotEmpty()) {
                            Text(
                                text = "Detected Ingredients:",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ChefPalette.GoldLight
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                aiDish.keyIngredients.forEach { ing ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(ChefPalette.RoastSurface)
                                            .border(1.dp, ChefPalette.WarmBorder, RoundedCornerShape(999.dp))
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(ing, fontSize = 11.5.sp, color = ChefPalette.Cream)
                                    }
                                }
                            }
                        }

                        // 1-Tap Save & Cook exact detected dish (works even for regional dishes outside the 412 catalog!)
                        Button(
                            onClick = {
                                onCraftDishRecipe(aiDish) { newRecipeId ->
                                    onOpenRecipe(newRecipeId)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChefPalette.Gold,
                                contentColor = ChefPalette.EspressoBg
                            )
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate & Save Step-by-Step Recipe", fontWeight = FontWeight.Bold)
                        }

                        if (matched != null && matched.matchingRecipes.isNotEmpty()) {
                            Text(
                                text = "Matching Offline Recipes (${matched.matchingRecipes.size})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ChefPalette.MutedSand
                            )
                            matched.matchingRecipes.take(4).forEach { recipe ->
                                ScannedDishRecipeRow(
                                    recipe = recipe,
                                    onClick = { onOpenRecipe(recipe.id) }
                                )
                            }
                        }
                    }
                }
            }

            // Quick Offline Dish Style Picker (always free & offline!)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
                border = BorderStroke(1.dp, ChefPalette.WarmBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Or browse dishes offline (0 AI quota used)",
                        style = MaterialTheme.typography.titleSmall,
                        color = ChefPalette.GoldLight
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OfflineDishRecognizer.quickDishCategories.forEach { (label, key) ->
                            FilterChip(
                                selected = dishMatchResult?.detectedLabel == label && cloudDishResult == null,
                                onClick = {
                                    cloudDishResult = null
                                    dishMatchResult = OfflineDishRecognizer.matchByCategoryKey(
                                        categoryKey = key,
                                        catalog = recipeCatalog,
                                        allergies = userAllergies
                                    )
                                    statusText = "Showing offline $label recipes."
                                },
                                label = { Text(label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChefPalette.Gold,
                                    selectedLabelColor = ChefPalette.EspressoBg,
                                    containerColor = ChefPalette.RoastSurface,
                                    labelColor = ChefPalette.Cream
                                )
                            )
                        }
                    }

                    if (cloudDishResult == null && dishMatchResult != null && dishMatchResult!!.matchingRecipes.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        dishMatchResult!!.matchingRecipes.take(5).forEach { recipe ->
                            ScannedDishRecipeRow(
                                recipe = recipe,
                                onClick = { onOpenRecipe(recipe.id) }
                            )
                        }
                    }
                }
            }
        } else {
            // ============================================================
            // FRIDGE / RECEIPT OCR / BARCODE DETECTED ITEMS SECTION
            // ============================================================
            if (detectedItems.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
                    border = BorderStroke(1.dp, ChefPalette.Gold.copy(alpha = 0.65f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Spotted Groceries (${selectedNames.size} selected)",
                                style = MaterialTheme.typography.titleMedium,
                                color = ChefPalette.GoldLight
                            )
                            TextButton(onClick = {
                                detectedItems = emptyList()
                                selectedNames = emptySet()
                            }) {
                                Text("Clear", color = ChefPalette.MutedSand, fontSize = 12.sp)
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            detectedItems.forEach { item ->
                                val active = item.name in selectedNames
                                val suffix = buildString {
                                    if (item.quantityHint.isNotBlank()) append(" (${item.quantityHint})")
                                    if (item.source == DetectionSource.VISION_AI) append(" • ${item.confidencePercent}%")
                                    else append(" • ${item.source.badge}")
                                }
                                FilterChip(
                                    selected = active,
                                    onClick = {
                                        selectedNames = if (active) selectedNames - item.name else selectedNames + item.name
                                    },
                                    leadingIcon = if (active) {
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    label = { Text("${item.name}$suffix", fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ChefPalette.Gold,
                                        selectedLabelColor = ChefPalette.EspressoBg
                                    )
                                )
                            }
                        }

                        Button(
                            onClick = { onConfirmIngredients(selectedNames.toList()) },
                            enabled = selectedNames.isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChefPalette.SageGreen,
                                contentColor = ChefPalette.EspressoBg
                            )
                        ) {
                            Text(
                                "Add ${selectedNames.size} Item(s) to My Fridge",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 1-Second Manual Add + Instant Everyday Staples (always free & offline!)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
                border = BorderStroke(1.dp, ChefPalette.WarmBorder)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Quick Tap Staples or Type Any Item (Always Free)",
                        fontSize = 12.sp,
                        color = ChefPalette.MutedSand,
                        fontWeight = FontWeight.Medium
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        INSTANT_STAPLES.forEach { staple ->
                            val alreadySelected = staple in selectedNames
                            FilterChip(
                                selected = alreadySelected,
                                onClick = {
                                    if (alreadySelected) {
                                        selectedNames = selectedNames - staple
                                    } else {
                                        addQuickItem(staple)
                                    }
                                },
                                label = { Text("+ $staple", fontSize = 11.5.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChefPalette.SageGreen,
                                    selectedLabelColor = ChefPalette.EspressoBg,
                                    containerColor = ChefPalette.RoastSurface,
                                    labelColor = ChefPalette.Cream
                                )
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = manualDraft,
                            onValueChange = { manualDraft = it },
                            placeholder = { Text("e.g. Coriander, Atta, Butter...", fontSize = 13.sp, color = ChefPalette.MutedSand) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                addQuickItem(manualDraft)
                                manualDraft = ""
                            }),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ChefPalette.Gold,
                                unfocusedBorderColor = ChefPalette.WarmBorder,
                                focusedTextColor = ChefPalette.Cream,
                                unfocusedTextColor = ChefPalette.Cream
                            )
                        )
                        Button(
                            onClick = {
                                addQuickItem(manualDraft)
                                manualDraft = ""
                            },
                            enabled = manualDraft.isNotBlank(),
                            modifier = Modifier.height(52.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChefPalette.Gold,
                                contentColor = ChefPalette.EspressoBg
                            )
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add")
                        }
                    }
                }
            }
        }
        }
    }

    // Chef Aika Pro & Rewarded Ad Dialog
    if (showProDialog) {
        ChefAikaProDialog(
            billingState = billingState,
            rewardedAdState = rewardedAdState,
            remainingScansToday = if (scanQuotaState.isPro) 999 else remainingAiScans,
            canWatchRewardedAd = canWatchAd,
            adFeedbackMessage = adFeedbackMessage ?: rewardedAdState.lastError,
            onWatchRewardedAd = {
                val host = activity
                if (host == null) {
                    adFeedbackMessage = "Unable to open ad from this context."
                } else {
                    adFeedbackMessage = null
                    onWatchRewardedAd(
                        host,
                        {
                            showProDialog = false
                            statusText = "Unlocked +${ScanQuotaPolicy.REWARDED_AD_BONUS} bonus AI scans! Tap Scan Now."
                        },
                        { errMsg ->
                            adFeedbackMessage = errMsg
                        }
                    )
                }
            },
            onSelectPlan = { tier ->
                val host = activity
                if (host != null) {
                    onSelectProPlan(host, tier)
                }
            },
            onRestorePurchases = onRestorePurchases,
            onUseOfflineTools = {
                showProDialog = false
                scanMode = ScanMode.OFFLINE_OCR
            },
            onDismiss = {
                onClearBillingMessage()
                showProDialog = false
            }
        )
    }

    // Teach-Once Offline Barcode Memory Dialog
    val barcodeWaiting = pendingBarcodeToName
    if (barcodeWaiting != null) {
        AlertDialog(
            onDismissRequest = { pendingBarcodeToName = null },
            containerColor = ChefPalette.WarmCardElevated,
            titleContentColor = ChefPalette.GoldLight,
            textContentColor = ChefPalette.Cream,
            title = { Text("Remember Barcode Offline") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Barcode $barcodeWaiting isn't saved yet. Name this product once and Chef Aika will recognize it offline every time!",
                        fontSize = 13.sp,
                        color = ChefPalette.MutedSand
                    )
                    OutlinedTextField(
                        value = barcodeLabelDraft,
                        onValueChange = { barcodeLabelDraft = it },
                        placeholder = { Text("e.g. Amul Paneer, Oats, Milk") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = barcodeLabelDraft.trim()
                        if (cleaned.isNotEmpty()) {
                            onRememberBarcode(barcodeWaiting, cleaned)
                            val entry = DetectedGrocery(
                                name = cleaned,
                                source = DetectionSource.BARCODE_MEMORY,
                                confidence = 1.0f,
                                barcode = barcodeWaiting
                            )
                            mergeNewDetections(listOf(entry), "Saved $cleaned for barcode $barcodeWaiting!")
                        }
                        pendingBarcodeToName = null
                    },
                    enabled = barcodeLabelDraft.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChefPalette.Gold,
                        contentColor = ChefPalette.EspressoBg
                    )
                ) {
                    Text("Save & Add", fontWeight = FontWeight.Bold)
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
private fun ModePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) ChefPalette.Gold else ChefPalette.WarmCard)
            .border(
                width = 1.dp,
                color = if (selected) ChefPalette.Gold else ChefPalette.WarmBorder,
                shape = RoundedCornerShape(11.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) ChefPalette.EspressoBg else ChefPalette.GoldLight,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) ChefPalette.EspressoBg else ChefPalette.Cream,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ScannedDishRecipeRow(
    recipe: RecipeDetail,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = ChefPalette.RoastSurface),
        border = BorderStroke(1.dp, ChefPalette.WarmBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CuisineArtHeader(
                cuisine = recipe.cuisine,
                modifier = Modifier
                    .width(72.dp)
                    .height(56.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = recipe.name,
                    color = ChefPalette.Cream,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${recipe.cuisine} • ${recipe.totalMinutes}m • ${recipe.caloriesPerServing} kcal",
                    color = ChefPalette.MutedSand,
                    fontSize = 11.5.sp,
                    maxLines = 1
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Open Recipe",
                tint = ChefPalette.GoldLight,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun CameraPreviewBox(
    torchEnabled: Boolean,
    onFlashAvailability: (Boolean) -> Unit,
    onCameraBound: (Boolean, ImageCapture?) -> Unit,
    onCameraError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(boundCamera, torchEnabled) {
        runCatching {
            val cam = boundCamera
            if (cam != null && cam.cameraInfo.hasFlashUnit()) {
                cam.cameraControl.enableTorch(torchEnabled)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        var resolvedProvider: ProcessCameraProvider? = null
        val listener = Runnable {
            try {
                val cameraProvider = future.get()
                resolvedProvider = cameraProvider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(1280, 720),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()

                cameraProvider.unbindAll()
                val captureToBind = try {
                    val primaryCapture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setResolutionSelector(resolutionSelector)
                        .build()
                    val cam = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        primaryCapture
                    )
                    boundCamera = cam
                    onFlashAvailability(cam.cameraInfo.hasFlashUnit())
                    primaryCapture
                } catch (_: Exception) {
                    cameraProvider.unbindAll()
                    val fallbackCapture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    val cam = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        fallbackCapture
                    )
                    boundCamera = cam
                    onFlashAvailability(cam.cameraInfo.hasFlashUnit())
                    fallbackCapture
                }
                onCameraBound(true, captureToBind)
            } catch (err: Exception) {
                onCameraBound(false, null)
                onCameraError(err.localizedMessage ?: "Camera init failed")
            }
        }
        future.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            runCatching { resolvedProvider?.unbindAll() }
            onCameraBound(false, null)
        }
    }

    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
}

/**
 * Lightweight lazy pool strictly for 100%-offline ML Kit OCR & Barcode engines.
 */
private class OfflineMlKitPool {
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
            ScanMode.AI_FRIDGE, ScanMode.AI_DISH -> closeAllInternal()
            ScanMode.OFFLINE_OCR -> {
                runCatching { barcode?.close() }; barcode = null
            }
            ScanMode.BARCODE -> {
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
        runCatching { textRec?.close() }; textRec = null
        runCatching { barcode?.close() }; barcode = null
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
