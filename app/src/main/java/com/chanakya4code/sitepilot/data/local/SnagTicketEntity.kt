package com.chanakya4code.sitepilot.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "snag_tickets",
    indices = [
        Index(value = ["updatedAtEpochMs"]),
        Index(value = ["severity"]),
        Index(value = ["status"])
    ]
)
data class SnagTicketEntity(
    @PrimaryKey
    val ticketId: String,
    val title: String,
    val description: String,
    val rawTranscript: String,
    val category: String,
    val locationHint: String,
    val severity: String,
    val actionRequired: String,
    val status: String,
    val photoLocalPath: String?,
    val photoSha256: String?,
    val latitude: Double?,
    val longitude: Double?,
    val compassAzimuth: Float?,
    val compassCardinal: String?,
    val createdByDeviceId: String,
    val createdByUserName: String,
    val resolvedByUserName: String?,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val receivedViaMesh: Boolean = false,
    val hqSyncPending: Boolean = true,
    // v2: Offline identity, site grouping & ECDSA tamper-evidence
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
    val resolutionSignature: String? = null,
    val signatureVerified: String = "UNSIGNED",
    val resolutionVerified: String = "UNSIGNED"
)
