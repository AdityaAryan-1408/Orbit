package com.orbit.app.core.ai

import com.orbit.app.core.database.RecurrenceType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class NaturalLanguageQuickAddTest {

    @Test
    fun parseLocal_extractsMultipleTimesAndDailyRecurrence() {
        val parsed = NaturalLanguageQuickAdd.parseLocal("Take medicine at 9am and 9pm daily")
        assertEquals(QuickAddKind.REMINDER, parsed.kind)
        assertEquals(RecurrenceType.DAILY, parsed.recurrence)
        assertEquals(listOf(LocalTime.of(9, 0), LocalTime.of(21, 0)), parsed.times)
    }

    @Test
    fun parseLocal_detectsAlarmKeyword() {
        val parsed = NaturalLanguageQuickAdd.parseLocal("Set alarm 6:30am daily")
        assertEquals(QuickAddKind.ALARM, parsed.kind)
        assertEquals(listOf(LocalTime.of(6, 30)), parsed.times)
        assertEquals(RecurrenceType.DAILY, parsed.recurrence)
    }
}
