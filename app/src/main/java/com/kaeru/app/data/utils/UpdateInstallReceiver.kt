package com.kaeru.app.data.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log

/**
 * Receives the result of the in-app update install session. On success the process is usually
 * replaced before this runs, so a failure is all there is to report.
 */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        when (status) {
            PackageInstaller.STATUS_SUCCESS -> UpdateInstallStatus.clear()
            PackageInstaller.STATUS_PENDING_USER_ACTION -> launchConfirmation(context, intent)
            else -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Log.w(TAG, "Update install failed ($status): $message")
                UpdateInstallStatus.reportFailure(message)
            }
        }
    }

    /**
     * The package installer asks the app to show its confirmation UI instead of opening it
     * automatically. Without this the session silently stalls and looks like a failed install.
     */
    private fun launchConfirmation(context: Context, intent: Intent) {
        val confirmation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_INTENT)
        }
        if (confirmation == null) {
            Log.w(TAG, "Installer confirmation intent is missing")
            UpdateInstallStatus.reportFailure("Installer confirmation intent is missing")
            return
        }
        confirmation.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(confirmation) }
            .onFailure {
                Log.w(TAG, "Could not open the installer confirmation", it)
                UpdateInstallStatus.reportFailure(it.message)
            }
    }

    private companion object {
        const val TAG = "UpdateInstallReceiver"
    }
}
