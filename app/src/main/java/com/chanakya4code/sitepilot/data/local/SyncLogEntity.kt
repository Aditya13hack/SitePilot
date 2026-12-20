package com.chanakya4code.sitepilot.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sync_logs",
    indices = [Index(value = ["timestampMs"])]
)
data class SyncLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestampMs: Long,
    val peerName: String,
    val eventType: String,
    val details: String
)
