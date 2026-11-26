package com.orbit.app.core.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

class RecurrenceCalculatorTest {

    private val utc = ZoneId.of("UTC")

    @Test
    fun noneRecurrenceReturnsNull() {
        val now = ZonedDateTime.of(2026, 11, 25, 10, 0, 0, 0, utc).toInstant().toEpochMilli()
        val result = RecurrenceCalculator.nextTriggerEpochMs(
            currentTriggerMs = now,
            recurrence = RecurrenceType.NONE,
            daysMask = 0,
            nowMs = now,
            zoneId = utc
        )
        assertNull(result)
    }

    @Test
    fun dailyRecurrenceAdvancesStrictlyPastNow() {
        val trigger = ZonedDateTime.of(2026, 11, 23, 8, 30, 0, 0, utc).toInstant().toEpochMilli()
        val now = ZonedDateTime.of(2026, 11, 25, 9, 0, 0, 0, utc).toInstant().toEpochMilli()
        val expected = ZonedDateTime.of(2026, 11, 26, 8, 30, 0, 0, utc).toInstant().toEpochMilli()

        val result = RecurrenceCalculator.nextTriggerEpochMs(
            currentTriggerMs = trigger,
            recurrence = RecurrenceType.DAILY,
            daysMask = 0,
            nowMs = now,
            zoneId = utc
        )
        assertEquals(expected, result)
    }

    @Test
    fun customDaysPicksNextMatchingWeekday() {
        // 2026-11-25 is Wednesday
        val trigger = ZonedDateTime.of(2026, 11, 25, 7, 0, 0, 0, utc).toInstant().toEpochMilli()
        val now = ZonedDateTime.of(2026, 11, 25, 7, 1, 0, 0, utc).toInstant().toEpochMilli()

        // Select Monday and Friday
        var mask = 0
        mask = RecurrenceCalculator.toggleDay(mask, DayOfWeek.MONDAY)
        mask = RecurrenceCalculator.toggleDay(mask, DayOfWeek.FRIDAY)

        val expectedFriday = ZonedDateTime.of(2026, 11, 27, 7, 0, 0, 0, utc).toInstant().toEpochMilli()
        val result = RecurrenceCalculator.nextTriggerEpochMs(
            currentTriggerMs = trigger,
            recurrence = RecurrenceType.CUSTOM_DAYS,
            daysMask = mask,
            nowMs = now,
            zoneId = utc
        )
        assertEquals(expectedFriday, result)
    }

    @Test
    fun yearlyRecurrenceSchedulesNextYear() {
        val trigger = ZonedDateTime.of(2026, 11, 29, 9, 0, 0, 0, utc).toInstant().toEpochMilli()
        val now = ZonedDateTime.of(2026, 11, 29, 9, 5, 0, 0, utc).toInstant().toEpochMilli()
        val expectedNextYear = ZonedDateTime.of(2027, 11, 29, 9, 0, 0, 0, utc).toInstant().toEpochMilli()

        val result = RecurrenceCalculator.nextTriggerEpochMs(
            currentTriggerMs = trigger,
            recurrence = RecurrenceType.YEARLY,
            daysMask = 0,
            nowMs = now,
            zoneId = utc
        )
        assertEquals(expectedNextYear, result)
    }
}
