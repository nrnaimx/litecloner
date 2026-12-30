package com.litecloner.engine.repackage

/**
 * Pure Kotlin helpers for validating target package names and rewriting
 * manifest identifiers (authorities, custom permissions, relative class names).
 */
object PackageNameValidator {
    private val PACKAGE_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")
    private val SUFFIX_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*$")

    fun isValidPackageName(packageName: String): Boolean =
        PACKAGE_REGEX.matches(packageName)

    fun buildTargetPackageName(originalPackage: String, suffix: String): String {
        val cleanSuffix = suffix.trim().lowercase()
        require(isValidPackageName(originalPackage)) {
            "Invalid original package name: $originalPackage"
        }
        require(SUFFIX_REGEX.matches(cleanSuffix)) {
            "Invalid clone suffix '$suffix'. Use letters, digits, or underscore starting with a letter."
        }
        return "$originalPackage.$cleanSuffix"
    }

    /**
     * Converts relative component class names (e.g. ".MainActivity" or "ui.MainActivity")
     * into absolute class names anchored to the original package name.
     */
    fun toAbsoluteClassName(originalPackage: String, rawName: String): String {
        return when {
            rawName.startsWith(".") -> "$originalPackage$rawName"
            !rawName.contains(".") -> "$originalPackage.$rawName"
            else -> rawName
        }
    }

    /**
     * Rewrites semicolon-separated provider authorities belonging to the original package.
     */
    fun rewriteAuthorities(
        originalPackage: String,
        targetPackage: String,
        rawAuthorities: String
    ): String {
        return rawAuthorities
            .split(";")
            .joinToString(";") { authority ->
                when {
                    authority == originalPackage -> targetPackage
                    authority.startsWith("$originalPackage.") ->
                        targetPackage + authority.removePrefix(originalPackage)
                    else -> authority
                }
            }
    }

    /**
     * Rewrites custom permission names scoped to the original package prefix.
     * Leaves system permissions (android.permission.*) untouched.
     */
    fun rewritePermissionName(
        originalPackage: String,
        targetPackage: String,
        rawPermission: String
    ): String {
        return when {
            rawPermission == originalPackage -> targetPackage
            rawPermission.startsWith("$originalPackage.") ->
                targetPackage + rawPermission.removePrefix(originalPackage)
            else -> rawPermission
        }
    }
}
