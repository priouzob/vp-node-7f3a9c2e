package com.vitalpulse.app.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

interface WidgetRefresher {
    suspend fun refreshWidgets()
}

object NoOpWidgetRefresher : WidgetRefresher {
    override suspend fun refreshWidgets() = Unit
}

@Singleton
class GlanceWidgetRefresher @Inject constructor(
    @ApplicationContext private val context: Context
) : WidgetRefresher {
    override suspend fun refreshWidgets() {
        runCatching {
            VitalGlanceWidget().updateAll(context)
        }
    }
}
