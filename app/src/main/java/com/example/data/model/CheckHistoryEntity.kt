package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "check_history",
    foreignKeys = [
        ForeignKey(
            entity = ServerTargetEntity::class,
            parentColumns = ["id"],
            childColumns = ["serverId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["serverId", "timestamp"])]
)
data class CheckHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val serverId: Long,
    val timestamp: Long = System.currentTimeMillis(),
    val isUp: Boolean,
    val latencyMs: Long? = null,
    val httpCode: Int? = null,
    val errorMessage: String? = null
)
