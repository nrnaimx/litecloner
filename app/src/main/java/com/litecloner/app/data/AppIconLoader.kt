package com.litecloner.app.data

import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads installed app icons off the main thread and caches them in memory.
 */
class AppIconLoader(private val packageManager: PackageManager) {
    private val cache = LruCache<String, Drawable>(120)

    fun getCached(packageName: String): Drawable? = cache.get(packageName)

    suspend fun load(packageName: String): Drawable? {
        cache.get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching { packageManager.getApplicationIcon(packageName) }
                .getOrNull()
                ?.also { cache.put(packageName, it) }
        }
    }
}
