package com.chanakya4code.sitepilot.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

data class GeneratedKeyMaterial(
    val publicKeyBase64: String,
    val badgeFingerprint: String
)

/**
 * Hardware-backed Android Keystore ECDSA (P-256 / secp256r1) manager.
 * Each local user profile gets its own non-exportable private key alias.
 */
class ProfileCryptoManager {
    private val keyStore: KeyStore by lazy {
        KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
    }

    fun ensureKeyPair(profileId: String): GeneratedKeyMaterial {
        val alias = aliasFor(profileId)
        val existingCert = runCatching { keyStore.getCertificate(alias) }.getOrNull()
        val publicKeyBytes = if (existingCert != null) {
            existingCert.publicKey.encoded
        } else {
            val generator = KeyPairGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_EC,
                KEYSTORE_PROVIDER
            )
            val spec = KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
            )
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256)
                .build()
            generator.initialize(spec)
            generator.generateKeyPair().public.encoded
        }

        return GeneratedKeyMaterial(
            publicKeyBase64 = Base64.getEncoder().encodeToString(publicKeyBytes),
            badgeFingerprint = TicketSignatureVerifier.computeBadgeFingerprint(publicKeyBytes)
        )
    }

    fun signPayload(profileId: String, payload: ByteArray): String? {
        val alias = aliasFor(profileId)
        val privateKey = runCatching {
            keyStore.getKey(alias, null) as? PrivateKey
        }.getOrNull() ?: return null

        return runCatching {
            val sigBytes = Signature.getInstance(SIGNATURE_ALGORITHM).run {
                initSign(privateKey)
                update(payload)
                sign()
            }
            Base64.getEncoder().encodeToString(sigBytes)
        }.getOrNull()
    }

    fun deleteKeyPair(profileId: String) {
        val alias = aliasFor(profileId)
        runCatching {
            if (keyStore.containsAlias(alias)) {
                keyStore.deleteEntry(alias)
            }
        }
    }

    private fun aliasFor(profileId: String): String = "$ALIAS_PREFIX$profileId"

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val SIGNATURE_ALGORITHM = "SHA256withECDSA"
        private const val ALIAS_PREFIX = "sitepilot_profile_"
    }
}
