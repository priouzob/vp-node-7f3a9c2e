package com.vitalpulse.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import com.vitalpulse.app.data.local.VitalPulseDatabase
import com.vitalpulse.app.data.local.dao.FoodDao
import com.vitalpulse.app.data.local.dao.GoalDao
import com.vitalpulse.app.data.local.dao.PlannerDao
import com.vitalpulse.app.data.local.dao.ProfileDao
import com.vitalpulse.app.data.local.dao.ShoppingDao
import com.vitalpulse.app.widget.GlanceWidgetRefresher
import com.vitalpulse.app.widget.WidgetRefresher
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        prettyPrint = true
    }

    @Provides
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @Singleton
    @Named("standardClient")
    fun provideStandardOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Provides
    @Singleton
    @Named("noRedirectClient")
    fun provideNoRedirectOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): VitalPulseDatabase =
        Room.databaseBuilder(
            context,
            VitalPulseDatabase::class.java,
            "vitalpulse.db"
        )
            .addMigrations(
                VitalPulseDatabase.MIGRATION_1_2,
                VitalPulseDatabase.MIGRATION_2_3,
                VitalPulseDatabase.MIGRATION_3_4
            )
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .build()

    @Provides
    @Singleton
    fun provideWidgetRefresher(@ApplicationContext context: Context): WidgetRefresher =
        GlanceWidgetRefresher(context)
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseDaosModule {

    @Provides
    fun provideProfileDao(db: VitalPulseDatabase): ProfileDao = db.profileDao()

    @Provides
    fun provideFoodDao(db: VitalPulseDatabase): FoodDao = db.foodDao()

    @Provides
    fun providePlannerDao(db: VitalPulseDatabase): PlannerDao = db.plannerDao()

    @Provides
    fun provideGoalDao(db: VitalPulseDatabase): GoalDao = db.goalDao()

    @Provides
    fun provideShoppingDao(db: VitalPulseDatabase): ShoppingDao = db.shoppingDao()
}
