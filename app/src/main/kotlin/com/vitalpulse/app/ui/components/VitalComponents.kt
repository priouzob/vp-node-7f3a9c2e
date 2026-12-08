package com.vitalpulse.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.vitalpulse.app.domain.calculator.FoodSearchMatcher
import com.vitalpulse.app.domain.calculator.NumberFormatters
import com.vitalpulse.app.domain.model.DailyPercentages
import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.DailyTaskInstance
import com.vitalpulse.app.domain.model.HealthDailyActivity
import com.vitalpulse.app.domain.model.NutritionTotals
import com.vitalpulse.app.domain.model.TaskCategory
import com.vitalpulse.app.domain.model.TaskProgressionSuggestion
import com.vitalpulse.app.domain.model.TaskType
import com.vitalpulse.app.domain.model.WeekDaySummary
import com.vitalpulse.app.ui.theme.AlertRed
import com.vitalpulse.app.ui.theme.CarbsViolet
import com.vitalpulse.app.ui.theme.FatsAmber
import com.vitalpulse.app.ui.theme.ProteinEmerald
import com.vitalpulse.app.ui.theme.PulseOrange
import com.vitalpulse.app.ui.theme.VitalPulseTheme
import com.vitalpulse.app.ui.theme.WaterCyan
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun rememberConsumeSheetVerticalDragConnection(): NestedScrollConnection = remember {
    object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset = Offset(0f, available.y)

        override suspend fun onPostFling(
            consumed: Velocity,
            available: Velocity
        ): Velocity = Velocity(0f, available.y)
    }
}

@Composable
fun VitalCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.985f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "vitalCardPressScale"
    )

    val resolvedContainerColor = if (containerColor.alpha < 0.99f) {
        containerColor.compositeOver(MaterialTheme.colorScheme.surface)
    } else {
        containerColor
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(shape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = androidx.compose.foundation.LocalIndication.current,
                            onClick = onClick
                        )
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = resolvedContainerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailing()
    }
}

@Composable
fun MacroProgressBar(
    label: String,
    current: Double,
    target: Double,
    unit: String,
    percentage: Double,
    accentColor: Color,
    modifier: Modifier = Modifier,
    isMaxLimit: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val fraction = if (target > 0.0) (current / target).toFloat().coerceIn(0f, 1f) else 0f
    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "macroBar_$label"
    )
    val overLimit = isMaxLimit && current > target && target > 0
    val barColor = if (overLimit) AlertRed else accentColor

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentColor.copy(alpha = 0.06f))
                        .clickable(onClick = onClick)
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                } else {
                    Modifier.padding(vertical = 2.dp)
                }
            ),
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(barColor)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${NumberFormatters.formatClean(current)} / ${NumberFormatters.formatClean(target)} $unit",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = barColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = NumberFormatters.formatPercent(percentage),
                        style = MaterialTheme.typography.labelSmall,
                        color = barColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                if (onClick != null) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Voir les aliments pour $label",
                        tint = barColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFraction)
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(barColor)
            )
        }
    }
}

@Composable
fun CalorieHeroCard(
    intake: NutritionTotals,
    targets: DailyTargets,
    percentages: DailyPercentages,
    modifier: Modifier = Modifier,
    cyclingLabel: String? = null,
    healthActivityLabel: String? = null,
    onOpenNutrition: () -> Unit = {}
) {
    val kcalRatio = if (targets.targetKcal > 0) {
        (intake.kcal / targets.targetKcal.toDouble()).toFloat().coerceIn(0f, 1.1f)
    } else 0f
    val animatedSweep by animateFloatAsState(
        targetValue = kcalRatio.coerceAtMost(1f) * 260f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "calorieRing"
    )
    val animatedKcal by animateIntAsState(
        targetValue = intake.kcal.roundToInt(),
        animationSpec = tween(durationMillis = 500),
        label = "calorieCounter"
    )
    val remaining = (targets.targetKcal - intake.kcal.roundToInt())
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val ringColor = if (remaining < 0) AlertRed else PulseOrange
    val ringBrush = if (remaining < 0) {
        Brush.sweepGradient(listOf(AlertRed, FatsAmber, AlertRed))
    } else {
        Brush.sweepGradient(listOf(PulseOrange, FatsAmber, ProteinEmerald, PulseOrange))
    }

    VitalCard(
        modifier = modifier,
        borderColor = PulseOrange.copy(alpha = 0.28f),
        onClick = onOpenNutrition
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(118.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(110.dp)) {
                    val stroke = 11.dp.toPx()
                    val inset = stroke / 2f
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(
                        color = trackColor,
                        startAngle = 140f,
                        sweepAngle = 260f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = ringBrush,
                        startAngle = 140f,
                        sweepAngle = animatedSweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$animatedKcal",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "/ ${targets.targetKcal} kcal",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = NumberFormatters.formatPercent(percentages.kcalPct),
                        style = MaterialTheme.typography.labelSmall,
                        color = ringColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MacroProgressBar(
                    label = "Protéines",
                    current = intake.proteinG,
                    target = targets.proteinG,
                    unit = "g",
                    percentage = percentages.proteinPct,
                    accentColor = ProteinEmerald
                )
                MacroProgressBar(
                    label = "Glucides",
                    current = intake.carbsG,
                    target = targets.carbsG,
                    unit = "g",
                    percentage = percentages.carbsPct,
                    accentColor = CarbsViolet
                )
                MacroProgressBar(
                    label = "Lipides",
                    current = intake.fatsG,
                    target = targets.fatsG,
                    unit = "g",
                    percentage = percentages.fatsPct,
                    accentColor = FatsAmber
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (remaining >= 0) "Reste aujourd'hui : $remaining kcal" else "Dépassement : ${-remaining} kcal",
                style = MaterialTheme.typography.bodySmall,
                color = if (remaining >= 0) MaterialTheme.colorScheme.onSurfaceVariant else AlertRed
            )
            Text(
                text = "Fibres ${NumberFormatters.formatClean(intake.fiberG)}/${NumberFormatters.formatClean(targets.fiberG)}g · Ca ${NumberFormatters.formatPercent(percentages.calciumPct)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
        if (!cyclingLabel.isNullOrBlank() || !healthActivityLabel.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!cyclingLabel.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ProteinEmerald.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = cyclingLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ProteinEmerald,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (!healthActivityLabel.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = WaterCyan.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = healthActivityLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = WaterCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HydrationQuickCard(
    waterMl: Int,
    targetWaterMl: Int,
    onAddWater: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onAddBottleWater: ((Int, String) -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    var showBottleDialog by remember { mutableStateOf(false) }
    val pct = if (targetWaterMl > 0) (waterMl * 100.0 / targetWaterMl) else 0.0
    val fraction = if (targetWaterMl > 0) (waterMl.toFloat() / targetWaterMl.toFloat()).coerceIn(0f, 1f) else 0f
    val animProgress by animateFloatAsState(
        targetValue = fraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "waterProgress"
    )
    val animatedWater by animateIntAsState(
        targetValue = waterMl,
        animationSpec = tween(durationMillis = 420),
        label = "waterCounter"
    )

    VitalCard(
        modifier = modifier,
        borderColor = WaterCyan.copy(alpha = 0.32f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(WaterCyan.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WaterDrop,
                        contentDescription = null,
                        tint = WaterCyan
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Eau pure",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${NumberFormatters.formatMlOrCl(animatedWater)} / ${NumberFormatters.formatMlOrCl(targetWaterMl)} (${NumberFormatters.formatPercent(pct)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = WaterCyan,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Robinet en 1 tap ou eau en bouteille",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            FilledTonalIconButton(
                onClick = { onAddWater(-250) },
                enabled = waterMl > 0
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Retirer un verre d'eau"
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animProgress)
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(WaterCyan)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                200 to "+20 cl",
                250 to "+1 verre (25 cl)",
                330 to "+33 cl",
                500 to "+50 cl"
            ).forEach { (ml, label) ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = WaterCyan.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, WaterCyan.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAddWater(ml)
                        }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = WaterCyan,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            if (onAddBottleWater != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, WaterCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showBottleDialog = true
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WaterDrop,
                            contentDescription = null,
                            tint = WaterCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Bouteille...",
                            style = MaterialTheme.typography.labelMedium,
                            color = WaterCyan,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    if (showBottleDialog && onAddBottleWater != null) {
        BottleWaterDialog(
            onDismiss = { showBottleDialog = false },
            onConfirm = { ml, name ->
                onAddBottleWater(ml, name)
                showBottleDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BottleWaterDialog(
    onDismiss: () -> Unit,
    onConfirm: (volumeMl: Int, bottleName: String) -> Unit
) {
    var bottleName by remember { mutableStateOf("") }
    var volumeClText by remember { mutableStateOf("50") }
    val parsedCl = volumeClText.replace(',', '.').toDoubleOrNull()?.coerceIn(5.0, 300.0)
    val volumeMl = parsedCl?.let { (it * 10.0).roundToInt() } ?: 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajouter une eau en bouteille") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choisissez une marque ou saisissez le nom de votre bouteille :",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = bottleName,
                    onValueChange = { bottleName = it },
                    label = { Text("Nom de la bouteille") },
                    placeholder = { Text("Ex: Cristaline, Evian, Volvic, Hépar...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FoodSearchMatcher.bottledWaterPresets.take(9).forEach { preset ->
                        FilterChip(
                            selected = bottleName.equals(preset, ignoreCase = true),
                            onClick = { bottleName = preset },
                            label = { Text(preset) }
                        )
                    }
                }
                OutlinedTextField(
                    value = volumeClText,
                    onValueChange = { volumeClText = it },
                    label = { Text("Volume (cl)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("25", "33", "50", "75", "100", "150").forEach { clStr ->
                        val label = if (clStr == "100") "1 L" else if (clStr == "150") "1,5 L" else "$clStr cl"
                        FilterChip(
                            selected = volumeClText == clStr,
                            onClick = { volumeClText = clStr },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(volumeMl, bottleName.trim()) },
                enabled = bottleName.isNotBlank() && volumeMl > 0
            ) {
                Text("Ajouter")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StepsQuickCard(
    healthActivity: HealthDailyActivity,
    onAdjustSteps: (Long) -> Unit,
    onSetSteps: (Long) -> Unit,
    onSyncOrConnectHealth: () -> Unit,
    modifier: Modifier = Modifier,
    stepGoal: Long = 10_000L,
    selectedDate: LocalDate = LocalDate.now()
) {
    val haptics = LocalHapticFeedback.current
    var showManualDialog by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val isFutureDate = selectedDate.isAfter(today)
    val steps = if (isFutureDate) 0L else healthActivity.steps.coerceAtLeast(0L)
    val activeKcal = if (isFutureDate) 0 else healthActivity.activeKcal.coerceAtLeast(0)
    val dateFmt = remember { DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH) }
    val cardTitle = when {
        selectedDate == today -> "Pas du jour"
        selectedDate == today.minusDays(1) -> "Pas d'hier"
        isFutureDate -> "Pas à venir (${selectedDate.format(dateFmt)})"
        else -> "Pas du ${selectedDate.format(dateFmt)}"
    }
    val safeGoal = stepGoal.coerceAtLeast(1L)
    val pct = (steps * 100.0 / safeGoal)
    val fraction = (steps.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f)
    val animProgress by animateFloatAsState(
        targetValue = fraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "stepsProgress"
    )
    val animatedSteps by animateIntAsState(
        targetValue = steps.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        animationSpec = tween(durationMillis = 420),
        label = "stepsCounter"
    )
    val estKm = NumberFormatters.formatClean(steps * 0.00075)

    VitalCard(
        modifier = modifier,
        borderColor = ProteinEmerald.copy(alpha = 0.32f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ProteinEmerald.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.DirectionsWalk,
                        contentDescription = null,
                        tint = ProteinEmerald
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = cardTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$animatedSteps / $safeGoal pas (${NumberFormatters.formatPercent(pct)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = ProteinEmerald,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "~$estKm km · +$activeKcal kcal actives",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (!isFutureDate) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onSyncOrConnectHealth,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = if (healthActivity.permissionsGranted) {
                                "Synchroniser Health Connect"
                            } else {
                                "Connecter Health Connect"
                            },
                            tint = if (healthActivity.permissionsGranted) ProteinEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { showManualDialog = true },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Saisir mes pas"
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animProgress)
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(ProteinEmerald)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        if (isFutureDate) {
            Text(
                text = "Journée à venir — compteur à 0 pas, aucun report des jours précédents",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (steps > 0L) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAdjustSteps(-500L)
                            }
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "-500",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                listOf(
                    1_000L to "+1 000",
                    2_500L to "+2 500",
                    5_000L to "+5 000"
                ).forEach { (delta, label) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ProteinEmerald.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, ProteinEmerald.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAdjustSteps(delta)
                            }
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = ProteinEmerald,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, ProteinEmerald.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showManualDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, tint = ProteinEmerald, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Saisir",
                            style = MaterialTheme.typography.labelMedium,
                            color = ProteinEmerald,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = when {
                    healthActivity.permissionsGranted -> "Synchronisé jour par jour avec Health Connect"
                    healthActivity.sdkAvailable -> "Touchez ↻ pour connecter Health Connect ou ajoutez vos pas ici"
                    else -> "Ajout rapide ou manuel (~40 kcal actives / 1 000 pas)"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showManualDialog && !isFutureDate) {
        ManualStepsDialog(
            initialSteps = steps,
            titleLabel = cardTitle,
            onDismiss = { showManualDialog = false },
            onConfirm = { newSteps ->
                onSetSteps(newSteps)
                showManualDialog = false
            }
        )
    }
}

@Composable
private fun ManualStepsDialog(
    initialSteps: Long,
    titleLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    var stepsText by remember(initialSteps) {
        mutableStateOf(if (initialSteps > 0L) initialSteps.toString() else "")
    }
    val parsedSteps = stepsText.filter { it.isDigit() }.toLongOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(titleLabel) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Indiquez votre total de pas pour cette journée :",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = stepsText,
                    onValueChange = { stepsText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nombre de pas") },
                    placeholder = { Text("Ex: 8500") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(parsedSteps ?: 0L) },
                enabled = parsedSteps != null
            ) {
                Text("Valider")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdaptiveTaskCard(
    task: DailyTaskInstance,
    onToggleDone: () -> Unit,
    onIncrement: (Double) -> Unit,
    onDuplicateClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
    onEditClick: () -> Unit = {},
    linkedFoodSummary: String? = null,
    progressionSuggestion: TaskProgressionSuggestion? = null,
    onAcceptProgression: (() -> Unit)? = null,
    onDismissProgression: (() -> Unit)? = null,
    onStartRestTimer: ((Int) -> Unit)? = null,
    onAddWorkoutSet: ((Double) -> Unit)? = null,
    onRemoveLastSet: (() -> Unit)? = null
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val categoryColor = when (task.category) {
        TaskCategory.HYDRATATION -> WaterCyan
        TaskCategory.ALIMENTATION -> ProteinEmerald
        TaskCategory.SPORT -> PulseOrange
        TaskCategory.HABITUDE -> CarbsViolet
    }
    val categoryIcon: ImageVector = when (task.category) {
        TaskCategory.HYDRATATION -> Icons.Rounded.LocalDrink
        TaskCategory.ALIMENTATION -> Icons.Rounded.Restaurant
        TaskCategory.SPORT -> Icons.Rounded.FitnessCenter
        TaskCategory.HABITUDE -> Icons.Rounded.TaskAlt
    }
    val checkBg by animateColorAsState(
        targetValue = if (task.isCompleted) categoryColor else Color.Transparent,
        label = "checkBg_${task.id}"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (task.isCompleted) 1.06f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "checkScale_${task.id}"
    )
    val baseCardColor = MaterialTheme.colorScheme.surfaceContainerLow
    val cardBg by animateColorAsState(
        targetValue = when {
            task.isSkippedForRest -> MaterialTheme.colorScheme.surfaceContainerHigh
            task.isCompleted -> categoryColor.copy(alpha = 0.09f).compositeOver(baseCardColor)
            else -> baseCardColor
        },
        label = "taskBg_${task.id}"
    )
    val haptics = LocalHapticFeedback.current

    VitalCard(
        modifier = modifier,
        containerColor = cardBg,
        borderColor = if (task.isCompleted) categoryColor.copy(alpha = 0.40f) else MaterialTheme.colorScheme.outlineVariant
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable(enabled = !task.isSkippedForRest) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleDone()
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .graphicsLayer {
                            scaleX = checkScale
                            scaleY = checkScale
                        }
                        .clip(CircleShape)
                        .background(checkBg)
                        .border(2.dp, if (task.isSkippedForRest) MaterialTheme.colorScheme.outline else categoryColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (task.isCompleted) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Tâche terminée",
                            tint = Color(0xFF0B1120),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = categoryIcon,
                        contentDescription = null,
                        tint = categoryColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = task.category.labelFr + (task.scheduledTime?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = categoryColor
                    )
                    if (task.isSkippedForRest) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Hotel,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Repos",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (task.isSkippedForRest) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (task.isCompleted || task.isSkippedForRest) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (task.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = task.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!linkedFoodSummary.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ProteinEmerald.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = linkedFoodSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = ProteinEmerald,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                if (task.category == TaskCategory.SPORT && task.setLogs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = PulseOrange.copy(alpha = 0.12f)
                        ) {
                            val seq = task.setLogs.joinToString(" + ") { NumberFormatters.formatClean(it.value) }
                            val total = NumberFormatters.formatClean(task.setLogs.sumOf { it.value })
                            Text(
                                text = "Séries : $seq = $total ${task.unit}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PulseOrange,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (onRemoveLastSet != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onRemoveLastSet() }
                            ) {
                                Text(
                                    text = "Annuler série",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Options de la tâche",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Modifier cette tâche") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onEditClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Dupliquer / étendre vers d'autres jours") },
                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onDuplicateClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Supprimer pour ce jour") },
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onDeleteClick()
                        }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = !task.isSkippedForRest &&
                (task.taskType == TaskType.INCREMENTAL || task.taskType == TaskType.HYDRATION)
        ) {
            Column(modifier = Modifier.padding(top = 10.dp)) {
                val animProg by animateFloatAsState(
                    targetValue = task.progressFraction,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "taskProg_${task.id}"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${NumberFormatters.formatAmountWithUnit(task.currentValue, task.unit)} / ${NumberFormatters.formatAmountWithUnit(task.targetValue, task.unit)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = NumberFormatters.formatPercent((task.progressFraction * 100.0)),
                        style = MaterialTheme.typography.labelMedium,
                        color = categoryColor,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animProg)
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(categoryColor)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                val steps = task.quickPresets.ifEmpty { listOf(task.stepValue) }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = task.currentValue > 0.0) {
                                onIncrement(-task.stepValue)
                            }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "-${NumberFormatters.formatClean(task.stepValue)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    steps.forEach { preset ->
                        val chipLabel = if (task.taskType == TaskType.HYDRATION) {
                            "+${NumberFormatters.formatMlOrCl(preset.roundToInt())}"
                        } else {
                            "+${NumberFormatters.formatClean(preset)} ${task.unit}"
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = categoryColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, categoryColor.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onIncrement(preset) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = categoryColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = chipLabel.removePrefix("+"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = categoryColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    if (task.category == TaskCategory.SPORT && onAddWorkoutSet != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = PulseOrange.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, PulseOrange.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onAddWorkoutSet(task.stepValue) }
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+ Série (${NumberFormatters.formatClean(task.stepValue)})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PulseOrange,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    if (task.category == TaskCategory.SPORT && onStartRestTimer != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onStartRestTimer(60) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = "Chrono repos 60s",
                                    tint = PulseOrange,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Repos 60s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PulseOrange
                                )
                            }
                        }
                    }
                }
            }
        }

        if (progressionSuggestion != null && onAcceptProgression != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ProteinEmerald.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, ProteinEmerald.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoGraph,
                        contentDescription = null,
                        tint = ProteinEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = progressionSuggestion.messageFr,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ProteinEmerald,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onAcceptProgression)
                    ) {
                        Text(
                            text = "Passer",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF0B1120),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    if (onDismissProgression != null) {
                        IconButton(
                            onClick = onDismissProgression,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Ignorer la suggestion",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        if (!task.isSkippedForRest && task.taskType == TaskType.NUTRITION) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (task.isCompleted) {
                    categoryColor.copy(alpha = 0.14f).compositeOver(baseCardColor)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                border = BorderStroke(
                    1.dp,
                    if (task.isCompleted) categoryColor.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onToggleDone)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (task.isCompleted) Icons.Rounded.Check else Icons.Rounded.Restaurant,
                        contentDescription = null,
                        tint = if (task.isCompleted) categoryColor else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (task.isCompleted) "Loggé dans Nutrition · Appuyer pour annuler" else "Valider & logger dans Nutrition",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (task.isCompleted) categoryColor else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun WeekDayStrip(
    days: List<WeekDaySummary>,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = LocalDate.now()
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        days.forEach { summary ->
            val date = LocalDate.ofEpochDay(summary.dateEpochDay)
            val isSelected = date == selectedDate
            val isToday = date == today
            val dayLetter = date.dayOfWeek
                .getDisplayName(TextStyle.NARROW, Locale.FRENCH)
                .uppercase(Locale.FRENCH)

            val bg = when {
                isSelected -> MaterialTheme.colorScheme.primary
                summary.isRestDay -> MaterialTheme.colorScheme.surfaceContainerHigh
                else -> MaterialTheme.colorScheme.surfaceContainerLow
            }
            val fg = when {
                isSelected -> MaterialTheme.colorScheme.onPrimary
                else -> MaterialTheme.colorScheme.onSurface
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = bg,
                border = when {
                    isSelected -> null
                    isToday -> BorderStroke(1.5.dp, PulseOrange)
                    else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                },
                modifier = Modifier
                    .weight(1f)
                    .height(72.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelectDate(date) }
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = dayLetter,
                        style = MaterialTheme.typography.labelSmall,
                        color = fg.copy(alpha = 0.78f)
                    )
                    Text(
                        text = date.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = fg,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        if (summary.isRestDay) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) fg else FatsAmber)
                            )
                        } else if (summary.totalTasks > 0 && summary.completedTasks == summary.totalTasks) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) fg else ProteinEmerald)
                            )
                        } else if (summary.totalTasks > 0) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) fg.copy(alpha = 0.7f) else WaterCyan)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WorkoutRestTimerCard(
    label: String,
    remainingSeconds: Int,
    totalSeconds: Int,
    isRunning: Boolean,
    onTogglePause: () -> Unit,
    onAddSeconds: (Int) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeTotal = totalSeconds.coerceAtLeast(1)
    val frac = (remainingSeconds.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val clockText = "%02d:%02d".format(mins, secs)

    VitalCard(
        modifier = modifier,
        borderColor = PulseOrange.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = PulseOrange)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Récupération · $label",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = clockText,
                        style = MaterialTheme.typography.headlineSmall,
                        color = PulseOrange,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onAddSeconds(15) }
                ) {
                    Text(
                        text = "+15s",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
                FilledTonalIconButton(onClick = onTogglePause, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isRunning) "Pause" else "Reprendre"
                    )
                }
                IconButton(onClick = onStop, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Rounded.Stop, contentDescription = "Arrêter le chrono")
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(frac)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(PulseOrange)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CalorieHeroPreview() {
    VitalPulseTheme(darkTheme = true) {
        CalorieHeroCard(
            intake = NutritionTotals(kcal = 1420.0, proteinG = 95.0, carbsG = 145.0, fatsG = 48.0, fiberG = 18.0),
            targets = DailyTargets(1750, 2500, 2400, 148.0, 290.0, 72.0, 26.0, 60.0, 34.0, 5.0, 2600, 1000.0, 8.0, 90.0, 3500.0),
            percentages = DailyPercentages(kcalPct = 59.2, proteinPct = 64.2, carbsPct = 50.0, fatsPct = 66.7, calciumPct = 42.0),
            modifier = Modifier.padding(16.dp)
        )
    }
}
