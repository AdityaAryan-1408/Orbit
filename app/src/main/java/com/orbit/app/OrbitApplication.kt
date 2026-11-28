package com.orbit.app

import android.app.Application
import com.orbit.app.core.alarm.OrbitNotificationChannels
import com.orbit.app.core.alarm.OrbitScheduledNotifier
import com.orbit.app.core.brief.ScreenOffTracker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class OrbitApplication : Application() {

    @Inject lateinit var scheduledNotifier: OrbitScheduledNotifier

    override fun onCreate() {
        super.onCreate()
        OrbitNotificationChannels.ensureChannels(this)
        scheduledNotifier.scheduleAll()
        ScreenOffTracker.register(this)
    }
}
