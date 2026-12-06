package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.ActivityLevel
import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.EquipmentMode
import com.vitalpulse.app.domain.model.ExerciseDefinition
import com.vitalpulse.app.domain.model.ExerciseMuscleGroup
import com.vitalpulse.app.domain.model.GeneratedWorkoutPlan
import com.vitalpulse.app.domain.model.GeneratedWorkoutSession
import com.vitalpulse.app.domain.model.MuscleFocus
import com.vitalpulse.app.domain.model.NutritionGoalType
import com.vitalpulse.app.domain.model.PlannedExerciseItem
import com.vitalpulse.app.domain.model.SportIntent
import com.vitalpulse.app.domain.model.UserProfile
import com.vitalpulse.app.domain.model.WeekMask
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

object WorkoutPlannerEngine {

    fun generateProgram(
        profile: UserProfile,
        targets: DailyTargets,
        equipment: EquipmentMode,
        intent: SportIntent,
        focus: MuscleFocus,
        daysPerWeek: Int,
        durationMinutes: Int,
        variationSeed: Long = 0L
    ): GeneratedWorkoutPlan {
        val safeDays = daysPerWeek.coerceIn(2, 5)
        val safeMinutes = durationMinutes.coerceIn(20, 75)
        val effectiveIntent = resolveEffectiveIntent(profile, intent)
        val weightDelta = profile.targetWeightKg - profile.weightKg
        val isBeginner = profile.activityLevel == ActivityLevel.SEDENTAIRE ||
            profile.activityLevel == ActivityLevel.LEGER ||
            profile.age >= 55

        val availableExercises = filterByEquipment(ExerciseCatalog.exercises, equipment)
        val rng = Random(buildSeed(profile, equipment, effectiveIntent, focus, safeDays) xor variationSeed)

        val dayTemplates = buildDayBlueprints(safeDays, effectiveIntent, focus)
        val targetExerciseCount = when {
            safeMinutes <= 25 -> 4
            safeMinutes <= 40 -> 5
            else -> 6
        }

        val sessions = dayTemplates.mapIndexed { idx, spec ->
            val picked = pickSessionExercises(
                pool = availableExercises,
                targetGroups = spec.groups,
                count = targetExerciseCount,
                effectiveIntent = effectiveIntent,
                rng = rng
            )
            val plannedItems = picked.map { ex ->
                calibrateExercise(ex, effectiveIntent, isBeginner, weightDelta)
            }
            val avgMet = plannedItems.map { it.exercise.metValue }.average().takeIf { !it.isNaN() } ?: 5.5
            val estKcal = (avgMet * profile.weightKg.coerceIn(40.0, 200.0) * (safeMinutes / 60.0) * 0.88).roundToInt()

            GeneratedWorkoutSession(
                dayNumber = idx + 1,
                dayLabel = spec.dayLabel,
                title = spec.title,
                weekMaskBit = spec.weekMaskBit,
                estimatedMinutes = safeMinutes,
                estimatedKcalBurned = estKcal,
                warmupFr = buildWarmupAdvice(spec.groups, effectiveIntent),
                progressionTipFr = buildProgressionTip(effectiveIntent, isBeginner),
                postWorkoutNutritionFr = buildPostWorkoutAdvice(effectiveIntent, estKcal, targets),
                exercises = plannedItems
            )
        }

        val deltaText = when {
            weightDelta >= 1.0 -> "+${NumberFormatters.formatClean(weightDelta)} kg visés"
            weightDelta <= -1.0 -> "${NumberFormatters.formatClean(weightDelta)} kg visés"
            else -> "maintien à ${NumberFormatters.formatClean(profile.weightKg)} kg"
        }
        val headline = "${effectiveIntent.labelFr} · ${equipment.labelFr} ($safeDays j/sem)"
        val profileSummary = "${NumberFormatters.formatClean(profile.weightKg)} kg → ${NumberFormatters.formatClean(profile.targetWeightKg)} kg ($deltaText) · ${profile.activityLevel.labelFr}"
        val avgSessionKcal = sessions.map { it.estimatedKcalBurned }.average().roundToInt()
        val nutritionTip = buildNutritionSyncTip(effectiveIntent, avgSessionKcal, targets)
        val rationale = buildProgramRationale(profile, intent, effectiveIntent, equipment, weightDelta)

        return GeneratedWorkoutPlan(
            headlineFr = headline,
            profileSummaryFr = profileSummary,
            rationaleFr = rationale,
            nutritionSyncTipFr = nutritionTip,
            effectiveIntent = effectiveIntent,
            equipment = equipment,
            daysPerWeek = safeDays,
            sessions = sessions
        )
    }

    fun swapSingleExercise(
        session: GeneratedWorkoutSession,
        targetExerciseId: String,
        equipment: EquipmentMode,
        effectiveIntent: SportIntent,
        profile: UserProfile
    ): GeneratedWorkoutSession {
        val currentItem = session.exercises.firstOrNull { it.exercise.id == targetExerciseId } ?: return session
        val usedIds = session.exercises.map { it.exercise.id }.toHashSet()
        val isBeginner = profile.activityLevel == ActivityLevel.SEDENTAIRE || profile.activityLevel == ActivityLevel.LEGER
        val weightDelta = profile.targetWeightKg - profile.weightKg

        val allAllowed = filterByEquipment(ExerciseCatalog.exercises, equipment)
        val sameGroupAll = allAllowed.filter { it.muscleGroup == currentItem.exercise.muscleGroup }
        val cycleBase = if (sameGroupAll.any { it.id !in usedIds }) sameGroupAll else allAllowed
        val curIdx = cycleBase.indexOfFirst { it.id == targetExerciseId }.coerceAtLeast(0)
        val candidate = (1..cycleBase.size)
            .map { offset -> cycleBase[(curIdx + offset) % cycleBase.size] }
            .firstOrNull { it.id !in usedIds }
            ?: return session

        val calibrated = calibrateExercise(candidate, effectiveIntent, isBeginner, weightDelta)
        val updatedList = session.exercises.map {
            if (it.exercise.id == targetExerciseId) calibrated else it
        }
        return session.copy(exercises = updatedList)
    }

    fun filterExercisesForCatalog(
        query: String,
        equipment: EquipmentMode,
        muscleFilter: ExerciseMuscleGroup?
    ): List<ExerciseDefinition> {
        val normQ = FoodSearchMatcher.normalize(query)
        return filterByEquipment(ExerciseCatalog.exercises, equipment)
            .filter { muscleFilter == null || it.muscleGroup == muscleFilter }
            .filter {
                normQ.isBlank() ||
                    FoodSearchMatcher.normalize("${it.name} ${it.muscleGroup.labelFr} ${it.cueFr}").contains(normQ)
            }
    }

    private fun resolveEffectiveIntent(profile: UserProfile, chosen: SportIntent): SportIntent {
        if (chosen != SportIntent.AUTO_GUIDE) return chosen
        val delta = profile.targetWeightKg - profile.weightKg
        return when {
            profile.goalType == NutritionGoalType.PRISE_MASSE ||
                profile.goalType == NutritionGoalType.PRISE_MASSE_SECHE ||
                delta >= 1.5 -> SportIntent.HYPERTROPHY
            profile.goalType == NutritionGoalType.SECHE || delta <= -1.5 -> SportIntent.FAT_LOSS
            profile.goalType == NutritionGoalType.PERFORMANCE -> SportIntent.CARDIO_ENDURANCE
            else -> SportIntent.HYPERTROPHY
        }
    }

    private fun filterByEquipment(all: List<ExerciseDefinition>, mode: EquipmentMode): List<ExerciseDefinition> =
        when (mode) {
            EquipmentMode.BODYWEIGHT -> all.filter { it.equipment == EquipmentMode.BODYWEIGHT }
            EquipmentMode.HOME_DUMBBELLS -> all.filter {
                it.equipment == EquipmentMode.BODYWEIGHT || it.equipment == EquipmentMode.HOME_DUMBBELLS
            }
            EquipmentMode.GYM_MACHINES -> all.filter {
                it.equipment == EquipmentMode.GYM_MACHINES ||
                    it.equipment == EquipmentMode.HOME_DUMBBELLS ||
                    it.muscleGroup == ExerciseMuscleGroup.ABDOS_GAINAGE ||
                    it.muscleGroup == ExerciseMuscleGroup.MOBILITE ||
                    it.id in setOf("bw_pullups", "bw_dips")
            }
            EquipmentMode.ALL_EQUIPMENT -> all
        }

    private fun pickSessionExercises(
        pool: List<ExerciseDefinition>,
        targetGroups: List<ExerciseMuscleGroup>,
        count: Int,
        effectiveIntent: SportIntent,
        rng: Random
    ): List<ExerciseDefinition> {
        val chosen = mutableListOf<ExerciseDefinition>()
        val usedIds = hashSetOf<String>()

        targetGroups.forEach { group ->
            if (chosen.size >= count) return@forEach
            val candidates = pool
                .filter { it.muscleGroup == group && it.id !in usedIds }
                .sortedWith(compareByDescending<ExerciseDefinition> { it.isCompound })
                .toMutableList()
            if (candidates.isNotEmpty()) {
                val window = candidates.take(4).toMutableList()
                window.shuffle(rng)
                val pick = window.first()
                chosen += pick
                usedIds += pick.id
            }
        }

        // Fill up to target count if some muscle groups had few entries
        if (chosen.size < count) {
            val fallbackGroup = if (effectiveIntent == SportIntent.FAT_LOSS || effectiveIntent == SportIntent.CARDIO_ENDURANCE) {
                ExerciseMuscleGroup.CARDIO
            } else {
                ExerciseMuscleGroup.ABDOS_GAINAGE
            }
            val extras = pool.filter { it.id !in usedIds }
                .sortedByDescending { if (it.muscleGroup == fallbackGroup) 1 else 0 }
                .toMutableList()
            for (ex in extras) {
                if (chosen.size >= count) break
                chosen += ex
                usedIds += ex.id
            }
        }
        return chosen
    }

    private fun calibrateExercise(
        ex: ExerciseDefinition,
        intent: SportIntent,
        isBeginner: Boolean,
        weightDelta: Double
    ): PlannedExerciseItem {
        val sets = when (intent) {
            SportIntent.MOBILITY_RECOVERY -> 2
            SportIntent.CARDIO_ENDURANCE -> if (ex.defaultUnit == "min") 1 else 3
            SportIntent.FAT_LOSS -> if (isBeginner) 3 else 4
            SportIntent.HYPERTROPHY, SportIntent.AUTO_GUIDE -> when {
                isBeginner -> 3
                ex.isCompound && weightDelta >= 1.5 -> 4
                ex.isCompound -> 4
                else -> 3
            }
        }

        val targetQty = when {
            ex.defaultUnit == "min" -> if (intent == SportIntent.CARDIO_ENDURANCE) {
                (ex.baseQuantity * 1.25).roundToInt().coerceAtLeast(10)
            } else {
                ex.baseQuantity.roundToInt()
            }
            ex.defaultUnit == "sec" -> if (isBeginner) ex.baseQuantity.roundToInt() else (ex.baseQuantity + 15).roundToInt()
            intent == SportIntent.HYPERTROPHY && ex.isCompound -> (ex.baseQuantity * 0.85).roundToInt().coerceIn(8, 12)
            intent == SportIntent.FAT_LOSS -> (ex.baseQuantity * 1.2).roundToInt().coerceIn(12, 20)
            else -> ex.baseQuantity.roundToInt()
        }

        val restSec = when {
            intent == SportIntent.MOBILITY_RECOVERY -> 20
            intent == SportIntent.FAT_LOSS || intent == SportIntent.CARDIO_ENDURANCE -> 45
            ex.isCompound -> 90
            else -> 60
        }

        val note = "$sets × $targetQty ${ex.defaultUnit} · Repos ${restSec}s · ${ex.cueFr}"
        return PlannedExerciseItem(
            exercise = ex,
            sets = sets,
            targetPerSet = targetQty,
            unit = ex.defaultUnit,
            restSeconds = restSec,
            noteFr = note
        )
    }

    private fun buildDayBlueprints(
        days: Int,
        intent: SportIntent,
        focus: MuscleFocus
    ): List<DayTemplateSpec> {
        if (intent == SportIntent.MOBILITY_RECOVERY) {
            return (0 until days).map { idx ->
                DayTemplateSpec(
                    dayLabel = weekdayLabel(idx, days),
                    title = "Mobilité, Dos & Récupération",
                    weekMaskBit = weekdayMask(idx, days),
                    groups = listOf(
                        ExerciseMuscleGroup.MOBILITE,
                        ExerciseMuscleGroup.MOBILITE,
                        ExerciseMuscleGroup.ABDOS_GAINAGE,
                        ExerciseMuscleGroup.CARDIO
                    )
                )
            }
        }
        if (intent == SportIntent.CARDIO_ENDURANCE || focus == MuscleFocus.CORE_CARDIO) {
            return (0 until days).map { idx ->
                DayTemplateSpec(
                    dayLabel = weekdayLabel(idx, days),
                    title = if (idx % 2 == 0) "Cardio & Sangle Abdominale" else "Endurance & Tonus Global",
                    weekMaskBit = weekdayMask(idx, days),
                    groups = listOf(
                        ExerciseMuscleGroup.CARDIO,
                        ExerciseMuscleGroup.ABDOS_GAINAGE,
                        ExerciseMuscleGroup.JAMBES_FESSIERS,
                        ExerciseMuscleGroup.CARDIO,
                        ExerciseMuscleGroup.MOBILITE
                    )
                )
            }
        }

        return when (focus) {
            MuscleFocus.UPPER_BODY -> (0 until days).map { idx ->
                DayTemplateSpec(
                    dayLabel = weekdayLabel(idx, days),
                    title = "Haut du corps complet (Séance ${idx + 1})",
                    weekMaskBit = weekdayMask(idx, days),
                    groups = listOf(
                        ExerciseMuscleGroup.PECTORAUX,
                        ExerciseMuscleGroup.DOS,
                        ExerciseMuscleGroup.EPAULES,
                        ExerciseMuscleGroup.BRAS,
                        ExerciseMuscleGroup.ABDOS_GAINAGE
                    )
                )
            }
            MuscleFocus.LOWER_BODY -> (0 until days).map { idx ->
                DayTemplateSpec(
                    dayLabel = weekdayLabel(idx, days),
                    title = "Jambes, Fessiers & Gainage (Séance ${idx + 1})",
                    weekMaskBit = weekdayMask(idx, days),
                    groups = listOf(
                        ExerciseMuscleGroup.JAMBES_FESSIERS,
                        ExerciseMuscleGroup.JAMBES_FESSIERS,
                        ExerciseMuscleGroup.JAMBES_FESSIERS,
                        ExerciseMuscleGroup.ABDOS_GAINAGE,
                        ExerciseMuscleGroup.CARDIO
                    )
                )
            }
            MuscleFocus.PUSH_PULL -> (0 until days).map { idx ->
                when (idx % 3) {
                    0 -> DayTemplateSpec(weekdayLabel(idx, days), "Push : Pectoraux, Épaules & Triceps", weekdayMask(idx, days), listOf(ExerciseMuscleGroup.PECTORAUX, ExerciseMuscleGroup.PECTORAUX, ExerciseMuscleGroup.EPAULES, ExerciseMuscleGroup.BRAS, ExerciseMuscleGroup.ABDOS_GAINAGE))
                    1 -> DayTemplateSpec(weekdayLabel(idx, days), "Pull : Dos, Arrière Épaules & Biceps", weekdayMask(idx, days), listOf(ExerciseMuscleGroup.DOS, ExerciseMuscleGroup.DOS, ExerciseMuscleGroup.EPAULES, ExerciseMuscleGroup.BRAS, ExerciseMuscleGroup.ABDOS_GAINAGE))
                    else -> DayTemplateSpec(weekdayLabel(idx, days), "Jambes, Fessiers & Conditionnement", weekdayMask(idx, days), listOf(ExerciseMuscleGroup.JAMBES_FESSIERS, ExerciseMuscleGroup.JAMBES_FESSIERS, ExerciseMuscleGroup.JAMBES_FESSIERS, ExerciseMuscleGroup.ABDOS_GAINAGE, ExerciseMuscleGroup.CARDIO))
                }
            }
            else -> {
                if (days >= 4) {
                    (0 until days).map { idx ->
                        if (idx % 2 == 0) {
                            DayTemplateSpec(weekdayLabel(idx, days), "Haut du corps (Pecs / Dos / Épaules)", weekdayMask(idx, days), listOf(ExerciseMuscleGroup.PECTORAUX, ExerciseMuscleGroup.DOS, ExerciseMuscleGroup.EPAULES, ExerciseMuscleGroup.BRAS, ExerciseMuscleGroup.ABDOS_GAINAGE))
                        } else {
                            DayTemplateSpec(weekdayLabel(idx, days), "Bas du corps & Gainage", weekdayMask(idx, days), listOf(ExerciseMuscleGroup.JAMBES_FESSIERS, ExerciseMuscleGroup.JAMBES_FESSIERS, ExerciseMuscleGroup.JAMBES_FESSIERS, ExerciseMuscleGroup.ABDOS_GAINAGE, ExerciseMuscleGroup.CARDIO))
                        }
                    }
                } else {
                    val finisher = if (intent == SportIntent.FAT_LOSS) ExerciseMuscleGroup.CARDIO else ExerciseMuscleGroup.ABDOS_GAINAGE
                    (0 until days).map { idx ->
                        DayTemplateSpec(
                            dayLabel = weekdayLabel(idx, days),
                            title = "Full Body Adaptatif (Séance ${idx + 1})",
                            weekMaskBit = weekdayMask(idx, days),
                            groups = listOf(
                                ExerciseMuscleGroup.PECTORAUX,
                                ExerciseMuscleGroup.DOS,
                                ExerciseMuscleGroup.JAMBES_FESSIERS,
                                ExerciseMuscleGroup.EPAULES,
                                finisher
                            )
                        )
                    }
                }
            }
        }
    }
}

private fun weekdayMask(idx: Int, totalDays: Int): Int = when (totalDays) {
    2 -> if (idx == 0) WeekMask.MON else WeekMask.THU
    3 -> when (idx) { 0 -> WeekMask.MON; 1 -> WeekMask.WED; else -> WeekMask.FRI }
    4 -> when (idx) { 0 -> WeekMask.MON; 1 -> WeekMask.TUE; 2 -> WeekMask.THU; else -> WeekMask.FRI }
    else -> when (idx) { 0 -> WeekMask.MON; 1 -> WeekMask.TUE; 2 -> WeekMask.WED; 3 -> WeekMask.FRI; else -> WeekMask.SAT }
}

private fun weekdayLabel(idx: Int, totalDays: Int): String = when (weekdayMask(idx, totalDays)) {
    WeekMask.MON -> "Lundi"
    WeekMask.TUE -> "Mardi"
    WeekMask.WED -> "Mercredi"
    WeekMask.THU -> "Jeudi"
    WeekMask.FRI -> "Vendredi"
    WeekMask.SAT -> "Samedi"
    else -> "Dimanche"
}

private fun buildWarmupAdvice(groups: List<ExerciseMuscleGroup>, intent: SportIntent): String {
    val hasLower = groups.contains(ExerciseMuscleGroup.JAMBES_FESSIERS)
    val hasUpper = groups.any {
        it == ExerciseMuscleGroup.PECTORAUX || it == ExerciseMuscleGroup.DOS || it == ExerciseMuscleGroup.EPAULES
    }
    return when {
        intent == SportIntent.MOBILITY_RECOVERY -> "3 min respiration diaphragmatique + mobilité articulaire douce."
        hasLower && hasUpper -> "4 min : cercles hanches & épaules + 15 squats à vide + 8 pompes douces."
        hasLower -> "4 min : rotations chevilles/hanches, 12 fentes poids du corps + 15 squats progressifs."
        hasUpper -> "4 min : ouvertures thoraciques, rotations épaules + 10 pompes légères."
        else -> "3 min montée cardio progressive + gainage actif 30 s."
    }
}

private fun buildProgressionTip(intent: SportIntent, isBeginner: Boolean): String =
    when (intent) {
        SportIntent.HYPERTROPHY -> if (isBeginner) {
            "Semaine suivante : visez +1 à +2 reps sur chaque série proprement avant d'augmenter la charge."
        } else {
            "Double progression : dès que vous validez toutes les séries au max, ajoutez +2 kg ou 1 série."
        }
        SportIntent.FAT_LOSS ->
            "Réduisez les temps de repos de 5 à 10 s ou ajoutez 2 reps par exercice pour intensifier."
        SportIntent.CARDIO_ENDURANCE ->
            "Allongez de +3 min par semaine en conservant une respiration contrôlée."
        SportIntent.MOBILITY_RECOVERY ->
            "Gagnez en amplitude sans douleur sur les dernières secondes de maintien."
        SportIntent.AUTO_GUIDE ->
            "Notez vos répétitions réussies dans Aujourd'hui et augmentez doucement chaque semaine."
    }

private fun buildPostWorkoutAdvice(intent: SportIntent, estKcal: Int, targets: DailyTargets): String {
    val protDose = (targets.proteinG * 0.28).roundToInt().coerceIn(22, 45)
    val waterExtra = if (estKcal >= 350) "50 cl" else "30 cl"
    return when (intent) {
        SportIntent.HYPERTROPHY, SportIntent.AUTO_GUIDE ->
            "Post-séance conseillé : ~$protDose g de protéines + $waterExtra d'eau (dépense ~$estKcal kcal)."
        SportIntent.FAT_LOSS ->
            "Post-séance : ~$protDose g de protéines maigres + fibres, +$waterExtra d'eau (~$estKcal kcal brûlées)."
        SportIntent.CARDIO_ENDURANCE ->
            "Récupération : +$waterExtra d'eau riche en potassium/magnésium + glucides complexes."
        SportIntent.MOBILITY_RECOVERY ->
            "Hydratez-vous ($waterExtra d'eau) et privilégiez un repas digeste."
    }
}

private fun buildProgramRationale(
    profile: UserProfile,
    chosen: SportIntent,
    effective: SportIntent,
    equipment: EquipmentMode,
    weightDelta: Double
): String {
    val prefix = if (chosen == SportIntent.AUTO_GUIDE) "Choix auto du coach : " else "Réglage personnalisé : "
    return when {
        effective == SportIntent.HYPERTROPHY && weightDelta >= 1.0 ->
            "${prefix}priorité aux exercices polyarticulaires (${equipment.labelFr}) en 8–12 reps avec 90s de repos pour soutenir votre prise de masse (+${NumberFormatters.formatClean(weightDelta)} kg)."
        effective == SportIntent.FAT_LOSS || weightDelta <= -1.0 ->
            "${prefix}circuit rythmé en séries modérées à hautes (repos court 45s) sur ${equipment.labelFr} pour maximiser la dépense calorique tout en préservant le muscle."
        effective == SportIntent.CARDIO_ENDURANCE ->
            "${prefix}travail cardio & sangle abdominale adapté à votre niveau (${profile.activityLevel.labelFr})."
        effective == SportIntent.MOBILITY_RECOVERY ->
            "${prefix}mobilité articulaire, posture et récupération active sans charge traumatique."
        else ->
            "${prefix}programme équilibré force & tonicité (${equipment.labelFr}) ajusté à votre objectif (${profile.goalType.labelFr})."
    }
}

private fun buildNutritionSyncTip(intent: SportIntent, estKcal: Int, targets: DailyTargets): String =
    when (intent) {
        SportIntent.HYPERTROPHY, SportIntent.AUTO_GUIDE ->
            "~$estKcal kcal / séance · Visez ${NumberFormatters.formatClean(targets.proteinG)} g de protéines et ${NumberFormatters.formatMlOrCl(targets.waterMl)} d'eau (+50 cl après effort)."
        SportIntent.FAT_LOSS ->
            "~$estKcal kcal brûlées / séance · Conservez ${NumberFormatters.formatClean(targets.proteinG)} g de protéines pour protéger votre masse maigre."
        SportIntent.CARDIO_ENDURANCE ->
            "~$estKcal kcal brûlées / séance · Rechargez en glucides (${NumberFormatters.formatClean(targets.carbsG)} g) et électrolytes."
        SportIntent.MOBILITY_RECOVERY ->
            "Séance douce (~$estKcal kcal) compatible avec vos jours de repos sans casser la récupération."
    }

private fun buildSeed(
    profile: UserProfile,
    eq: EquipmentMode,
    intent: SportIntent,
    focus: MuscleFocus,
    days: Int
): Long {
    var h = 987654321L
    h = h * 31L + (profile.weightKg * 10).roundToInt()
    h = h * 31L + (profile.targetWeightKg * 10).roundToInt()
    h = h * 31L + profile.goalType.ordinal
    h = h * 31L + eq.ordinal
    h = h * 31L + intent.ordinal
    h = h * 31L + focus.ordinal
    h = h * 31L + days
    return h
}

private data class DayTemplateSpec(
    val dayLabel: String,
    val title: String,
    val weekMaskBit: Int,
    val groups: List<ExerciseMuscleGroup>
)
