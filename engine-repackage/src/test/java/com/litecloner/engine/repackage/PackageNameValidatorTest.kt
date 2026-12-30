package com.litecloner.engine.repackage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PackageNameValidatorTest {
    @Test
    fun isValidPackageName_acceptsValidAndRejectsInvalid() {
        assertTrue(PackageNameValidator.isValidPackageName("com.example.notes"))
        assertTrue(PackageNameValidator.isValidPackageName("org.app_1.clone2"))
        assertFalse(PackageNameValidator.isValidPackageName("notes"))
        assertFalse(PackageNameValidator.isValidPackageName("com.example..notes"))
        assertFalse(PackageNameValidator.isValidPackageName("com.1example.notes"))
    }

    @Test
    fun buildTargetPackageName_appendsSuffix() {
        assertEquals(
            "com.example.notes.clone1",
            PackageNameValidator.buildTargetPackageName("com.example.notes", "clone1")
        )
        assertEquals(
            "com.example.notes.clone2",
            PackageNameValidator.buildTargetPackageName("com.example.notes", "CLONE2")
        )
    }

    @Test
    fun toAbsoluteClassName_resolvesRelativeAndShortNames() {
        assertEquals(
            "com.example.notes.MainActivity",
            PackageNameValidator.toAbsoluteClassName("com.example.notes", ".MainActivity")
        )
        assertEquals(
            "com.example.notes.MainActivity",
            PackageNameValidator.toAbsoluteClassName("com.example.notes", "MainActivity")
        )
        assertEquals(
            "androidx.core.content.FileProvider",
            PackageNameValidator.toAbsoluteClassName(
                "com.example.notes",
                "androidx.core.content.FileProvider"
            )
        )
    }

    @Test
    fun rewriteAuthorities_handlesMultipleSemicolonSeparatedEntries() {
        val result = PackageNameValidator.rewriteAuthorities(
            originalPackage = "com.example.notes",
            targetPackage = "com.example.notes.clone2",
            rawAuthorities = "com.example.notes.provider;com.other.shared.auth;com.example.notes"
        )
        assertEquals(
            "com.example.notes.clone2.provider;com.other.shared.auth;com.example.notes.clone2",
            result
        )
    }

    @Test
    fun rewritePermissionName_onlyRewritesAppScopedPermissions() {
        assertEquals(
            "com.example.notes.clone1.READ_DATA",
            PackageNameValidator.rewritePermissionName(
                "com.example.notes",
                "com.example.notes.clone1",
                "com.example.notes.READ_DATA"
            )
        )
        assertEquals(
            "android.permission.CAMERA",
            PackageNameValidator.rewritePermissionName(
                "com.example.notes",
                "com.example.notes.clone1",
                "android.permission.CAMERA"
            )
        )
    }
}
