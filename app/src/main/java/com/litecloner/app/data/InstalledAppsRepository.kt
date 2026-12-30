package com.litecloner.app.data

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.litecloner.core.model.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class InstalledAppsRepository(
    private val packageManager: PackageManager,
    private val selfPackageName: String
) {
    @Volatile
    private var cachedApps: List<InstalledAppInfo>? = null

    fun getCachedApps(): List<InstalledAppInfo>? = cachedApps

    suspend fun loadLaunchableApps(forceRefresh: Boolean = false): List<InstalledAppInfo> {
        if (!forceRefresh) {
            cachedApps?.let { return it }
        }
        return withContext(Dispatchers.IO) {
            val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.queryIntentActivities(
                    launcherIntent,
                    PackageManager.ResolveInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.queryIntentActivities(launcherIntent, 0)
            }

            val seenPackages = mutableSetOf<String>()
            resolveInfos.mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == selfPackageName || !seenPackages.add(pkg)) return@mapNotNull null

                val appName = info.loadLabel(packageManager)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                val pkgInfo = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        packageManager.getPackageInfo(pkg, 0)
                    }
                }.getOrNull()

                InstalledAppInfo(
                    packageName = pkg,
                    appName = appName,
                    versionName = pkgInfo?.versionName ?: "—",
                    versionCode = pkgInfo?.longVersionCode ?: 0L
                )
            }.sortedBy { it.appName.lowercase() }.also { cachedApps = it }
        }
    }
}
