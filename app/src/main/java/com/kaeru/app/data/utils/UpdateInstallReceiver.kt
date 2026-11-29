package com.kaeru.app.data.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log

/**
 * Receives the result of the in-app update install session. On success the process is usually
 * replaced before this runs, so a failure is all there is to report.
 */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status != PackageInstaller.STATUS_SUCCESS) {
            val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
            Log.w(TAG, "Update install failed: $message")
            UpdateInstallStatus.reportFailure(message)
        } else {
            UpdateInstallStatus.clear()
        }
    }

    private companion object {
        const val TAG = "UpdateInstallReceiver"
    }
}
