package com.litecloner.engine.repackage

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.litecloner.core.database.LiteClonerDatabase
import com.litecloner.core.model.ActivityLogEntry
import com.litecloner.core.model.CloneMode
import com.litecloner.core.model.CloneStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Receives PackageInstaller session status callbacks for user-approved
 * repackaged clone installations.
 */
class RepackageInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        val cloneId = intent.getStringExtra(EXTRA_CLONE_ID)

        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_INTENT)
            }
            if (confirmIntent != null) {
                confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(confirmIntent) }
            }
            return
        }

        val pendingResult = goAsync()
        val db = LiteClonerDatabase.getInstance(context.applicationContext)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                val isSuccess = status == PackageInstaller.STATUS_SUCCESS
                if (cloneId != null) {
                    val existing = db.cloneDao().getById(cloneId)
                    if (existing != null) {
                        db.cloneDao().update(
                            existing.copy(
                                status = if (isSuccess) CloneStatus.INSTALLED else CloneStatus.FAILED,
                                lastError = if (isSuccess) null else statusMessage.ifBlank { "Install failed (code $status)" },
                                updatedAtEpochMs = now
                            )
                        )
                    }
                }
                db.activityLogDao().insert(
                    ActivityLogEntry(
                        cloneId = cloneId,
                        mode = CloneMode.REPACKAGE,
                        action = "INSTALL_SESSION",
                        outcome = if (isSuccess) "SUCCESS" else "FAILED",
                        message = if (isSuccess) {
                            "Repackaged clone installed successfully."
                        } else {
                            "Install failed (code $status): ${statusMessage.ifBlank { "user cancelled or incompatible APK" }}"
                        },
                        timestampEpochMs = now
                    )
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_CLONE_ID = "extra_clone_id"
    }
}
