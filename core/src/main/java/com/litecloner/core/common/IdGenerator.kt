package com.litecloner.core.common

import java.security.SecureRandom

object IdGenerator {
    private val secureRandom = SecureRandom()

    /**
     * Generates a lowercase 16-character hexadecimal string suitable for
     * per-virtual-user ANDROID_ID isolation in Mode A.
     */
    fun generateAndroidIdHex(): String {
        val bytes = ByteArray(8)
        secureRandom.nextBytes(bytes)
        return buildString(16) {
            for (b in bytes) {
                append(((b.toInt() and 0xFF) shr 4).toString(16))
                append((b.toInt() and 0x0F).toString(16))
            }
        }
    }

    /** Builds a clean clone package suffix like "clone1", "clone2". */
    fun buildPackageSuffix(instanceIndex: Int): String {
        require(instanceIndex >= 1) { "instanceIndex must be >= 1" }
        return "clone$instanceIndex"
    }

    /** Builds a default multi-instance display label like "App #2". */
    fun buildDefaultLabel(originalAppName: String, instanceIndex: Int): String {
        require(instanceIndex >= 1) { "instanceIndex must be >= 1" }
        return "$originalAppName #${instanceIndex + 1}"
    }
}
