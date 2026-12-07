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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restaurant
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vitalpulse.app.domain.model.UpdateCheckState
import com.vitalpulse.app.ui.screens.GoalsScreen
import com.vitalpulse.app.ui.screens.NutritionScreen
import com.vitalpulse.app.ui.screens.OnboardingScreen
import com.vitalpulse.app.ui.screens.PinLockScreen
import com.vitalpulse.app.ui.screens.PlannerScreen
import com.vitalpulse.app.ui.screens.ProfileScreen
import com.vitalpulse.app.ui.screens.SportScreen
import com.vitalpulse.app.ui.screens.TodayScreen
import com.vitalpulse.app.ui.theme.VitalPulseTheme
import com.vitalpulse.app.ui.viewmodel.GoalsViewModel
import com.vitalpulse.app.ui.viewmodel.NutritionViewModel
import com.vitalpulse.app.ui.viewmodel.PlannerViewModel
import com.vitalpulse.app.ui.viewmodel.ProfileAction
import com.vitalpulse.app.ui.viewmodel.ProfileViewModel
import com.vitalpulse.app.ui.viewmodel.SportViewModel
import com.vitalpulse.app.ui.viewmodel.TodayAction
import com.vitalpulse.app.ui.viewmodel.TodayViewModel
import dagger.hilt.android.AndroidEntryPoint

enum class VitalTab(val labelFr: String, val icon: ImageVector) {
    AUJOURDHUI("Aujourd'hui", Icons.Rounded.Checklist),
    NUTRITION("Nutrition", Icons.Rounded.Restaurant),
    SPORT("Sport", Icons.Rounded.FitnessCenter),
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
            "sport" -> VitalTab.SPORT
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
    var pendingBarcodeLaunch by rememberSaveable { mutableStateOf(false) }

    val todayViewModel: TodayViewModel = hiltViewModel()
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(initialAction) {
        if (!shortcutActionHandled && !initialAction.isNullOrBlank()) {
            shortcutActionHandled = true
            when (initialAction) {
                "add_water_250" -> todayViewModel.onAction(TodayAction.AddWater(250))
                "scan_barcode" -> {
                    currentTab = VitalTab.NUTRITION
                    pendingBarcodeLaunch = true
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 2.dp,
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .height(66.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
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
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (tab == VitalTab.PROFIL && currentTab != VitalTab.PROFIL) {
                                        profileInitialSubTab = 0
                                    }
                                    currentTab = tab
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 44.dp, height = 28.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                                ) {
                                    val iconTint = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    if (showBadge) {
                                        BadgedBox(badge = { Badge() }) {
                                            Icon(
                                                tab.icon,
                                                contentDescription = tab.labelFr,
                                                tint = iconTint,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            tab.icon,
                                            contentDescription = tab.labelFr,
                                            tint = iconTint,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = tab.labelFr,
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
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
                    fadeIn(tween(95)).togetherWith(fadeOut(tween(70)))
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
                    VitalTab.NUTRITION -> {
                        val nutritionViewModel: NutritionViewModel = hiltViewModel()
                        NutritionScreen(
                            viewModel = nutritionViewModel,
                            launchBarcodeOnOpen = pendingBarcodeLaunch,
                            onBarcodeHandled = { pendingBarcodeLaunch = false }
                        )
                    }
                    VitalTab.SPORT -> {
                        val sportViewModel: SportViewModel = hiltViewModel()
                        SportScreen(viewModel = sportViewModel)
                    }
                    VitalTab.PLANNING -> {
                        val plannerViewModel: PlannerViewModel = hiltViewModel()
                        PlannerScreen(viewModel = plannerViewModel)
                    }
                    VitalTab.OBJECTIFS -> {
                        val goalsViewModel: GoalsViewModel = hiltViewModel()
                        GoalsScreen(viewModel = goalsViewModel)
                    }
                    VitalTab.PROFIL -> ProfileScreen(
                        viewModel = profileViewModel,
                        initialTab = profileInitialSubTab
                    )
                }
            }
        }
    }
}
