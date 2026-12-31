package com.orbit.app.core.workouts

import com.orbit.app.core.database.RoutePoint
import com.orbit.app.core.database.WorkoutType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutMetricsTest {

    @Test
    fun haversineMeters_computesKnownShortDistance() {
        val d = WorkoutMetrics.haversineMeters(28.6139, 77.2090, 28.6149, 77.2090)
        assertTrue(d in 105.0..115.0)
    }

    @Test
    fun isRealisticSegment_rejectsHugeGpsSpike() {
        val p1 = RoutePoint(28.6139, 77.2090, 1_000L)
        val p2 = RoutePoint(28.6239, 77.2090, 2_000L) // ~1.1 km in 1s
        assertFalse(WorkoutMetrics.isRealisticSegment(p1, p2, WorkoutType.WALKING))
    }

    @Test
    fun estimateCalories_scalesWithWeightAndDuration() {
        val c70 = WorkoutMetrics.estimateCalories(WorkoutType.RUNNING, 1800, 70f, 170f, 4.0)
        val c90 = WorkoutMetrics.estimateCalories(WorkoutType.RUNNING, 1800, 90f, 170f, 4.0)
        assertTrue(c70 > 200)
        assertTrue(c90 > c70)
    }

    @Test
    fun formatPace_formatsMinutesPerKm() {
        val pace = WorkoutMetrics.computeAvgPaceMinPerKm(elapsedSeconds = 1800, distanceKm = 5.0)
        assertEquals("6:00 /km", WorkoutMetrics.formatPace(pace))
    }
}
