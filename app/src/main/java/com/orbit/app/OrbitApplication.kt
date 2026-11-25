package com.orbit.app

import android.app.Application
import com.orbit.app.core.alarm.OrbitNotificationChannels
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class OrbitApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        OrbitNotificationChannels.ensureChannels(this)
    }
}
