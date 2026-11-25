package com.orbit.app.core.designsystem.theme

import android.app.ActivityManager
import android.content.Context
import android.os.PowerManager
import androidx.compose.runtime.staticCompositionLocalOf
import com.orbit.app.core.datastore.AppearanceSettings
import com.orbit.app.core.datastore.GlassTier
import com.orbit.app.core.datastore.GlassTierPreference

val LocalGlassTier = staticCompositionLocalOf { GlassTier.B_FROSTED_FAKE }

object GlassTierResolver {
    fun resolve(context: Context, settings: AppearanceSettings): GlassTier {
        if (settings.reduceTransparency) return GlassTier.C_SOLID

        return when (settings.glassTierPreference) {
            GlassTierPreference.SOLID -> GlassTier.C_SOLID
            GlassTierPreference.FROSTED_FAKE -> GlassTier.B_FROSTED_FAKE
            GlassTierPreference.GLASS -> GlassTier.A_GLASS
            GlassTierPreference.AUTO -> {
                val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                val isLowRam = activityManager?.isLowRamDevice == true
                val isPowerSave = powerManager?.isPowerSaveMode == true
                if (isLowRam || isPowerSave) {
                    GlassTier.B_FROSTED_FAKE
                } else {
                    GlassTier.A_GLASS
                }
            }
        }
    }
}
