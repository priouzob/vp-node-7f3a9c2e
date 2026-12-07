package com.vitalpulse.app.data.vision

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.tensorflow.lite.DataType

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class OnDeviceFoodClassifierTest {

    @Test
    fun `bundled food_v1 labels and tflite assets exist with expected class count`() {
        val assets = ApplicationProvider.getApplicationContext<android.content.Context>().assets
        val labelsText = assets.open(OnDeviceFoodClassifier.LABELS_ASSET_NAME)
            .bufferedReader()
            .use { it.readText() }
        val labels = OnDeviceFoodClassifier.parseLabelsText(labelsText)
            .filter { it.isNotBlank() }

        assertEquals(2024, labels.size)
        assertEquals("__background__", labels.first())
        assertTrue(labels.contains("Hamburger"))
        assertTrue(labels.contains("Sushi"))
        assertTrue(labels.contains("Omelette"))

        val modelSize = assets.open(OnDeviceFoodClassifier.MODEL_ASSET_NAME).use { stream ->
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val read = stream.read(buf)
                if (read <= 0) break
                total += read
            }
            total
        }
        assertTrue(modelSize > 15_000_000)
    }

    @Test
    fun `extractTopPredictions filters background and knowledge graph IDs`() {
        val labels = listOf(
            "__background__",
            "/g/11b8_rxx4d",
            "Sushi",
            "Hamburger",
            "hamburger",
            "Omelette"
        )
        val scores = floatArrayOf(0.92f, 0.85f, 0.64f, 0.42f, 0.30f, 0.05f)

        val top = OnDeviceFoodClassifier.extractTopPredictions(
            scores = scores,
            labels = labels,
            topK = 4,
            minConfidence = 0.10f
        )

        assertEquals(2, top.size)
        assertEquals("Sushi", top[0].rawLabel)
        assertEquals(0.64f, top[0].confidence, 0.001f)
        assertEquals("Hamburger", top[1].rawLabel)
        assertFalse(top.any { it.rawLabel.startsWith("/g/") || it.rawLabel == "__background__" })
    }

    @Test
    fun `decodeScores dequantizes uint8 output cleanly`() {
        val buf = ByteBuffer.allocateDirect(3).order(ByteOrder.nativeOrder())
        buf.put(0.toByte())
        buf.put(128.toByte())
        buf.put(255.toByte())
        buf.rewind()

        val scores = OnDeviceFoodClassifier.decodeScores(
            buffer = buf,
            numClasses = 3,
            dataType = DataType.UINT8,
            quantScale = 1f / 255f,
            quantZeroPoint = 0
        )

        assertEquals(0f, scores[0], 0.001f)
        assertEquals(128f / 255f, scores[1], 0.01f)
        assertEquals(1f, scores[2], 0.001f)
    }
}
