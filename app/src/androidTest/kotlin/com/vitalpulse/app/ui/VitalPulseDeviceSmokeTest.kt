package com.vitalpulse.app.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vitalpulse.app.domain.calculator.NutritionCalculator
import com.vitalpulse.app.domain.model.UserProfile
import com.vitalpulse.app.ui.screens.TodayScreenContent
import com.vitalpulse.app.ui.theme.VitalPulseTheme
import com.vitalpulse.app.ui.viewmodel.TodayUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VitalPulseDeviceSmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun todayScreenRendersUserGreeting() {
        val profile = UserProfile(displayName = "Sacha")
        composeRule.setContent {
            VitalPulseTheme(darkTheme = true) {
                TodayScreenContent(
                    state = TodayUiState(
                        isLoading = false,
                        profile = profile,
                        targets = NutritionCalculator.calculateDailyTargets(profile)
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onAction = {},
                    onNavigateToNutrition = {},
                    onNavigateToProfileUpdates = {}
                )
            }
        }
        composeRule.onNodeWithText("Bonjour Sacha").assertIsDisplayed()
    }
}
