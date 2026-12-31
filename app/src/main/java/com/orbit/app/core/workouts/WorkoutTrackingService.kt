package com.orbit.app.core.workouts

import android.Manifest
import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.content.ContextCompat
import com.orbit.app.core.database.RoutePoint
import com.orbit.app.core.database.WorkoutType
import com.orbit.app.core.datastore.PreferencesRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class WorkoutTrackingService : Service() {

    @Inject lateinit var workoutRepository: WorkoutRepository
    @Inject lateinit var liveUpdateManager: WorkoutLiveUpdateManager
    @Inject lateinit var preferencesRepository: PreferencesRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null
    private var locationManager: LocationManager? = null
    private var isTrackingLocation = false

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (location.hasAccuracy() && location.accuracy > 30f) return
            val state = workoutRepository.liveTrackingState.value
            if (!state.isActive || state.isPaused) return
            val point = RoutePoint(
                lat = location.latitude,
                lng = location.longitude,
                epochMs = location.time.takeIf { it > 0L } ?: System.currentTimeMillis()
            )
            workoutRepository.appendRoutePoint(point)
        }

        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val typeName = intent.getStringExtra(EXTRA_WORKOUT_TYPE)
                val type = runCatching { typeName?.let { WorkoutType.valueOf(it) } }.getOrNull()
                    ?: WorkoutType.WALKING
                startTracking(type)
            }
            ACTION_PAUSE -> {
                workoutRepository.setLivePaused(true)
                stopLocationUpdates()
                updateNotificationNow()
            }
            ACTION_RESUME -> {
                workoutRepository.setLivePaused(false)
                startLocationUpdates()
                updateNotificationNow()
            }
            ACTION_FINISH -> {
                stopTrackingAndFinish()
            }
        }
        return START_NOT_STICKY
    }

    private fun startTracking(type: WorkoutType) {
        workoutRepository.beginLiveTracking(type)
        val initialNotification = liveUpdateManager.buildNotification(
            type = type,
            elapsedSeconds = 0,
            isPaused = false,
            accentColorArgb = 0xFFFF8A71
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                WorkoutLiveUpdateManager.LIVE_NOTIFICATION_ID,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(WorkoutLiveUpdateManager.LIVE_NOTIFICATION_ID, initialNotification)
        }

        startLocationUpdates()
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (true) {
                delay(1000L)
                val settings = preferencesRepository.appearanceSettings.first()
                val updated = workoutRepository.tickLiveSecond(
                    weightKg = settings.userWeightKg,
                    heightCm = settings.userHeightCm
                )
                if (!updated.isActive) break
                if (!updated.isPaused && updated.elapsedSeconds % 5 == 0) {
                    liveUpdateManager.showOrUpdate(
                        type = updated.type,
                        elapsedSeconds = updated.elapsedSeconds,
                        isPaused = false,
                        accentColorArgb = settings.effectiveSeedArgb,
                        distanceKm = updated.distanceKm,
                        calories = updated.estimatedCalories
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        if (isTrackingLocation) return
        val hasFine = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return

        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        locationManager = lm
        runCatching {
            if (hasFine && lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    2000L,
                    3f,
                    locationListener,
                    Looper.getMainLooper()
                )
                isTrackingLocation = true
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    4000L,
                    5f,
                    locationListener,
                    Looper.getMainLooper()
                )
                isTrackingLocation = true
            }
        }
    }

    private fun stopLocationUpdates() {
        if (!isTrackingLocation) return
        runCatching { locationManager?.removeUpdates(locationListener) }
        isTrackingLocation = false
    }

    private fun updateNotificationNow() {
        serviceScope.launch {
            val state = workoutRepository.liveTrackingState.value
            if (!state.isActive) return@launch
            val settings = preferencesRepository.appearanceSettings.first()
            liveUpdateManager.showOrUpdate(
                type = state.type,
                elapsedSeconds = state.elapsedSeconds,
                isPaused = state.isPaused,
                accentColorArgb = settings.effectiveSeedArgb,
                distanceKm = state.distanceKm,
                calories = state.estimatedCalories
            )
        }
    }

    private fun stopTrackingAndFinish() {
        tickerJob?.cancel()
        stopLocationUpdates()
        workoutRepository.finishLiveTracking()
        liveUpdateManager.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        stopLocationUpdates()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.orbit.app.workout.service.START"
        const val ACTION_PAUSE = "com.orbit.app.workout.service.PAUSE"
        const val ACTION_RESUME = "com.orbit.app.workout.service.RESUME"
        const val ACTION_FINISH = "com.orbit.app.workout.service.FINISH"
        const val EXTRA_WORKOUT_TYPE = "extra_workout_type"

        fun start(context: Context, type: WorkoutType) {
            val intent = Intent(context, WorkoutTrackingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_WORKOUT_TYPE, type.name)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, WorkoutTrackingService::class.java).apply {
                this.action = action
            }
            context.startService(intent)
        }
    }
}
