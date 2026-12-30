package com.litecloner.core.platform

import com.litecloner.core.model.CloneMode
import com.litecloner.core.result.CapabilityStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CapabilityEngineTest {
    private val engine = CapabilityEngine()

    private fun baseSnapshot(
        apiLevel: Int = 35,
        supportsManagedUsers: Boolean = true,
        insideManagedProfile: Boolean = false,
        hasExistingWorkProfile: Boolean = false,
        isProfileOwner: Boolean = false,
        canResolveProvisioning: Boolean = true,
        storageMb: Long = 2048L,
        workProfileImplemented: Boolean = true,
        repackageImplemented: Boolean = true,
        virtualImplemented: Boolean = true
    ) = DeviceEnvironmentSnapshot(
        apiLevel = apiLevel,
        supportsManagedUsersFeature = supportsManagedUsers,
        isRunningInsideManagedProfile = insideManagedProfile,
        hasExistingWorkProfile = hasExistingWorkProfile,
        isCurrentAppProfileOwner = isProfileOwner,
        canResolveProvisioningIntent = canResolveProvisioning,
        availableStorageBytes = storageMb * 1024L * 1024L,
        workProfileEngineImplemented = workProfileImplemented,
        repackageEngineImplemented = repackageImplemented,
        virtualEngineImplemented = virtualImplemented
    )

    @Test
    fun workProfile_withoutManagedUsersFeature_returnsNotSupportedWithAlternatives() {
        val result = engine.evaluate(
            CloneMode.WORK_PROFILE,
            baseSnapshot(supportsManagedUsers = false)
        )
        assertEquals(CapabilityStatus.NOT_SUPPORTED, result.status)
        assertEquals(listOf(CloneMode.REPACKAGE, CloneMode.VIRTUAL), result.suggestedAlternatives)
    }

    @Test
    fun workProfile_runningInsideManagedProfile_returnsNotSupported() {
        val result = engine.evaluate(
            CloneMode.WORK_PROFILE,
            baseSnapshot(insideManagedProfile = true)
        )
        assertEquals(CapabilityStatus.NOT_SUPPORTED, result.status)
        assertTrue(result.summary.contains("Already inside", ignoreCase = true))
    }

    @Test
    fun workProfile_ownedByAnotherApp_returnsNotSupportedWithAlternatives() {
        val result = engine.evaluate(
            CloneMode.WORK_PROFILE,
            baseSnapshot(hasExistingWorkProfile = true, isProfileOwner = false)
        )
        assertEquals(CapabilityStatus.NOT_SUPPORTED, result.status)
        assertTrue(result.summary.contains("another app", ignoreCase = true))
        assertEquals(listOf(CloneMode.REPACKAGE, CloneMode.VIRTUAL), result.suggestedAlternatives)
    }

    @Test
    fun workProfile_duplicateCloneAttempt_enforcesOneCloneLimit() {
        val result = engine.evaluate(
            CloneMode.WORK_PROFILE,
            baseSnapshot(hasExistingWorkProfile = true, isProfileOwner = true),
            existingClonesInModeForPackage = 1
        )
        assertEquals(CapabilityStatus.NOT_SUPPORTED, result.status)
        assertTrue(result.summary.contains("1-clone-per-profile", ignoreCase = true))
        assertEquals(listOf(CloneMode.REPACKAGE, CloneMode.VIRTUAL), result.suggestedAlternatives)
    }

    @Test
    fun workProfile_needsProvisioning_returnsSupportedWithUserAction() {
        val result = engine.evaluate(
            CloneMode.WORK_PROFILE,
            baseSnapshot(hasExistingWorkProfile = false, isProfileOwner = false, canResolveProvisioning = true)
        )
        assertEquals(CapabilityStatus.SUPPORTED_WITH_USER_ACTION, result.status)
    }

    @Test
    fun workProfile_activeProfileOwner_returnsSupported() {
        val result = engine.evaluate(
            CloneMode.WORK_PROFILE,
            baseSnapshot(hasExistingWorkProfile = true, isProfileOwner = true)
        )
        assertEquals(CapabilityStatus.SUPPORTED, result.status)
    }

    @Test
    fun workProfile_lowStorage_requiresConfiguration() {
        val result = engine.evaluate(
            CloneMode.WORK_PROFILE,
            baseSnapshot(storageMb = 20L)
        )
        assertEquals(CapabilityStatus.REQUIRES_CONFIGURATION, result.status)
    }

    @Test
    fun workProfile_unimplementedEngine_returnsNotSupportedYet() {
        val result = engine.evaluate(
            CloneMode.WORK_PROFILE,
            baseSnapshot(workProfileImplemented = false)
        )
        assertEquals(CapabilityStatus.NOT_SUPPORTED, result.status)
        assertTrue(result.summary.contains("Phase 3"))
    }

    @Test
    fun repackage_lowStorage_requiresConfiguration() {
        val result = engine.evaluate(
            CloneMode.REPACKAGE,
            baseSnapshot(storageMb = 100L)
        )
        assertEquals(CapabilityStatus.REQUIRES_CONFIGURATION, result.status)
    }

    @Test
    fun repackage_allowsMultipleClonesOfSameApp() {
        val result = engine.evaluate(
            CloneMode.REPACKAGE,
            baseSnapshot(),
            existingClonesInModeForPackage = 5
        )
        assertEquals(CapabilityStatus.SUPPORTED_WITH_USER_ACTION, result.status)
    }

    @Test
    fun repackage_unimplementedEngine_returnsNotSupportedYet() {
        val result = engine.evaluate(
            CloneMode.REPACKAGE,
            baseSnapshot(repackageImplemented = false)
        )
        assertEquals(CapabilityStatus.NOT_SUPPORTED, result.status)
        assertTrue(result.summary.contains("Phase 4"))
    }

    @Test
    fun virtual_allowsMultipleClonesOfSameApp() {
        val result = engine.evaluate(
            CloneMode.VIRTUAL,
            baseSnapshot(),
            existingClonesInModeForPackage = 4
        )
        assertEquals(CapabilityStatus.SUPPORTED, result.status)
    }

    @Test
    fun virtual_lowStorage_requiresConfiguration() {
        val result = engine.evaluate(
            CloneMode.VIRTUAL,
            baseSnapshot(storageMb = 40L)
        )
        assertEquals(CapabilityStatus.REQUIRES_CONFIGURATION, result.status)
    }

    @Test
    fun virtual_unimplementedEngine_returnsNotSupportedYet() {
        val result = engine.evaluate(
            CloneMode.VIRTUAL,
            baseSnapshot(virtualImplemented = false)
        )
        assertEquals(CapabilityStatus.NOT_SUPPORTED, result.status)
        assertTrue(result.summary.contains("Deferred"))
    }
}
