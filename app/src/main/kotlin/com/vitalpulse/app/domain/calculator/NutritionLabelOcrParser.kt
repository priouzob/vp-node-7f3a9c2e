package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.NutritionPer100
import kotlin.math.roundToInt

/**
 * Extracts per-100g / per-100ml nutrition facts from French/English packaging label OCR text.
 */
object NutritionLabelOcrParser {

    fun parseNutritionLabel(rawText: String): NutritionPer100 {
        val text = rawText
            .replace('\n', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
        if (text.isBlank()) return NutritionPer100()

        val kcal = extractKcal(text)
        val fats = extractNumberAfter(
            text,
            listOf("matieres grasses", "matières grasses", "lipides", "fat")
        )
        val saturatedFats = extractNumberAfter(
            text,
            listOf("acides gras satures", "acides gras saturés", "dont satures", "dont saturés", "saturated")
        )
        val carbs = extractNumberAfter(
            text,
            listOf("glucides", "carbohydrate", "carbohydrates")
        )
        val sugars = extractNumberAfter(
            text,
            listOf("dont sucres", "sucres", "sugars")
        )
        val fiber = extractNumberAfter(
            text,
            listOf("fibres alimentaires", "fibres", "fiber", "fibre")
        )
        val protein = extractNumberAfter(
            text,
            listOf("proteines", "protéines", "protein")
        )
        val salt = extractNumberAfter(
            text,
            listOf("sel", "salt")
        )

        return NutritionPer100(
            kcal = kcal,
            proteinG = protein,
            carbsG = carbs,
            sugarsG = sugars,
            fatsG = fats,
            saturatedFatsG = saturatedFats,
            fiberG = fiber,
            saltG = salt
        )
    }

    private fun extractKcal(text: String): Double {
        val kcalRegex = Regex("(\\d+(?:[.,]\\d+)?)\\s*k\\s*cal", RegexOption.IGNORE_CASE)
        kcalRegex.find(text)?.groupValues?.getOrNull(1)?.toNormalizedDouble()?.let {
            if (it in 1.0..950.0) return it
        }
        val kjRegex = Regex("(\\d+(?:[.,]\\d+)?)\\s*k\\s*j", RegexOption.IGNORE_CASE)
        kjRegex.find(text)?.groupValues?.getOrNull(1)?.toNormalizedDouble()?.let { kj ->
            val converted = (kj / 4.184).roundToInt().toDouble()
            if (converted in 1.0..950.0) return converted
        }
        return 0.0
    }

    private fun extractNumberAfter(text: String, keywords: List<String>): Double {
        for (kw in keywords) {
            val escaped = Regex.escape(kw)
            val pattern = Regex(
                "$escaped[^0-9]{0,24}(\\d+(?:[.,]\\d+)?)\\s*(?:g|gr)?",
                RegexOption.IGNORE_CASE
            )
            val match = pattern.find(text)
            val value = match?.groupValues?.getOrNull(1)?.toNormalizedDouble()
            if (value != null && value in 0.0..100.0) {
                return value
            }
        }
        return 0.0
    }

    private fun String.toNormalizedDouble(): Double? =
        replace(',', '.').toDoubleOrNull()
}
