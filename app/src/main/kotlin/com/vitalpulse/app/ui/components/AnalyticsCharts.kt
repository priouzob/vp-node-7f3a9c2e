package com.vitalpulse.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vitalpulse.app.domain.calculator.DailyAnalyticsPoint
import com.vitalpulse.app.domain.calculator.HeatmapDayCell
import com.vitalpulse.app.domain.calculator.NumberFormatters
import com.vitalpulse.app.domain.model.WeightEntry
import com.vitalpulse.app.ui.theme.ProteinEmerald
import com.vitalpulse.app.ui.theme.PulseOrange
import com.vitalpulse.app.ui.theme.WaterCyan

@Composable
fun WeightTrendChartCard(
    entries: List<WeightEntry>,
    targetWeightKg: Double,
    latestWeightKg: Double,
    weightDeltaKg: Double?,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val primaryColor = PulseOrange

    VitalCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Courbe de poids", style = MaterialTheme.typography.titleMedium)
                val targetFmt = NumberFormatters.formatClean(targetWeightKg)
                val curFmt = NumberFormatters.formatClean(latestWeightKg)
                Text(
                    text = "Actuel : $curFmt kg · Cible : $targetFmt kg",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (weightDeltaKg != null) {
                val sign = if (weightDeltaKg > 0) "+" else ""
                val badgeColor = if (weightDeltaKg <= 0.0) ProteinEmerald else PulseOrange
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "$sign${NumberFormatters.formatClean(weightDeltaKg)} kg",
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        if (entries.isEmpty()) {
            Text(
                text = "Enregistrez vos pesées ci-dessous pour visualiser votre progression et ajuster automatiquement vos besoins.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val weights = entries.map { it.weightKg } + targetWeightKg
            val minW = (weights.minOrNull() ?: 60.0) - 1.5
            val maxW = (weights.maxOrNull() ?: 80.0) + 1.5
            val span = (maxW - minW).coerceAtLeast(2.0)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                val padY = 12.dp.toPx()
                val usableH = (size.height - padY * 2).coerceAtLeast(10f)
                fun yFor(w: Double): Float {
                    val norm = ((w - minW) / span).toFloat().coerceIn(0f, 1f)
                    return size.height - padY - (norm * usableH)
                }

                val targetY = yFor(targetWeightKg)
                drawLine(
                    color = ProteinEmerald.copy(alpha = 0.7f),
                    start = Offset(0f, targetY),
                    end = Offset(size.width, targetY),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                )

                val coords = if (entries.size == 1) {
                    listOf(Offset(size.width * 0.5f, yFor(entries.first().weightKg)))
                } else {
                    entries.mapIndexed { idx, item ->
                        val x = (idx.toFloat() / (entries.size - 1).toFloat()) * size.width
                        Offset(x, yFor(item.weightKg))
                    }
                }

                if (coords.size >= 2) {
                    val fillPath = Path().apply {
                        moveTo(coords.first().x, size.height)
                        coords.forEach { lineTo(it.x, it.y) }
                        lineTo(coords.last().x, size.height)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(primaryColor.copy(alpha = 0.28f), Color.Transparent)
                        )
                    )

                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        coords.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(
                        path = linePath,
                        color = primaryColor,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                coords.forEach { pt ->
                    drawCircle(color = trackColor, radius = 5.5.dp.toPx(), center = pt)
                    drawCircle(color = primaryColor, radius = 3.8.dp.toPx(), center = pt)
                }
            }
        }
    }
}

@Composable
fun DailyBarsChartCard(
    title: String,
    subtitle: String,
    points: List<DailyAnalyticsPoint>,
    targetValue: Double,
    accentColor: Color,
    valueExtractor: (DailyAnalyticsPoint) -> Double,
    modifier: Modifier = Modifier
) {
    val mutedTrack = MaterialTheme.colorScheme.surfaceContainerHigh

    VitalCard(modifier = modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))

        val values = points.map(valueExtractor)
        val maxVal = maxOf(targetValue * 1.15, values.maxOrNull() ?: targetValue, 1.0)

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        ) {
            if (points.isEmpty()) return@Canvas
            val barSpacing = 4.dp.toPx()
            val count = points.size.coerceAtLeast(1)
            val barWidth = ((size.width - barSpacing * (count - 1)) / count).coerceAtLeast(2f)

            val targetY = size.height - ((targetValue / maxVal).toFloat().coerceIn(0f, 1f) * size.height)
            drawLine(
                color = accentColor.copy(alpha = 0.65f),
                start = Offset(0f, targetY),
                end = Offset(size.width, targetY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
            )

            values.forEachIndexed { idx, v ->
                val x = idx * (barWidth + barSpacing)
                drawRoundRect(
                    color = mutedTrack,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
                val h = ((v / maxVal).toFloat().coerceIn(0f, 1f)) * size.height
                if (h > 0f) {
                    val color = if (v >= targetValue && targetValue > 0.0) ProteinEmerald else accentColor
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, size.height - h),
                        size = Size(barWidth, h),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
fun ActivityHeatmapCard(
    cells: List<HeatmapDayCell>,
    modifier: Modifier = Modifier
) {
    val emptyColor = MaterialTheme.colorScheme.surfaceContainerHigh
    VitalCard(modifier = modifier) {
        Text("Régularité sur 16 semaines", style = MaterialTheme.typography.titleMedium)
        Text(
            text = "${cells.count { it.level == 3 }} jour(s) à 80%+ · ${cells.count { it.isRestDay }} repos",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))

        val columns = cells.chunked(7)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            columns.forEach { week ->
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    week.forEach { cell ->
                        val color = when (cell.level) {
                            3 -> ProteinEmerald
                            2 -> WaterCyan.copy(alpha = 0.65f)
                            1 -> PulseOrange.copy(alpha = 0.65f)
                            else -> emptyColor
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(13.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(color)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeatmapLegendItem(emptyColor, "0%")
            HeatmapLegendItem(PulseOrange.copy(alpha = 0.65f), "Partiel")
            HeatmapLegendItem(WaterCyan.copy(alpha = 0.65f), "Repos")
            HeatmapLegendItem(ProteinEmerald, "80-100%")
        }
    }
}

@Composable
private fun HeatmapLegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
