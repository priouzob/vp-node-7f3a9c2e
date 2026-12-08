package com.vitalpulse.app.ui.screens

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vitalpulse.app.domain.calculator.HeatmapDayCell
import com.vitalpulse.app.domain.calculator.NutritionCalculator
import com.vitalpulse.app.domain.model.DailyTaskInstance
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.GoalCategory
import com.vitalpulse.app.domain.model.GoalItem
import com.vitalpulse.app.domain.model.GoalType
import com.vitalpulse.app.domain.model.HealthDailyActivity
import com.vitalpulse.app.domain.model.MacroGapSuggestion
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.domain.model.NutritionPer100
import com.vitalpulse.app.domain.model.NutritionTotals
import com.vitalpulse.app.domain.model.TaskCategory
import com.vitalpulse.app.domain.model.TaskProgressionSuggestion
import com.vitalpulse.app.domain.model.TaskType
import com.vitalpulse.app.domain.model.UserProfile
import com.vitalpulse.app.domain.model.WorkoutSetEntry
import com.vitalpulse.app.ui.components.ActivityHeatmapCard
import com.vitalpulse.app.ui.theme.VitalPulseTheme
import com.vitalpulse.app.ui.viewmodel.GoalFilterTab
import com.vitalpulse.app.ui.viewmodel.GoalsAction
import com.vitalpulse.app.ui.viewmodel.GoalsUiState
import com.vitalpulse.app.ui.viewmodel.NutritionAction
import com.vitalpulse.app.ui.viewmodel.NutritionUiState
import com.vitalpulse.app.ui.viewmodel.ProfileUiState
import com.vitalpulse.app.ui.viewmodel.TodayAction
import com.vitalpulse.app.ui.viewmodel.TodayUiState
import com.vitalpulse.app.ui.viewmodel.WorkoutRestTimerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class VitalPulseComposeUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val verticalListMatcher =
        hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    @Test
    fun todayScreen_waterAndProgressionActionsWork() {
        val today = LocalDate.now().toEpochDay()
        val task = DailyTaskInstance(
            id = 42L,
            dateEpochDay = today,
            title = "Faire 20 pompes",
            category = TaskCategory.SPORT,
            taskType = TaskType.INCREMENTAL,
            currentValue = 10.0,
            targetValue = 20.0,
            unit = "pompes",
            stepValue = 5.0,
            quickPresets = listOf(1.0, 5.0, 10.0),
            skipOnRestDays = true
        )
        val suggestion = TaskProgressionSuggestion(
            taskId = 42L,
            suggestedTargetValue = 25.0,
            consecutiveSuccessCount = 3,
            messageFr = "3 séances réussies ! Passer à 25 pompes ?"
        )
        val profile = UserProfile(displayName = "Sacha")
        val targets = NutritionCalculator.calculateDailyTargets(profile)
        val capturedActions = mutableListOf<TodayAction>()

        composeRule.setContent {
            VitalPulseTheme(darkTheme = true) {
                TodayScreenContent(
                    state = TodayUiState(
                        isLoading = false,
                        profile = profile,
                        targets = targets,
                        tasks = listOf(task),
                        progressionSuggestions = mapOf(42L to suggestion),
                        restTimer = WorkoutRestTimerState(
                            label = "Pompes",
                            totalSeconds = 60,
                            remainingSeconds = 45,
                            isRunning = true
                        )
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onAction = { capturedActions += it },
                    onNavigateToNutrition = {},
                    onNavigateToProfileUpdates = {}
                )
            }
        }

        composeRule.onNodeWithText("Bonjour Sacha").assertIsDisplayed()
        composeRule.onNode(verticalListMatcher).performScrollToNode(hasText("00:45"))
        composeRule.onNodeWithText("00:45").assertIsDisplayed()
        composeRule.onNode(verticalListMatcher).performTouchInput { swipeUp() }
        composeRule.onNodeWithText("Faire 20 pompes").assertIsDisplayed()
        composeRule.onNodeWithText("Passer").performClick()
        composeRule.waitForIdle()

        assertTrue(capturedActions.any { it is TodayAction.ApplyProgressionSuggestion })
    }

    @Test
    fun nutritionScreen_displaysCopyYesterdayAndQuickMacros() {
        val profile = UserProfile()
        val targets = NutritionCalculator.calculateDailyTargets(profile)
        var copiedYesterday = false

        composeRule.setContent {
            VitalPulseTheme(darkTheme = true) {
                NutritionScreenContent(
                    state = NutritionUiState(targets = targets),
                    snackbarHostState = SnackbarHostState(),
                    onAction = { action ->
                        if (action is NutritionAction.CopyYesterdayMeals) {
                            copiedYesterday = true
                        }
                    }
                )
            }
        }

        composeRule.onNodeWithText("Nutrition & Apports").assertIsDisplayed()
        composeRule.onNode(verticalListMatcher).performScrollToNode(hasText("Copier hier"))
        composeRule.onNodeWithText("Copier hier").performClick()
        assertTrue(copiedYesterday)
    }

    @Test
    fun todayScreen_displaysWorkoutSetsAndTriggersAddSet() {
        val today = LocalDate.now().toEpochDay()
        val task = DailyTaskInstance(
            id = 55L,
            dateEpochDay = today,
            title = "30 pompes",
            category = TaskCategory.SPORT,
            taskType = TaskType.INCREMENTAL,
            currentValue = 22.0,
            targetValue = 30.0,
            unit = "pompes",
            stepValue = 10.0,
            quickPresets = listOf(5.0, 10.0),
            setLogs = listOf(
                WorkoutSetEntry(setNumber = 1, value = 12.0),
                WorkoutSetEntry(setNumber = 2, value = 10.0)
            )
        )
        val profile = UserProfile(displayName = "Sacha")
        val actions = mutableListOf<TodayAction>()

        composeRule.setContent {
            VitalPulseTheme(darkTheme = true) {
                TodayScreenContent(
                    state = TodayUiState(
                        isLoading = false,
                        profile = profile,
                        targets = NutritionCalculator.calculateDailyTargets(profile),
                        tasks = listOf(task)
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onAction = { actions += it },
                    onNavigateToNutrition = {},
                    onNavigateToProfileUpdates = {}
                )
            }
        }

        composeRule.onNode(verticalListMatcher).performScrollToNode(hasText("Séries : 12 + 10 = 22 pompes"))
        composeRule.onNodeWithText("Séries : 12 + 10 = 22 pompes").assertIsDisplayed()
        composeRule.onNodeWithText("+ Série (10)").performClick()
        assertTrue(actions.any { it is TodayAction.AddWorkoutSet })
    }

    @Test
    fun goalsScreen_incrementsGoalAndSwitchesFilter() {
        val goal = GoalItem(
            id = 1L,
            title = "30 pompes de suite",
            category = GoalCategory.SPORT,
            goalType = GoalType.MILESTONE,
            currentValue = 20.0,
            targetValue = 30.0,
            unit = "pompes"
        )
        var updatedValue: Double? = null
        var selectedFilter: GoalFilterTab? = null

        composeRule.setContent {
            VitalPulseTheme(darkTheme = true) {
                GoalsScreenContent(
                    state = GoalsUiState(goals = listOf(goal)),
                    snackbarHostState = SnackbarHostState(),
                    onAction = { action ->
                        when (action) {
                            is GoalsAction.UpdateProgress -> updatedValue = action.newValue
                            is GoalsAction.SelectFilter -> selectedFilter = action.filter
                            else -> Unit
                        }
                    }
                )
            }
        }

        composeRule.onNodeWithText("30 pompes de suite").assertIsDisplayed()
        composeRule.onNodeWithText("+5").performClick()
        assertEquals(25.0, updatedValue ?: 0.0, 0.01)

        composeRule.onNodeWithText(GoalFilterTab.ACCOMPLIS.labelFr).performClick()
        assertEquals(GoalFilterTab.ACCOMPLIS, selectedFilter)
    }

    @Test
    fun profileScreen_rendersStatsAndRemindersTabs() {
        val profile = UserProfile(displayName = "Sacha")
        composeRule.setContent {
            VitalPulseTheme(darkTheme = true) {
                ProfileScreenContent(
                    state = ProfileUiState(
                        profile = profile,
                        targets = NutritionCalculator.calculateDailyTargets(profile)
                    ),
                    initialTab = 1,
                    snackbarHostState = SnackbarHostState(),
                    onAction = {},
                    onExportBackup = {},
                    onImportBackup = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithText("Enregistrer une pesée").assertIsDisplayed()
        composeRule.onNodeWithText("Rappels & Sécurité").performClick()
        composeRule.onNodeWithText("Rappels intelligents").assertIsDisplayed()
    }

    @Test
    fun nutritionScreen_displaysPlannedMealAndMacroSuggestionActions() {
        val profile = UserProfile()
        val targets = NutritionCalculator.calculateDailyTargets(profile)
        val today = LocalDate.now().toEpochDay()
        val planned = FoodLogEntry(
            id = 88L,
            dateEpochDay = today,
            mealSlot = MealSlot.DINER,
            foodNameSnapshot = "Poulet planifié",
            quantityLabel = "150 g",
            amountGramsOrMl = 150.0,
            nutrition = NutritionTotals(kcal = 250.0, proteinG = 45.0),
            isPlanned = true
        )
        val food = FoodItem(id = 9L, name = "Skyr 0%", per100 = NutritionPer100(kcal = 62.0, proteinG = 10.5))
        val suggestion = MacroGapSuggestion(
            food = food,
            title = "Skyr 0%",
            subtitle = "Suggestion protéinée",
            servingLabel = "1 pot",
            amountGramsOrMl = 150.0,
            nutrition = NutritionTotals(kcal = 93.0, proteinG = 15.8),
            matchReason = "+15.8 g protéines"
        )
        var confirmedId: Long? = null

        composeRule.setContent {
            VitalPulseTheme(darkTheme = true) {
                NutritionScreenContent(
                    state = NutritionUiState(
                        targets = targets,
                        plannedLogs = listOf(planned),
                        macroSuggestions = listOf(suggestion)
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onAction = { action ->
                        if (action is NutritionAction.ConfirmPlannedMeal) confirmedId = action.entryId
                    }
                )
            }
        }

        composeRule.onNode(verticalListMatcher).performScrollToNode(hasText("Que manger pour boucler mes macros ?"))
        composeRule.onNodeWithText("Que manger pour boucler mes macros ?").assertIsDisplayed()
        composeRule.onNode(verticalListMatcher).performScrollToNode(hasText("Poulet planifié (Dîner)"))
        composeRule.onNodeWithText("Consommé").performClick()
        assertEquals(88L, confirmedId)
    }

    @Test
    fun activityHeatmapCard_displays16WeekSummaryLabel() {
        val today = LocalDate.now().toEpochDay()
        val cells = (0 until 112).map { idx ->
            HeatmapDayCell(
                dateEpochDay = today - idx,
                level = if (idx % 3 == 0) 3 else 0,
                isRestDay = false,
                completedTasks = if (idx % 3 == 0) 3 else 0,
                totalTasks = 3
            )
        }
        composeRule.setContent {
            VitalPulseTheme(darkTheme = true) {
                ActivityHeatmapCard(cells = cells)
            }
        }
        composeRule.onNodeWithText("Régularité sur 16 semaines").assertIsDisplayed()
    }

    @Test
    fun todayScreen_displaysStepsCardAndPureWaterWithBottleButton() {
        val captured = mutableListOf<TodayAction>()
        val targets = NutritionCalculator.calculateDailyTargets(UserProfile())
        composeRule.setContent {
            VitalPulseTheme(darkTheme = true) {
                TodayScreenContent(
                    state = TodayUiState(isLoading = false, targets = targets),
                    snackbarHostState = SnackbarHostState(),
                    onAction = { captured += it },
                    onNavigateToNutrition = {},
                    onNavigateToProfileUpdates = {}
                )
            }
        }

        composeRule.onNode(verticalListMatcher).performScrollToNode(hasText("Eau pure"))
        composeRule.onNodeWithText("Bouteille...").assertIsDisplayed()
        composeRule.onNode(verticalListMatcher).performScrollToNode(hasText("Pas du jour"))
        composeRule.onNodeWithText("+2 500").performClick()
        composeRule.waitForIdle()

        assertTrue(captured.any { it is TodayAction.AdjustSteps && it.deltaSteps == 2500L })
    }

    @Test
    fun nutritionScreen_displaysPhotoRepasAndSeparateWaterAndDrinksSlots() {
        val captured = mutableListOf<NutritionAction>()
        val targets = NutritionCalculator.calculateDailyTargets(UserProfile())
        composeRule.setContent {
            VitalPulseTheme(darkTheme = true) {
                NutritionScreenContent(
                    state = NutritionUiState(targets = targets),
                    snackbarHostState = SnackbarHostState(),
                    onAction = { captured += it }
                )
            }
        }

        composeRule.onNode(verticalListMatcher).performScrollToNode(hasText("Photo repas"))
        composeRule.onNodeWithText("Photo repas").performClick()
        composeRule.waitForIdle()
        assertTrue(captured.any { it is NutritionAction.OpenMealPhotoScanner })

        composeRule.onNode(verticalListMatcher).performScrollToNode(hasText("Boissons"))
        composeRule.onNodeWithText("Boissons").assertIsDisplayed()
        composeRule.onNodeWithText("Eau").assertIsDisplayed()
    }

    @Test
    fun todayScreen_futureDateShowsZeroStepsAndDoesNotCarryOverPreviousDaySteps() {
        val targets = NutritionCalculator.calculateDailyTargets(UserProfile())
        val futureDate = LocalDate.now().plusDays(2)
        composeRule.setContent {
            VitalPulseTheme(darkTheme = true) {
                TodayScreenContent(
                    state = TodayUiState(
                        isLoading = false,
                        selectedDate = futureDate,
                        targets = targets,
                        healthActivity = HealthDailyActivity(steps = 4000L, activeKcal = 160)
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onAction = {},
                    onNavigateToNutrition = {},
                    onNavigateToProfileUpdates = {}
                )
            }
        }

        composeRule.onNode(verticalListMatcher).performScrollToNode(hasText("0 / 10000 pas (0 %)"))
        composeRule.onNodeWithText("0 / 10000 pas (0 %)").assertIsDisplayed()
        composeRule.onNodeWithText("Journée à venir — compteur à 0 pas, aucun report des jours précédents").assertIsDisplayed()
    }
}
