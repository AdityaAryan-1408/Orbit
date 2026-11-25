package com.orbit.app.feature.reminders

import com.orbit.app.core.database.SnoozeChallengeType
import kotlin.random.Random

data class SnoozeChallenge(
    val type: SnoozeChallengeType,
    val prompt: String,
    val expectedAnswer: String,
    val memorySequence: String? = null
)

object SnoozeChallengeGenerator {

    fun generate(type: SnoozeChallengeType, random: Random = Random.Default): SnoozeChallenge? {
        return when (type) {
            SnoozeChallengeType.NONE -> null
            SnoozeChallengeType.MATH -> {
                val a = random.nextInt(12, 48)
                val b = random.nextInt(7, 29)
                val isAdd = random.nextBoolean()
                if (isAdd) {
                    SnoozeChallenge(
                        type = SnoozeChallengeType.MATH,
                        prompt = "Solve to snooze: $a + $b = ?",
                        expectedAnswer = (a + b).toString()
                    )
                } else {
                    val big = maxOf(a, b)
                    val small = minOf(a, b)
                    SnoozeChallenge(
                        type = SnoozeChallengeType.MATH,
                        prompt = "Solve to snooze: $big − $small = ?",
                        expectedAnswer = (big - small).toString()
                    )
                }
            }
            SnoozeChallengeType.MEMORY -> {
                val digits = (1..4).map { random.nextInt(1, 10) }.joinToString("")
                SnoozeChallenge(
                    type = SnoozeChallengeType.MEMORY,
                    prompt = "Type the 4-digit code to snooze",
                    expectedAnswer = digits,
                    memorySequence = digits
                )
            }
        }
    }

    fun verify(challenge: SnoozeChallenge, userInput: String): Boolean {
        return userInput.trim() == challenge.expectedAnswer
    }
}
