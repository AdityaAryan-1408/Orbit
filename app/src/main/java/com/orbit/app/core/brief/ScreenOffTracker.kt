package com.orbit.app.core.brief

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Environment
import android.os.StatFs
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object ScreenOffTracker {
    private const val PREFS = "orbit_screen_gap"
    private const val KEY_LAST_OFF_MS = "last_screen_off_ms"
    private const val KEY_LONGEST_GAP_MIN = "longest_overnight_gap_min"
    private const val KEY_GAP_DAY = "longest_overnight_gap_day"

    fun register(context: Context) {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                val now = System.currentTimeMillis()
                when (intent.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        prefs.edit().putLong(KEY_LAST_OFF_MS, now).apply()
                    }
                    Intent.ACTION_SCREEN_ON -> {
                        val lastOff = prefs.getLong(KEY_LAST_OFF_MS, 0L)
                        if (lastOff > 0L && now > lastOff) {
                            val gapMin = ((now - lastOff) / 60_000L).toInt()
                            val zone = ZoneId.systemDefault()
                            val offHour = Instant.ofEpochMilli(lastOff).atZone(zone).hour
                            val onHour = Instant.ofEpochMilli(now).atZone(zone).hour
                            val isOvernight = offHour >= 21 || offHour <= 7 || onHour <= 11
                            val today = LocalDate.now(zone).toEpochDay()
                            val savedDay = prefs.getLong(KEY_GAP_DAY, -1L)
                            val prevLongest = if (savedDay == today) prefs.getInt(KEY_LONGEST_GAP_MIN, 0) else 0
                            if (isOvernight && gapMin >= 60 && gapMin > prevLongest) {
                                prefs.edit()
                                    .putInt(KEY_LONGEST_GAP_MIN, gapMin)
                                    .putLong(KEY_GAP_DAY, today)
                                    .apply()
                            }
                        }
                    }
                }
            }
        }
        context.applicationContext.registerReceiver(receiver, filter)
    }

    fun getOvernightEstimate(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val today = LocalDate.now().toEpochDay()
        if (prefs.getLong(KEY_GAP_DAY, -1L) != today) return null
        val mins = prefs.getInt(KEY_LONGEST_GAP_MIN, 0)
        if (mins < 60) return null
        val h = mins / 60
        val m = mins % 60
        val dur = if (m > 0) "${h}h ${m}m" else "${h}h"
        return "Your phone was untouched for $dur last night (screen-off idle estimate)."
    }
}

object PhoneHealthChecker {
    fun getWarningIfNeeded(): String? = runCatching {
        val stat = StatFs(Environment.getDataDirectory().path)
        val availBytes = stat.availableBytes
        val totalBytes = stat.totalBytes.coerceAtLeast(1L)
        val availGb = availBytes / (1024.0 * 1024.0 * 1024.0)
        val pctFree = (availBytes * 100.0) / totalBytes
        when {
            availGb < 1.5 || pctFree < 7.0 ->
                "Low storage: only ${String.format(java.util.Locale.US, "%.1f", availGb)} GB free on your device."
            else -> null
        }
    }.getOrNull()
}
