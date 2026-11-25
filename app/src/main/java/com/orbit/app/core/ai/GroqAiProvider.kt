package com.orbit.app.core.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class GroqChatRequest(
    val model: String,
    val messages: List<GroqMessage>,
    val temperature: Double = 0.4,
    val max_tokens: Int = 350
)

@Serializable
private data class GroqMessage(
    val role: String,
    val content: String
)

@Serializable
private data class GroqChatResponse(
    val choices: List<GroqChoice> = emptyList()
)

@Serializable
private data class GroqChoice(
    val message: GroqMessage
)

@Singleton
class GroqAiProvider @Inject constructor() {

    private val json = Json { ignoreUnknownKeys = true }
    private val timeFmt = DateTimeFormatter.ofPattern("EEE, h:mm a")

    suspend fun answerWithKey(
        apiKey: String,
        prompt: String,
        context: OrbitAiContext
    ): Result<OrbitAiResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL(GROQ_ENDPOINT)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $apiKey")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "OrbitAndroid/1.0")
            }

            val body = GroqChatRequest(
                model = DEFAULT_MODEL,
                messages = listOf(
                    GroqMessage(
                        role = "system",
                        content = "You are Orbit, a calm, concise personal productivity assistant on Android. " +
                            "Answer using ONLY the user's local Orbit context provided. Be brief, clear, and actionable."
                    ),
                    GroqMessage(
                        role = "user",
                        content = "Context:\n${formatContext(context)}\n\nUser question: $prompt"
                    )
                )
            )

            conn.outputStream.use { out ->
                out.write(json.encodeToString(body).toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                val err = conn.errorStream?.bufferedReader()?.readText().orEmpty()
                error("Groq HTTP $code: ${err.take(120)}")
            }

            val responseText = conn.inputStream.bufferedReader().readText()
            val parsed = json.decodeFromString<GroqChatResponse>(responseText)
            val content = parsed.choices.firstOrNull()?.message?.content?.trim()
                ?: error("Empty Groq response")

            OrbitAiResponse(answer = content, source = OrbitAiSource.GROQ_CLOUD)
        }
    }

    suspend fun testKey(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL("https://api.groq.com/openai/v1/models")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Authorization", "Bearer $apiKey")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "OrbitAndroid/1.0")
            }
            val code = conn.responseCode
            if (code in 200..299) {
                "Connected to Groq API (HTTP $code)"
            } else {
                val err = conn.errorStream?.bufferedReader()?.readText().orEmpty()
                error("HTTP $code: ${err.take(120)}")
            }
        }
    }

    private fun formatContext(ctx: OrbitAiContext): String = buildString {
        appendLine("Period: last ${ctx.periodHours}h")
        appendLine("Habits today (${ctx.todayHabits.size}):")
        ctx.todayHabits.forEach {
            appendLine("- ${it.habit.title}: ${it.completedCount}/${it.habit.targetCount} ${it.habit.unitLabel}")
        }
        appendLine("Pending tasks (${ctx.pendingTasks.size}):")
        ctx.pendingTasks.take(10).forEach { appendLine("- ${it.title}") }
        appendLine("Upcoming reminders (${ctx.upcomingReminders.size}):")
        ctx.upcomingReminders.forEach {
            val t = Instant.ofEpochMilli(it.triggerAtEpochMs).atZone(ZoneId.systemDefault()).format(timeFmt)
            appendLine("- ${it.title} ($t)")
        }
        appendLine("Notifications (${ctx.totalNotifications} total, ${ctx.importantNotifications.size} important):")
        ctx.importantNotifications.take(8).forEach {
            appendLine("- [${it.appName}] ${it.title}: ${it.text.take(80)}")
        }
    }

    private companion object {
        const val GROQ_ENDPOINT = "https://api.groq.com/openai/v1/chat/completions"
        const val DEFAULT_MODEL = "llama-3.1-8b-instant"
    }
}
