package com.orbit.app.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class WorkoutType(val label: String) {
    WALKING("Walking"),
    JOGGING("Jogging"),
    RUNNING("Running"),
    CYCLING("Cycling"),
    GYM("Gym"),
    YOGA("Yoga"),
    SPORTS("Sports"),
    OTHER("Other")
}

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
    val loggedAtEpochMs: Long = System.currentTimeMillis()
) {
    val imagePaths: List<String>
        get() = imagePathsCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() }
}
