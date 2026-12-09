package com.example.data.repository

import com.example.data.local.MonitorPreferences
import com.example.data.local.ServerDao
import com.example.data.model.CheckHistoryEntity
import com.example.data.model.CheckMethod
import com.example.data.model.IncidentEventType
import com.example.data.model.IncidentLogEntity
import com.example.data.model.ServerStatus
import com.example.data.model.ServerTargetEntity
import com.example.data.model.ServerWithHistory
import com.example.network.NetworkMonitorEngine
import com.example.notifications.AlertNotificationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

class MonitorRepository(
    private val serverDao: ServerDao,
    private val networkEngine: NetworkMonitorEngine,
    private val notificationManager: AlertNotificationManager,
    private val preferences: MonitorPreferences
) {
    val serversWithHistoryFlow: Flow<List<ServerWithHistory>> = combine(
        serverDao.observeServers(),
        serverDao.observeAllRecentChecks()
    ) { servers, checks ->
        val grouped = checks.groupBy { it.serverId }
        servers.map { server ->
            val recent = (grouped[server.id] ?: emptyList())
                .sortedBy { it.timestamp }
                .takeLast(20)
            ServerWithHistory(server = server, recentChecks = recent)
        }
    }

    val incidentsFlow: Flow<List<IncidentLogEntity>> = serverDao.observeIncidents()

    fun observeServerWithHistory(serverId: Long): Flow<ServerWithHistory?> = combine(
        serverDao.observeServerById(serverId),
        serverDao.observeHistoryForServer(serverId, limit = 40)
    ) { server, history ->
        server?.let {
            ServerWithHistory(
                server = it,
                recentChecks = history.sortedBy { check -> check.timestamp }
            )
        }
    }

    suspend fun addOrUpdateServer(
        id: Long = 0L,
        name: String,
        address: String,
        checkMethod: CheckMethod,
        port: Int,
        timeoutMs: Int,
        failureThreshold: Int,
        notifyOnDown: Boolean
    ): Long {
        val existing = if (id > 0L) serverDao.getServerByIdOnce(id) else null
        val target = if (existing != null) {
            existing.copy(
                name = name.trim(),
                address = address.trim(),
                checkMethod = checkMethod,
                port = port.coerceIn(1, 65535),
                timeoutMs = timeoutMs.coerceIn(1000, 30000),
                failureThreshold = failureThreshold.coerceIn(1, 10),
                notifyOnDown = notifyOnDown
            )
        } else {
            ServerTargetEntity(
                name = name.trim(),
                address = address.trim(),
                checkMethod = checkMethod,
                port = port.coerceIn(1, 65535),
                timeoutMs = timeoutMs.coerceIn(1000, 30000),
                failureThreshold = failureThreshold.coerceIn(1, 10),
                notifyOnDown = notifyOnDown
            )
        }
        val savedId = serverDao.insertServer(target)
        val effectiveId = if (id > 0L) id else savedId
        checkServerById(effectiveId)
        return effectiveId
    }

    suspend fun togglePause(server: ServerTargetEntity) {
        val newPaused = !server.isPaused
        serverDao.updateServer(
            server.copy(
                isPaused = newPaused,
                currentStatus = if (newPaused) ServerStatus.PAUSED else ServerStatus.PENDING
            )
        )
    }

    suspend fun deleteServer(serverId: Long) {
        serverDao.deleteServerById(serverId)
    }

    suspend fun clearIncidents() {
        serverDao.clearIncidents()
    }

    suspend fun checkAllActiveServers(): Int = withContext(Dispatchers.IO) {
        val activeServers = serverDao.getAllServersOnce().filter { !it.isPaused }
        if (activeServers.isEmpty()) return@withContext 0
        coroutineScope {
            activeServers.map { server ->
                async { checkSingleServer(server) }
            }.awaitAll()
        }
        activeServers.size
    }

    suspend fun checkServerById(serverId: Long) {
        val server = serverDao.getServerByIdOnce(serverId) ?: return
        if (!server.isPaused) {
            checkSingleServer(server)
        }
    }

    private suspend fun checkSingleServer(server: ServerTargetEntity) {
        val settings = preferences.getSettingsOnce()
        val probe = networkEngine.probe(server)
        val now = System.currentTimeMillis()

        serverDao.insertCheckHistory(
            CheckHistoryEntity(
                serverId = server.id,
                timestamp = now,
                isUp = probe.isUp,
                latencyMs = probe.latencyMs,
                httpCode = probe.httpCode,
                errorMessage = probe.errorMessage
            )
        )
        serverDao.trimHistoryForServer(server.id)

        val totalChecks = server.totalChecks + 1
        val successfulChecks = if (probe.isUp) server.successfulChecks + 1 else server.successfulChecks

        if (probe.isUp) {
            val wasAlertedDown = server.alertSentForCurrentOutage
            val updated = server.copy(
                currentStatus = ServerStatus.ONLINE,
                lastLatencyMs = probe.latencyMs,
                lastHttpCode = probe.httpCode,
                lastError = null,
                lastCheckedAt = now,
                consecutiveFailures = 0,
                totalChecks = totalChecks,
                successfulChecks = successfulChecks,
                alertSentForCurrentOutage = false
            )
            serverDao.updateServer(updated)

            if (wasAlertedDown) {
                val notified = if (server.notifyOnDown && settings.notifyOnRecovery) {
                    notificationManager.notifyServerRecovered(
                        server = updated,
                        latencyMs = probe.latencyMs,
                        soundAndVibrate = settings.soundAndVibrate
                    )
                } else {
                    false
                }
                serverDao.insertIncident(
                    IncidentLogEntity(
                        serverId = server.id,
                        serverName = server.name,
                        serverAddress = server.address,
                        eventType = IncidentEventType.RECOVERED,
                        detail = "Kembali online (${probe.latencyMs ?: 0} ms)",
                        timestamp = now,
                        notificationSent = notified
                    )
                )
            }
        } else {
            val failures = server.consecutiveFailures + 1
            val thresholdReached = failures >= server.failureThreshold
            val errorText = probe.errorMessage ?: "Server tidak merespons"
            val newStatus = if (thresholdReached) ServerStatus.DOWN else server.currentStatus

            var alertSent = server.alertSentForCurrentOutage
            if (thresholdReached && !server.alertSentForCurrentOutage) {
                val notified = if (server.notifyOnDown) {
                    notificationManager.notifyServerDown(
                        server = server,
                        errorDetail = errorText,
                        soundAndVibrate = settings.soundAndVibrate
                    )
                } else {
                    false
                }
                alertSent = true
                serverDao.insertIncident(
                    IncidentLogEntity(
                        serverId = server.id,
                        serverName = server.name,
                        serverAddress = server.address,
                        eventType = IncidentEventType.DOWN,
                        detail = errorText,
                        timestamp = now,
                        notificationSent = notified
                    )
                )
            }

            serverDao.updateServer(
                server.copy(
                    currentStatus = newStatus,
                    lastLatencyMs = probe.latencyMs,
                    lastHttpCode = probe.httpCode,
                    lastError = errorText,
                    lastCheckedAt = now,
                    consecutiveFailures = failures,
                    totalChecks = totalChecks,
                    successfulChecks = successfulChecks,
                    alertSentForCurrentOutage = alertSent
                )
            )
        }
    }
}
