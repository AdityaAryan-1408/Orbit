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

private val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `captured_notifications` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `notificationKey` TEXT NOT NULL,
                `packageName` TEXT NOT NULL,
                `appName` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `text` TEXT NOT NULL,
                `subText` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `postedAtEpochMs` INTEGER NOT NULL,
                `isImportant` INTEGER NOT NULL,
                `isArchived` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_captured_notifications_packageName` ON `captured_notifications` (`packageName`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_captured_notifications_postedAtEpochMs` ON `captured_notifications` (`postedAtEpochMs`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `app_notification_rules` (
                `packageName` TEXT NOT NULL,
                `appName` TEXT NOT NULL,
                `isExcluded` INTEGER NOT NULL,
                `isPrioritized` INTEGER NOT NULL,
                `updatedAtEpochMs` INTEGER NOT NULL,
                PRIMARY KEY(`packageName`)
            )
            """.trimIndent()
        )
    }
}

private val MIGRATION_3_4: Migration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `reminders` ADD COLUMN `snoozeChallengeType` TEXT NOT NULL DEFAULT 'NONE'"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `habits` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `targetCount` INTEGER NOT NULL,
                `unitLabel` TEXT NOT NULL,
                `colorArgb` INTEGER NOT NULL,
                `repeatDaysMask` INTEGER NOT NULL,
                `isArchived` INTEGER NOT NULL,
                `createdAtEpochMs` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `habit_logs` (
                `habitId` INTEGER NOT NULL,
                `dateEpochDay` INTEGER NOT NULL,
                `completedCount` INTEGER NOT NULL,
                PRIMARY KEY(`habitId`, `dateEpochDay`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `tasks` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `dueDateEpochDay` INTEGER NOT NULL,
                `isCompleted` INTEGER NOT NULL,
                `completedAtEpochMs` INTEGER,
                `createdAtEpochMs` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}

private val MIGRATION_4_5: Migration = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `focus_sessions` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `label` TEXT NOT NULL,
                `plannedDurationSeconds` INTEGER NOT NULL,
                `elapsedSeconds` INTEGER NOT NULL,
                `status` TEXT NOT NULL,
                `startedAtEpochMs` INTEGER NOT NULL,
                `endedAtEpochMs` INTEGER
            )
            """.trimIndent()
        )
    }
}

private val MIGRATION_5_6: Migration = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `captured_notifications` ADD COLUMN `isRead` INTEGER NOT NULL DEFAULT 0"
        )
    }
}

private val MIGRATION_6_7: Migration = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `reminders` ADD COLUMN `snoozeChallengeCount` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `reminders` ADD COLUMN `customTuneUri` TEXT")
        db.execSQL("ALTER TABLE `reminders` ADD COLUMN `tuneStartMs` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `reminders` ADD COLUMN `tuneEndMs` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `reminders` ADD COLUMN `remindDayBeforeMultiple` INTEGER NOT NULL DEFAULT 0")
    }
}

private val MIGRATION_7_8: Migration = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `workouts` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `type` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `durationMinutes` INTEGER NOT NULL,
                `distanceKm` REAL,
                `calories` INTEGER,
                `notes` TEXT NOT NULL,
                `imagePathsCsv` TEXT NOT NULL,
                `dateEpochDay` INTEGER NOT NULL,
                `loggedAtEpochMs` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}

private val MIGRATION_8_9: Migration = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `focus_sessions` ADD COLUMN `notes` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `focus_sessions` ADD COLUMN `linkedTaskId` INTEGER")
    }
}

private val MIGRATION_9_10: Migration = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `workouts` ADD COLUMN `routePointsJson` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `workouts` ADD COLUMN `avgPaceMinPerKm` REAL")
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
            .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10
            )
            .build()
    }

    @Provides
    fun provideAppMetadataDao(database: OrbitDatabase): AppMetadataDao = database.appMetadataDao()

    @Provides
    fun provideReminderDao(database: OrbitDatabase): ReminderDao = database.reminderDao()

    @Provides
    fun provideNotificationDao(database: OrbitDatabase): NotificationDao = database.notificationDao()

    @Provides
    fun provideHabitDao(database: OrbitDatabase): HabitDao = database.habitDao()

    @Provides
    fun provideTaskDao(database: OrbitDatabase): TaskDao = database.taskDao()

    @Provides
    fun provideFocusDao(database: OrbitDatabase): FocusDao = database.focusDao()

    @Provides
    fun provideWorkoutDao(database: OrbitDatabase): WorkoutDao = database.workoutDao()
}
