package com.litecloner.engine.workprofile

/**
 * Maps DevicePolicyManager / LauncherApps failures into readable, honest user messages.
 */
object WorkProfileErrorMapper {
    fun mapInstallFailure(packageName: String, error: Throwable?): String {
        val raw = error?.message.orEmpty()
        return when {
            raw.contains("split", ignoreCase = true) ->
                "Could not clone $packageName: split APK installation failed in Work Profile."
            error is SecurityException ->
                "Permission denied while installing $packageName. Make sure LiteCloner owns the Work Profile."
            error is IllegalArgumentException ->
                "$packageName could not be installed in Work Profile (package unavailable or restricted)."
            raw.isNotBlank() ->
                "Failed to clone $packageName in Work Profile: $raw"
            else ->
                "Work Profile declined to install $packageName. Some apps or split APKs are not supported by managed profile policies."
        }
    }
}
