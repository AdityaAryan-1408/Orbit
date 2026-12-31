package com.orbit.app.core.database

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

@Entity(tableName = "app_metadata")
data class AppMetadataEntity(
    @PrimaryKey val key: String,
    val value: String,
    val updatedAtEpochMs: Long
)

@Dao
interface AppMetadataDao {
    @Query("SELECT * FROM app_metadata WHERE `key` = :key LIMIT 1")
    suspend fun get(key: String): AppMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AppMetadataEntity)
}

class OrbitTypeConverters {
    @TypeConverter
    fun fromRecurrenceType(value: RecurrenceType): String = value.name

    @TypeConverter
    fun toRecurrenceType(value: String): RecurrenceType =
        runCatching { RecurrenceType.valueOf(value) }.getOrDefault(RecurrenceType.NONE)

    @TypeConverter
    fun fromSnoozeChallengeType(value: SnoozeChallengeType): String = value.name

    @TypeConverter
    fun toSnoozeChallengeType(value: String): SnoozeChallengeType =
        runCatching { SnoozeChallengeType.valueOf(value) }.getOrDefault(SnoozeChallengeType.NONE)

    @TypeConverter
    fun fromHabitCategory(value: HabitCategory): String = value.name

    @TypeConverter
    fun toHabitCategory(value: String): HabitCategory =
        runCatching { HabitCategory.valueOf(value) }.getOrDefault(HabitCategory.HEALTH)

    @TypeConverter
    fun fromFocusSessionStatus(value: FocusSessionStatus): String = value.name

    @TypeConverter
    fun toFocusSessionStatus(value: String): FocusSessionStatus =
        runCatching { FocusSessionStatus.valueOf(value) }.getOrDefault(FocusSessionStatus.COMPLETED)

    @TypeConverter
    fun fromWorkoutType(value: WorkoutType): String = value.name

    @TypeConverter
    fun toWorkoutType(value: String): WorkoutType =
        runCatching { WorkoutType.valueOf(value) }.getOrDefault(WorkoutType.OTHER)
}

@Database(
    entities = [
        AppMetadataEntity::class,
        ReminderEntity::class,
        CapturedNotificationEntity::class,
        AppNotificationRuleEntity::class,
        HabitEntity::class,
        HabitLogEntity::class,
        TaskEntity::class,
        FocusSessionEntity::class,
        WorkoutEntity::class
    ],
    version = 10,
    exportSchema = false
)
@TypeConverters(OrbitTypeConverters::class)
abstract class OrbitDatabase : RoomDatabase() {
    abstract fun appMetadataDao(): AppMetadataDao
    abstract fun reminderDao(): ReminderDao
    abstract fun notificationDao(): NotificationDao
    abstract fun habitDao(): HabitDao
    abstract fun taskDao(): TaskDao
    abstract fun focusDao(): FocusDao
    abstract fun workoutDao(): WorkoutDao
}
