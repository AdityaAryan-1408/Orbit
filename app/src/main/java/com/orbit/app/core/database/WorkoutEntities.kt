package com.orbit.app.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import org.json.JSONArray
import org.json.JSONObject

enum class WorkoutType(val label: String, val metValue: Double) {
    WALKING("Walking", 3.5),
    JOGGING("Jogging", 7.0),
    RUNNING("Running", 9.8),
    CYCLING("Cycling", 7.5),
    GYM("Gym", 5.0),
    YOGA("Yoga", 2.5),
    SPORTS("Sports", 6.5),
    OTHER("Other", 4.0)
}

data class RoutePoint(
    val lat: Double,
    val lng: Double,
    val epochMs: Long
)

@Entity(tableName = "workouts")
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: WorkoutType,
    val title: String,
    val durationMinutes: Int,
    val distanceKm: Double? = null,
    val calories: Int? = null,
    val notes: String = "",
    val imagePathsCsv: String = "",
    val dateEpochDay: Long,
    val loggedAtEpochMs: Long = System.currentTimeMillis(),
    val routePointsJson: String = "",
    val avgPaceMinPerKm: Double? = null
) {
    val imagePaths: List<String>
        get() = imagePathsCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() }

    val routePoints: List<RoutePoint>
        get() = decodeRoutePoints(routePointsJson)

    companion object {
        fun encodeRoutePoints(points: List<RoutePoint>): String {
            if (points.isEmpty()) return ""
            val arr = JSONArray()
            for (pt in points) {
                arr.put(
                    JSONObject().apply {
                        put("lat", pt.lat)
                        put("lng", pt.lng)
                        put("t", pt.epochMs)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeRoutePoints(json: String): List<RoutePoint> {
            if (json.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(json)
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        add(
                            RoutePoint(
                                lat = obj.getDouble("lat"),
                                lng = obj.getDouble("lng"),
                                epochMs = obj.optLong("t", 0L)
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
