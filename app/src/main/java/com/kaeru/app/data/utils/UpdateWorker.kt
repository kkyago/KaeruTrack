package com.kaeru.app.data.utils

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.kaeru.app.tracking.NotificationHelper

class UpdateWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("kaeru_prefs", Context.MODE_PRIVATE)

        // The periodic worker keeps running so the schedule survives settings changes,
        // but it must never hit the network while automatic checks are turned off.
        if (!prefs.getBoolean("check_updates_start", true)) {
            return Result.success()
        }

        val updateManager = UpdateManager()
        val notificationHelper = NotificationHelper(applicationContext)
        return try {
            val newRelease = updateManager.checkForUpdate()
            if (newRelease != null && prefs.getBoolean("check_updates_notifications", true)) {
                // Only notify once per version instead of every work cycle.
                val lastNotified = prefs.getString("last_notified_update", null)
                if (lastNotified != newRelease.tagName) {
                    notificationHelper.showUpdateNotification(
                        version = newRelease.tagName,
                        url = newRelease.htmlUrl
                    )
                    prefs.edit().putString("last_notified_update", newRelease.tagName).apply()
                }
            }
            Result.success()
        } catch (e: Exception) {
            e.printStackTrace()
            Result.retry()
        }
    }
}
