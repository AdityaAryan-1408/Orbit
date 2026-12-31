package com.orbit.app.core.workouts

import com.orbit.app.core.database.RoutePoint
import com.orbit.app.core.database.WorkoutType
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object WorkoutMetrics {
    private const val EARTH_RADIUS_M = 6_371_000.0

    fun haversineMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_M * c
    }

    fun isRealisticSegment(
        prev: RoutePoint,
        next: RoutePoint,
        type: WorkoutType
    ): Boolean {
        val dtSec = ((next.epochMs - prev.epochMs) / 1000.0).coerceAtLeast(0.5)
        val distM = haversineMeters(prev.lat, prev.lng, next.lat, next.lng)
        if (distM < 2.0) return false
        val maxSpeedMps = when (type) {
            WorkoutType.CYCLING -> 28.0
            WorkoutType.RUNNING, WorkoutType.JOGGING -> 12.0
            else -> 8.0
        }
        return (distM / dtSec) <= maxSpeedMps
    }

    fun estimateCalories(
        type: WorkoutType,
        durationSeconds: Int,
        weightKg: Float,
        heightCm: Float,
        distanceKm: Double = 0.0
    ): Int {
        if (durationSeconds <= 0) return 0
        val hours = durationSeconds / 3600.0
        val safeWeight = weightKg.coerceIn(25f, 250f).toDouble()
        val heightFactor = (heightCm.coerceIn(120f, 220f) / 170.0).coerceIn(0.85, 1.15)
        val base = type.metValue * safeWeight * hours * heightFactor
        val distanceBonus = if (distanceKm > 0.1 && type in setOf(WorkoutType.WALKING, WorkoutType.JOGGING, WorkoutType.RUNNING)) {
            safeWeight * distanceKm * 0.12
        } else {
            0.0
        }
        return maxOf(base, base * 0.8 + distanceBonus).roundToInt().coerceAtLeast(1)
    }

    fun computeAvgPaceMinPerKm(elapsedSeconds: Int, distanceKm: Double): Double? {
        if (distanceKm < 0.05 || elapsedSeconds <= 0) return null
        return (elapsedSeconds / 60.0) / distanceKm
    }

    fun formatPace(avgPaceMinPerKm: Double?): String {
        if (avgPaceMinPerKm == null || avgPaceMinPerKm.isNaN() || avgPaceMinPerKm.isInfinite() || avgPaceMinPerKm > 60.0) {
            return "--:-- /km"
        }
        val totalSec = (avgPaceMinPerKm * 60.0).roundToInt()
        val mins = totalSec / 60
        val secs = totalSec % 60
        return "%d:%02d /km".format(mins, secs)
    }
}
