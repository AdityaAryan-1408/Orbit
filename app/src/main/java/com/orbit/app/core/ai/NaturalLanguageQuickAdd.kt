package com.orbit.app.core.ai

import com.orbit.app.core.database.RecurrenceType
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

enum class QuickAddKind {
    HABIT,
    TASK,
    REMINDER,
    ALARM
}

data class ParsedQuickAdd(
    val kind: QuickAddKind,
    val title: String,
    val times: List<LocalTime> = listOf(LocalTime.of(9, 0)),
    val recurrence: RecurrenceType = RecurrenceType.NONE,
    val date: LocalDate = LocalDate.now()
)

@Singleton
class NaturalLanguageQuickAdd @Inject constructor(
    private val orbitAiRepository: OrbitAiRepository
) {
    suspend fun parse(input: String): ParsedQuickAdd {
        val local = parseLocal(input)
        val aiResult = runCatching {
            val prompt = """
                Parse this reminder/task/habit request into strict JSON ONLY (no markdown):
                {"kind":"REMINDER|TASK|HABIT|ALARM","title":"short title","times":["HH:mm"],"recurrence":"NONE|DAILY|WEEKLY","daysFromToday":0}
                Input: "$input"
            """.trimIndent()
            val resp = orbitAiRepository.ask(prompt)
            if (resp.source == OrbitAiSource.GROQ_CLOUD) {
                parseJson(resp.answer)
            } else {
                null
            }
        }.getOrNull()
        return aiResult ?: local
    }

    private fun parseJson(raw: String): ParsedQuickAdd? = runCatching {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return@runCatching null
        val obj = JSONObject(raw.substring(start, end + 1))
        val kind = runCatching { QuickAddKind.valueOf(obj.optString("kind", "REMINDER").uppercase()) }
            .getOrDefault(QuickAddKind.REMINDER)
        val title = obj.optString("title").trim().ifBlank { return@runCatching null }
        val recurrence = runCatching { RecurrenceType.valueOf(obj.optString("recurrence", "NONE").uppercase()) }
            .getOrDefault(RecurrenceType.NONE)
        val days = obj.optInt("daysFromToday", 0).coerceIn(0, 365)
        val arr = obj.optJSONArray("times")
        val times = mutableListOf<LocalTime>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val parts = arr.optString(i).split(":")
                if (parts.size == 2) {
                    val h = parts[0].toIntOrNull()?.coerceIn(0, 23)
                    val m = parts[1].toIntOrNull()?.coerceIn(0, 59)
                    if (h != null && m != null) times.add(LocalTime.of(h, m))
                }
            }
        }
        ParsedQuickAdd(
            kind = kind,
            title = title,
            times = times.ifEmpty { listOf(LocalTime.of(9, 0)) },
            recurrence = recurrence,
            date = LocalDate.now().plusDays(days.toLong())
        )
    }.getOrNull()

    companion object {
        private val timeRegex = Regex("""\b(\d{1,2})(?::(\d{2}))?\s*(am|pm)?\b""", RegexOption.IGNORE_CASE)

        fun parseLocal(input: String): ParsedQuickAdd {
            val lower = input.lowercase()
            val times = mutableListOf<LocalTime>()
            timeRegex.findAll(input).forEach { match ->
                val rawH = match.groupValues[1].toIntOrNull() ?: return@forEach
                val min = match.groupValues[2].toIntOrNull() ?: 0
                val ampm = match.groupValues[3].lowercase()
                if (ampm.isEmpty() && match.groupValues[2].isEmpty()) return@forEach
                val hour = when {
                    ampm == "pm" && rawH in 1..11 -> rawH + 12
                    ampm == "am" && rawH == 12 -> 0
                    else -> rawH.coerceIn(0, 23)
                }
                if (min in 0..59) {
                    val t = LocalTime.of(hour, min)
                    if (t !in times) times.add(t)
                }
            }

            val recurrence = when {
                "daily" in lower || "every day" in lower -> RecurrenceType.DAILY
                "weekly" in lower || "every week" in lower -> RecurrenceType.WEEKLY
                else -> RecurrenceType.NONE
            }
            val date = if ("tomorrow" in lower) LocalDate.now().plusDays(1) else LocalDate.now()
            val kind = when {
                "alarm" in lower || "wake" in lower -> QuickAddKind.ALARM
                "habit" in lower -> QuickAddKind.HABIT
                times.isNotEmpty() || "remind" in lower -> QuickAddKind.REMINDER
                else -> QuickAddKind.TASK
            }
            val cleanedTitle = input
                .replace(timeRegex, " ")
                .replace(Regex("""\b(remind me to|remind me|add habit|add task|set alarm|daily|every day|weekly|tomorrow|at|and|&)\b""", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
                .replaceFirstChar { it.uppercase() }
                .ifBlank { input.trim() }

            return ParsedQuickAdd(
                kind = kind,
                title = cleanedTitle,
                times = times.ifEmpty { listOf(LocalTime.of(9, 0)) },
                recurrence = recurrence,
                date = date
            )
        }
    }
}
