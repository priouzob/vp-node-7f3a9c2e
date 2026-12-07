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
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class MealPhotoAnalysisResult(
    val items: List<DetectedMealItem>,
    val rawLabelsDebug: List<String>,
    val usedAiVision: Boolean,
    val usedNeuralFoodModel: Boolean = false,
    val detectedBoxesCount: Int,
    val dishSummary: String? = null,
    val ocrSnippet: String? = null
)

private data class PlateCropSpec(
    val rect: Rect,
    val zoneLabel: String
)

private data class GeminiPlatePayload(
    val dishSummary: String?,
    val cues: List<RawFoodCue>
)

@Singleton
class MealPhotoAnalyzer @Inject constructor(
    @Named("standardClient") private val httpClient: OkHttpClient,
    private val json: Json,
    private val configStore: SecureUpdaterConfigStore,
    private val foodClassifier: OnDeviceFoodClassifier
) {

    suspend fun analyzeMealBitmap(
        bitmap: Bitmap,
        allFoods: List<FoodItem>
    ): MealPhotoAnalysisResult = withContext(Dispatchers.Default) {
        val workingBitmap = downscaleBitmapIfNeeded(bitmap, maxEdgePx = 1152)
        try {
            val geminiKey = configStore.getGeminiApiKey()
            if (geminiKey.isNotBlank()) {
                val aiPayload = runCatching {
                    withContext(Dispatchers.IO) { queryGeminiVisionPlate(workingBitmap, geminiKey) }
                }.getOrNull()
                if (aiPayload != null && aiPayload.cues.isNotEmpty()) {
                    val matched = MealPhotoFoodMatcher.matchCuesToFoods(aiPayload.cues, allFoods)
                    if (matched.isNotEmpty()) {
                        return@withContext MealPhotoAnalysisResult(
                            items = matched,
                            rawLabelsDebug = aiPayload.cues.map {
                                "${it.rawLabel} (${it.suggestedGramsOrMl?.toInt() ?: "?"}g)"
                            },
                            usedAiVision = true,
                            detectedBoxesCount = matched.size,
                            dishSummary = aiPayload.dishSummary
                        )
                    }
                }
            }

            analyzeWithOnDeviceVision(workingBitmap, allFoods)
        } finally {
            if (workingBitmap !== bitmap && !workingBitmap.isRecycled) {
                workingBitmap.recycle()
            }
        }
    }

    private suspend fun analyzeWithOnDeviceVision(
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
                .setConfidenceThreshold(0.38f)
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
            var neuralHitsCount = 0

            val fullNeuralPredictions = runCatching {
                foodClassifier.classify(bitmap, topK = 5, minConfidence = 0.08f)
            }.getOrDefault(emptyList())
            fullNeuralPredictions.forEach { pred ->
                neuralHitsCount++
                cues += RawFoodCue(
                    rawLabel = pred.rawLabel,
                    confidence = (pred.confidence * 1.25f).coerceIn(0.45f, 0.96f),
                    zoneHint = "Assiette",
                    colorHint = fullColorHint
                )
            }

            fullLabels.forEach { label ->
                cues += RawFoodCue(
                    rawLabel = label.text,
                    confidence = (label.confidence * 0.85f).coerceIn(0.25f, 0.88f),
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
                    val cropNeural = runCatching {
                        foodClassifier.classify(cropBmp, topK = 3, minConfidence = 0.12f)
                    }.getOrDefault(emptyList())
                    cropNeural.forEach { pred ->
                        neuralHitsCount++
                        cues += RawFoodCue(
                            rawLabel = pred.rawLabel,
                            confidence = (pred.confidence * 1.30f).coerceIn(0.50f, 0.98f),
                            zoneHint = spec.zoneLabel,
                            colorHint = cropColor
                        )
                    }

                    val cropLabels = runCatching {
                        imageLabeler.process(InputImage.fromBitmap(cropBmp, 0)).awaitTask()
                    }.getOrDefault(emptyList())
                    cropLabels.forEach { label ->
                        cues += RawFoodCue(
                            rawLabel = label.text,
                            confidence = (label.confidence * 0.90f).coerceAtMost(0.92f),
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
                cues += RawFoodCue(rawLabel = token, confidence = 0.68f, zoneHint = "Étiquette")
            }

            val matched = MealPhotoFoodMatcher.matchCuesToFoods(cues, allFoods, maxItems = 10)
            val debugLabels = cues
                .sortedByDescending { it.confidence }
                .distinctBy { it.rawLabel.lowercase() }
                .take(10)
                .map { "${it.rawLabel} (${(it.confidence * 100).toInt()}%)" }

            val summary = if (matched.isNotEmpty()) {
                val engine = if (neuralHitsCount > 0) "IA locale 2 024 plats + zones" else "Analyse multi-zones"
                "$engine · ${matched.size} élément(s) estimé(s)"
            } else {
                null
            }

            MealPhotoAnalysisResult(
                items = matched,
                rawLabelsDebug = debugLabels,
                usedAiVision = false,
                usedNeuralFoodModel = neuralHitsCount > 0,
                detectedBoxesCount = detectedObjects.size,
                dishSummary = summary,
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
        val specs = mutableListOf<PlateCropSpec>()
        val centerMarginX = (width * 0.20f).toInt()
        val centerMarginY = (height * 0.20f).toInt()
        specs += PlateCropSpec(
            rect = Rect(
                centerMarginX,
                centerMarginY,
                max(centerMarginX + 48, width - centerMarginX),
                max(centerMarginY + 48, height - centerMarginY)
            ),
            zoneLabel = "Centre"
        )

        if (detectedObjects.size >= 2) {
            detectedObjects.take(4).forEachIndexed { idx, obj ->
                val b = obj.boundingBox
                val pad = 16
                specs += PlateCropSpec(
                    rect = Rect(
                        max(0, b.left - pad),
                        max(0, b.top - pad),
                        min(width, b.right + pad),
                        min(height, b.bottom + pad)
                    ),
                    zoneLabel = "Zone ${idx + 1}"
                )
            }
            return specs
        }

        val midX = width / 2
        val midY = height / 2
        val overlapX = (width * 0.08f).toInt()
        val overlapY = (height * 0.08f).toInt()
        specs += listOf(
            PlateCropSpec(Rect(0, 0, min(width, midX + overlapX), min(height, midY + overlapY)), "Haut gauche"),
            PlateCropSpec(Rect(max(0, midX - overlapX), 0, width, min(height, midY + overlapY)), "Haut droit"),
            PlateCropSpec(Rect(0, max(0, midY - overlapY), min(width, midX + overlapX), height), "Bas gauche"),
            PlateCropSpec(Rect(max(0, midX - overlapX), max(0, midY - overlapY), width, height), "Bas droit")
        )
        return specs
    }

    private fun queryGeminiVisionPlate(bitmap: Bitmap, apiKey: String): GeminiPlatePayload {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 86, baos)
        val b64Image = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)

        val promptText = """
            Tu es un nutritionniste expert. Analyse cette photo d'assiette ou de repas avec grande précision.
            1. Identifie TOUS les aliments visibles, garnitures, fromages râpés/fondus, sauces, boissons, pains ET matières grasses probables de cuisson (ex: huile d'olive, beurre si aspect brillant/poêlé).
            2. Estime le poids réaliste en grammes (ou ml si boisson) en prenant une assiette standard (26 cm) / verre (25 cl) comme repère visuel.
            3. Pour CHAQUE élément, estime les valeurs nutritionnelles réelles pour 100 g (ou 100 ml) selon les tables CIQUAL : kcal, protéines, glucides, sucres, lipides, acides gras saturés, fibres, sel, calcium (mg), fer (mg), vitamine C (mg), potassium (mg).
            Réponds uniquement en JSON valide :
            {"dish_summary":"résumé court du repas en français","items":[{"name_fr":"Blanc de poulet grillé","grams":160,"confidence":0.95,"zone":"centre","category":"viande","is_liquid":false,"note":"grillé","kcal_100g":148,"protein_100g":27.0,"carbs_100g":0.0,"sugars_100g":0.0,"fats_100g":4.2,"sat_fat_100g":1.2,"fiber_100g":0.0,"salt_100g":0.18,"calcium_mg_100g":12.0,"iron_mg_100g":0.9,"vit_c_mg_100g":0.0,"potassium_mg_100g":320.0}]}
        """.trimIndent()

        val payload = buildJsonObject {
            put(
                "contents",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put(
                                "parts",
                                buildJsonArray {
                                    add(buildJsonObject { put("text", promptText) })
                                    add(
                                        buildJsonObject {
                                            put(
                                                "inline_data",
                                                buildJsonObject {
                                                    put("mime_type", "image/jpeg")
                                                    put("data", b64Image)
                                                }
                                            )
                                        }
                                    )
                                }
                            )
                        }
                    )
                }
            )
            put(
                "generationConfig",
                buildJsonObject {
                    put("temperature", 0.15)
                    put("maxOutputTokens", 2048)
                    put("responseMimeType", "application/json")
                }
            )
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
        val req = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        return httpClient.newCall(req).execute().use { resp ->
            val rawBody = if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
            val textPart = extractGeminiTextPart(rawBody)
            if (textPart != null) {
                val (summary, cues) = MealPhotoFoodMatcher.parseGeminiPlateStructured(textPart)
                GeminiPlatePayload(dishSummary = summary, cues = cues)
            } else {
                GeminiPlatePayload(null, emptyList())
            }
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
