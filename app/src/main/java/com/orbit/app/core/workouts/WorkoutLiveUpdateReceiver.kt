package com.orbit.app.core.workouts

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import android.content.BroadcastReceiver
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class WorkoutLiveUpdateReceiver : BroadcastReceiver() {

    @Inject lateinit var workoutRepository: WorkoutRepository

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_PAUSE -> {
                WorkoutTrackingService.sendAction(context, WorkoutTrackingService.ACTION_PAUSE)
                workoutRepository.emitControlCommand(WorkoutControlCommand.PAUSE)
            }
            ACTION_RESUME -> {
                WorkoutTrackingService.sendAction(context, WorkoutTrackingService.ACTION_RESUME)
                workoutRepository.emitControlCommand(WorkoutControlCommand.RESUME)
            }
            ACTION_FINISH -> {
                WorkoutTrackingService.sendAction(context, WorkoutTrackingService.ACTION_FINISH)
                workoutRepository.emitControlCommand(WorkoutControlCommand.FINISH)
            }
        }
    }

    companion object {
        const val ACTION_PAUSE = "com.orbit.app.workout.ACTION_PAUSE"
        const val ACTION_RESUME = "com.orbit.app.workout.ACTION_RESUME"
        const val ACTION_FINISH = "com.orbit.app.workout.ACTION_FINISH"
    }
}
