package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "incident_logs")
data class IncidentLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val serverId: Long,
    val serverName: String,
    val serverAddress: String,
    val eventType: IncidentEventType,
    val detail: String,
    val timestamp: Long = System.currentTimeMillis(),
    val notificationSent: Boolean = false
)
