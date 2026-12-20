package com.chanakya4code.sitepilot.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SnagTicketDao {
    @Query("SELECT * FROM snag_tickets ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<SnagTicketEntity>>

    @Query("SELECT * FROM snag_tickets WHERE ticketId = :ticketId LIMIT 1")
    fun observeById(ticketId: String): Flow<SnagTicketEntity?>

    @Query("SELECT * FROM snag_tickets WHERE ticketId = :ticketId LIMIT 1")
    suspend fun getById(ticketId: String): SnagTicketEntity?

    @Query("SELECT * FROM snag_tickets ORDER BY updatedAtEpochMs DESC")
    suspend fun getAll(): List<SnagTicketEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(ticket: SnagTicketEntity)

    @Query("UPDATE snag_tickets SET photoLocalPath = :path, photoSha256 = :sha256 WHERE ticketId = :ticketId")
    suspend fun updatePhoto(ticketId: String, path: String, sha256: String)

    @Query(
        """
        UPDATE snag_tickets
        SET status = :status,
            resolvedByUserName = :resolvedByUserName,
            resolvedByProfileId = :resolvedByProfileId,
            resolvedByRole = :resolvedByRole,
            resolvedByPublicKey = :resolvedByPublicKey,
            resolvedByBadge = :resolvedByBadge,
            resolutionSignature = :resolutionSignature,
            resolutionVerified = :resolutionVerified,
            updatedAtEpochMs = :updatedAtEpochMs,
            hqSyncPending = 1
        WHERE ticketId = :ticketId
        """
    )
    suspend fun updateStatusSigned(
        ticketId: String,
        status: String,
        resolvedByUserName: String?,
        resolvedByProfileId: String?,
        resolvedByRole: String?,
        resolvedByPublicKey: String?,
        resolvedByBadge: String?,
        resolutionSignature: String?,
        resolutionVerified: String,
        updatedAtEpochMs: Long
    )

    @Query("SELECT COUNT(*) FROM snag_tickets")
    suspend fun count(): Int
}
