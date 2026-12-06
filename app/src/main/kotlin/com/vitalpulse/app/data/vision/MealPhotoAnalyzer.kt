package com.vitalpulse.app.data.vision

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.util.Base64
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.objects.DetectedObject
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.vitalpulse.app.data.local.SecureUpdaterConfigStore
import com.vitalpulse.app.domain.calculator.DetectedMealItem
import com.vitalpulse.app.domain.calculator.FoodSearchMatcher
import com.vitalpulse.app.domain.calculator.MealPhotoFoodMatcher
import com.vitalpulse.app.domain.calculator.PlateColorHint
import com.vitalpulse.app.domain.calculator.RawFoodCue
import com.vitalpulse.app.domain.model.FoodItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min

data class MealPhotoAnalysisResult(
    val items: List<DetectedMealItem>,
    val rawLabelsDebug: List<String>,
    val usedAiVision: Boolean,
    val detectedBoxesCount: Int,
    val ocrSnippet: String? = null
)

private data class PlateCropSpec(
    val rect: Rect,
    val zoneLabel: String
)

@Singleton
class MealPhotoAnalyzer @Inject constructor(
    @Named("standardClient") private val httpClient: OkHttpClient,
    private val json: Json,
    private val configStore: SecureUpdaterConfigStore
) {

    suspend fun analyzeMealBitmap(
        bitmap: Bitmap,
        allFoods: List<FoodItem>
    ): MealPhotoAnalysisResult = withContext(Dispatchers.Default) {
        val workingBitmap = downscaleBitmapIfNeeded(bitmap, maxEdgePx = 960)
        try {
            val geminiKey = configStore.getGeminiApiKey()
            if (geminiKey.isNotBlank()) {
                val aiCues = runCatching {
                    withContext(Dispatchers.IO) { queryGeminiVisionPlate(workingBitmap, geminiKey) }
                }.getOrDefault(emptyList())
                if (aiCues.isNotEmpty()) {
                    val matched = MealPhotoFoodMatcher.matchCuesToFoods(aiCues, allFoods)
                    if (matched.isNotEmpty()) {
                        return@withContext MealPhotoAnalysisResult(
                            items = matched,
                            rawLabelsDebug = aiCues.map { "${it.rawLabel} (${it.suggestedGramsOrMl?.toInt() ?: "?"}g)" },
                            usedAiVision = true,
                            detectedBoxesCount = matched.size
                        )
                    }
                }
            }

            analyzeWithOnDeviceMlKit(workingBitmap, allFoods)
        } finally {
            if (workingBitmap !== bitmap && !workingBitmap.isRecycled) {
                workingBitmap.recycle()
            }
        }
    }

    private suspend fun analyzeWithOnDeviceMlKit(
        bitmap: Bitmap,
        allFoods: List<FoodItem>
    ): MealPhotoAnalysisResult {
        val objectDetector = ObjectDetection.getClient(
            ObjectDetectorOptions.Builder()
                .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
                .enableMultipleObjects()
                .enableClassification()
                .build()
        )
        val imageLabeler = ImageLabeling.getClient(
            ImageLabelerOptions.Builder()
                .setConfidenceThreshold(0.42f)
                .build()
        )
        val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

        return try {
            val fullInput = InputImage.fromBitmap(bitmap, 0)
            val detectedObjects = runCatching { objectDetector.process(fullInput).awaitTask() }
                .getOrDefault(emptyList())
            val fullLabels = runCatching { imageLabeler.process(fullInput).awaitTask() }
                .getOrDefault(emptyList())
            val ocrText = runCatching { textRecognizer.process(fullInput).awaitTask().text }
                .getOrDefault("")

            val cues = mutableListOf<RawFoodCue>()
            val fullColorHint = estimateDominantPlateColor(bitmap)
            fullLabels.forEach { label ->
                cues += RawFoodCue(
                    rawLabel = label.text,
                    confidence = label.confidence,
                    zoneHint = "Assiette",
                    colorHint = fullColorHint
                )
            }

            val crops = buildPlateCropSpecs(bitmap.width, bitmap.height, detectedObjects)
            for (spec in crops) {
                if (spec.rect.width() < 48 || spec.rect.height() < 48) continue
                val cropBmp = Bitmap.createBitmap(
                    bitmap,
                    spec.rect.left,
                    spec.rect.top,
                    spec.rect.width(),
                    spec.rect.height()
                )
                try {
                    val cropColor = estimateDominantPlateColor(cropBmp)
                    val cropLabels = runCatching {
                        imageLabeler.process(InputImage.fromBitmap(cropBmp, 0)).awaitTask()
                    }.getOrDefault(emptyList())
                    cropLabels.forEach { label ->
                        cues += RawFoodCue(
                            rawLabel = label.text,
                            confidence = (label.confidence + 0.05f).coerceAtMost(0.99f),
                            zoneHint = spec.zoneLabel,
                            colorHint = cropColor
                        )
                    }
                } finally {
                    cropBmp.recycle()
                }
            }

            val ocrLines = extractMeaningfulOcrTokens(ocrText)
            ocrLines.forEach { token ->
                cues += RawFoodCue(rawLabel = token, confidence = 0.65f, zoneHint = "Étiquette")
            }

            val matched = MealPhotoFoodMatcher.matchCuesToFoods(cues, allFoods)
            val debugLabels = cues
                .distinctBy { it.rawLabel.lowercase() }
                .take(8)
                .map { it.rawLabel }

            MealPhotoAnalysisResult(
                items = matched,
                rawLabelsDebug = debugLabels,
                usedAiVision = false,
                detectedBoxesCount = detectedObjects.size,
                ocrSnippet = ocrText.trim().takeIf { it.length >= 3 }?.take(80)
            )
        } finally {
            runCatching { objectDetector.close() }
            runCatching { imageLabeler.close() }
            runCatching { textRecognizer.close() }
        }
    }

    private fun buildPlateCropSpecs(
        width: Int,
        height: Int,
        detectedObjects: List<DetectedObject>
    ): List<PlateCropSpec> {
        if (detectedObjects.size >= 2) {
            return detectedObjects.take(5).mapIndexed { idx, obj ->
                val b = obj.boundingBox
                val pad = 16
                val rect = Rect(
                    max(0, b.left - pad),
                    max(0, b.top - pad),
                    min(width, b.right + pad),
                    min(height, b.bottom + pad)
                )
                PlateCropSpec(rect, "Zone ${idx + 1}")
            }
        }
        val midX = width / 2
        val midY = height / 2
        val overlapX = (width * 0.08f).toInt()
        val overlapY = (height * 0.08f).toInt()
        return listOf(
            PlateCropSpec(Rect(0, 0, min(width, midX + overlapX), min(height, midY + overlapY)), "Haut gauche"),
            PlateCropSpec(Rect(max(0, midX - overlapX), 0, width, min(height, midY + overlapY)), "Haut droit"),
            PlateCropSpec(Rect(0, max(0, midY - overlapY), min(width, midX + overlapX), height), "Bas gauche"),
            PlateCropSpec(Rect(max(0, midX - overlapX), max(0, midY - overlapY), width, height), "Bas droit")
        )
    }

    private fun queryGeminiVisionPlate(bitmap: Bitmap, apiKey: String): List<RawFoodCue> {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos)
        val b64Image = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)

        val promptText = "Analyse cette photo de repas ou d'assiette. Identifie TOUS les aliments, " +
            "accompagnements, sauces et boissons visibles avec leur nom français simple, le poids " +
            "estimé en grammes (ou ml pour les liquides), le niveau de confiance (0.1..1.0) et la zone. " +
            "Réponds UNIQUEMENT par un tableau JSON valide : " +
            "[{\"name_fr\":\"...\",\"grams\":150,\"confidence\":0.95,\"zone\":\"centre\"}]"

        val payload = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", promptText) })
                        add(buildJsonObject {
                            put("inline_data", buildJsonObject {
                                put("mime_type", "image/jpeg")
                                put("data", b64Image)
                            })
                        })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("temperature", 0.2)
                put("maxOutputTokens", 1024)
            })
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
        val req = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        return httpClient.newCall(req).execute().use { resp ->
            val rawBody = if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
            val textPart = extractGeminiTextPart(rawBody)
            if (textPart != null) MealPhotoFoodMatcher.parseGeminiPlateJson(textPart) else emptyList()
        }
    }

    private fun extractGeminiTextPart(rawBody: String): String? {
        if (rawBody.isBlank()) return null
        val root = runCatching { json.parseToJsonElement(rawBody).jsonObject }.getOrNull()
        val firstCandidate = (root?.get("candidates") as? JsonArray)?.firstOrNull() as? JsonObject
        val contentObj = firstCandidate?.get("content") as? JsonObject
        val parts = contentObj?.get("parts") as? JsonArray
        return parts?.firstNotNullOfOrNull { (it as? JsonObject)?.get("text")?.jsonPrimitive?.content }
    }

    private fun extractMeaningfulOcrTokens(rawText: String): List<String> {
        if (rawText.isBlank()) return emptyList()
        return rawText
            .lineSequence()
            .map { FoodSearchMatcher.normalize(it) }
            .filter { line -> line.length in 4..28 && line.any(Char::isLetter) }
            .distinct()
            .take(4)
            .toList()
    }

    private fun downscaleBitmapIfNeeded(source: Bitmap, maxEdgePx: Int): Bitmap {
        val maxEdge = max(source.width, source.height)
        if (maxEdge <= maxEdgePx) return source
        val scale = maxEdgePx.toFloat() / maxEdge.toFloat()
        val dstW = (source.width * scale).toInt().coerceAtLeast(1)
        val dstH = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, dstW, dstH, true)
    }

    private fun estimateDominantPlateColor(bitmap: Bitmap): PlateColorHint {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 8 || h < 8) return PlateColorHint.GOLDEN
        var greenHits = 0
        var redHits = 0
        var goldenHits = 0
        var whiteHits = 0
        var brownHits = 0
        val stepX = max(1, w / 10)
        val stepY = max(1, h / 10)
        var x = stepX / 2
        while (x < w) {
            var y = stepY / 2
            while (y < h) {
                val px = bitmap.getPixel(x, y)
                val r = Color.red(px)
                val g = Color.green(px)
                val b = Color.blue(px)
                when {
                    r > 205 && g > 200 && b > 195 -> whiteHits++
                    g > r + 15 && g > b + 15 -> greenHits++
                    r > g + 35 && r > b + 35 -> redHits++
                    r > 155 && g in 110..205 && b < 110 -> goldenHits++
                    r in 65..150 && g in 40..115 && b < 90 -> brownHits++
                }
                y += stepY
            }
            x += stepX
        }
        val ranked = listOf(
            PlateColorHint.GREEN to greenHits,
            PlateColorHint.RED to redHits,
            PlateColorHint.GOLDEN to goldenHits,
            PlateColorHint.BROWN to brownHits,
            PlateColorHint.CREAMY to whiteHits
        )
        return ranked.maxByOrNull { it.second }?.takeIf { it.second > 4 }?.first ?: PlateColorHint.GOLDEN
    }
}

private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener { error ->
        if (cont.isActive) cont.resumeWithException(error)
    }
}
