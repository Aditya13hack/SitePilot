package com.chanakya4code.sitepilot.data.repository

import android.content.Context
import com.chanakya4code.sitepilot.data.local.SnagTicketDao
import com.chanakya4code.sitepilot.data.local.SnagTicketEntity
import com.chanakya4code.sitepilot.data.local.SyncLogDao
import com.chanakya4code.sitepilot.data.local.SyncLogEntity
import com.chanakya4code.sitepilot.data.local.UserProfileEntity
import com.chanakya4code.sitepilot.data.model.ManifestEntry
import com.chanakya4code.sitepilot.data.model.SignatureVerification
import com.chanakya4code.sitepilot.data.model.SnagTicketDto
import com.chanakya4code.sitepilot.data.model.SyncEventType
import com.chanakya4code.sitepilot.data.model.TicketStatus
import com.chanakya4code.sitepilot.data.model.UserRole
import com.chanakya4code.sitepilot.data.model.toEntity
import com.chanakya4code.sitepilot.security.CanonicalTicketPayload
import com.chanakya4code.sitepilot.security.ProfileCryptoManager
import com.chanakya4code.sitepilot.security.TicketSignatureVerifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

sealed class StatusUpdateResult {
    data object Updated : StatusUpdateResult()
    data class Denied(val reason: String) : StatusUpdateResult()
    data class Failed(val reason: String) : StatusUpdateResult()
}

class TicketRepository(
    context: Context,
    private val ticketDao: SnagTicketDao,
    private val syncLogDao: SyncLogDao,
    private val identityPreferences: IdentityPreferences,
    private val profileRepository: ProfileRepository,
    private val cryptoManager: ProfileCryptoManager
) {
    private val appContext = context.applicationContext
    private val photosDir = File(appContext.filesDir, "photos").apply { mkdirs() }
    private val mergeMutex = Mutex()

    @Volatile
    private var onLocalChangeListener: (() -> Unit)? = null

    fun setOnLocalChangeListener(listener: (() -> Unit)?) {
        onLocalChangeListener = listener
    }

    fun observeAllTickets(): Flow<List<SnagTicketEntity>> = ticketDao.observeAll()

    fun observeTicketById(ticketId: String): Flow<SnagTicketEntity?> = ticketDao.observeById(ticketId)

    fun observeSyncLogs(): Flow<List<SyncLogEntity>> = syncLogDao.observeRecent()

    suspend fun getAllTickets(): List<SnagTicketEntity> = withContext(Dispatchers.IO) {
        ticketDao.getAll()
    }

    suspend fun getTicketById(ticketId: String): SnagTicketEntity? = withContext(Dispatchers.IO) {
        ticketDao.getById(ticketId)
    }

    suspend fun buildManifestEntries(): List<ManifestEntry> = withContext(Dispatchers.IO) {
        val localSite = identityPreferences.activeSiteCode.value
        ticketDao.getAll()
            .filter { ticket ->
                IdentityPreferences.sitesMatch(localSite, ticket.siteCode.orEmpty())
            }
            .map { ticket ->
                val validSha = if (hasValidPhotoFile(ticket.photoLocalPath)) {
                    ticket.photoSha256
                } else {
                    null
                }
                ManifestEntry(
                    ticketId = ticket.ticketId,
                    updatedAtEpochMs = ticket.updatedAtEpochMs,
                    photoSha256 = validSha
                )
            }
    }

    fun photoFileFor(ticketId: String): File = File(photosDir, "$ticketId.jpg")

    fun hasValidPhotoFile(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val file = File(path)
        return file.isFile && file.length() > 0L
    }

    /**
     * Stamps active profile metadata and signs the canonical creation payload with
     * the profile's hardware-backed Android Keystore ECDSA key.
     */
    suspend fun saveLocalTicket(ticket: SnagTicketEntity) {
        withContext(Dispatchers.IO) {
            val activeProfile = profileRepository.getActiveProfileOrNull()
            val stamped = if (activeProfile != null) {
                val base = ticket.copy(
                    siteCode = activeProfile.siteCode,
                    createdByProfileId = activeProfile.profileId,
                    createdByUserName = activeProfile.displayName,
                    createdByRole = activeProfile.role,
                    createdByPublicKey = activeProfile.publicKeyBase64,
                    createdByBadge = activeProfile.badgeFingerprint
                )
                val sig = cryptoManager.signPayload(
                    activeProfile.profileId,
                    CanonicalTicketPayload.forCreation(base)
                )
                val verified = TicketSignatureVerifier.verify(
                    payload = CanonicalTicketPayload.forCreation(base),
                    signatureBase64 = sig,
                    publicKeyBase64 = activeProfile.publicKeyBase64,
                    expectedBadge = activeProfile.badgeFingerprint
                )
                base.copy(
                    creationSignature = sig,
                    signatureVerified = verified.name,
                    resolutionVerified = SignatureVerification.UNSIGNED.name
                )
            } else {
                ticket
            }
            ticketDao.upsert(stamped)
        }
        onLocalChangeListener?.invoke()
    }

    /**
     * Role-gated status update with optional PIN verification and ECDSA sign-off.
     * Resolving a ticket or reopening an already-resolved ticket requires a SUPERVISOR profile.
     */
    suspend fun updateTicketStatus(
        ticketId: String,
        newStatus: TicketStatus,
        enteredPin: String? = null,
        signerOverride: UserProfileEntity? = null
    ): StatusUpdateResult {
        val result = withContext(Dispatchers.IO) {
            val existing = ticketDao.getById(ticketId)
                ?: return@withContext StatusUpdateResult.Failed("Ticket not found.")

            val signer = signerOverride ?: profileRepository.getActiveProfileOrNull()
                ?: return@withContext StatusUpdateResult.Denied("Create a profile before updating ticket status.")

            val role = UserRole.fromRaw(signer.role)
            val existingStatus = TicketStatus.fromRaw(existing.status)
            val requiresSupervisor = newStatus == TicketStatus.RESOLVED ||
                existingStatus == TicketStatus.RESOLVED

            if (requiresSupervisor && !role.canResolveAndSignOff) {
                return@withContext StatusUpdateResult.Denied(
                    "Only a Supervisor can sign off or reopen resolved tickets."
                )
            }

            if (requiresSupervisor && signer.hasPin) {
                when (val pinCheck = profileRepository.verifyProfilePin(signer, enteredPin.orEmpty())) {
                    is ProfileActionResult.Error ->
                        return@withContext StatusUpdateResult.Denied(pinCheck.message)
                    is ProfileActionResult.Success -> Unit
                }
            }

            val now = maxOf(System.currentTimeMillis(), existing.updatedAtEpochMs + 1L)
            val isSigningResolution = newStatus == TicketStatus.RESOLVED
            val resolvedByName = if (isSigningResolution) signer.displayName else null
            val resolvedByProfileId = if (isSigningResolution) signer.profileId else null
            val resolvedByRole = if (isSigningResolution) signer.role else null
            val resolvedByPubKey = if (isSigningResolution) signer.publicKeyBase64 else null
            val resolvedByBadge = if (isSigningResolution) signer.badgeFingerprint else null

            val resolutionSig = if (isSigningResolution) {
                cryptoManager.signPayload(
                    signer.profileId,
                    CanonicalTicketPayload.forResolution(
                        ticketId = ticketId,
                        status = newStatus.name,
                        resolvedByProfileId = resolvedByProfileId,
                        resolvedByUserName = resolvedByName,
                        resolvedByRole = resolvedByRole,
                        updatedAtEpochMs = now
                    )
                )
            } else {
                null
            }

            val resolutionVerified = if (isSigningResolution) {
                TicketSignatureVerifier.verify(
                    payload = CanonicalTicketPayload.forResolution(
                        ticketId = ticketId,
                        status = newStatus.name,
                        resolvedByProfileId = resolvedByProfileId,
                        resolvedByUserName = resolvedByName,
                        resolvedByRole = resolvedByRole,
                        updatedAtEpochMs = now
                    ),
                    signatureBase64 = resolutionSig,
                    publicKeyBase64 = resolvedByPubKey,
                    expectedBadge = resolvedByBadge
                ).name
            } else {
                SignatureVerification.UNSIGNED.name
            }

            ticketDao.updateStatusSigned(
                ticketId = ticketId,
                status = newStatus.name,
                resolvedByUserName = resolvedByName,
                resolvedByProfileId = resolvedByProfileId,
                resolvedByRole = resolvedByRole,
                resolvedByPublicKey = resolvedByPubKey,
                resolvedByBadge = resolvedByBadge,
                resolutionSignature = resolutionSig,
                resolutionVerified = resolutionVerified,
                updatedAtEpochMs = now
            )
            StatusUpdateResult.Updated
        }

        if (result is StatusUpdateResult.Updated) {
            onLocalChangeListener?.invoke()
        }
        return result
    }

    /**
     * Last-Write-Wins conflict-free merge rule with site-code scoping and local
     * ECDSA signature verification. Tampered (INVALID) payloads are rejected.
     */
    suspend fun mergeIncomingTicket(dto: SnagTicketDto): Boolean = mergeMutex.withLock {
        withContext(Dispatchers.IO) {
            val localSite = identityPreferences.activeSiteCode.value
            if (!IdentityPreferences.sitesMatch(localSite, dto.siteCode.orEmpty())) {
                logSyncEvent(
                    dto.createdByUserName,
                    SyncEventType.ERROR,
                    "Rejected ticket ${dto.ticketId.take(8)}: site code mismatch"
                )
                return@withContext false
            }

            val creationCheck = TicketSignatureVerifier.verifyCreation(dto)
            val resolutionCheck = TicketSignatureVerifier.verifyResolution(dto)
            if (creationCheck == SignatureVerification.INVALID ||
                resolutionCheck == SignatureVerification.INVALID
            ) {
                logSyncEvent(
                    dto.createdByUserName,
                    SyncEventType.ERROR,
                    "Rejected tampered ticket ${dto.ticketId.take(8)} (invalid ECDSA signature)"
                )
                return@withContext false
            }

            val existing = ticketDao.getById(dto.ticketId)
            if (existing == null) {
                val localPhoto = photoFileFor(dto.ticketId).takeIf { it.isFile && it.length() > 0L }
                ticketDao.upsert(
                    dto.toEntity(
                        photoLocalPath = localPhoto?.absolutePath,
                        receivedViaMesh = true,
                        signatureVerified = creationCheck.name,
                        resolutionVerified = resolutionCheck.name
                    )
                )
                return@withContext true
            }
            if (dto.updatedAtEpochMs > existing.updatedAtEpochMs) {
                // Prevent an unsigned remote update from downgrading a cryptographically signed creation
                if (existing.signatureVerified == SignatureVerification.VERIFIED.name &&
                    creationCheck != SignatureVerification.VERIFIED
                ) {
                    logSyncEvent(
                        dto.createdByUserName,
                        SyncEventType.ERROR,
                        "Blocked unsigned overwrite of signed ticket ${dto.ticketId.take(8)}"
                    )
                    return@withContext false
                }
                val preservedPath = existing.photoLocalPath?.takeIf { hasValidPhotoFile(it) }
                ticketDao.upsert(
                    dto.toEntity(
                        photoLocalPath = preservedPath,
                        receivedViaMesh = true,
                        signatureVerified = creationCheck.name,
                        resolutionVerified = resolutionCheck.name
                    )
                )
                return@withContext true
            }
            false
        }
    }

    suspend fun storeIncomingPhoto(
        ticketId: String,
        inputStream: InputStream,
        expectedSha256: String
    ): PhotoStoreResult = withContext(Dispatchers.IO) {
        val targetFile = photoFileFor(ticketId)
        val tempFile = File(photosDir, "$ticketId.jpg.tmp")
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            inputStream.use { input ->
                tempFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }
            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            if (tempFile.length() == 0L) {
                tempFile.delete()
                return@withContext PhotoStoreResult.Error("Received empty photo payload")
            }
            if (expectedSha256.isNotBlank() && !actualSha.equals(expectedSha256, ignoreCase = true)) {
                tempFile.delete()
                return@withContext PhotoStoreResult.Error("SHA-256 mismatch for $ticketId")
            }
            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            ticketDao.updatePhoto(ticketId, targetFile.absolutePath, actualSha)
            PhotoStoreResult.Stored(targetFile.absolutePath, actualSha, targetFile.length())
        } catch (t: Throwable) {
            tempFile.delete()
            PhotoStoreResult.Error(t.message ?: "Failed storing photo")
        }
    }

    suspend fun logSyncEvent(
        peerName: String,
        eventType: SyncEventType,
        details: String
    ) {
        withContext(Dispatchers.IO) {
            syncLogDao.insert(
                SyncLogEntity(
                    timestampMs = System.currentTimeMillis(),
                    peerName = peerName,
                    eventType = eventType.name,
                    details = details
                )
            )
            syncLogDao.pruneOldLogs()
        }
    }

    suspend fun clearSyncLogs() {
        withContext(Dispatchers.IO) {
            syncLogDao.clearAll()
        }
    }

    sealed class PhotoStoreResult {
        data class Stored(val path: String, val sha256: String, val bytes: Long) : PhotoStoreResult()
        data class Error(val reason: String) : PhotoStoreResult()
    }
}
