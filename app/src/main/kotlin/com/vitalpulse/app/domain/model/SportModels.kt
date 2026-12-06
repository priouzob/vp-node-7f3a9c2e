package com.vitalpulse.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class EquipmentMode(val labelFr: String) {
    BODYWEIGHT("Poids du corps"),
    HOME_DUMBBELLS("Maison + Haltères"),
    GYM_MACHINES("Salle & Machines"),
    ALL_EQUIPMENT("Tout matériel")
}

@Serializable
enum class SportIntent(val labelFr: String, val subtitleFr: String) {
    AUTO_GUIDE("Je ne sais pas quoi faire", "Programme auto adapté à votre poids & objectif"),
    HYPERTROPHY("Renforcement & Muscle", "Hypertrophie, force et prise de masse"),
    FAT_LOSS("Brûle-calories & Tonus", "Sèche, dépense élevée et maintien musculaire"),
    CARDIO_ENDURANCE("Cardio & Endurance", "Souffle, cœur et conditionnement"),
    MOBILITY_RECOVERY("Mobilité & Récup", "Souplesse, posture et zéro impact")
}

@Serializable
enum class MuscleFocus(val labelFr: String) {
    FULL_BODY("Tout le corps"),
    UPPER_BODY("Haut du corps"),
    LOWER_BODY("Jambes & Fessiers"),
    PUSH_PULL("Pecs / Dos / Bras"),
    CORE_CARDIO("Abdos & Cardio")
}

@Serializable
enum class ExerciseMuscleGroup(val labelFr: String) {
    PECTORAUX("Pectoraux"),
    DOS("Dos"),
    EPAULES("Épaules"),
    BRAS("Bras"),
    JAMBES_FESSIERS("Jambes & Fessiers"),
    ABDOS_GAINAGE("Abdos & Gainage"),
    CARDIO("Cardio"),
    MOBILITE("Mobilité")
}

@Serializable
data class ExerciseDefinition(
    val id: String,
    val name: String,
    val muscleGroup: ExerciseMuscleGroup,
    val equipment: EquipmentMode,
    val isCompound: Boolean,
    val metValue: Double,
    val cueFr: String,
    val defaultUnit: String = "reps",
    val baseQuantity: Double = 12.0,
    val stepValue: Double = 4.0
)

@Serializable
data class PlannedExerciseItem(
    val exercise: ExerciseDefinition,
    val sets: Int,
    val targetPerSet: Int,
    val unit: String,
    val restSeconds: Int,
    val noteFr: String
)

@Serializable
data class SportCoachConfig(
    val equipment: EquipmentMode = EquipmentMode.BODYWEIGHT,
    val intent: SportIntent = SportIntent.AUTO_GUIDE,
    val focus: MuscleFocus = MuscleFocus.FULL_BODY,
    val daysPerWeek: Int = 3,
    val durationMinutes: Int = 35
)

@Serializable
data class GeneratedWorkoutSession(
    val dayNumber: Int,
    val dayLabel: String,
    val title: String,
    val weekMaskBit: Int,
    val estimatedMinutes: Int,
    val estimatedKcalBurned: Int,
    val warmupFr: String = "",
    val progressionTipFr: String = "",
    val postWorkoutNutritionFr: String = "",
    val exercises: List<PlannedExerciseItem>
)

@Serializable
data class GeneratedWorkoutPlan(
    val headlineFr: String,
    val profileSummaryFr: String,
    val rationaleFr: String = "",
    val nutritionSyncTipFr: String,
    val effectiveIntent: SportIntent,
    val equipment: EquipmentMode,
    val daysPerWeek: Int,
    val sessions: List<GeneratedWorkoutSession>
)

@Serializable
data class CompletedExerciseLog(
    val exerciseId: String,
    val name: String,
    val completedSets: Int,
    val repsPerSet: Int,
    val loadKg: Double = 0.0,
    val unit: String = "reps"
)

@Serializable
data class WorkoutSessionLog(
    val id: Long = 0L,
    val dateEpochDay: Long,
    val completedAtMillis: Long,
    val sessionTitle: String,
    val equipment: EquipmentMode,
    val durationMinutes: Int,
    val estimatedKcalBurned: Int,
    val totalSetsCompleted: Int,
    val exerciseLogs: List<CompletedExerciseLog> = emptyList()
)
