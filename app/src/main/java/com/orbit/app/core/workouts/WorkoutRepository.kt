package com.orbit.app.core.workouts

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.orbit.app.MainActivity
import com.orbit.app.R
import com.orbit.app.core.alarm.OrbitNotificationChannels
import com.orbit.app.core.database.RoutePoint
import com.orbit.app.core.database.WorkoutDao
import com.orbit.app.core.database.WorkoutEntity
import com.orbit.app.core.database.WorkoutType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class WorkoutStreakStats(
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val workedOutToday: Boolean = false,
    val totalWorkouts: Int = 0,
    val totalMinutes: Int = 0,
    val totalDistanceKm: Double = 0.0,
    val weeklyActiveDays: List<Boolean> = List(7) { false }
)

data class LiveTrackingDraft(
    val type: WorkoutType,
    val durationMinutes: Int,
    val distanceKm: Double,
    val calories: Int,
    val routePointsJson: String,
    val avgPaceMinPerKm: Double?
)

data class LiveTrackingState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val type: WorkoutType = WorkoutType.WALKING,
    val elapsedSeconds: Int = 0,
    val distanceKm: Double = 0.0,
    val estimatedCalories: Int = 0,
    val routePoints: List<RoutePoint> = emptyList(),
    val finishedDraft: LiveTrackingDraft? = null
)

enum class WorkoutControlCommand {
    PAUSE,
    RESUME,
    FINISH
}

@Singleton
class WorkoutRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val workoutDao: WorkoutDao
) {
    private val _controlCommands = MutableSharedFlow<WorkoutControlCommand>(extraBufferCapacity = 8)
    val controlCommands: SharedFlow<WorkoutControlCommand> = _controlCommands.asSharedFlow()

    private val _liveTrackingState = MutableStateFlow(LiveTrackingState())
    val liveTrackingState: StateFlow<LiveTrackingState> = _liveTrackingState.asStateFlow()

    fun emitControlCommand(command: WorkoutControlCommand) {
        _controlCommands.tryEmit(command)
    }

    fun beginLiveTracking(type: WorkoutType) {
        _liveTrackingState.value = LiveTrackingState(
            isActive = true,
            isPaused = false,
            type = type,
            elapsedSeconds = 0,
            distanceKm = 0.0,
            estimatedCalories = 0,
            routePoints = emptyList()
        )
    }

    fun setLivePaused(paused: Boolean) {
        _liveTrackingState.update { if (it.isActive) it.copy(isPaused = paused) else it }
    }

    fun appendRoutePoint(point: RoutePoint) {
        _liveTrackingState.update { state ->
            if (!state.isActive || state.isPaused) return@update state
            val prev = state.routePoints.lastOrNull()
            if (prev != null && !WorkoutMetrics.isRealisticSegment(prev, point, state.type)) {
                return@update state
            }
            val addedKm = if (prev != null) {
                WorkoutMetrics.haversineMeters(prev.lat, prev.lng, point.lat, point.lng) / 1000.0
            } else {
                0.0
            }
            state.copy(
                distanceKm = state.distanceKm + addedKm,
                routePoints = state.routePoints + point
            )
        }
    }

    fun tickLiveSecond(weightKg: Float, heightCm: Float): LiveTrackingState {
        var latest = _liveTrackingState.value
        _liveTrackingState.update { state ->
            if (!state.isActive || state.isPaused) {
                latest = state
                return@update state
            }
            val nextSec = state.elapsedSeconds + 1
            val cals = WorkoutMetrics.estimateCalories(
                type = state.type,
                durationSeconds = nextSec,
                weightKg = weightKg,
                heightCm = heightCm,
                distanceKm = state.distanceKm
            )
            latest = state.copy(elapsedSeconds = nextSec, estimatedCalories = cals)
            latest
        }
        return latest
    }

    fun finishLiveTracking() {
        _liveTrackingState.update { state ->
            if (!state.isActive) return@update state
            val mins = ((state.elapsedSeconds + 30) / 60).coerceAtLeast(1)
            val pace = WorkoutMetrics.computeAvgPaceMinPerKm(state.elapsedSeconds, state.distanceKm)
            val draft = LiveTrackingDraft(
                type = state.type,
                durationMinutes = mins,
                distanceKm = state.distanceKm,
                calories = state.estimatedCalories,
                routePointsJson = WorkoutEntity.encodeRoutePoints(state.routePoints),
                avgPaceMinPerKm = pace
            )
            LiveTrackingState(isActive = false, finishedDraft = draft)
        }
    }

    fun consumeFinishedDraft() {
        _liveTrackingState.update { it.copy(finishedDraft = null) }
    }

    val workouts: Flow<List<WorkoutEntity>> = workoutDao.observeAll()

    val stats: Flow<WorkoutStreakStats> = workouts.map { list ->
        computeStats(list)
    }

    suspend fun logWorkout(
        type: WorkoutType,
        title: String,
        durationMinutes: Int,
        distanceKm: Double?,
        calories: Int?,
        notes: String,
        imagePaths: List<String>,
        date: LocalDate = LocalDate.now(),
        routePointsJson: String = "",
        avgPaceMinPerKm: Double? = null
    ): WorkoutStreakStats {
        val computedPace = avgPaceMinPerKm ?: distanceKm?.let {
            WorkoutMetrics.computeAvgPaceMinPerKm(durationMinutes * 60, it)
        }
        val entity = WorkoutEntity(
            type = type,
            title = title.trim().ifBlank { type.label },
            durationMinutes = durationMinutes.coerceAtLeast(1),
            distanceKm = distanceKm?.takeIf { it > 0.0 },
            calories = calories?.takeIf { it > 0 },
            notes = notes.trim(),
            imagePathsCsv = imagePaths.joinToString("|"),
            dateEpochDay = date.toEpochDay(),
            routePointsJson = routePointsJson,
            avgPaceMinPerKm = computedPace
        )
        workoutDao.insert(entity)

        val updatedStats = computeStats(workoutDao.getAll())
        if (updatedStats.currentStreakDays >= 1) {
            postStreakEncouragement(updatedStats.currentStreakDays, entity.title, entity.durationMinutes)
        }
        return updatedStats
    }

    suspend fun deleteWorkout(workout: WorkoutEntity) {
        workout.imagePaths.forEach { path ->
            runCatching { File(path).delete() }
        }
        workoutDao.deleteById(workout.id)
    }

    suspend fun getCurrentStats(): WorkoutStreakStats = computeStats(workoutDao.getAll())

    suspend fun importImage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "workout_images").apply { mkdirs() }
            val outFile = File(dir, "workout_${UUID.randomUUID()}.jpg")
            val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@runCatching null

            val maxDim = 1280
            val scale = minOf(1f, maxDim.toFloat() / maxOf(bitmap.width, bitmap.height).coerceAtLeast(1))
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }

            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, fos)
            }
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    private fun postStreakEncouragement(streakDays: Int, title: String, durationMinutes: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        OrbitNotificationChannels.ensureChannels(context)
        val openIntent = PendingIntent.getActivity(
            context,
            8801,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_ROUTE, ROUTE_WORKOUTS)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = if (streakDays == 1) {
            "Logged $title ($durationMinutes min). Day 1 of your streak—keep going!"
        } else {
            "You have a $streakDays-day workout streak! Keep going!"
        }
        val notification = NotificationCompat.Builder(context, OrbitNotificationChannels.CHANNEL_WORKOUTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Workout Logged • $streakDays-Day Streak")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(8801, notification)
    }

    companion object {
        const val EXTRA_OPEN_ROUTE = "orbit_open_route"
        const val ROUTE_WORKOUTS = "workouts"
        const val ROUTE_DAILY_BRIEF = "daily_brief"

        fun computeStats(list: List<WorkoutEntity>, today: LocalDate = LocalDate.now()): WorkoutStreakStats {
            if (list.isEmpty()) return WorkoutStreakStats()

            val activeDays = list.map { it.dateEpochDay }.toSet()
            val todayEpoch = today.toEpochDay()
            val workedOutToday = todayEpoch in activeDays

            var cursor = if (workedOutToday) todayEpoch else todayEpoch - 1L
            var currentStreak = 0
            while (cursor in activeDays) {
                currentStreak++
                cursor--
            }

            val sortedDays = activeDays.sorted()
            var longest = 0
            var run = 0
            var prev: Long? = null
            for (d in sortedDays) {
                run = if (prev != null && d == prev + 1L) run + 1 else 1
                if (run > longest) longest = run
                prev = d
            }

            val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val weekly = (0..6).map { offset ->
                monday.plusDays(offset.toLong()).toEpochDay() in activeDays
            }

            return WorkoutStreakStats(
                currentStreakDays = currentStreak,
                longestStreakDays = longest,
                workedOutToday = workedOutToday,
                totalWorkouts = list.size,
                totalMinutes = list.sumOf { it.durationMinutes },
                totalDistanceKm = list.sumOf { it.distanceKm ?: 0.0 },
                weeklyActiveDays = weekly
            )
        }
    }
}
