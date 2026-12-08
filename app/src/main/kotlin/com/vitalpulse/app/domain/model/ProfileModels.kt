package com.vitalpulse.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class BiologicalSex(val labelFr: String) {
    HOMME("Homme"),
    FEMME("Femme")
}

@Serializable
enum class ActivityLevel(
    val labelFr: String,
    val descriptionFr: String,
    val factor: Double,
    val waterBonusMl: Int
) {
    SEDENTAIRE("Sédentaire", "Bureau, peu d'exercice", 1.2, 0),
    LEGER("Légèrement actif", "1 à 2 séances / sem.", 1.375, 250),
    MODERE("Modérément actif", "3 à 4 séances / sem.", 1.55, 450),
    ACTIF("Très actif", "5 à 6 séances / sem.", 1.725, 650),
    ATHLETE("Athlète", "Entraînement quotidien intense", 1.9, 900)
}

@Serializable
enum class NutritionGoalType(
    val labelFr: String,
    val descriptionFr: String,
    val calorieDelta: Int,
    val proteinPerKg: Double,
    val fatPerKg: Double
) {
    SECHE("Perte de gras", "Déficit maîtrisé (-400 kcal), protéines hautes", -400, 2.0, 0.85),
    MAINTIEN("Maintien & Santé", "Équilibre calorique et vitalité", 0, 1.6, 0.9),
    PRISE_MASSE_SECHE("Prise de muscle sec", "Léger surplus (+250 kcal) optimal", 250, 2.0, 0.95),
    PRISE_MASSE("Prise de masse", "Surplus (+450 kcal) pour volume", 450, 1.9, 1.0),
    PERFORMANCE("Performance & Endurance", "Énergie glucidique et récupération", 150, 1.8, 0.9)
}

@Serializable
data class UserProfile(
    val id: Long = 1L,
    val displayName: String = "Moi",
    val sex: BiologicalSex = BiologicalSex.HOMME,
    val age: Int = 24,
    val heightCm: Int = 178,
    val weightKg: Double = 74.0,
    val targetWeightKg: Double = 74.0,
    val activityLevel: ActivityLevel = ActivityLevel.MODERE,
    val goalType: NutritionGoalType = NutritionGoalType.MAINTIEN,
    val customCaloriesKcal: Int? = null,
    val customProteinG: Double? = null,
    val customCarbsG: Double? = null,
    val customFatsG: Double? = null,
    val customWaterMl: Int? = null,
    val onboardingCompleted: Boolean = false,
    val darkThemePreferred: Boolean = false,
    val dynamicColorEnabled: Boolean = false,
    val pinLockCode: String? = null,
    val biometricLockEnabled: Boolean = false,
    val autoRecalculateNeedsOnWeightLog: Boolean = true,
    val restDayCalorieCyclingEnabled: Boolean = false,
    val restDayKcalDeltaPct: Int = -12,
    val trainingDayKcalDeltaPct: Int = 8,
    val healthConnectStepsBonusEnabled: Boolean = true
)

@Serializable
data class HealthDailyActivity(
    val steps: Long = 0L,
    val activeKcal: Int = 0,
    val lastSyncMillis: Long = 0L,
    val sdkAvailable: Boolean = false,
    val permissionsGranted: Boolean = false,
    val isManualOverride: Boolean = false
)

@Serializable
data class WeightEntry(
    val id: Long = 0L,
    val dateEpochDay: Long,
    val weightKg: Double,
    val note: String = "",
    val recordedAtMillis: Long = 0L
)

@Serializable
data class DailyTargets(
    val bmrKcal: Int,
    val tdeeKcal: Int,
    val targetKcal: Int,
    val proteinG: Double,
    val carbsG: Double,
    val fatsG: Double,
    val saturatedFatsMaxG: Double,
    val sugarsMaxG: Double,
    val fiberG: Double,
    val saltMaxG: Double,
    val waterMl: Int,
    val calciumMg: Double,
    val ironMg: Double,
    val vitaminCMg: Double,
    val potassiumMg: Double
)
