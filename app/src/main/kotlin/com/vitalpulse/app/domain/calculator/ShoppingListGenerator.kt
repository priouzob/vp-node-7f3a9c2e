package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.DailyTaskInstance
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.domain.model.ShoppingItem
import com.vitalpulse.app.domain.model.TaskType

object ShoppingListGenerator {

    fun generateFromPlannedAndTasks(
        weekStartEpochDay: Long,
        plannedMeals: List<FoodLogEntry>,
        upcomingTasks: List<DailyTaskInstance>
    ): List<ShoppingItem> {
        val grouped = linkedMapOf<String, MutableAggregate>()

        plannedMeals.forEach { entry ->
            if (!entry.isPlanned) return@forEach
            val key = "${entry.foodNameSnapshot.trim().lowercase()}|${entry.brandSnapshot.trim().lowercase()}|${entry.isLiquid}"
            val agg = grouped.getOrPut(key) {
                MutableAggregate(
                    name = entry.foodNameSnapshot.trim(),
                    brand = entry.brandSnapshot.trim(),
                    isLiquid = entry.isLiquid
                )
            }
            agg.totalAmount += entry.amountGramsOrMl.coerceAtLeast(0.0)
            agg.slots += entry.mealSlot.labelFr
            agg.occurrences++
        }

        upcomingTasks.forEach { task ->
            if (task.isSkippedForRest || task.taskType != TaskType.NUTRITION || task.linkedFoodId == null) {
                return@forEach
            }
            val foodName = (task.linkedFoodName ?: task.title).trim()
            val amount = task.linkedFoodAmountGramsOrMl ?: task.targetValue
            val isLiquid = task.unit.equals("ml", ignoreCase = true) || task.unit.equals("cl", ignoreCase = true)
            val key = "${foodName.lowercase()}||$isLiquid"
            val agg = grouped.getOrPut(key) {
                MutableAggregate(
                    name = foodName,
                    brand = "To-do planifiée",
                    isLiquid = isLiquid
                )
            }
            agg.totalAmount += amount.coerceAtLeast(0.0)
            agg.slots += (task.linkedMealSlot ?: MealSlot.COLLATION).labelFr
            agg.occurrences++
        }

        return grouped.values.map { agg ->
            val qtyText = if (agg.isLiquid) {
                NumberFormatters.formatMlOrCl(agg.totalAmount.toInt())
            } else {
                val grams = NumberFormatters.formatClean(agg.totalAmount)
                if (agg.occurrences > 1) "$grams g (${agg.occurrences}x)" else "$grams g"
            }
            ShoppingItem(
                name = agg.name,
                brand = agg.brand,
                totalQuantityText = qtyText,
                totalGramsOrMl = agg.totalAmount,
                mealSlotsSummary = agg.slots.distinct().take(2).joinToString(" · "),
                isChecked = false,
                weekStartEpochDay = weekStartEpochDay,
                isManual = false
            )
        }
    }

    private data class MutableAggregate(
        val name: String,
        val brand: String,
        val isLiquid: Boolean,
        var totalAmount: Double = 0.0,
        var occurrences: Int = 0,
        val slots: MutableList<String> = mutableListOf()
    )
}
