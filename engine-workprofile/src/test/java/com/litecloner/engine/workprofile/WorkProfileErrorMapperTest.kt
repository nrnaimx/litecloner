package com.litecloner.engine.workprofile

import org.junit.Assert.assertTrue
import org.junit.Test

class WorkProfileErrorMapperTest {
    @Test
    fun mapsSplitApkFailureClearly() {
        val message = WorkProfileErrorMapper.mapInstallFailure(
            "com.example.split",
            RuntimeException("INSTALL_FAILED_MISSING_SPLIT: split config missing")
        )
        assertTrue(message.contains("split APK", ignoreCase = true))
    }

    @Test
    fun mapsSecurityExceptionClearly() {
        val message = WorkProfileErrorMapper.mapInstallFailure(
            "com.example.app",
            SecurityException("Not profile owner")
        )
        assertTrue(message.contains("owns the Work Profile", ignoreCase = true))
    }

    @Test
    fun mapsNullErrorWithHonestFallback() {
        val message = WorkProfileErrorMapper.mapInstallFailure("com.example.app", null)
        assertTrue(message.contains("not supported", ignoreCase = true))
    }
}
