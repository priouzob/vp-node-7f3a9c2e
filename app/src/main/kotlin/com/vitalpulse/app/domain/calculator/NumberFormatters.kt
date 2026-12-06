package com.vitalpulse.app.domain.calculator

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToInt

/**
 * Plain-string number formatting helpers that avoid Double.toString() scientific notation
 * and trailing ".0" clutter on whole numbers.
 */
object NumberFormatters {

    fun formatClean(value: Double, maxDecimals: Int = 1): String {
        if (!value.isFinite()) return "0"
        val bd = BigDecimal.valueOf(value)
            .setScale(maxDecimals, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        return if (bd.compareTo(BigDecimal.ZERO) == 0) "0" else bd.toPlainString()
    }

    fun formatPercent(pct: Double): String {
        if (!pct.isFinite()) return "0 %"
        val rounded = pct.roundToInt()
        return "$rounded %"
    }

    fun formatMlOrCl(ml: Int): String {
        return when {
            ml >= 1000 && ml % 100 == 0 -> "${formatClean(ml / 1000.0, 1)} L"
            ml >= 1000 -> "${formatClean(ml / 1000.0, 2)} L"
            ml % 10 == 0 && ml in 10..990 -> "${ml / 10} cl"
            else -> "$ml ml"
        }
    }

    fun formatAmountWithUnit(value: Double, unit: String): String {
        if (unit.equals("ml", ignoreCase = true) && value >= 1000.0) {
            return formatMlOrCl(value.roundToInt())
        }
        return "${formatClean(value, 1)} $unit"
    }
}
