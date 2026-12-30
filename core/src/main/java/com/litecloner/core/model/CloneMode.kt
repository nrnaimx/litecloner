package com.litecloner.core.model

enum class CloneMode(val displayName: String, val oneLineLimitation: String) {
    VIRTUAL(
        displayName = "Virtual",
        oneLineLimitation = "Most fragile; shares host app permissions (avoid banking apps)."
    ),
    REPACKAGE(
        displayName = "Repackage",
        oneLineLimitation = "New signature may break Google Sign-In, push, games, and banking."
    ),
    WORK_PROFILE(
        displayName = "Work Profile",
        oneLineLimitation = "Max 1 extra clone per app; system assigns ANDROID_ID."
    )
}
