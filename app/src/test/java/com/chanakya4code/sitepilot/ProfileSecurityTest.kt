package com.chanakya4code.sitepilot

import com.chanakya4code.sitepilot.data.model.ManifestEntry
import com.chanakya4code.sitepilot.data.model.MeshMessage
import com.chanakya4code.sitepilot.data.model.SignatureVerification
import com.chanakya4code.sitepilot.data.model.SnagTicketDto
import com.chanakya4code.sitepilot.data.model.SyncEventType
import com.chanakya4code.sitepilot.data.model.UserRole
import com.chanakya4code.sitepilot.data.repository.IdentityPreferences
import com.chanakya4code.sitepilot.mesh.MeshProtocolHandler
import com.chanakya4code.sitepilot.mesh.MeshTicketStore
import com.chanakya4code.sitepilot.mesh.MeshTransport
import com.chanakya4code.sitepilot.security.CanonicalTicketPayload
import com.chanakya4code.sitepilot.security.PinHasher
import com.chanakya4code.sitepilot.security.TicketSignatureVerifier
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

class ProfileSecurityTest {

    private fun generateTestEcPair() =
        KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"))
        }.generateKeyPair()

    private fun sign(privateKey: java.security.PrivateKey, payload: ByteArray): String {
        val bytes = Signature.getInstance("SHA256withECDSA").run {
            initSign(privateKey)
            update(payload)
            sign()
        }
        return Base64.getEncoder().encodeToString(bytes)
    }

    @Test
    fun pinHasher_hashesWithUniqueSaltAndVerifiesCorrectly() {
        val pin = "4829".toCharArray()
        val first = PinHasher.hashPin(pin)
        val second = PinHasher.hashPin("4829".toCharArray())

        assertNotEquals(first.saltBase64, second.saltBase64)
        assertNotEquals(first.hashBase64, second.hashBase64)
        assertTrue(PinHasher.verifyPin("4829".toCharArray(), first.saltBase64, first.hashBase64))
        assertFalse(PinHasher.verifyPin("4828".toCharArray(), first.saltBase64, first.hashBase64))
        assertFalse(PinHasher.verifyPin("4829".toCharArray(), "bad-salt", first.hashBase64))
        assertFalse(PinHasher.verifyPin("4829".toCharArray(), first.saltBase64, null))
    }

    @Test(expected = IllegalArgumentException::class)
    fun pinHasher_rejectsShortPin() {
        PinHasher.hashPin("123".toCharArray())
    }

    @Test
    fun ecdsaVerifier_acceptsValidSignatureAndDetectsTampering() {
        val keyPair = generateTestEcPair()
        val pubB64 = Base64.getEncoder().encodeToString(keyPair.public.encoded)
        val badge = TicketSignatureVerifier.computeBadgeFingerprint(keyPair.public.encoded)

        val baseDto = SnagTicketDto(
            ticketId = "t-sec-1",
            title = "Exposed breaker box",
            description = "Cover missing in corridor C",
            rawTranscript = "Exposed breaker box in corridor C",
            category = "ELECTRICAL",
            locationHint = "Corridor C",
            severity = "HIGH",
            actionRequired = "Lock out and replace cover",
            status = "OPEN",
            createdByDeviceId = "DEV12345",
            createdByUserName = "Arjun Mehta",
            createdAtEpochMs = 10_000L,
            updatedAtEpochMs = 10_000L,
            siteCode = "SITE-B2",
            createdByProfileId = "prof-1",
            createdByRole = UserRole.INSPECTOR.name,
            createdByPublicKey = pubB64,
            createdByBadge = badge
        )
        val signedDto = baseDto.copy(
            creationSignature = sign(keyPair.private, CanonicalTicketPayload.forCreation(baseDto))
        )

        assertEquals(SignatureVerification.VERIFIED, TicketSignatureVerifier.verifyCreation(signedDto))
        // Tamper severity -> INVALID
        assertEquals(
            SignatureVerification.INVALID,
            TicketSignatureVerifier.verifyCreation(signedDto.copy(severity = "LOW"))
        )
        // Tamper badge -> INVALID
        assertEquals(
            SignatureVerification.INVALID,
            TicketSignatureVerifier.verifyCreation(signedDto.copy(createdByBadge = "0000-0000-0000"))
        )
        // Partial signature -> INVALID
        assertEquals(
            SignatureVerification.INVALID,
            TicketSignatureVerifier.verifyCreation(signedDto.copy(createdByPublicKey = null))
        )
        // Legacy unsigned -> UNSIGNED
        assertEquals(
            SignatureVerification.UNSIGNED,
            TicketSignatureVerifier.verifyCreation(
                baseDto.copy(createdByPublicKey = null, createdByBadge = null, creationSignature = null)
            )
        )
    }

    @Test
    fun canonicalPayload_blocksDelimiterInjection() {
        val a = CanonicalTicketPayload.forResolution("id", "OPEN", "p1", "Alice\n4:Role", "INS", 100L)
        val b = CanonicalTicketPayload.forResolution("id", "OPEN", "p1", "Alice", "4:Role\nINS", 100L)
        assertFalse(a.contentEquals(b))
    }

    @Test
    fun endpointIdentity_parsesV2AndLegacyV1() {
        val encoded = IdentityPreferences.encodeEndpointName("Arjun|X", "AB12CD34", "site b2!", "SUPERVISOR")
        val v2 = IdentityPreferences.parseEndpointIdentity(encoded)
        assertEquals("Arjun X", v2.displayName)
        assertEquals("AB12CD34", v2.deviceId)
        assertEquals("SITE-B2", v2.siteCode)
        assertEquals(UserRole.SUPERVISOR.name, v2.role)

        val v1 = IdentityPreferences.parseEndpointIdentity("Inspector-A|7F3A9C12")
        assertEquals("Inspector-A", v1.displayName)
        assertEquals("7F3A9C12", v1.deviceId)
        assertEquals("", v1.siteCode)
        assertEquals(UserRole.INSPECTOR.name, v1.role)

        assertTrue(IdentityPreferences.sitesMatch("site b2", "SITE-B2"))
        assertFalse(IdentityPreferences.sitesMatch("SITE-B2", "SITE-A1"))
        assertFalse(IdentityPreferences.sitesMatch("SITE-B2", ""))
    }

    @Test
    fun meshProtocol_ignoresManifestWithMismatchedSiteCode() = runTest {
        val sent = mutableListOf<ByteArray>()
        val logs = mutableListOf<Pair<SyncEventType, String>>()
        val handler = MeshProtocolHandler(
            localDeviceId = "DEVB",
            store = object : MeshTicketStore {
                override suspend fun getLocalManifest(): List<ManifestEntry> = emptyList()
                override suspend fun getTicketForWire(ticketId: String) = null
                override suspend fun mergeIncomingTicket(dto: SnagTicketDto) = false
                override suspend fun hasValidPhoto(ticketId: String, expectedSha256: String?) = false
                override suspend fun onLogEvent(peerName: String, eventType: SyncEventType, details: String) {
                    logs.add(eventType to details)
                }
            },
            transport = object : MeshTransport {
                override fun sendBytes(endpointId: String, bytes: ByteArray) {
                    sent.add(bytes)
                }
                override fun sendPhotoFile(endpointId: String, ticketId: String, photoPath: String, sha256: String) = Unit
            },
            localSiteCodeProvider = { "SITE-B2" }
        )

        val wrongSiteManifest = handler.encode(
            MeshMessage.Manifest(
                senderDeviceId = "DEVA",
                entries = listOf(ManifestEntry("t-foreign", 999L, null)),
                senderSiteCode = "SITE-Z9"
            )
        )
        handler.handleIncomingBytes("ep-a", "PeerA", wrongSiteManifest) {}
        assertTrue(sent.isEmpty())
        assertTrue(logs.any { it.first == SyncEventType.ERROR && it.second.contains("site code", ignoreCase = true) })
    }
}
