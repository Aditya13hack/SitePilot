package com.chanakya4code.sitepilot.security

import com.chanakya4code.sitepilot.data.model.SignatureVerification
import com.chanakya4code.sitepilot.data.model.SnagTicketDto
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Pure JVM ECDSA (SHA256withECDSA) verifier and badge fingerprint calculator.
 * Never trusts pre-computed verification flags received from remote peers.
 */
object TicketSignatureVerifier {
    private const val SIGNATURE_ALGORITHM = "SHA256withECDSA"

    fun computeBadgeFingerprint(publicKeyBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(publicKeyBytes)
        val hex = digest.joinToString("") { "%02X".format(it) }.take(12)
        return "${hex.substring(0, 4)}-${hex.substring(4, 8)}-${hex.substring(8, 12)}"
    }

    fun decodePublicKey(publicKeyBase64: String): PublicKey? = runCatching {
        val keyBytes = Base64.getDecoder().decode(publicKeyBase64)
        KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(keyBytes))
    }.getOrNull()

    fun verify(
        payload: ByteArray,
        signatureBase64: String?,
        publicKeyBase64: String?,
        expectedBadge: String? = null
    ): SignatureVerification {
        if (signatureBase64.isNullOrBlank() && publicKeyBase64.isNullOrBlank()) {
            return SignatureVerification.UNSIGNED
        }
        if (signatureBase64.isNullOrBlank() || publicKeyBase64.isNullOrBlank()) {
            return SignatureVerification.INVALID
        }
        val keyBytes = runCatching { Base64.getDecoder().decode(publicKeyBase64) }.getOrNull()
            ?: return SignatureVerification.INVALID
        val sigBytes = runCatching { Base64.getDecoder().decode(signatureBase64) }.getOrNull()
            ?: return SignatureVerification.INVALID

        if (!expectedBadge.isNullOrBlank()) {
            val actualBadge = computeBadgeFingerprint(keyBytes)
            if (!actualBadge.equals(expectedBadge, ignoreCase = true)) {
                return SignatureVerification.INVALID
            }
        }

        val publicKey = runCatching {
            KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(keyBytes))
        }.getOrNull() ?: return SignatureVerification.INVALID

        val valid = runCatching {
            Signature.getInstance(SIGNATURE_ALGORITHM).run {
                initVerify(publicKey)
                update(payload)
                verify(sigBytes)
            }
        }.getOrDefault(false)

        return if (valid) SignatureVerification.VERIFIED else SignatureVerification.INVALID
    }

    fun verifyCreation(dto: SnagTicketDto): SignatureVerification = verify(
        payload = CanonicalTicketPayload.forCreation(dto),
        signatureBase64 = dto.creationSignature,
        publicKeyBase64 = dto.createdByPublicKey,
        expectedBadge = dto.createdByBadge
    )

    fun verifyResolution(dto: SnagTicketDto): SignatureVerification {
        if (dto.resolutionSignature.isNullOrBlank() && dto.resolvedByPublicKey.isNullOrBlank()) {
            return SignatureVerification.UNSIGNED
        }
        return verify(
            payload = CanonicalTicketPayload.forResolution(dto),
            signatureBase64 = dto.resolutionSignature,
            publicKeyBase64 = dto.resolvedByPublicKey,
            expectedBadge = dto.resolvedByBadge
        )
    }
}
