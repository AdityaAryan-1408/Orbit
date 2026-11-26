package com.orbit.app.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

enum class RecurrenceType {
    NONE,
    DAILY,
    WEEKLY,
    YEARLY,
    CUSTOM_DAYS
}

enum class SnoozeChallengeType(val label: String) {
    NONE("Off"),
    MATH("Math"),
    MEMORY("Memory")
}

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val triggerAtEpochMs: Long,
    val isAlarm: Boolean = false,
    val recurrence: RecurrenceType = RecurrenceType.NONE,
    /** Bitmask for DayOfWeek (bit 0 = Monday .. bit 6 = Sunday). Used when recurrence == CUSTOM_DAYS. */
    val recurrenceDaysMask: Int = 0,
    val isEnabled: Boolean = true,
    val snoozeMinutes: Int = 10,
    val snoozeChallengeType: SnoozeChallengeType = SnoozeChallengeType.NONE,
    val snoozeChallengeCount: Int = 1,
    val customTuneUri: String? = null,
    val tuneStartMs: Long = 0L,
    val tuneEndMs: Long = 0L,
    val remindDayBeforeMultiple: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val lastFiredAtEpochMs: Long? = null
)

object RecurrenceCalculator {

    /**
     * Computes the next trigger timestamp strictly after [nowMs], or null if non-recurring.
     */
    fun nextTriggerEpochMs(
        currentTriggerMs: Long,
        recurrence: RecurrenceType,
        daysMask: Int,
        nowMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (recurrence == RecurrenceType.NONE) return null

        var candidate = ZonedDateTime.ofInstant(Instant.ofEpochMilli(currentTriggerMs), zoneId)
        val nowZdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMs), zoneId)

        return when (recurrence) {
            RecurrenceType.NONE -> null
            RecurrenceType.DAILY -> {
                while (!candidate.isAfter(nowZdt)) {
                    candidate = candidate.plusDays(1)
                }
                candidate.toInstant().toEpochMilli()
            }
            RecurrenceType.WEEKLY -> {
                while (!candidate.isAfter(nowZdt)) {
                    candidate = candidate.plusWeeks(1)
                }
                candidate.toInstant().toEpochMilli()
            }
            RecurrenceType.YEARLY -> {
                while (!candidate.isAfter(nowZdt)) {
                    candidate = candidate.plusYears(1)
                }
                candidate.toInstant().toEpochMilli()
            }
            RecurrenceType.CUSTOM_DAYS -> {
                if (daysMask == 0) return null
                // Advance day-by-day up to 14 days to find the next matching day strictly after nowZdt
                for (offset in 0..14) {
                    val check = candidate.plusDays(offset.toLong())
                    if (check.isAfter(nowZdt) && isDaySelected(check.dayOfWeek, daysMask)) {
                        return check.toInstant().toEpochMilli()
                    }
                }
                null
            }
        }
    }

    fun isDaySelected(day: DayOfWeek, mask: Int): Boolean {
        val bit = 1 shl (day.value - 1) // Monday = 1 -> bit 0
        return (mask and bit) != 0
    }

    fun toggleDay(mask: Int, day: DayOfWeek): Int {
        val bit = 1 shl (day.value - 1)
        return mask xor bit
    }
}
