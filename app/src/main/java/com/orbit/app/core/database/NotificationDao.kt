package com.orbit.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationDao {

    @Query(
        """
        SELECT * FROM captured_notifications
        WHERE isArchived = 0
        ORDER BY postedAtEpochMs DESC
        LIMIT :limit
        """
    )
    fun observeRecent(limit: Int = 200): Flow<List<CapturedNotificationEntity>>

    @Query(
        """
        SELECT * FROM captured_notifications
        WHERE isArchived = 0 AND postedAtEpochMs >= :sinceEpochMs
        ORDER BY postedAtEpochMs DESC
        """
    )
    suspend fun getSince(sinceEpochMs: Long): List<CapturedNotificationEntity>

    @Query(
        """
        SELECT * FROM captured_notifications
        WHERE isArchived = 0 AND postedAtEpochMs >= :sinceEpochMs AND postedAtEpochMs <= :untilEpochMs
        ORDER BY postedAtEpochMs DESC
        """
    )
    suspend fun getBetween(sinceEpochMs: Long, untilEpochMs: Long): List<CapturedNotificationEntity>

    @Query("UPDATE captured_notifications SET isRead = 1 WHERE postedAtEpochMs >= :sinceEpochMs")
    suspend fun markAllReadSince(sinceEpochMs: Long)

    @Query("SELECT COUNT(*) FROM captured_notifications WHERE isArchived = 0 AND isRead = 0")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM captured_notifications WHERE notificationKey = :key AND postedAtEpochMs = :postedAtEpochMs")
    suspend fun countByKeyAndTime(key: String, postedAtEpochMs: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CapturedNotificationEntity): Long

    @Query("UPDATE captured_notifications SET isRead = 1 WHERE packageName = :packageName")
    suspend fun markGroupAsRead(packageName: String)

    @Query("UPDATE captured_notifications SET isImportant = :important WHERE packageName = :packageName")
    suspend fun setImportantByPackage(packageName: String, important: Boolean)

    @Query("UPDATE captured_notifications SET isArchived = 1 WHERE id = :id")
    suspend fun archiveById(id: Long)

    @Query("DELETE FROM captured_notifications WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)

    @Query("DELETE FROM captured_notifications WHERE postedAtEpochMs < :cutoffEpochMs")
    suspend fun deleteOlderThan(cutoffEpochMs: Long): Int

    @Query("DELETE FROM captured_notifications")
    suspend fun clearAll()

    // App rules
    @Query("SELECT * FROM app_notification_rules ORDER BY appName ASC")
    fun observeRules(): Flow<List<AppNotificationRuleEntity>>

    @Query("SELECT * FROM app_notification_rules WHERE packageName = :packageName LIMIT 1")
    suspend fun getRule(packageName: String): AppNotificationRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: AppNotificationRuleEntity)
}
