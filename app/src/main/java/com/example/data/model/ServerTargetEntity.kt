package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "server_targets")
data class ServerTargetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val address: String,
    val checkMethod: CheckMethod = CheckMethod.HTTP_GET,
    val port: Int = 443,
    val timeoutMs: Int = 5000,
    val failureThreshold: Int = 1,
    val notifyOnDown: Boolean = true,
    val currentStatus: ServerStatus = ServerStatus.PENDING,
    val lastLatencyMs: Long? = null,
    val lastHttpCode: Int? = null,
    val lastError: String? = null,
    val lastCheckedAt: Long? = null,
    val consecutiveFailures: Int = 0,
    val totalChecks: Int = 0,
    val successfulChecks: Int = 0,
    val isPaused: Boolean = false,
    val alertSentForCurrentOutage: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    val uptimePercentage: Double
        get() = if (totalChecks == 0) 100.0 else (successfulChecks.toDouble() / totalChecks.toDouble()) * 100.0
}
