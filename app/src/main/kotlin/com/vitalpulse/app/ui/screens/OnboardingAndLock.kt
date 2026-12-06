package com.vitalpulse.app.ui.screens

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.vitalpulse.app.domain.calculator.NumberFormatters
import com.vitalpulse.app.domain.calculator.NutritionCalculator
import com.vitalpulse.app.domain.model.ActivityLevel
import com.vitalpulse.app.domain.model.BiologicalSex
import com.vitalpulse.app.domain.model.NutritionGoalType
import com.vitalpulse.app.domain.model.UserProfile
import com.vitalpulse.app.ui.components.VitalCard
import com.vitalpulse.app.ui.theme.ProteinEmerald
import com.vitalpulse.app.ui.theme.PulseOrange
import com.vitalpulse.app.ui.theme.WaterCyan

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialProfile: UserProfile,
    onComplete: (UserProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    var name by remember { mutableStateOf(initialProfile.displayName) }
    var sex by remember { mutableStateOf(initialProfile.sex) }
    var ageText by remember { mutableStateOf(initialProfile.age.toString()) }
    var heightText by remember { mutableStateOf(initialProfile.heightCm.toString()) }
    var weightText by remember { mutableStateOf(NumberFormatters.formatClean(initialProfile.weightKg)) }
    var activity by remember { mutableStateOf(initialProfile.activityLevel) }
    var goalType by remember { mutableStateOf(initialProfile.goalType) }

    val draft = initialProfile.copy(
        displayName = name.ifBlank { "Moi" },
        sex = sex,
        age = ageText.toIntOrNull() ?: 24,
        heightCm = heightText.toIntOrNull() ?: 178,
        weightKg = weightText.replace(',', '.').toDoubleOrNull() ?: 74.0,
        targetWeightKg = weightText.replace(',', '.').toDoubleOrNull() ?: 74.0,
        activityLevel = activity,
        goalType = goalType,
        onboardingCompleted = true
    )
    val targets = remember(draft) { NutritionCalculator.calculateDailyTargets(draft) }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.secondaryContainer
                            )
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = PulseOrange
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Bienvenue sur VitalPulse",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = "Votre coach quotidien 100 % local : besoins nutritionnels intelligents, hydratation et to-do adaptative.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            VitalCard(modifier = Modifier.animateContentSize()) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Votre prénom") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BiologicalSex.entries.forEach { s ->
                        FilterChip(selected = sex == s, onClick = { sex = s }, label = { Text(s.labelFr) })
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { ageText = it },
                        label = { Text("Âge") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { heightText = it },
                        label = { Text("Taille (cm)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it },
                        label = { Text("Poids (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("Activité physique", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActivityLevel.entries.forEach { a ->
                        FilterChip(selected = activity == a, onClick = { activity = a }, label = { Text(a.labelFr) })
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("Objectif principal", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NutritionGoalType.entries.forEach { g ->
                        FilterChip(selected = goalType == g, onClick = { goalType = g }, label = { Text(g.labelFr) })
                    }
                }
            }

            VitalCard(borderColor = ProteinEmerald.copy(alpha = 0.45f)) {
                Text("Vos apports intelligents calculés :", style = MaterialTheme.typography.titleMedium, color = ProteinEmerald)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${targets.targetKcal} kcal/j · P ${NumberFormatters.formatClean(targets.proteinG)}g · G ${NumberFormatters.formatClean(targets.carbsG)}g · L ${NumberFormatters.formatClean(targets.fatsG)}g",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Eau recommandée : ${NumberFormatters.formatMlOrCl(targets.waterMl)} / jour · Fibres ${NumberFormatters.formatClean(targets.fiberG)}g",
                    style = MaterialTheme.typography.bodySmall,
                    color = WaterCyan
                )
            }

            Button(
                onClick = { onComplete(draft) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("Démarrer mon programme")
            }
        }
    }
}

@Composable
fun PinLockScreen(
    onSubmitPin: (String) -> Unit,
    modifier: Modifier = Modifier,
    biometricEnabled: Boolean = false,
    onBiometricUnlocked: () -> Unit = {}
) {
    var pin by remember { mutableStateOf("") }
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val canBiometric = remember(context, biometricEnabled) {
        biometricEnabled &&
            activity != null &&
            BiometricManager.from(context).canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun launchBiometricPrompt() {
        val hostActivity = activity ?: return
        val executor = ContextCompat.getMainExecutor(hostActivity)
        val prompt = BiometricPrompt(
            hostActivity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onBiometricUnlocked()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Déverrouiller VitalPulse")
            .setSubtitle("Confirmez votre identité par empreinte ou biométrie")
            .setNegativeButtonText("Utiliser le code PIN")
            .build()
        prompt.authenticate(info)
    }

    LaunchedEffect(canBiometric) {
        if (canBiometric) {
            launchBiometricPrompt()
        }
    }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = PulseOrange,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text("VitalPulse Verrouillé", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Saisissez votre code PIN personnel",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(20.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it },
                label = { Text("Code PIN") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                enabled = pin.length >= 4,
                onClick = { onSubmitPin(pin) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Déverrouiller")
            }
            if (canBiometric) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { launchBiometricPrompt() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Déverrouiller par biométrie")
                }
            }
        }
    }
}
