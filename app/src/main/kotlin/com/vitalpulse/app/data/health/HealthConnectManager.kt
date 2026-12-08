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

    suspend fun refreshTodayActivity(): HealthDailyActivity = refreshRecentDays(daysBack = 7)

    suspend fun refreshRecentDays(daysBack: Int = 7): HealthDailyActivity {
        val client = resolveReadyClient()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        if (client == null) {
            return configStore.getActivityForDate(today, today)
        }
        val now = Instant.now()
        var todayResult = configStore.getActivityForDate(today, today)
        for (offset in 0 until daysBack.coerceIn(1, 30)) {
            val targetDate = today.minusDays(offset.toLong())
            val synced = queryAndStoreDate(client, targetDate, today, zone, now)
            if (offset == 0) {
                todayResult = synced
            }
        }
        return todayResult
    }

    suspend fun refreshDateActivity(date: LocalDate): HealthDailyActivity {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        if (date.isAfter(today)) {
            return configStore.getActivityForDate(date, today)
        }
        val client = resolveReadyClient() ?: return configStore.getActivityForDate(date, today)
        return queryAndStoreDate(client, date, today, zone, Instant.now())
    }

    private suspend fun resolveReadyClient(): HealthConnectClient? {
        if (!isAvailable()) {
            configStore.saveHealthPermissionsMeta(sdkAvailable = false, permissionsGranted = false)
            return null
        }
        val client = getClientOrNull()
        if (client == null) {
            configStore.saveHealthPermissionsMeta(sdkAvailable = false, permissionsGranted = false)
            return null
        }
        val granted = runCatching {
            val perms = client.permissionController.getGrantedPermissions()
            requiredPermissions.all { it in perms }
        }.getOrDefault(false)
        configStore.saveHealthPermissionsMeta(sdkAvailable = true, permissionsGranted = granted)
        return if (granted) client else null
    }

    private suspend fun queryAndStoreDate(
        client: HealthConnectClient,
        date: LocalDate,
        today: LocalDate,
        zone: ZoneId,
        now: Instant
    ): HealthDailyActivity {
        val existing = configStore.getActivityForDate(date, today)
        val start = date.atStartOfDay(zone).toInstant()
        val rawEnd = date.plusDays(1).atStartOfDay(zone).toInstant()
        val end = if (date == today && now.isAfter(start) && now.isBefore(rawEnd)) now else rawEnd
        if (!end.isAfter(start)) return existing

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
            val hcSteps = (aggregate[StepsRecord.COUNT_TOTAL] ?: 0L).coerceAtLeast(0L)
            val rawHcKcal = aggregate[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]
                ?.inKilocalories
                ?.roundToInt()
                ?.coerceAtLeast(0)
            val hcKcal = rawHcKcal?.takeIf { it > 0 } ?: estimateActiveKcalFromSteps(hcSteps)

            val resolvedSteps = if (existing.isManualOverride) {
                maxOf(hcSteps, existing.steps)
            } else {
                hcSteps
            }
            val resolvedKcal = if (existing.isManualOverride) {
                maxOf(hcKcal, estimateActiveKcalFromSteps(resolvedSteps))
            } else {
                hcKcal
            }

            HealthDailyActivity(
                steps = resolvedSteps,
                activeKcal = resolvedKcal,
                lastSyncMillis = System.currentTimeMillis(),
                sdkAvailable = true,
                permissionsGranted = true,
                isManualOverride = existing.isManualOverride && existing.steps > hcSteps
            )
        }.getOrElse {
            existing.copy(
                sdkAvailable = true,
                permissionsGranted = true,
                lastSyncMillis = System.currentTimeMillis()
            )
        }
        configStore.recordHealthActivity(result, date.toEpochDay())
        return result
    }

    private fun getClientOrNull(): HealthConnectClient? = runCatching {
        if (!isAvailable()) null else HealthConnectClient.getOrCreate(context)
    }.getOrNull()

    private fun estimateActiveKcalFromSteps(steps: Long): Int =
        ((steps.coerceAtLeast(0L) / 1000.0) * 40.0).roundToInt()
}
