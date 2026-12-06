package com.vitalpulse.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.vitalpulse.app.MainActivity
import com.vitalpulse.app.data.repository.VitalPulseRepository
import com.vitalpulse.app.data.repository.WidgetTodaySnapshot
import com.vitalpulse.app.domain.calculator.NumberFormatters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.LocalDate

@EntryPoint
@InstallIn(SingletonComponent::class)
interface VitalWidgetEntryPoint {
    fun repository(): VitalPulseRepository
}

class VitalGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = EntryPointAccessors
            .fromApplication(context.applicationContext, VitalWidgetEntryPoint::class.java)
            .repository()
        val snapshot = repo.getQuickWidgetSnapshot(LocalDate.now())

        provideContent {
            GlanceTheme {
                VitalWidgetContent(context = context, snapshot = snapshot)
            }
        }
    }
}

@Composable
private fun VitalWidgetContent(
    context: Context,
    snapshot: WidgetTodaySnapshot
) {
    val size = LocalSize.current
    val showTasks = size.height >= 150.dp
    val openTodayIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    val bgColor = ColorProvider(Color(0xFF0F172A))
    val surfaceColor = ColorProvider(Color(0xFF1E293B))
    val titleColor = ColorProvider(Color(0xFFF8FAFC))
    val subtleColor = ColorProvider(Color(0xFF94A3B8))
    val orangeColor = ColorProvider(Color(0xFFF97316))
    val cyanColor = ColorProvider(Color(0xFF0EA5E9))
    val emeraldColor = ColorProvider(Color(0xFF22C55E))

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bgColor)
            .cornerRadius(20.dp)
            .padding(12.dp)
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .clickable(actionStartActivity(openTodayIntent)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = "VitalPulse",
                    style = TextStyle(color = orangeColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "${snapshot.kcalToday} / ${snapshot.targetKcal} kcal",
                    style = TextStyle(color = titleColor, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                val waterNow = NumberFormatters.formatMlOrCl(snapshot.waterMlToday)
                val waterTarget = NumberFormatters.formatMlOrCl(snapshot.targetWaterMl)
                Text(
                    text = "$waterNow / $waterTarget",
                    style = TextStyle(color = cyanColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "${snapshot.completedTasksCount}/${snapshot.totalTasksCount} tâches",
                    style = TextStyle(color = subtleColor, fontSize = 11.sp)
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                text = "+25 cl eau",
                onClick = actionRunCallback<WidgetWaterAction>(
                    actionParametersOf(WidgetWaterAction.KEY_DELTA_ML to 250)
                ),
                colors = ButtonDefaults.buttonColors(
                    backgroundColor = ColorProvider(Color(0xFF0C4A6E)),
                    contentColor = ColorProvider(Color(0xFFBAE6FD))
                ),
                modifier = GlanceModifier.defaultWeight()
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            Button(
                text = "+50 cl eau",
                onClick = actionRunCallback<WidgetWaterAction>(
                    actionParametersOf(WidgetWaterAction.KEY_DELTA_ML to 500)
                ),
                colors = ButtonDefaults.buttonColors(
                    backgroundColor = ColorProvider(Color(0xFF075985)),
                    contentColor = ColorProvider(Color(0xFFE0F2FE))
                ),
                modifier = GlanceModifier.defaultWeight()
            )
        }

        if (showTasks) {
            Spacer(modifier = GlanceModifier.height(8.dp))
            if (snapshot.pendingTasks.isEmpty()) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(surfaceColor)
                        .cornerRadius(12.dp)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "Toutes les tâches du jour sont terminées !",
                        style = TextStyle(color = emeraldColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    )
                }
            } else {
                snapshot.pendingTasks.forEach { task ->
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .background(surfaceColor)
                            .cornerRadius(10.dp)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .clickable(
                                actionRunCallback<WidgetToggleTaskAction>(
                                    actionParametersOf(WidgetToggleTaskAction.KEY_TASK_ID to task.id)
                                )
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "[ ] ${task.title}",
                            style = TextStyle(color = titleColor, fontSize = 12.sp),
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight()
                        )
                        Text(
                            text = "Valider",
                            style = TextStyle(color = orangeColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

class WidgetWaterAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val deltaMl = parameters[KEY_DELTA_ML] ?: 250
        val repo = EntryPointAccessors
            .fromApplication(context.applicationContext, VitalWidgetEntryPoint::class.java)
            .repository()
        repo.addWaterIntake(LocalDate.now(), deltaMl)
        VitalGlanceWidget().update(context, glanceId)
    }

    companion object {
        val KEY_DELTA_ML = ActionParameters.Key<Int>("delta_ml")
    }
}

class WidgetToggleTaskAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val taskId = parameters[KEY_TASK_ID] ?: return
        val repo = EntryPointAccessors
            .fromApplication(context.applicationContext, VitalWidgetEntryPoint::class.java)
            .repository()
        repo.toggleTaskCompleted(taskId)
        VitalGlanceWidget().update(context, glanceId)
    }

    companion object {
        val KEY_TASK_ID = ActionParameters.Key<Long>("task_id")
    }
}

class VitalGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = VitalGlanceWidget()
}
