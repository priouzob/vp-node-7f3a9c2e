package com.vitalpulse.app.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.vitalpulse.app.data.vision.MealPhotoAnalysisResult
import com.vitalpulse.app.domain.calculator.DetectedMealItem
import com.vitalpulse.app.domain.calculator.FoodSearchMatcher
import com.vitalpulse.app.domain.calculator.MealPhotoFoodMatcher
import com.vitalpulse.app.domain.calculator.NumberFormatters
import com.vitalpulse.app.domain.calculator.NutritionCalculator
import com.vitalpulse.app.domain.calculator.PlateNutritionSummary
import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodSource
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.domain.model.NutritionPer100
import com.vitalpulse.app.domain.model.NutritionTotals
import com.vitalpulse.app.domain.model.UserProfile
import com.vitalpulse.app.ui.theme.CarbsViolet
import com.vitalpulse.app.ui.theme.FatsAmber
import com.vitalpulse.app.ui.theme.MicroTeal
import com.vitalpulse.app.ui.theme.ProteinEmerald
import com.vitalpulse.app.ui.theme.PulseOrange
import com.vitalpulse.app.ui.theme.WaterCyan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MealPhotoScannerDialog(
    defaultSlot: MealSlot,
    allFoods: List<FoodItem>,
    targets: DailyTargets = NutritionCalculator.calculateDailyTargets(UserProfile()),
    isAnalyzing: Boolean,
    analysisResult: MealPhotoAnalysisResult?,
    hasGeminiKey: Boolean,
    onAnalyzeBitmap: (Bitmap) -> Unit,
    onSaveGeminiKey: (String) -> Unit,
    onConfirmItems: (List<Pair<FoodItem, Double>>, MealSlot) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var captureError by remember { mutableStateOf<String?>(null) }
    var selectedSlot by remember(defaultSlot) { mutableStateOf(defaultSlot) }
    var showAiKeyDialog by remember { mutableStateOf(false) }

    val editableItems = remember { mutableStateListOf<DetectedMealItem>() }
    var swapTargetTempId by remember { mutableStateOf<String?>(null) }
    var extraSearchQuery by remember { mutableStateOf("") }

    LaunchedEffect(analysisResult) {
        editableItems.clear()
        if (analysisResult != null) {
            editableItems.addAll(analysisResult.items)
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) { decodeUriBitmap(context, uri) }
                if (bmp != null) {
                    capturedBitmap = bmp
                    captureError = null
                    onAnalyzeBitmap(bmp)
                } else {
                    captureError = "Impossible de lire cette photo."
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Photo du repas",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = if (hasGeminiKey) "Boost Vision IA · Macros & Micronutriments"
                            else "IA locale 2 024 plats + ML Kit (100 % hors ligne)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalButton(
                            onClick = { showAiKeyDialog = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = if (hasGeminiKey) ProteinEmerald else PulseOrange,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (hasGeminiKey) "IA prête" else "Boost IA")
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                        }
                    }
                }

                if (capturedBitmap == null) {
                    MealCameraCaptureBody(
                        hasCameraPermission = hasCameraPermission,
                        permissionRequestedOnce = permissionRequestedOnce,
                        captureError = captureError,
                        onRequestPermission = { permLauncher.launch(Manifest.permission.CAMERA) },
                        onOpenSettings = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            context.startActivity(intent)
                        },
                        onPickFromGallery = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onPhotoCaptured = { bmp ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            capturedBitmap = bmp
                            captureError = null
                            onAnalyzeBitmap(bmp)
                        },
                        onCaptureError = { captureError = it },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    val bmp = capturedBitmap!!
                    MealDetectionReviewBody(
                        bitmap = bmp,
                        isAnalyzing = isAnalyzing,
                        analysisResult = analysisResult,
                        editableItems = editableItems,
                        allFoods = allFoods,
                        targets = targets,
                        selectedSlot = selectedSlot,
                        extraSearchQuery = extraSearchQuery,
                        onExtraSearchChange = { extraSearchQuery = it },
                        onSelectSlot = { selectedSlot = it },
                        onRetake = {
                            capturedBitmap = null
                            editableItems.clear()
                            extraSearchQuery = ""
                        },
                        onPickGallery = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onToggleItem = { idx ->
                            val cur = editableItems[idx]
                            editableItems[idx] = cur.copy(isSelected = !cur.isSelected)
                        },
                        onUpdateAmount = { idx, newGrams ->
                            val cur = editableItems[idx]
                            editableItems[idx] = cur.copy(
                                estimatedAmountGramsOrMl = newGrams.coerceIn(5.0, 2000.0)
                            )
                        },
                        onRequestSwap = { item -> swapTargetTempId = item.tempId },
                        onAddExtraFood = { food ->
                            val grams = food.defaultServingAmount.coerceIn(20.0, 400.0)
                            editableItems.add(
                                DetectedMealItem(
                                    tempId = "manual_${System.nanoTime()}_${food.id}",
                                    detectedLabelFr = food.name,
                                    matchedFood = food,
                                    estimatedAmountGramsOrMl = grams,
                                    confidence = 1.0f,
                                    zoneLabel = "Ajouté",
                                    alternativeMatches = emptyList(),
                                    isSelected = true
                                )
                            )
                            extraSearchQuery = ""
                        },
                        onConfirmAddAll = {
                            val selected = editableItems
                                .filter { it.isSelected && it.estimatedAmountGramsOrMl > 0.0 }
                                .map { it.matchedFood to it.estimatedAmountGramsOrMl }
                            if (selected.isNotEmpty()) {
                                onConfirmItems(selected, selectedSlot)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    swapTargetTempId?.let { targetId ->
        val idx = editableItems.indexOfFirst { it.tempId == targetId }
        if (idx >= 0) {
            val targetItem = editableItems[idx]
            SwapDetectedFoodDialog(
                currentItem = targetItem,
                allFoods = allFoods,
                onSelectReplacement = { replacement ->
                    editableItems[idx] = targetItem.copy(
                        matchedFood = replacement,
                        estimatedAmountGramsOrMl = replacement.defaultServingAmount.coerceIn(20.0, 400.0)
                    )
                    swapTargetTempId = null
                },
                onDismiss = { swapTargetTempId = null }
            )
        } else {
            swapTargetTempId = null
        }
    }

    if (showAiKeyDialog) {
        GeminiVisionKeyDialog(
            hasExistingKey = hasGeminiKey,
            onSave = { key ->
                onSaveGeminiKey(key)
                showAiKeyDialog = false
                capturedBitmap?.let(onAnalyzeBitmap)
            },
            onDismiss = { showAiKeyDialog = false }
        )
    }
}

@Composable
private fun MealCameraCaptureBody(
    hasCameraPermission: Boolean,
    permissionRequestedOnce: Boolean,
    captureError: String?,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickFromGallery: () -> Unit,
    onPhotoCaptured: (Bitmap) -> Unit,
    onCaptureError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var isTakingPhoto by remember { mutableStateOf(false) }
    val captureExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() }
            captureExecutor.shutdown()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (hasCameraPermission) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.Black)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                        }.also { previewView ->
                            val providerFuture = ProcessCameraProvider.getInstance(ctx)
                            providerFuture.addListener(
                                {
                                    val provider = runCatching { providerFuture.get() }.getOrNull() ?: return@addListener
                                    val preview = Preview.Builder().build().apply {
                                        surfaceProvider = previewView.surfaceProvider
                                    }
                                    val cap = ImageCapture.Builder()
                                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                        .build()
                                    imageCapture = cap
                                    runCatching {
                                        provider.unbindAll()
                                        boundCamera = provider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            cap
                                        )
                                    }
                                },
                                ContextCompat.getMainExecutor(ctx)
                            )
                        }
                    }
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.62f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(14.dp)
                ) {
                    Text(
                        text = "Cadrez toute votre assiette bien éclairée",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                if (boundCamera?.cameraInfo?.hasFlashUnit() == true) {
                    IconButton(
                        onClick = {
                            torchEnabled = !torchEnabled
                            boundCamera?.cameraControl?.enableTorch(torchEnabled)
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.52f))
                    ) {
                        Icon(
                            imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                            contentDescription = "Flash",
                            tint = if (torchEnabled) PulseOrange else Color.White
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoCamera,
                    contentDescription = null,
                    tint = PulseOrange,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text("Caméra pour scanner l'assiette", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Autorisez la caméra pour photographier votre assiette, ou choisissez une photo depuis votre galerie.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(onClick = onRequestPermission) {
                    Text("Autoriser la caméra")
                }
                if (permissionRequestedOnce) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = onOpenSettings) {
                        Text("Ouvrir les paramètres")
                    }
                }
            }
        }

        captureError?.let { err ->
            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onPickFromGallery,
                modifier = Modifier.heightIn(min = 50.dp)
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Galerie")
            }
            Button(
                enabled = hasCameraPermission && imageCapture != null && !isTakingPhoto,
                onClick = {
                    val cap = imageCapture ?: return@Button
                    isTakingPhoto = true
                    cap.takePicture(
                        captureExecutor,
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                val bmp = imageProxyToRotatedBitmap(image)
                                image.close()
                                ContextCompat.getMainExecutor(context).execute {
                                    isTakingPhoto = false
                                    if (bmp != null) {
                                        onPhotoCaptured(bmp)
                                    } else {
                                        onCaptureError("Capture impossible, réessayez.")
                                    }
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                ContextCompat.getMainExecutor(context).execute {
                                    isTakingPhoto = false
                                    onCaptureError("Erreur capture photo (${exception.message ?: "caméra"})")
                                }
                            }
                        }
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
                    .semantics(mergeDescendants = true) {}
            ) {
                if (isTakingPhoto) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Analyser l'assiette")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MealDetectionReviewBody(
    bitmap: Bitmap,
    isAnalyzing: Boolean,
    analysisResult: MealPhotoAnalysisResult?,
    editableItems: List<DetectedMealItem>,
    allFoods: List<FoodItem>,
    targets: DailyTargets,
    selectedSlot: MealSlot,
    extraSearchQuery: String,
    onExtraSearchChange: (String) -> Unit,
    onSelectSlot: (MealSlot) -> Unit,
    onRetake: () -> Unit,
    onPickGallery: () -> Unit,
    onToggleItem: (Int) -> Unit,
    onUpdateAmount: (Int, Double) -> Unit,
    onRequestSwap: (DetectedMealItem) -> Unit,
    onAddExtraFood: (FoodItem) -> Unit,
    onConfirmAddAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var extraMatches by remember { mutableStateOf<List<FoodItem>>(emptyList()) }
    LaunchedEffect(extraSearchQuery, allFoods) {
        extraMatches = if (extraSearchQuery.trim().length >= 2) {
            withContext(Dispatchers.Default) {
                FoodSearchMatcher.filterAndRank(allFoods, extraSearchQuery, maxResults = 6)
            }
        } else {
            emptyList()
        }
    }

    val summary = MealPhotoFoodMatcher.computePlateNutritionSummary(editableItems, targets)
    val selectedCount = summary.selectedCount
    val selectedTotalKcal = summary.totals.kcal.roundToInt()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Photo du repas",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = when {
                            isAnalyzing -> "Analyse nutritionnelle de l'assiette..."
                            analysisResult?.usedAiVision == true -> "Vision IA · ${editableItems.size} aliment(s)"
                            analysisResult?.usedNeuralFoodModel == true -> "IA 2 024 plats · ${editableItems.size} aliment(s)"
                            else -> "Détection locale · ${editableItems.size} aliment(s)"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (analysisResult?.usedAiVision == true) ProteinEmerald else PulseOrange
                    )
                    if (!analysisResult?.dishSummary.isNullOrBlank()) {
                        Text(
                            text = analysisResult?.dishSummary.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (analysisResult != null && analysisResult.rawLabelsDebug.isNotEmpty()) {
                        Text(
                            text = "Indices : ${analysisResult.rawLabelsDebug.take(4).joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = onRetake,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reprendre")
                        }
                        TextButton(
                            onClick = onPickGallery,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Autre photo")
                        }
                    }
                }
            }
        }

        if (isAnalyzing) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = PulseOrange)
                    Text(
                        text = "Calcul des portions, macronutriments et micronutriments...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                if (selectedCount > 0) {
                    item(key = "plate_nutrition_recap") {
                        PlateNutritionRecapCard(summary = summary)
                    }
                }

                if (editableItems.isEmpty()) {
                    item(key = "empty_detection") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Aucun aliment reconnu automatiquement",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Ajoutez les aliments ci-dessous par recherche rapide ou activez le Boost IA gratuit (Gemini) pour une analyse complète macros + micronutriments.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                items(editableItems.indices.toList(), key = { editableItems[it].tempId }) { idx ->
                    val item = editableItems[idx]
                    DetectedMealItemCard(
                        item = item,
                        onToggle = { onToggleItem(idx) },
                        onUpdateAmount = { grams -> onUpdateAmount(idx, grams) },
                        onSwapClick = { onRequestSwap(item) }
                    )
                }

                item(key = "quick_boost_add") {
                    QuickPlateBoostRow(allFoods = allFoods, onAddFood = onAddExtraFood)
                }

                item(key = "add_extra_food") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = extraSearchQuery,
                                onValueChange = onExtraSearchChange,
                                label = { Text("+ Ajouter un aliment de l'assiette") },
                                placeholder = { Text("Ex: Riz, sauce, escalope, coca...") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = if (extraSearchQuery.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { onExtraSearchChange("") }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Effacer")
                                        }
                                    }
                                } else null,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            extraMatches.forEach { food ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onAddExtraFood(food) }
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(food.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${food.per100.kcal.roundToInt()} kcal/100g · ${food.defaultServingName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(Icons.Rounded.Add, contentDescription = "Ajouter", tint = PulseOrange)
                                }
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider()
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MealSlot.entries.forEach { slot ->
                FilterChip(
                    selected = selectedSlot == slot,
                    onClick = { onSelectSlot(slot) },
                    label = { Text(slot.labelFr) }
                )
            }
        }

        Button(
            enabled = !isAnalyzing && selectedCount > 0,
            onClick = onConfirmAddAll,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
                .heightIn(min = 52.dp)
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Ajouter $selectedCount aliment(s) (+$selectedTotalKcal kcal)")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetectedMealItemCard(
    item: DetectedMealItem,
    onToggle: () -> Unit,
    onUpdateAmount: (Double) -> Unit,
    onSwapClick: () -> Unit
) {
    val computed = NutritionCalculator.computeFoodNutrition(item.matchedFood, item.estimatedAmountGramsOrMl)
    val unitLabel = if (item.matchedFood.isLiquid) "ml" else "g"
    var amountText by remember(item.tempId, item.estimatedAmountGramsOrMl) {
        mutableStateOf(NumberFormatters.formatClean(item.estimatedAmountGramsOrMl))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (item.isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (item.isSelected) PulseOrange.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = item.isSelected, onCheckedChange = { onToggle() })
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.matchedFood.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            if (item.zoneLabel.isNotBlank()) append("${item.zoneLabel} · ")
                            append("Détecté : ${item.detectedLabelFr}")
                            if (item.preparationNote.isNotBlank()) append(" (${item.preparationNote})")
                            if (item.matchedFood.brand.isNotBlank() && item.preparationNote.isBlank()) {
                                append(" · ${item.matchedFood.brand}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${computed.kcal.roundToInt()} kcal · P ${NumberFormatters.formatClean(computed.proteinG)}g · " +
                            "G ${NumberFormatters.formatClean(computed.carbsG)}g · L ${NumberFormatters.formatClean(computed.fatsG)}g",
                        style = MaterialTheme.typography.labelMedium,
                        color = PulseOrange,
                        fontWeight = FontWeight.SemiBold
                    )
                    val microLine = buildItemMicroSummary(computed)
                    if (microLine.isNotBlank()) {
                        Text(
                            text = microLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = MicroTeal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TextButton(
                    onClick = onSwapClick,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = "Changer d'aliment", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text("Changer")
                }
            }

            if (item.isSelected) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = { onUpdateAmount(item.estimatedAmountGramsOrMl - 25.0) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("-25$unitLabel")
                    }
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { txt ->
                            amountText = txt
                            txt.replace(',', '.').toDoubleOrNull()?.let { v ->
                                if (v > 0.0) onUpdateAmount(v)
                            }
                        },
                        label = { Text("Qté ($unitLabel)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = { onUpdateAmount(item.estimatedAmountGramsOrMl + 25.0) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("+25$unitLabel")
                    }
                }
            }
        }
    }
}

@Composable
private fun SwapDetectedFoodDialog(
    currentItem: DetectedMealItem,
    allFoods: List<FoodItem>,
    onSelectReplacement: (FoodItem) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var list by remember(currentItem) { mutableStateOf(currentItem.alternativeMatches) }
    LaunchedEffect(query, currentItem, allFoods) {
        list = withContext(Dispatchers.Default) {
            if (query.trim().length >= 2) {
                FoodSearchMatcher.filterAndRank(allFoods, query, maxResults = 12)
            } else {
                currentItem.alternativeMatches.ifEmpty {
                    FoodSearchMatcher.filterAndRank(allFoods, currentItem.detectedLabelFr, maxResults = 10)
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choisir l'aliment exact") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Rechercher (marque, variété...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(list, key = { "${it.id}_${it.name}" }) { food ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectReplacement(food) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(food.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${food.brand.ifBlank { food.category.labelFr }} · ${food.per100.kcal.roundToInt()} kcal/100g",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fermer") }
        }
    )
}

@Composable
private fun GeminiVisionKeyDialog(
    hasExistingKey: Boolean,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var apiKey by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Boost Vision IA (optionnel)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "L'IA embarquée (2 024 plats + ML Kit) fonctionne déjà 100 % hors ligne. Pour une estimation ultra-précise des plats composés, sauces cachées et micronutriments, saisissez votre clé gratuite Google AI Studio (Gemini Flash), stockée chiffrée uniquement sur votre téléphone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text(if (hasExistingKey) "Nouvelle clé Gemini (vide pour effacer)" else "Clé API Gemini (AIza...)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(apiKey) }) {
                Text(if (apiKey.isBlank() && hasExistingKey) "Supprimer" else "Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlateNutritionRecapCard(summary: PlateNutritionSummary) {
    val t = summary.totals
    val p = summary.percentages
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, PulseOrange.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bilan complet de l'assiette",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = PulseOrange.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "${t.kcal.roundToInt()} kcal (${p.kcalPct.roundToInt()} %)",
                        style = MaterialTheme.typography.labelMedium,
                        color = PulseOrange,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlateMacroPill(
                    label = "Protéines",
                    valueText = "${NumberFormatters.formatClean(t.proteinG)} g",
                    pct = p.proteinPct.roundToInt(),
                    accent = ProteinEmerald,
                    modifier = Modifier.weight(1f)
                )
                PlateMacroPill(
                    label = "Glucides",
                    valueText = "${NumberFormatters.formatClean(t.carbsG)} g",
                    pct = p.carbsPct.roundToInt(),
                    accent = CarbsViolet,
                    modifier = Modifier.weight(1f)
                )
                PlateMacroPill(
                    label = "Lipides",
                    valueText = "${NumberFormatters.formatClean(t.fatsG)} g",
                    pct = p.fatsPct.roundToInt(),
                    accent = FatsAmber,
                    modifier = Modifier.weight(1f)
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Fibres ${NumberFormatters.formatClean(t.fiberG)} g (${p.fiberPct.roundToInt()} %)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("·", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = "Sucres ${NumberFormatters.formatClean(t.sugarsG)} g",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("·", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = "Saturés ${NumberFormatters.formatClean(t.saturatedFatsG)} g",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("·", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = "Sel ${NumberFormatters.formatClean(t.saltG)} g",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "Micronutriments clés (% objectif jour)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PlateMicroTile("Calcium", "${t.calciumMg.roundToInt()} mg", p.calciumPct.roundToInt(), Modifier.weight(1f))
                PlateMicroTile("Fer", "${NumberFormatters.formatClean(t.ironMg)} mg", p.ironPct.roundToInt(), Modifier.weight(1f))
                PlateMicroTile("Vit. C", "${t.vitaminCMg.roundToInt()} mg", p.vitaminCPct.roundToInt(), Modifier.weight(1f))
                PlateMicroTile("Potass.", "${t.potassiumMg.roundToInt()} mg", p.potassiumPct.roundToInt(), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PlateMacroPill(
    label: String,
    valueText: String,
    pct: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.11f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1)
            Text(valueText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text("$pct % AJR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlateMicroTile(
    label: String,
    valueText: String,
    pct: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MicroTeal.copy(alpha = 0.09f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MicroTeal, maxLines = 1)
            Text(valueText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text("$pct %", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickPlateBoostRow(
    allFoods: List<FoodItem>,
    onAddFood: (FoodItem) -> Unit
) {
    val boosts = listOf(
        Triple("Huile d'olive (10 g)", "huile d olive", 10.0),
        Triple("Beurre (10 g)", "beurre", 10.0),
        Triple("Pain / Baguette (45 g)", "baguette", 45.0),
        Triple("Eau (250 ml)", "eau", 250.0)
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Ajouts rapides (cuisson / accompagnement)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            boosts.forEach { (chipLabel, query, gramsOrMl) ->
                val isWater = query == "eau"
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = (if (isWater) WaterCyan else PulseOrange).copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, (if (isWater) WaterCyan else PulseOrange).copy(alpha = 0.25f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .clickable {
                            val food = resolveQuickBoostFood(allFoods, query, chipLabel, gramsOrMl, isWater)
                            onAddFood(food)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            tint = if (isWater) WaterCyan else PulseOrange,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = chipLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

private fun resolveQuickBoostFood(
    allFoods: List<FoodItem>,
    query: String,
    chipLabel: String,
    defaultGramsOrMl: Double,
    isWater: Boolean
): FoodItem {
    val hit = FoodSearchMatcher.filterAndRank(allFoods, query, maxResults = 3).firstOrNull()
    if (hit != null) {
        return hit.copy(defaultServingAmount = defaultGramsOrMl)
    }
    return when (query) {
        "huile d olive" -> FoodItem(
            externalKey = "quick_olive_oil",
            name = "Huile d'olive vierge",
            brand = "Cuisson / Assaisonnement",
            category = FoodCategory.LIPIDE_OLEAGINEUX,
            defaultServingName = "1 c.à.s (10 g)",
            defaultServingAmount = 10.0,
            per100 = NutritionPer100(kcal = 884.0, fatsG = 100.0, saturatedFatsG = 14.0),
            source = FoodSource.CUSTOM
        )
        "beurre" -> FoodItem(
            externalKey = "quick_butter",
            name = "Beurre doux",
            brand = "Cuisson / Tartine",
            category = FoodCategory.LIPIDE_OLEAGINEUX,
            defaultServingName = "1 noisette (10 g)",
            defaultServingAmount = 10.0,
            per100 = NutritionPer100(kcal = 717.0, fatsG = 81.0, saturatedFatsG = 51.0, calciumMg = 24.0),
            source = FoodSource.CUSTOM
        )
        "baguette" -> FoodItem(
            externalKey = "quick_bread",
            name = "Pain baguette",
            brand = "Accompagnement",
            category = FoodCategory.FECULENT,
            defaultServingName = "1 morceau (45 g)",
            defaultServingAmount = 45.0,
            per100 = NutritionPer100(kcal = 274.0, proteinG = 9.0, carbsG = 56.0, fiberG = 3.2, saltG = 1.4, potassiumMg = 140.0),
            source = FoodSource.CUSTOM
        )
        else -> FoodItem(
            externalKey = "quick_water",
            name = "Eau du robinet",
            category = FoodCategory.BOISSON,
            isLiquid = true,
            defaultServingName = "1 verre (250 ml)",
            defaultServingAmount = 250.0,
            hydrationContributionFactor = if (isWater) 1.0 else 0.0,
            per100 = NutritionPer100(calciumMg = 8.0),
            source = FoodSource.CUSTOM
        )
    }.let {
        if (it.name.isBlank()) it.copy(name = chipLabel, defaultServingAmount = defaultGramsOrMl) else it
    }
}

private fun buildItemMicroSummary(computed: NutritionTotals): String {
    val parts = buildList {
        if (computed.fiberG >= 0.3) add("Fibres ${NumberFormatters.formatClean(computed.fiberG)}g")
        if (computed.calciumMg >= 5.0) add("Ca ${computed.calciumMg.roundToInt()}mg")
        if (computed.ironMg >= 0.15) add("Fe ${NumberFormatters.formatClean(computed.ironMg)}mg")
        if (computed.vitaminCMg >= 1.5) add("Vit C ${computed.vitaminCMg.roundToInt()}mg")
        if (computed.potassiumMg >= 25.0) add("K ${computed.potassiumMg.roundToInt()}mg")
    }
    return parts.joinToString(" · ")
}

private fun decodeUriBitmap(context: Context, uri: Uri): Bitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val maxEdge = maxOf(info.size.width, info.size.height)
            if (maxEdge > 1280) {
                val scale = 1280f / maxEdge.toFloat()
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1)
                )
            }
        }
    } else {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            BitmapFactory.decodeStream(stream, null, opts)
        }
    }
}.getOrNull()

private fun imageProxyToRotatedBitmap(image: ImageProxy): Bitmap? = runCatching {
    val buffer = image.planes[0].buffer
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
    val rot = image.imageInfo.rotationDegrees
    if (rot == 0) return@runCatching raw
    val matrix = Matrix().apply { postRotate(rot.toFloat()) }
    Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
        if (it !== raw && !raw.isRecycled) raw.recycle()
    }
}.getOrNull()
