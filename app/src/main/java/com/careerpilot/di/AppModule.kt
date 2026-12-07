package com.careerpilot.di

import android.content.Context
import androidx.room.Room
import com.careerpilot.core.database.CareerPilotDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.io.File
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
        isLenient = true
        encodeDefaults = true
        explicitNulls = false
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun provideHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): CareerPilotDatabase =
        Room.databaseBuilder(context, CareerPilotDatabase::class.java, "careerpilot.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun conversationDao(db: CareerPilotDatabase) = db.conversationDao()

    @Provides
    fun messageDao(db: CareerPilotDatabase) = db.messageDao()

    @Provides
    fun jobDao(db: CareerPilotDatabase) = db.jobDao()

    @Provides
    fun applicationDao(db: CareerPilotDatabase) = db.applicationDao()

    @Provides
    fun documentDao(db: CareerPilotDatabase) = db.documentDao()

    @Provides
    fun workflowDao(db: CareerPilotDatabase) = db.workflowDao()

    @Provides
    fun memoryDao(db: CareerPilotDatabase) = db.memoryDao()

    @Provides
    fun profileDao(db: CareerPilotDatabase) = db.profileDao()

    @Provides
    fun taskLedgerDao(db: CareerPilotDatabase) = db.taskLedgerDao()

    @Provides
    @Singleton
    @Named("cacheDir")
    fun provideCacheDir(@ApplicationContext context: Context): File =
        File(context.cacheDir, "careerpilot").apply { mkdirs() }
}
