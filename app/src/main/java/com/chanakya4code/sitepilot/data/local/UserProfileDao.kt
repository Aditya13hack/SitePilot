package com.chanakya4code.sitepilot.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profiles ORDER BY lastActiveEpochMs DESC, displayName ASC")
    fun observeAll(): Flow<List<UserProfileEntity>>

    @Query("SELECT * FROM user_profiles WHERE profileId = :profileId LIMIT 1")
    fun observeById(profileId: String): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profiles WHERE profileId = :profileId LIMIT 1")
    suspend fun getById(profileId: String): UserProfileEntity?

    @Query("SELECT * FROM user_profiles ORDER BY lastActiveEpochMs DESC, displayName ASC")
    suspend fun getAll(): List<UserProfileEntity>

    @Query("SELECT COUNT(*) FROM user_profiles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: UserProfileEntity)

    @Query("UPDATE user_profiles SET lastActiveEpochMs = :epochMs WHERE profileId = :profileId")
    suspend fun touchLastActive(profileId: String, epochMs: Long)

    @Query("DELETE FROM user_profiles WHERE profileId = :profileId")
    suspend fun deleteById(profileId: String)
}
