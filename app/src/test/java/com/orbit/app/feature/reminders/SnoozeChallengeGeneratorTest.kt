package com.orbit.app.feature.reminders

import com.orbit.app.core.database.SnoozeChallengeType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SnoozeChallengeGeneratorTest {

    @Test
    fun noneTypeReturnsNull() {
        assertNull(SnoozeChallengeGenerator.generate(SnoozeChallengeType.NONE))
    }

    @Test
    fun mathAndMemoryChallengesVerifyCorrectly() {
        val math = SnoozeChallengeGenerator.generate(SnoozeChallengeType.MATH, Random(42))
        assertNotNull(math)
        assertTrue(SnoozeChallengeGenerator.verify(math!!, math.expectedAnswer))
        assertFalse(SnoozeChallengeGenerator.verify(math, "99999"))

        val memory = SnoozeChallengeGenerator.generate(SnoozeChallengeType.MEMORY, Random(42))
        assertNotNull(memory)
        assertNotNull(memory!!.memorySequence)
        assertTrue(SnoozeChallengeGenerator.verify(memory, memory.memorySequence!!))
    }
}
