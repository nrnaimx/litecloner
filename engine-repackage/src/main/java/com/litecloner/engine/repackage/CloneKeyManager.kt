package com.litecloner.engine.repackage

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.android.apksig.ApkSigner
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.Date
import javax.security.auth.x500.X500Principal

/**
 * Generates and reuses one unique RSA-2048 signing key per clone inside
 * Android Keystore. Zero hardcoded keys or passwords, zero extra crypto deps.
 */
object CloneKeyManager {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS_PREFIX = "litecloner_sign_"

    fun aliasForClone(cloneId: String): String =
        KEY_ALIAS_PREFIX + cloneId.replace(Regex("[^a-zA-Z0-9_]"), "_")

    fun getOrCreateSignerConfig(alias: String): ApkSigner.SignerConfig {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (!keyStore.containsAlias(alias)) {
            generateKeyPair(alias)
        }
        val entry = keyStore.getEntry(alias, null) as? KeyStore.PrivateKeyEntry
            ?: error("Android Keystore entry missing for alias: $alias")
        val privateKey: PrivateKey = entry.privateKey
        val cert = entry.certificate as? X509Certificate
            ?: error("X509 certificate missing for alias: $alias")

        return ApkSigner.SignerConfig.Builder(
            alias,
            privateKey,
            listOf(cert)
        ).build()
    }

    private fun generateKeyPair(alias: String) {
        val now = System.currentTimeMillis()
        val end = now + (25L * 365L * 24L * 60L * 60L * 1000L) // ~25 years
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
        )
            .setKeySize(2048)
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
            .setCertificateSubject(X500Principal("CN=LiteCloner Clone, O=LiteCloner"))
            .setCertificateSerialNumber(BigInteger.valueOf(now))
            .setCertificateNotBefore(Date(now - 60_000L))
            .setCertificateNotAfter(Date(end))
            .build()

        val kpg = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, ANDROID_KEYSTORE)
        kpg.initialize(spec)
        kpg.generateKeyPair()
    }
}
