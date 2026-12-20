package com.chanakya4code.sitepilot.mesh

import com.chanakya4code.sitepilot.data.model.ManifestEntry
import com.chanakya4code.sitepilot.data.model.MeshMessage
import com.chanakya4code.sitepilot.data.model.SnagTicketDto
import com.chanakya4code.sitepilot.data.model.SyncEventType
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

interface MeshTransport {
    fun sendBytes(endpointId: String, bytes: ByteArray)
    fun sendPhotoFile(endpointId: String, ticketId: String, photoPath: String, sha256: String)
}

interface MeshTicketStore {
    suspend fun getLocalManifest(): List<ManifestEntry>
    suspend fun getTicketForWire(ticketId: String): Pair<SnagTicketDto, String?>?
    suspend fun mergeIncomingTicket(dto: SnagTicketDto): Boolean
    suspend fun hasValidPhoto(ticketId: String, expectedSha256: String?): Boolean
    suspend fun onLogEvent(peerName: String, eventType: SyncEventType, details: String)
}

/**
 * Pure Kotlin wire protocol handler implementing manifest diffing, Last-Write-Wins
 * store-and-forward multi-hop sync, and loop prevention.
 */
class MeshProtocolHandler(
    private val localDeviceId: String,
    private val store: MeshTicketStore,
    private val transport: MeshTransport,
    private val localSiteCodeProvider: () -> String = { "" },
    private val onTicketMerged: (ticketId: String, sourceEndpointId: String) -> Unit = { _, _ -> }
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    fun encode(message: MeshMessage): ByteArray =
        json.encodeToString(MeshMessage.serializer(), message).toByteArray(Charsets.UTF_8)

    fun decode(bytes: ByteArray): MeshMessage? = runCatching {
        json.decodeFromString(MeshMessage.serializer(), bytes.toString(Charsets.UTF_8))
    }.getOrNull()

    suspend fun sendManifestTo(endpointId: String, peerName: String) {
        val entries = store.getLocalManifest()
        val siteCode = localSiteCodeProvider()
        val batches = chunkManifestEntries(entries, siteCode)
        for (batch in batches) {
            val payload = encode(MeshMessage.Manifest(localDeviceId, batch, siteCode))
            transport.sendBytes(endpointId, payload)
        }
        store.onLogEvent(
            peerName = peerName,
            eventType = SyncEventType.SENT_MANIFEST,
            details = "Sent ${entries.size} manifest item(s) in ${batches.size} packet(s)"
        )
    }

    suspend fun handleIncomingBytes(
        endpointId: String,
        peerName: String,
        bytes: ByteArray,
        onPhotoHeader: (MeshMessage.PhotoHeader) -> Unit
    ) {
        val message = decode(bytes)
        if (message == null) {
            store.onLogEvent(peerName, SyncEventType.ERROR, "Malformed mesh packet (${bytes.size} B)")
            return
        }

        when (message) {
            is MeshMessage.Manifest -> {
                if (message.senderDeviceId == localDeviceId) return
                val localSite = localSiteCodeProvider().trim().uppercase()
                val remoteSite = message.senderSiteCode.trim().uppercase()
                if (localSite != remoteSite) {
                    store.onLogEvent(
                        peerName = peerName,
                        eventType = SyncEventType.ERROR,
                        details = "Ignored manifest: site code mismatch"
                    )
                    return
                }
                store.onLogEvent(
                    peerName = peerName,
                    eventType = SyncEventType.RECEIVED_MANIFEST,
                    details = "Received ${message.entries.size} manifest item(s)"
                )
                val neededIds = computeMissingOrNewerTicketIds(message.entries)
                if (neededIds.isNotEmpty()) {
                    for (chunk in neededIds.chunked(MAX_REQUEST_IDS_PER_PACKET)) {
                        val reqBytes = encode(MeshMessage.RequestTickets(chunk))
                        transport.sendBytes(endpointId, reqBytes)
                    }
                }
            }

            is MeshMessage.RequestTickets -> {
                for (ticketId in message.ticketIds) {
                    val found = store.getTicketForWire(ticketId) ?: continue
                    val (dto, localPhotoPath) = found
                    val ticketBytes = encode(MeshMessage.TicketData(dto))
                    if (ticketBytes.size <= MAX_BYTES_PAYLOAD) {
                        transport.sendBytes(endpointId, ticketBytes)
                        store.onLogEvent(
                            peerName = peerName,
                            eventType = SyncEventType.SENT_TICKET,
                            details = "Sent ticket: ${dto.title}"
                        )
                    } else {
                        val compactDto = dto.copy(
                            description = dto.description.take(240),
                            rawTranscript = dto.rawTranscript.take(240)
                        )
                        val compactBytes = encode(MeshMessage.TicketData(compactDto))
                        if (compactBytes.size <= MAX_BYTES_PAYLOAD) {
                            transport.sendBytes(endpointId, compactBytes)
                            store.onLogEvent(
                                peerName = peerName,
                                eventType = SyncEventType.SENT_TICKET,
                                details = "Sent compact ticket: ${dto.title}"
                            )
                        } else {
                            store.onLogEvent(
                                peerName = peerName,
                                eventType = SyncEventType.ERROR,
                                details = "Ticket ${dto.ticketId.take(8)} exceeded 32 KB limit"
                            )
                        }
                    }

                    val sha = dto.photoSha256
                    if (!localPhotoPath.isNullOrBlank() && !sha.isNullOrBlank()) {
                        transport.sendPhotoFile(endpointId, dto.ticketId, localPhotoPath, sha)
                    }
                }
            }

            is MeshMessage.TicketData -> {
                val merged = store.mergeIncomingTicket(message.ticket)
                if (merged) {
                    store.onLogEvent(
                        peerName = peerName,
                        eventType = SyncEventType.RECEIVED_TICKET,
                        details = "Synced: ${message.ticket.title}"
                    )
                    onTicketMerged(message.ticket.ticketId, endpointId)
                }
            }

            is MeshMessage.PhotoHeader -> {
                onPhotoHeader(message)
            }
        }
    }

    suspend fun computeMissingOrNewerTicketIds(remoteEntries: List<ManifestEntry>): List<String> {
        val localById = store.getLocalManifest().associateBy { it.ticketId }
        val needed = ArrayList<String>()
        for (remote in remoteEntries) {
            val local = localById[remote.ticketId]
            val missingTicket = local == null
            val newerRemote = local != null && remote.updatedAtEpochMs > local.updatedAtEpochMs
            val missingPhoto = !remote.photoSha256.isNullOrBlank() &&
                !store.hasValidPhoto(remote.ticketId, remote.photoSha256)
            if (missingTicket || newerRemote || missingPhoto) {
                needed.add(remote.ticketId)
            }
        }
        return needed.distinct()
    }

    private fun chunkManifestEntries(
        entries: List<ManifestEntry>,
        siteCode: String
    ): List<List<ManifestEntry>> {
        if (entries.isEmpty()) return listOf(emptyList())
        val batches = ArrayList<List<ManifestEntry>>()
        var current = ArrayList<ManifestEntry>()
        for (entry in entries) {
            current.add(entry)
            val encodedSize = encode(MeshMessage.Manifest(localDeviceId, current, siteCode)).size
            if (encodedSize > SAFE_MANIFEST_BATCH_BYTES && current.size > 1) {
                val last = current.removeAt(current.lastIndex)
                batches.add(current)
                current = arrayListOf(last)
            }
        }
        if (current.isNotEmpty()) {
            batches.add(current)
        }
        return batches
    }

    companion object {
        const val MAX_BYTES_PAYLOAD = 30 * 1024
        const val SAFE_MANIFEST_BATCH_BYTES = 24 * 1024
        const val MAX_REQUEST_IDS_PER_PACKET = 100
    }
}
