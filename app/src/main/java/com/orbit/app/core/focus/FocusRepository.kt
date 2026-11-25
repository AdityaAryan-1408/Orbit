package com.orbit.app.core.focus

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import com.orbit.app.core.database.FocusDao
import com.orbit.app.core.database.FocusSessionEntity
import com.orbit.app.core.database.FocusSessionStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FocusRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val focusDao: FocusDao
) {
    val history: Flow<List<FocusSessionEntity>> = focusDao.observeHistory()

    suspend fun getActiveSession(): FocusSessionEntity? = focusDao.getActiveSession()

    suspend fun startSession(label: String, plannedDurationSeconds: Int): FocusSessionEntity {
        val now = System.currentTimeMillis()
        val entity = FocusSessionEntity(
            label = label,
            plannedDurationSeconds = plannedDurationSeconds,
            elapsedSeconds = 0,
            status = FocusSessionStatus.RUNNING,
            startedAtEpochMs = now
        )
        val id = focusDao.insert(entity)
        return entity.copy(id = id)
    }

    suspend fun updateSession(session: FocusSessionEntity) {
        focusDao.update(session)
    }

    suspend fun deleteSession(id: Long) {
        focusDao.deleteById(id)
    }

    /**
     * Checks Usage Access permission (never Accessibility Service, per PRD Section 2.5).
     */
    fun hasUsageAccessPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun usageAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
}
