package com.chanakya4code.sitepilot.data.model

import com.chanakya4code.sitepilot.data.local.SnagTicketEntity
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed class MeshMessage {
    @Serializable
    @SerialName("MANIFEST")
    data class Manifest(
        val senderDeviceId: String,
        val entries: List<ManifestEntry>,
        val senderSiteCode: String = ""
    ) : MeshMessage()

    @Serializable
    @SerialName("REQUEST")
    data class RequestTickets(
        val ticketIds: List<String>
    ) : MeshMessage()

    @Serializable
    @SerialName("TICKET")
    data class TicketData(
        val ticket: SnagTicketDto
    ) : MeshMessage()

    @Serializable
    @SerialName("PHOTO_HEADER")
    data class PhotoHeader(
        val payloadId: Long,
        val ticketId: String,
        val sha256: String
    ) : MeshMessage()
}

@Serializable
data class ManifestEntry(
    val ticketId: String,
    val updatedAtEpochMs: Long,
    val photoSha256: String? = null
)

@Serializable
data class SnagTicketDto(
    val ticketId: String,
    val title: String,
    val description: String,
    val rawTranscript: String,
    val category: String,
    val locationHint: String,
    val severity: String,
    val actionRequired: String,
    val status: String,
    val photoSha256: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val compassAzimuth: Float? = null,
    val compassCardinal: String? = null,
    val createdByDeviceId: String,
    val createdByUserName: String,
    val resolvedByUserName: String? = null,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val hqSyncPending: Boolean = true,
    // v2 identity & ECDSA audit fields (default null for wire backward compatibility)
    val siteCode: String? = null,
    val createdByProfileId: String? = null,
    val createdByRole: String? = null,
    val createdByPublicKey: String? = null,
    val createdByBadge: String? = null,
    val creationSignature: String? = null,
    val resolvedByProfileId: String? = null,
    val resolvedByRole: String? = null,
    val resolvedByPublicKey: String? = null,
    val resolvedByBadge: String? = null,
    val resolutionSignature: String? = null
)

fun SnagTicketEntity.toDto(): SnagTicketDto = SnagTicketDto(
    ticketId = ticketId,
    title = title,
    description = description,
    rawTranscript = rawTranscript,
    category = category,
    locationHint = locationHint,
    severity = severity,
    actionRequired = actionRequired,
    status = status,
    photoSha256 = photoSha256,
    latitude = latitude,
    longitude = longitude,
    compassAzimuth = compassAzimuth,
    compassCardinal = compassCardinal,
    createdByDeviceId = createdByDeviceId,
    createdByUserName = createdByUserName,
    resolvedByUserName = resolvedByUserName,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    hqSyncPending = hqSyncPending,
    siteCode = siteCode,
    createdByProfileId = createdByProfileId,
    createdByRole = createdByRole,
    createdByPublicKey = createdByPublicKey,
    createdByBadge = createdByBadge,
    creationSignature = creationSignature,
    resolvedByProfileId = resolvedByProfileId,
    resolvedByRole = resolvedByRole,
    resolvedByPublicKey = resolvedByPublicKey,
    resolvedByBadge = resolvedByBadge,
    resolutionSignature = resolutionSignature
)

fun SnagTicketDto.toEntity(
    photoLocalPath: String?,
    receivedViaMesh: Boolean,
    signatureVerified: String,
    resolutionVerified: String
): SnagTicketEntity = SnagTicketEntity(
    ticketId = ticketId,
    title = title,
    description = description,
    rawTranscript = rawTranscript,
    category = TicketCategory.fromRaw(category).name,
    locationHint = locationHint,
    severity = TicketSeverity.fromRaw(severity).name,
    actionRequired = actionRequired,
    status = TicketStatus.fromRaw(status).name,
    photoLocalPath = photoLocalPath,
    photoSha256 = photoSha256,
    latitude = latitude,
    longitude = longitude,
    compassAzimuth = compassAzimuth,
    compassCardinal = compassCardinal,
    createdByDeviceId = createdByDeviceId,
    createdByUserName = createdByUserName,
    resolvedByUserName = resolvedByUserName,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    receivedViaMesh = receivedViaMesh,
    hqSyncPending = hqSyncPending,
    siteCode = siteCode,
    createdByProfileId = createdByProfileId,
    createdByRole = createdByRole,
    createdByPublicKey = createdByPublicKey,
    createdByBadge = createdByBadge,
    creationSignature = creationSignature,
    resolvedByProfileId = resolvedByProfileId,
    resolvedByRole = resolvedByRole,
    resolvedByPublicKey = resolvedByPublicKey,
    resolvedByBadge = resolvedByBadge,
    resolutionSignature = resolutionSignature,
    signatureVerified = signatureVerified,
    resolutionVerified = resolutionVerified
)
