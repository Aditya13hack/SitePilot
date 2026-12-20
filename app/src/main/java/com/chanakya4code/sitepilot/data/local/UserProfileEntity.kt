package com.chanakya4code.sitepilot.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "user_profiles",
    indices = [
        Index(value = ["badgeFingerprint"]),
        Index(value = ["lastActiveEpochMs"])
    ]
)
data class UserProfileEntity(
    @PrimaryKey
    val profileId: String,
    val displayName: String,
    val role: String,                    // INSPECTOR, ENGINEER, SUPERVISOR
    val tradeOrTeam: String,             // e.g. "Civil / QA", "Plumbing"
    val siteCode: String,                // Optional crew grouping code (blank = open mesh)
    val badgeFingerprint: String,        // First 12 hex chars of SHA-256(publicKey)
    val publicKeyBase64: String,         // X.509 DER Base64 EC P-256 public key
    val pinSaltBase64: String?,          // 16-byte random salt if local PIN enabled
    val pinHashBase64: String?,          // PBKDF2WithHmacSHA256 derived hash
    val createdAtEpochMs: Long,
    val lastActiveEpochMs: Long
) {
    val hasPin: Boolean
        get() = !pinSaltBase64.isNullOrBlank() && !pinHashBase64.isNullOrBlank()
}
