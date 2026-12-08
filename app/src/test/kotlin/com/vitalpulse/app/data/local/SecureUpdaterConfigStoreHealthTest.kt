package com.vitalpulse.app.data.local

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vitalpulse.app.domain.model.HealthDailyActivity
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class SecureUpdaterConfigStoreHealthTest {

    private lateinit var store: SecureUpdaterConfigStore

    @Before
    fun setup() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        store = SecureUpdaterConfigStore(ctx)
    }

    @Test
    fun `midnight rollover preserves yesterday 4000 steps separately from today 112 steps and zero future steps`() {
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)
        val inTwoDays = today.plusDays(2)

        store.recordHealthActivity(
            HealthDailyActivity(steps = 4000L, activeKcal = 160, sdkAvailable = true, permissionsGranted = true),
            epochDay = yesterday.toEpochDay()
        )
        store.recordHealthActivity(
            HealthDailyActivity(steps = 112L, activeKcal = 4, sdkAvailable = true, permissionsGranted = true),
            epochDay = today.toEpochDay()
        )

        val yesterdayStored = store.getActivityForDate(yesterday, today)
        val todayStored = store.getActivityForDate(today, today)
        val futureStored = store.getActivityForDate(inTwoDays, today)

        assertEquals(4000L, yesterdayStored.steps)
        assertEquals(160, yesterdayStored.activeKcal)
        assertEquals(112L, todayStored.steps)
        assertEquals(4, todayStored.activeKcal)
        assertEquals(0L, futureStored.steps)
        assertEquals(0, futureStored.activeKcal)
    }

    @Test
    fun `manual edits modify only target past or present day and ignore future dates`() {
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)
        val wednesday = today.plusDays(2)

        store.setManualStepsForDate(yesterday, 4000L, today)
        store.setManualStepsForDate(today, 112L, today)
        store.adjustManualStepsForDate(yesterday, 500L, today)
        store.setManualStepsForDate(wednesday, 9000L, today)

        assertEquals(4500L, store.getActivityForDate(yesterday, today).steps)
        assertEquals(112L, store.getActivityForDate(today, today).steps)
        assertEquals(0L, store.getActivityForDate(wednesday, today).steps)
    }

    @Test
    fun `updating health permission metadata does not wipe previously stored steps`() {
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)

        store.recordHealthActivity(
            HealthDailyActivity(steps = 4200L, activeKcal = 168),
            epochDay = yesterday.toEpochDay()
        )
        store.saveHealthPermissionsMeta(sdkAvailable = true, permissionsGranted = false)

        val resolved = store.getActivityForDate(yesterday, today)
        assertEquals(4200L, resolved.steps)
        assertEquals(168, resolved.activeKcal)
    }
}
