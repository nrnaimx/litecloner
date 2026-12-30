package com.litecloner.engine.repackage

import com.android.apksig.ApkSigner
import java.io.File

/**
 * Signs repackaged base and split APKs with the clone's unique Keystore signer config.
 */
object ApkSignerHelper {
    fun signApk(
        inputApk: File,
        outputApk: File,
        signerConfig: ApkSigner.SignerConfig
    ) {
        ApkSigner.Builder(listOf(signerConfig))
            .setInputApk(inputApk)
            .setOutputApk(outputApk)
            .setV1SigningEnabled(true)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(true)
            .build()
            .sign()
    }
}
