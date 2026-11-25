package com.orbit.app.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `reminders` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `triggerAtEpochMs` INTEGER NOT NULL,
                `isAlarm` INTEGER NOT NULL,
                `recurrence` TEXT NOT NULL,
                `recurrenceDaysMask` INTEGER NOT NULL,
                `isEnabled` INTEGER NOT NULL,
                `snoozeMinutes` INTEGER NOT NULL,
                `createdAtEpochMs` INTEGER NOT NULL,
                `lastFiredAtEpochMs` INTEGER
            )
            """.trimIndent()
        )
    }
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideOrbitDatabase(
        @ApplicationContext context: Context
    ): OrbitDatabase {
        return Room.databaseBuilder(
            context,
            OrbitDatabase::class.java,
            "orbit.db"
        )
            .addMigrations(MIGRATION_1_2)
            .build()
    }

    @Provides
    fun provideAppMetadataDao(database: OrbitDatabase): AppMetadataDao = database.appMetadataDao()

    @Provides
    fun provideReminderDao(database: OrbitDatabase): ReminderDao = database.reminderDao()
}
