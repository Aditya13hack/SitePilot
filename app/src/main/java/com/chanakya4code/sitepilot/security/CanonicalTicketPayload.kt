package com.chanakya4code.sitepilot.security

import com.chanakya4code.sitepilot.data.local.SnagTicketEntity
import com.chanakya4code.sitepilot.data.model.SnagTicketDto

/**
 * Length-prefixed canonical UTF-8 payload serialization for ECDSA signing.
 * Immune to separator/delimiter injection attacks because every field carries its byte length.
 */
object CanonicalTicketPayload {
    private const val VERSION = "FM-SIG-V1"

    fun forCreation(ticket: SnagTicketEntity): ByteArray = forCreation(
        ticketId = ticket.ticketId,
        title = ticket.title,
        category = ticket.category,
        severity = ticket.severity,
        locationHint = ticket.locationHint,
        actionRequired = ticket.actionRequired,
        description = ticket.description,
        photoSha256 = ticket.photoSha256,
        createdByProfileId = ticket.createdByProfileId,
        createdByUserName = ticket.createdByUserName,
        createdByRole = ticket.createdByRole,
        createdByDeviceId = ticket.createdByDeviceId,
        siteCode = ticket.siteCode,
        createdAtEpochMs = ticket.createdAtEpochMs
    )

    fun forCreation(dto: SnagTicketDto): ByteArray = forCreation(
        ticketId = dto.ticketId,
        title = dto.title,
        category = dto.category,
        severity = dto.severity,
        locationHint = dto.locationHint,
        actionRequired = dto.actionRequired,
        description = dto.description,
        photoSha256 = dto.photoSha256,
        createdByProfileId = dto.createdByProfileId,
        createdByUserName = dto.createdByUserName,
        createdByRole = dto.createdByRole,
        createdByDeviceId = dto.createdByDeviceId,
        siteCode = dto.siteCode,
        createdAtEpochMs = dto.createdAtEpochMs
    )

    fun forCreation(
        ticketId: String,
        title: String,
        category: String,
        severity: String,
        locationHint: String,
        actionRequired: String,
        description: String,
        photoSha256: String?,
        createdByProfileId: String?,
        createdByUserName: String,
        createdByRole: String?,
        createdByDeviceId: String,
        siteCode: String?,
        createdAtEpochMs: Long
    ): ByteArray = encodeFields(
        VERSION,
        "CREATE",
        ticketId,
        title,
        category,
        severity,
        locationHint,
        actionRequired,
        description,
        photoSha256.orEmpty(),
        createdByProfileId.orEmpty(),
        createdByUserName,
        createdByRole.orEmpty(),
        createdByDeviceId,
        siteCode.orEmpty(),
        createdAtEpochMs.toString()
    )

    fun forResolution(dto: SnagTicketDto): ByteArray = forResolution(
        ticketId = dto.ticketId,
        status = dto.status,
        resolvedByProfileId = dto.resolvedByProfileId,
        resolvedByUserName = dto.resolvedByUserName,
        resolvedByRole = dto.resolvedByRole,
        updatedAtEpochMs = dto.updatedAtEpochMs
    )

    fun forResolution(
        ticketId: String,
        status: String,
        resolvedByProfileId: String?,
        resolvedByUserName: String?,
        resolvedByRole: String?,
        updatedAtEpochMs: Long
    ): ByteArray = encodeFields(
        VERSION,
        "STATUS",
        ticketId,
        status,
        resolvedByProfileId.orEmpty(),
        resolvedByUserName.orEmpty(),
        resolvedByRole.orEmpty(),
        updatedAtEpochMs.toString()
    )

    private fun encodeFields(vararg fields: String): ByteArray {
        val sb = StringBuilder()
        for (field in fields) {
            val bytes = field.toByteArray(Charsets.UTF_8)
            sb.append(bytes.size).append(':').append(field).append('\n')
        }
        return sb.toString().toByteArray(Charsets.UTF_8)
    }
}
