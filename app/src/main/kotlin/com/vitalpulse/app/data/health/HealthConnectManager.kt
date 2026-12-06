package com.vitalpulse.app.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.vitalpulse.app.data.local.SecureUpdaterConfigStore
import com.vitalpulse.app.domain.model.HealthDailyActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class HealthConnectManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val configStore: SecureUpdaterConfigStore
) {
    val requiredPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class)
    )

    fun getSdkStatus(): Int = runCatching {
        HealthConnectClient.getSdkStatus(context)
    }.getOrDefault(HealthConnectClient.SDK_UNAVAILABLE)

    fun isAvailable(): Boolean = getSdkStatus() == HealthConnectClient.SDK_AVAILABLE

    suspend fun hasAllPermissions(): Boolean {
        val client = getClientOrNull() ?: return false
        return runCatching {
            val granted = client.permissionController.getGrantedPermissions()
            requiredPermissions.all { it in granted }
        }.getOrDefault(false)
    }

    suspend fun refreshTodayActivity(): HealthDailyActivity {
        val existing = configStore.getCurrentTodayActivity()
        val available = isAvailable()
        if (!available) {
            val unavailable = existing.copy(sdkAvailable = false, permissionsGranted = false)
            configStore.recordHealthActivity(unavailable)
            return unavailable
        }
        val client = getClientOrNull() ?: run {
            val unavailable = existing.copy(sdkAvailable = false, permissionsGranted = false)
            configStore.recordHealthActivity(unavailable)
            return unavailable
        }
        val granted = runCatching {
            val perms = client.permissionController.getGrantedPermissions()
            requiredPermissions.all { it in perms }
        }.getOrDefault(false)

        if (!granted) {
            val state = existing.copy(
                sdkAvailable = true,
                permissionsGranted = false
            )
            configStore.recordHealthActivity(state)
            return state
        }

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val start = today.atStartOfDay(zone).toInstant()
        val end = Instant.now()

        val result = runCatching {
            val aggregate = client.aggregate(
                AggregateRequest(
                    metrics = setOf(
                        StepsRecord.COUNT_TOTAL,
                        ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,
                        TotalCaloriesBurnedRecord.ENERGY_TOTAL
                    ),
                    timeRangeFilter = TimeRangeFilter.between(start, end)
                )
            )
            val steps = aggregate[StepsRecord.COUNT_TOTAL] ?: 0L
            val activeEnergyKcal = aggregate[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]
                ?.inKilocalories
                ?.roundToInt()
                ?: estimateActiveKcalFromSteps(steps)
            HealthDailyActivity(
                steps = maxOf(steps.coerceAtLeast(0L), existing.steps),
                activeKcal = maxOf(activeEnergyKcal.coerceAtLeast(0), existing.activeKcal),
                lastSyncMillis = System.currentTimeMillis(),
                sdkAvailable = true,
                permissionsGranted = true
            )
        }.getOrElse {
            existing.copy(
                sdkAvailable = true,
                permissionsGranted = true,
                lastSyncMillis = System.currentTimeMillis()
            )
        }
        configStore.recordHealthActivity(result, today.toEpochDay())
        return result
    }

    private fun getClientOrNull(): HealthConnectClient? = runCatching {
        if (!isAvailable()) null else HealthConnectClient.getOrCreate(context)
    }.getOrNull()

    private fun estimateActiveKcalFromSteps(steps: Long): Int =
        ((steps.coerceAtLeast(0L) / 1000.0) * 40.0).roundToInt()
}
