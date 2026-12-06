package com.vitalpulse.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restaurant
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vitalpulse.app.domain.model.UpdateCheckState
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.ui.screens.GoalsScreen
import com.vitalpulse.app.ui.screens.NutritionScreen
import com.vitalpulse.app.ui.screens.OnboardingScreen
import com.vitalpulse.app.ui.screens.PinLockScreen
import com.vitalpulse.app.ui.screens.PlannerScreen
import com.vitalpulse.app.ui.screens.ProfileScreen
import com.vitalpulse.app.ui.screens.TodayScreen
import com.vitalpulse.app.ui.theme.VitalPulseTheme
import com.vitalpulse.app.ui.viewmodel.GoalsViewModel
import com.vitalpulse.app.ui.viewmodel.NutritionAction
import com.vitalpulse.app.ui.viewmodel.NutritionViewModel
import com.vitalpulse.app.ui.viewmodel.PlannerViewModel
import com.vitalpulse.app.ui.viewmodel.ProfileAction
import com.vitalpulse.app.ui.viewmodel.ProfileViewModel
import com.vitalpulse.app.ui.viewmodel.TodayAction
import com.vitalpulse.app.ui.viewmodel.TodayViewModel
import dagger.hilt.android.AndroidEntryPoint

enum class VitalTab(val labelFr: String, val icon: ImageVector) {
    AUJOURDHUI("Aujourd'hui", Icons.Rounded.Checklist),
    NUTRITION("Nutrition", Icons.Rounded.Restaurant),
    PLANNING("Planning", Icons.Rounded.CalendarMonth),
    OBJECTIFS("Objectifs", Icons.Rounded.EmojiEvents),
    PROFIL("Profil", Icons.Rounded.Person)
}

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialTab = when (intent?.getStringExtra("open_tab")) {
            "nutrition" -> VitalTab.NUTRITION
            "planning" -> VitalTab.PLANNING
            "objectifs" -> VitalTab.OBJECTIFS
            "profil" -> VitalTab.PROFIL
            else -> VitalTab.AUJOURDHUI
        }
        val initialAction = intent?.getStringExtra("open_action")
        setContent {
            VitalPulseRoot(initialTab = initialTab, initialAction = initialAction)
        }
    }
}

@Composable
private fun VitalPulseRoot(initialTab: VitalTab, initialAction: String?) {
    val profileViewModel: ProfileViewModel = hiltViewModel()
    val profileState by profileViewModel.uiState.collectAsStateWithLifecycle()

    VitalPulseTheme(
        darkTheme = profileState.profile.darkThemePreferred,
        dynamicColor = profileState.profile.dynamicColorEnabled
    ) {
        when {
            profileState.requiresPinUnlock -> {
                PinLockScreen(
                    biometricEnabled = profileState.profile.biometricLockEnabled,
                    onSubmitPin = { pin -> profileViewModel.onAction(ProfileAction.VerifyPin(pin)) },
                    onBiometricUnlocked = { profileViewModel.onAction(ProfileAction.UnlockWithBiometric) }
                )
            }
            !profileState.profile.onboardingCompleted -> {
                OnboardingScreen(
                    initialProfile = profileState.profile,
                    onComplete = { updated -> profileViewModel.onAction(ProfileAction.SaveProfile(updated)) }
                )
            }
            else -> {
                VitalMainShell(
                    profileViewModel = profileViewModel,
                    hasUpdateBadge = profileState.checkState is UpdateCheckState.UpdateAvailable,
                    initialTab = initialTab,
                    initialAction = initialAction
                )
            }
        }
    }
}

@Composable
private fun VitalMainShell(
    profileViewModel: ProfileViewModel,
    hasUpdateBadge: Boolean,
    initialTab: VitalTab,
    initialAction: String?
) {
    var currentTab by rememberSaveable {
        mutableStateOf(initialTab)
    }
    var profileInitialSubTab by rememberSaveable {
        mutableIntStateOf(if (initialTab == VitalTab.PROFIL) 2 else 0)
    }
    var shortcutActionHandled by rememberSaveable { mutableStateOf(false) }

    val todayViewModel: TodayViewModel = hiltViewModel()
    val nutritionViewModel: NutritionViewModel = hiltViewModel()
    val plannerViewModel: PlannerViewModel = hiltViewModel()
    val goalsViewModel: GoalsViewModel = hiltViewModel()
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(initialAction) {
        if (!shortcutActionHandled && !initialAction.isNullOrBlank()) {
            shortcutActionHandled = true
            when (initialAction) {
                "add_water_250" -> todayViewModel.onAction(TodayAction.AddWater(250))
                "scan_barcode" -> {
                    currentTab = VitalTab.NUTRITION
                    nutritionViewModel.onAction(NutritionAction.OpenBarcodeScanner(MealSlot.DEJEUNER))
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 2.dp
            ) {
                VitalTab.entries.forEach { tab ->
                    val isSelected = currentTab == tab
                    val showBadge = tab == VitalTab.PROFIL && hasUpdateBadge
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.14f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "tabScale_${tab.name}"
                    )
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (tab == VitalTab.PROFIL && currentTab != VitalTab.PROFIL) {
                                profileInitialSubTab = 0
                            }
                            currentTab = tab
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        icon = {
                            Box(
                                modifier = Modifier.graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                            ) {
                                if (showBadge) {
                                    BadgedBox(badge = { Badge() }) {
                                        Icon(tab.icon, contentDescription = tab.labelFr)
                                    }
                                } else {
                                    Icon(tab.icon, contentDescription = tab.labelFr)
                                }
                            }
                        },
                        label = { Text(tab.labelFr, maxLines = 1) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            AnimatedContent(
                targetState = currentTab,
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 28 })
                        .togetherWith(fadeOut(tween(150)))
                },
                label = "mainTabTransition"
            ) { tab ->
                when (tab) {
                    VitalTab.AUJOURDHUI -> TodayScreen(
                        viewModel = todayViewModel,
                        onNavigateToNutrition = { currentTab = VitalTab.NUTRITION },
                        onNavigateToProfileUpdates = {
                            profileInitialSubTab = 2
                            currentTab = VitalTab.PROFIL
                        }
                    )
                    VitalTab.NUTRITION -> NutritionScreen(viewModel = nutritionViewModel)
                    VitalTab.PLANNING -> PlannerScreen(viewModel = plannerViewModel)
                    VitalTab.OBJECTIFS -> GoalsScreen(viewModel = goalsViewModel)
                    VitalTab.PROFIL -> ProfileScreen(
                        viewModel = profileViewModel,
                        initialTab = profileInitialSubTab
                    )
                }
            }
        }
    }
}
