package com.vitalpulse.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomMigrationTest {

    @Test
    fun migrate1To2_preservesProfileAndValidatesRealRoomSchema() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "vitalpulse-migration-test.db"
        context.deleteDatabase(dbName)

        val schemaStream = requireNotNull(
            javaClass.classLoader?.getResourceAsStream(
                "com.vitalpulse.app.data.local.VitalPulseDatabase/1.json"
            )
        ) { "Exported v1 schema JSON not found on test classpath" }
        val schemaRoot = Json.parseToJsonElement(schemaStream.bufferedReader().use { it.readText() }).jsonObject
        val dbObj = schemaRoot["database"]!!.jsonObject
        val identityHash = dbObj["identityHash"]!!.jsonPrimitive.content
        val entities = dbObj["entities"]!!.jsonArray

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        entities.forEach { el ->
                            val e = el.jsonObject
                            val tableName = e["tableName"]!!.jsonPrimitive.content
                            val createSql = e["createSql"]!!.jsonPrimitive.content
                                .replace("\${TABLE_NAME}", tableName)
                            db.execSQL(createSql)
                            e["indices"]?.jsonArray?.forEach { idxEl ->
                                val idxSql = idxEl.jsonObject["createSql"]!!.jsonPrimitive.content
                                    .replace("\${TABLE_NAME}", tableName)
                                db.execSQL(idxSql)
                            }
                        }
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS room_master_table " +
                                "(id INTEGER PRIMARY KEY,identity_hash TEXT)"
                        )
                        db.execSQL(
                            "INSERT OR REPLACE INTO room_master_table (id,identity_hash) " +
                                "VALUES(42, '$identityHash')"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        helper.writableDatabase.use { v1Db ->
            v1Db.execSQL(
                """
                INSERT INTO user_profile (
                    id, displayName, sex, age, heightCm, weightKg, targetWeightKg,
                    activityLevel, goalType, customCaloriesKcal, customProteinG,
                    customCarbsG, customFatsG, customWaterMl, onboardingCompleted,
                    darkThemePreferred, dynamicColorEnabled, pinLockCode
                ) VALUES (
                    1, 'Sacha', 'HOMME', 25, 180, 75.5, 73.0,
                    'MODERE', 'MAINTIEN', NULL, NULL,
                    NULL, NULL, NULL, 1,
                    1, 0, NULL
                )
                """.trimIndent()
            )
        }
        helper.close()

        val roomDb = Room.databaseBuilder(context, VitalPulseDatabase::class.java, dbName)
            .addMigrations(
                VitalPulseDatabase.MIGRATION_1_2,
                VitalPulseDatabase.MIGRATION_2_3,
                VitalPulseDatabase.MIGRATION_3_4
            )
            .allowMainThreadQueries()
            .build()

        val profile = roomDb.profileDao().getProfileOnce()
        assertEquals("Sacha", profile?.displayName)
        assertEquals(75.5, profile?.weightKg ?: 0.0, 0.01)
        assertFalse(profile?.biometricLockEnabled ?: true)
        assertTrue(profile?.autoRecalculateNeedsOnWeightLog ?: false)
        assertFalse(profile?.restDayCalorieCyclingEnabled ?: true)
        assertFalse(profile?.darkThemePreferred ?: true)
        assertEquals(0, roomDb.profileDao().countWeightEntries())
        assertEquals(0, roomDb.foodDao().countMealCombos())
        assertEquals(0, roomDb.shoppingDao().getAllShoppingItemsOnce().size)
        roomDb.close()
    }

    @Test
    fun migrate2To3_preservesProfileLogsAndValidatesSchema() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "vitalpulse-migration-2-3.db"
        context.deleteDatabase(dbName)

        val schemaStream = requireNotNull(
            javaClass.classLoader?.getResourceAsStream(
                "com.vitalpulse.app.data.local.VitalPulseDatabase/2.json"
            )
        ) { "Exported v2 schema JSON not found on test classpath" }
        val schemaRoot = Json.parseToJsonElement(schemaStream.bufferedReader().use { it.readText() }).jsonObject
        val dbObj = schemaRoot["database"]!!.jsonObject
        val identityHash = dbObj["identityHash"]!!.jsonPrimitive.content
        val entities = dbObj["entities"]!!.jsonArray

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        entities.forEach { el ->
                            val e = el.jsonObject
                            val tableName = e["tableName"]!!.jsonPrimitive.content
                            val createSql = e["createSql"]!!.jsonPrimitive.content
                                .replace("\${TABLE_NAME}", tableName)
                            db.execSQL(createSql)
                            e["indices"]?.jsonArray?.forEach { idxEl ->
                                val idxSql = idxEl.jsonObject["createSql"]!!.jsonPrimitive.content
                                    .replace("\${TABLE_NAME}", tableName)
                                db.execSQL(idxSql)
                            }
                        }
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS room_master_table " +
                                "(id INTEGER PRIMARY KEY,identity_hash TEXT)"
                        )
                        db.execSQL(
                            "INSERT OR REPLACE INTO room_master_table (id,identity_hash) " +
                                "VALUES(42, '$identityHash')"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        helper.writableDatabase.use { v2Db ->
            v2Db.execSQL(
                """
                INSERT INTO user_profile (
                    id, displayName, sex, age, heightCm, weightKg, targetWeightKg,
                    activityLevel, goalType, customCaloriesKcal, customProteinG,
                    customCarbsG, customFatsG, customWaterMl, onboardingCompleted,
                    darkThemePreferred, dynamicColorEnabled, pinLockCode,
                    biometricLockEnabled, autoRecalculateNeedsOnWeightLog
                ) VALUES (
                    1, 'Sacha', 'HOMME', 25, 180, 74.0, 72.0,
                    'MODERE', 'MAINTIEN', NULL, NULL,
                    NULL, NULL, NULL, 1,
                    1, 0, NULL,
                    0, 1
                )
                """.trimIndent()
            )
        }
        helper.close()

        val roomDb = Room.databaseBuilder(context, VitalPulseDatabase::class.java, dbName)
            .addMigrations(VitalPulseDatabase.MIGRATION_2_3, VitalPulseDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()

        val profile = roomDb.profileDao().getProfileOnce()
        assertEquals("Sacha", profile?.displayName)
        assertEquals(-12, profile?.restDayKcalDeltaPct)
        assertEquals(8, profile?.trainingDayKcalDeltaPct)
        assertTrue(profile?.healthConnectStepsBonusEnabled ?: false)
        assertFalse(profile?.darkThemePreferred ?: true)
        assertEquals(0, roomDb.shoppingDao().getAllShoppingItemsOnce().size)
        roomDb.close()
    }
}
