package com.orbit.app.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "captured_notifications",
    indices = [
        Index(value = ["packageName"]),
        Index(value = ["postedAtEpochMs"])
    ]
)
data class CapturedNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val notificationKey: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val subText: String = "",
    val category: String = "",
    val postedAtEpochMs: Long,
    val isImportant: Boolean = false,
    val isArchived: Boolean = false,
    val isRead: Boolean = false
)

@Entity(tableName = "app_notification_rules")
data class AppNotificationRuleEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isExcluded: Boolean = false,
    val isPrioritized: Boolean = false,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)
