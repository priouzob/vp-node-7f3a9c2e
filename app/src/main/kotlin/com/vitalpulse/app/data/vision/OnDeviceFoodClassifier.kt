package com.vitalpulse.app.data.vision

import android.content.Context
import android.graphics.Bitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import javax.inject.Inject
import javax.inject.Singleton
import org.tensorflow.lite.DataType
import org.tensorflow.lite.InterpreterApi

data class FoodClassifierPrediction(
    val rawLabel: String,
    val confidence: Float
)

@Singleton
class OnDeviceFoodClassifier @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val initLock = Any()
    private val inferenceLock = Any()

    @Volatile
    private var initialized = false

    private var interpreter: InterpreterApi? = null
    private var labels: List<String> = emptyList()
    private var inputWidth: Int = DEFAULT_INPUT_SIZE
    private var inputHeight: Int = DEFAULT_INPUT_SIZE
    private var inputDataType: DataType = DataType.UINT8
    private var outputClasses: Int = 0
    private var outputDataType: DataType = DataType.UINT8
    private var outputScale: Float = 1f / 255f
    private var outputZeroPoint: Int = 0

    private var pixelScratch: IntArray = IntArray(DEFAULT_INPUT_SIZE * DEFAULT_INPUT_SIZE)
    private var inputByteBuffer: ByteBuffer? = null
    private var outputByteBuffer: ByteBuffer? = null

    val isAvailable: Boolean
        get() {
            ensureInitialized()
            return interpreter != null && labels.isNotEmpty()
        }

    fun classify(
        bitmap: Bitmap,
        topK: Int = 6,
        minConfidence: Float = 0.08f
    ): List<FoodClassifierPrediction> {
        ensureInitialized()
        val activeInterpreter = interpreter ?: return emptyList()
        if (labels.isEmpty() || outputClasses <= 0) return emptyList()

        synchronized(inferenceLock) {
            return runCatching {
                val scaled = if (bitmap.width == inputWidth && bitmap.height == inputHeight) {
                    bitmap
                } else {
                    Bitmap.createScaledBitmap(bitmap, inputWidth, inputHeight, true)
                }
                val neededPixels = inputWidth * inputHeight
                if (pixelScratch.size != neededPixels) {
                    pixelScratch = IntArray(neededPixels)
                }
                scaled.getPixels(pixelScratch, 0, inputWidth, 0, 0, inputWidth, inputHeight)
                if (scaled !== bitmap) {
                    scaled.recycle()
                }

                val inBuf = prepareInputBuffer()
                fillInputBuffer(inBuf, pixelScratch, inputDataType)

                val outBuf = prepareOutputBuffer()
                outBuf.rewind()
                activeInterpreter.run(inBuf, outBuf)
                outBuf.rewind()

                val scores = decodeScores(outBuf, outputClasses, outputDataType, outputScale, outputZeroPoint)
                extractTopPredictions(
                    scores = scores,
                    labels = labels,
                    topK = topK,
                    minConfidence = minConfidence
                )
            }.getOrDefault(emptyList())
        }
    }

    fun close() {
        synchronized(inferenceLock) {
            runCatching { interpreter?.close() }
            interpreter = null
            initialized = false
        }
    }

    private fun ensureInitialized() {
        if (initialized) return
        synchronized(initLock) {
            if (initialized) return
            runCatching {
                val loadedLabels = loadLabelsFromAssets(context)
                if (loadedLabels.isNotEmpty()) {
                    val modelBuffer = loadModelBuffer(context)
                    val options = InterpreterApi.Options().setNumThreads(2)
                    val created = InterpreterApi.create(modelBuffer, options)
                    val inTensor = created.getInputTensor(0)
                    val inShape = inTensor.shape()
                    inputHeight = inShape.getOrNull(1) ?: DEFAULT_INPUT_SIZE
                    inputWidth = inShape.getOrNull(2) ?: DEFAULT_INPUT_SIZE
                    inputDataType = inTensor.dataType()

                    val outTensor = created.getOutputTensor(0)
                    outputClasses = outTensor.shape().lastOrNull() ?: loadedLabels.size
                    outputDataType = outTensor.dataType()
                    val qParams = outTensor.quantizationParams()
                    outputScale = if (qParams.scale > 0f) qParams.scale else 1f / 255f
                    outputZeroPoint = qParams.zeroPoint

                    labels = loadedLabels
                    interpreter = created
                }
            }
            initialized = true
        }
    }

    private fun prepareInputBuffer(): ByteBuffer {
        val elemBytes = if (inputDataType == DataType.FLOAT32) 4 else 1
        val needed = inputWidth * inputHeight * 3 * elemBytes
        val existing = inputByteBuffer
        if (existing != null && existing.capacity() == needed) {
            existing.rewind()
            return existing
        }
        return ByteBuffer.allocateDirect(needed).order(ByteOrder.nativeOrder()).also {
            inputByteBuffer = it
        }
    }

    private fun prepareOutputBuffer(): ByteBuffer {
        val elemBytes = if (outputDataType == DataType.FLOAT32) 4 else 1
        val needed = outputClasses * elemBytes
        val existing = outputByteBuffer
        if (existing != null && existing.capacity() == needed) {
            existing.rewind()
            return existing
        }
        return ByteBuffer.allocateDirect(needed).order(ByteOrder.nativeOrder()).also {
            outputByteBuffer = it
        }
    }

    companion object {
        const val MODEL_ASSET_NAME = "food_v1.tflite"
        const val LABELS_ASSET_NAME = "food_v1_labels.txt"
        private const val DEFAULT_INPUT_SIZE = 192

        internal fun parseLabelsText(rawText: String): List<String> =
            rawText.lineSequence().map { it.trim() }.toList()

        internal fun isUsableFoodLabel(label: String): Boolean =
            label.isNotBlank() &&
                label != "__background__" &&
                !label.startsWith("/g/") &&
                !label.startsWith("/m/")

        internal fun extractTopPredictions(
            scores: FloatArray,
            labels: List<String>,
            topK: Int = 6,
            minConfidence: Float = 0.08f
        ): List<FoodClassifierPrediction> {
            val count = minOf(scores.size, labels.size)
            if (count <= 0) return emptyList()
            val candidates = ArrayList<FoodClassifierPrediction>(topK * 2)
            for (i in 0 until count) {
                val conf = scores[i]
                if (conf < minConfidence) continue
                val label = labels[i]
                if (!isUsableFoodLabel(label)) continue
                candidates += FoodClassifierPrediction(
                    rawLabel = label,
                    confidence = conf.coerceIn(0f, 1f)
                )
            }
            return candidates
                .sortedByDescending { it.confidence }
                .distinctBy { it.rawLabel.lowercase() }
                .take(topK)
        }

        internal fun fillInputBuffer(
            buffer: ByteBuffer,
            pixels: IntArray,
            dataType: DataType
        ) {
            buffer.rewind()
            if (dataType == DataType.FLOAT32) {
                for (px in pixels) {
                    buffer.putFloat(((px shr 16) and 0xFF) / 255f)
                    buffer.putFloat(((px shr 8) and 0xFF) / 255f)
                    buffer.putFloat((px and 0xFF) / 255f)
                }
            } else {
                for (px in pixels) {
                    buffer.put(((px shr 16) and 0xFF).toByte())
                    buffer.put(((px shr 8) and 0xFF).toByte())
                    buffer.put((px and 0xFF).toByte())
                }
            }
            buffer.rewind()
        }

        internal fun decodeScores(
            buffer: ByteBuffer,
            numClasses: Int,
            dataType: DataType,
            quantScale: Float,
            quantZeroPoint: Int
        ): FloatArray {
            buffer.rewind()
            val scores = FloatArray(numClasses)
            when (dataType) {
                DataType.FLOAT32 -> {
                    for (i in 0 until numClasses) {
                        scores[i] = buffer.getFloat()
                    }
                }
                DataType.INT8 -> {
                    for (i in 0 until numClasses) {
                        val raw = buffer.get().toInt()
                        scores[i] = ((raw - quantZeroPoint) * quantScale).coerceIn(0f, 1f)
                    }
                }
                else -> {
                    for (i in 0 until numClasses) {
                        val raw = buffer.get().toInt() and 0xFF
                        scores[i] = ((raw - quantZeroPoint) * quantScale).coerceIn(0f, 1f)
                    }
                }
            }
            return scores
        }

        private fun loadLabelsFromAssets(context: Context): List<String> =
            runCatching {
                context.assets.open(LABELS_ASSET_NAME).bufferedReader().use { reader ->
                    parseLabelsText(reader.readText())
                }
            }.getOrDefault(emptyList())

        private fun loadModelBuffer(context: Context): ByteBuffer {
            val mapped = runCatching {
                context.assets.openFd(MODEL_ASSET_NAME).use { afd ->
                    FileInputStream(afd.fileDescriptor).use { fis ->
                        fis.channel.map(
                            FileChannel.MapMode.READ_ONLY,
                            afd.startOffset,
                            afd.declaredLength
                        )
                    }
                }
            }.getOrNull()
            if (mapped != null) return mapped
            val bytes = context.assets.open(MODEL_ASSET_NAME).use { it.readBytes() }
            return ByteBuffer.allocateDirect(bytes.size)
                .order(ByteOrder.nativeOrder())
                .apply {
                    put(bytes)
                    rewind()
                }
        }
    }
}
