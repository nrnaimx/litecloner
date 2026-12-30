package com.litecloner.engine.repackage

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import java.io.File

/**
 * Streams one or more signed APK files (base + splits) into a PackageInstaller session
 * and commits it for explicit user approval.
 */
object PackageInstallerHelper {
    fun installApks(
        context: Context,
        cloneId: String,
        targetPackageName: String,
        signedApks: List<File>
    ) {
        val installer = context.packageManager.packageInstaller
        val totalSize = signedApks.sumOf { it.length() }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(targetPackageName)
            setSize(totalSize)
        }

        val sessionId = installer.createSession(params)
        var session: PackageInstaller.Session? = null
        try {
            session = installer.openSession(sessionId)
            for (apk in signedApks) {
                apk.inputStream().use { input ->
                    session.openWrite(apk.name, 0, apk.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
            }

            val callbackIntent = Intent(context, RepackageInstallReceiver::class.java).apply {
                putExtra(RepackageInstallReceiver.EXTRA_CLONE_ID, cloneId)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                sessionId,
                callbackIntent,
                flags
            )
            session.commit(pendingIntent.intentSender)
        } catch (error: Throwable) {
            runCatching { installer.abandonSession(sessionId) }
            throw error
        } finally {
            session?.close()
        }
    }
}
