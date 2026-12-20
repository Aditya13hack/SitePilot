package com.chanakya4code.sitepilot

import com.chanakya4code.sitepilot.data.model.ManifestEntry
import com.chanakya4code.sitepilot.data.model.MeshMessage
import com.chanakya4code.sitepilot.data.model.SnagTicketDto
import com.chanakya4code.sitepilot.data.model.SyncEventType
import com.chanakya4code.sitepilot.mesh.MeshProtocolHandler
import com.chanakya4code.sitepilot.mesh.MeshTicketStore
import com.chanakya4code.sitepilot.mesh.MeshTransport
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeshProtocolHandlerTest {

    private class FakeNode(val deviceId: String) {
        val tickets = linkedMapOf<String, SnagTicketDto>()
        val photos = mutableMapOf<String, String>() // ticketId -> sha256
        val sentBytes = mutableListOf<Pair<String, ByteArray>>()
        val sentPhotos = mutableListOf<Triple<String, String, String>>()
        val logs = mutableListOf<Pair<SyncEventType, String>>()

        val store = object : MeshTicketStore {
            override suspend fun getLocalManifest(): List<ManifestEntry> =
                tickets.values.map {
                    ManifestEntry(it.ticketId, it.updatedAtEpochMs, photos[it.ticketId])
                }

            override suspend fun getTicketForWire(ticketId: String): Pair<SnagTicketDto, String?>? {
                val dto = tickets[ticketId] ?: return null
                val photo = if (photos.containsKey(ticketId)) "/fake/$ticketId.jpg" else null
                return dto to photo
            }

            override suspend fun mergeIncomingTicket(dto: SnagTicketDto): Boolean {
                val existing = tickets[dto.ticketId]
                if (existing == null || dto.updatedAtEpochMs > existing.updatedAtEpochMs) {
                    tickets[dto.ticketId] = dto
                    return true
                }
                return false
            }

            override suspend fun hasValidPhoto(ticketId: String, expectedSha256: String?): Boolean {
                val localSha = photos[ticketId] ?: return false
                return expectedSha256.isNullOrBlank() || localSha == expectedSha256
            }

            override suspend fun onLogEvent(peerName: String, eventType: SyncEventType, details: String) {
                logs.add(eventType to details)
            }
        }

        val transport = object : MeshTransport {
            override fun sendBytes(endpointId: String, bytes: ByteArray) {
                sentBytes.add(endpointId to bytes)
            }

            override fun sendPhotoFile(endpointId: String, ticketId: String, photoPath: String, sha256: String) {
                sentPhotos.add(Triple(endpointId, ticketId, sha256))
            }
        }

        val handler = MeshProtocolHandler(deviceId, store, transport)
    }

    private fun sampleTicket(
        id: String,
        updatedAt: Long,
        status: String = "OPEN",
        sha: String? = "abc123"
    ) = SnagTicketDto(
        ticketId = id,
        title = "Leak $id",
        description = "Water leaking near pillar",
        rawTranscript = "Water leaking near pillar",
        category = "PLUMBING",
        locationHint = "Basement B2",
        severity = "HIGH",
        actionRequired = "Close valve",
        status = status,
        photoSha256 = sha,
        createdByDeviceId = "DEVAAAAA",
        createdByUserName = "Inspector-A",
        createdAtEpochMs = 1_000L,
        updatedAtEpochMs = updatedAt
    )

    @Test
    fun manifestDiff_requestsMissingNewerAndMissingPhotoOnly() = runTest {
        val node = FakeNode("NODEB")
        node.tickets["t1"] = sampleTicket("t1", updatedAt = 2_000L)
        node.photos["t1"] = "sha1"
        node.tickets["t2"] = sampleTicket("t2", updatedAt = 2_000L)
        node.photos["t2"] = "sha2"
        node.tickets["t3"] = sampleTicket("t3", updatedAt = 2_000L)
        // t3 has no local photo!

        val remote = listOf(
            ManifestEntry("t1", 2_000L, "sha1"),   // up to date
            ManifestEntry("t2", 3_000L, "sha2"),   // remote newer
            ManifestEntry("t3", 2_000L, "sha3"),   // photo missing
            ManifestEntry("t4", 1_000L, "sha4")    // ticket missing
        )

        val needed = node.handler.computeMissingOrNewerTicketIds(remote)
        assertEquals(listOf("t2", "t3", "t4"), needed)
    }

    @Test
    fun multiHopSync_propagatesFromAToBToC_andPreventsLoops() = runTest {
        val nodeA = FakeNode("DEVA")
        val nodeB = FakeNode("DEVB")
        val nodeC = FakeNode("DEVC")

        val t1 = sampleTicket("ticket-1", updatedAt = 5_000L, sha = "sha_t1")
        nodeA.tickets[t1.ticketId] = t1
        nodeA.photos[t1.ticketId] = "sha_t1"

        // Step 1: A -> B manifest -> B requests -> A sends ticket + photo
        nodeA.handler.sendManifestTo("ep-b", "B")
        val aManifestBytes = nodeA.sentBytes.removeAt(0).second
        nodeB.handler.handleIncomingBytes("ep-a", "A", aManifestBytes) {}
        val bReqBytes = nodeB.sentBytes.removeAt(0).second
        nodeA.handler.handleIncomingBytes("ep-b", "B", bReqBytes) {}

        assertEquals(1, nodeA.sentBytes.size)
        assertEquals(1, nodeA.sentPhotos.size)
        val ticketPacket = nodeA.sentBytes.removeAt(0).second
        nodeB.handler.handleIncomingBytes("ep-a", "A", ticketPacket) {}
        nodeB.photos[t1.ticketId] = "sha_t1"

        assertEquals("Leak ticket-1", nodeB.tickets["ticket-1"]?.title)

        // Step 2: B -> C multi-hop relay
        nodeB.handler.sendManifestTo("ep-c", "C")
        val bManifestBytes = nodeB.sentBytes.removeAt(0).second
        nodeC.handler.handleIncomingBytes("ep-b", "B", bManifestBytes) {}
        val cReqBytes = nodeC.sentBytes.removeAt(0).second
        nodeB.handler.handleIncomingBytes("ep-c", "C", cReqBytes) {}
        val relayedTicketPacket = nodeB.sentBytes.removeAt(0).second
        nodeC.handler.handleIncomingBytes("ep-b", "B", relayedTicketPacket) {}

        assertEquals("Leak ticket-1", nodeC.tickets["ticket-1"]?.title)

        // Step 3: Sending stale update back does NOT overwrite newer ticket (no loop)
        val resolvedOnC = t1.copy(status = "RESOLVED", updatedAtEpochMs = 9_000L)
        assertTrue(nodeC.store.mergeIncomingTicket(resolvedOnC))
        assertFalse(nodeC.store.mergeIncomingTicket(t1)) // older ignored
        assertFalse(nodeC.store.mergeIncomingTicket(resolvedOnC)) // equal ignored
        assertEquals("RESOLVED", nodeC.tickets["ticket-1"]?.status)
    }

    @Test
    fun malformedPacket_logsErrorWithoutThrowing() = runTest {
        val node = FakeNode("DEVA")
        node.handler.handleIncomingBytes("ep-x", "PeerX", "not-json".toByteArray()) {}
        assertTrue(node.logs.any { it.first == SyncEventType.ERROR })
    }

    @Test
    fun photoHeaderRoundTripsViaJson() {
        val node = FakeNode("DEVA")
        val encoded = node.handler.encode(MeshMessage.PhotoHeader(42L, "t-1", "deadbeef"))
        val decoded = node.handler.decode(encoded) as? MeshMessage.PhotoHeader
        assertNotNull(decoded)
        assertEquals(42L, decoded!!.payloadId)
        assertEquals("t-1", decoded.ticketId)
        assertEquals("deadbeef", decoded.sha256)
    }

    @Test
    fun selfManifestIsIgnored() = runTest {
        val node = FakeNode("DEVA")
        val selfManifest = node.handler.encode(
            MeshMessage.Manifest("DEVA", listOf(ManifestEntry("t-x", 10L, null)))
        )
        node.handler.handleIncomingBytes("ep-self", "Self", selfManifest) {}
        assertTrue(node.sentBytes.isEmpty())
    }

    @Test
    fun fourHopChain_relaysTicketAndLateArrivingPhotoFromP1ToP4_withoutLooping() = runTest {
        val mergedCallbacks = mutableListOf<Pair<String, String>>()
        fun createNode(id: String): FakeNode {
            val base = FakeNode(id)
            return base
        }

        val p1 = createNode("DEV1")
        val p2 = createNode("DEV2")
        val p3 = createNode("DEV3")
        val p4 = createNode("DEV4")

        val p2Handler = MeshProtocolHandler(
            localDeviceId = p2.deviceId,
            store = p2.store,
            transport = p2.transport,
            onTicketMerged = { ticketId, sourceEp -> mergedCallbacks.add(ticketId to sourceEp) }
        )

        val t = sampleTicket("chain-ticket", updatedAt = 10_000L, sha = "sha_chain")
        p1.tickets[t.ticketId] = t
        p1.photos[t.ticketId] = "sha_chain"

        // Helper performing one manifest -> request -> ticket (+ optional photo) hop
        suspend fun syncHop(
            sender: FakeNode,
            senderHandler: MeshProtocolHandler,
            senderEpOnReceiver: String,
            receiver: FakeNode,
            receiverHandler: MeshProtocolHandler,
            receiverEpOnSender: String
        ) {
            senderHandler.sendManifestTo(receiverEpOnSender, receiver.deviceId)
            val manifestBytes = sender.sentBytes.removeAt(0).second
            receiverHandler.handleIncomingBytes(senderEpOnReceiver, sender.deviceId, manifestBytes) {}
            if (receiver.sentBytes.isEmpty()) return
            val reqBytes = receiver.sentBytes.removeAt(0).second
            senderHandler.handleIncomingBytes(receiverEpOnSender, receiver.deviceId, reqBytes) {}
            if (sender.sentBytes.isNotEmpty()) {
                val ticketBytes = sender.sentBytes.removeAt(0).second
                receiverHandler.handleIncomingBytes(senderEpOnReceiver, sender.deviceId, ticketBytes) {}
            }
            if (sender.sentPhotos.isNotEmpty()) {
                val (_, ticketId, sha) = sender.sentPhotos.removeAt(0)
                receiver.photos[ticketId] = sha
            }
        }

        // Phase 1: Ticket JSON arrives at P2 BEFORE P2's photo finishes saving
        p1.handler.sendManifestTo("ep-p2", "P2")
        val p1Manifest = p1.sentBytes.removeAt(0).second
        p2Handler.handleIncomingBytes("ep-p1", "P1", p1Manifest) {}
        val p2Req = p2.sentBytes.removeAt(0).second
        p1.handler.handleIncomingBytes("ep-p2", "P2", p2Req) {}
        val p1Ticket = p1.sentBytes.removeAt(0).second
        val p1PhotoTriple = p1.sentPhotos.removeAt(0) // held back to simulate late photo arrival
        p2Handler.handleIncomingBytes("ep-p1", "P1", p1Ticket) {}

        // Confirm sourceEndpointId is passed so P2 won't bounce back to ep-p1
        assertEquals(listOf("chain-ticket" to "ep-p1"), mergedCallbacks)

        // Relay ticket-only P2 -> P3 -> P4 while P2 does not yet hold the photo
        syncHop(p2, p2Handler, "ep-p2", p3, p3.handler, "ep-p3")
        syncHop(p3, p3.handler, "ep-p3", p4, p4.handler, "ep-p4")
        assertEquals("Leak chain-ticket", p4.tickets["chain-ticket"]?.title)
        assertFalse(p4.photos.containsKey("chain-ticket"))

        // Phase 2: Photo finishes arriving on P2 -> P2 re-advertises manifest -> P3 -> P4 get photo
        p2.photos[p1PhotoTriple.second] = p1PhotoTriple.third
        syncHop(p2, p2Handler, "ep-p2", p3, p3.handler, "ep-p3")
        syncHop(p3, p3.handler, "ep-p3", p4, p4.handler, "ep-p4")
        assertEquals("sha_chain", p3.photos["chain-ticket"])
        assertEquals("sha_chain", p4.photos["chain-ticket"])

        // Phase 3: Re-announcing from P4 back to P3 requests nothing (zero loop)
        p4.handler.sendManifestTo("ep-p3", "P3")
        val p4Manifest = p4.sentBytes.removeAt(0).second
        p3.handler.handleIncomingBytes("ep-p4", "P4", p4Manifest) {}
        assertTrue("P3 should not re-request already-synced ticket/photo", p3.sentBytes.isEmpty())
    }
}
