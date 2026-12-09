package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.MonitorSettings
import com.example.data.model.CheckMethod
import com.example.data.model.IncidentLogEntity
import com.example.data.model.ServerStatus
import com.example.data.model.ServerTargetEntity
import com.example.data.model.ServerWithHistory
import com.example.data.model.ThemeMode
import com.example.network.DeviceDiscoverySnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class DiscoveryUiState(
    val isScanning: Boolean = false,
    val snapshot: DeviceDiscoverySnapshot = DeviceDiscoverySnapshot(),
    val searchQuery: String = ""
)

enum class ServerFilter(val label: String) {
    ALL("Semua"),
    ONLINE("Online"),
    DOWN("Down"),
    PAUSED("Dijeda")
}

data class MonitorDashboardState(
    val allServers: List<ServerWithHistory> = emptyList(),
    val filteredServers: List<ServerWithHistory> = emptyList(),
    val incidents: List<IncidentLogEntity> = emptyList(),
    val settings: MonitorSettings = MonitorSettings(),
    val filter: ServerFilter = ServerFilter.ALL,
    val searchQuery: String = "",
    val isCheckingAll: Boolean = false,
    val checkingServerIds: Set<Long> = emptySet(),
    val snackbarMessage: String? = null
) {
    val totalCount: Int get() = allServers.size
    val onlineCount: Int get() = allServers.count { it.server.currentStatus == ServerStatus.ONLINE }
    val downCount: Int get() = allServers.count { it.server.currentStatus == ServerStatus.DOWN }
    val averageLatencyMs: Long?
        get() {
            val values = allServers.mapNotNull { it.server.lastLatencyMs }
            return if (values.isEmpty()) null else values.average().toLong()
        }
}

class MonitorViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val filterFlow = MutableStateFlow(ServerFilter.ALL)
    private val searchQueryFlow = MutableStateFlow("")
    private val isCheckingAllFlow = MutableStateFlow(false)
    private val checkingIdsFlow = MutableStateFlow<Set<Long>>(emptySet())
    private val snackbarFlow = MutableStateFlow<String?>(null)
    private val _discoveryState = MutableStateFlow(DiscoveryUiState())
    val discoveryState: StateFlow<DiscoveryUiState> = _discoveryState.asStateFlow()

    private val repository = container.repository
    private val preferences = container.preferences
    private val workScheduler = container.workScheduler
    private val notificationManager = container.notificationManager
    private val deviceDiscovery = container.deviceDiscovery

    val dashboardState: StateFlow<MonitorDashboardState> = combine(
        repository.serversWithHistoryFlow,
        repository.incidentsFlow,
        preferences.settingsFlow,
        filterFlow,
        searchQueryFlow,
        isCheckingAllFlow,
        checkingIdsFlow,
        snackbarFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val servers = values[0] as List<ServerWithHistory>
        @Suppress("UNCHECKED_CAST")
        val incidents = values[1] as List<IncidentLogEntity>
        val settings = values[2] as MonitorSettings
        val filter = values[3] as ServerFilter
        val query = values[4] as String
        val checkingAll = values[5] as Boolean
        @Suppress("UNCHECKED_CAST")
        val checkingIds = values[6] as Set<Long>
        val snackbar = values[7] as String?

        val filtered = servers.filter { item ->
            val matchesFilter = when (filter) {
                ServerFilter.ALL -> true
                ServerFilter.ONLINE -> item.server.currentStatus == ServerStatus.ONLINE
                ServerFilter.DOWN -> item.server.currentStatus == ServerStatus.DOWN
                ServerFilter.PAUSED -> item.server.isPaused
            }
            val q = query.trim()
            val matchesQuery = q.isEmpty() ||
                item.server.name.contains(q, ignoreCase = true) ||
                item.server.address.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }

        MonitorDashboardState(
            allServers = servers,
            filteredServers = filtered,
            incidents = incidents,
            settings = settings,
            filter = filter,
            searchQuery = query,
            isCheckingAll = checkingAll,
            checkingServerIds = checkingIds,
            snackbarMessage = snackbar
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MonitorDashboardState()
    )

    init {
        startLiveForegroundMonitor()
        refreshDeviceDiscovery()
    }

    private fun startLiveForegroundMonitor() {
        viewModelScope.launch {
            preferences.settingsFlow.collect { settings ->
                if (settings.liveRefreshSeconds <= 0) return@collect
                while (isActive) {
                    delay(settings.liveRefreshSeconds * 1000L)
                    if (!isCheckingAllFlow.value) {
                        repository.checkAllActiveServers()
                    }
                }
            }
        }
    }

    fun observeServerDetail(serverId: Long): Flow<ServerWithHistory?> =
        repository.observeServerWithHistory(serverId)

    fun setFilter(filter: ServerFilter) {
        filterFlow.value = filter
    }

    fun setSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun clearSnackbar() {
        snackbarFlow.value = null
    }

    fun checkAllNow() {
        if (isCheckingAllFlow.value) return
        viewModelScope.launch {
            isCheckingAllFlow.value = true
            try {
                val count = repository.checkAllActiveServers()
                snackbarFlow.value = if (count > 0) {
                    "$count server selesai diperiksa"
                } else {
                    "Tidak ada server aktif untuk diperiksa"
                }
            } finally {
                isCheckingAllFlow.value = false
            }
        }
    }

    fun checkServerNow(serverId: Long) {
        if (checkingIdsFlow.value.contains(serverId)) return
        viewModelScope.launch {
            checkingIdsFlow.update { it + serverId }
            try {
                repository.checkServerById(serverId)
            } finally {
                checkingIdsFlow.update { it - serverId }
            }
        }
    }

    fun saveServer(
        id: Long = 0L,
        name: String,
        address: String,
        checkMethod: CheckMethod,
        port: Int,
        timeoutMs: Int,
        failureThreshold: Int,
        notifyOnDown: Boolean
    ) {
        viewModelScope.launch {
            repository.addOrUpdateServer(
                id = id,
                name = name,
                address = address,
                checkMethod = checkMethod,
                port = port,
                timeoutMs = timeoutMs,
                failureThreshold = failureThreshold,
                notifyOnDown = notifyOnDown
            )
            snackbarFlow.value = if (id > 0L) "Konfigurasi server diperbarui" else "Server ditambahkan & diperiksa"
        }
    }

    fun togglePause(server: ServerTargetEntity) {
        viewModelScope.launch {
            repository.togglePause(server)
            snackbarFlow.value = if (server.isPaused) "Pemantauan dilanjutkan" else "Pemantauan dijeda"
        }
    }

    fun deleteServer(serverId: Long) {
        viewModelScope.launch {
            repository.deleteServer(serverId)
            snackbarFlow.value = "Server dihapus"
        }
    }

    fun clearIncidents() {
        viewModelScope.launch {
            repository.clearIncidents()
            snackbarFlow.value = "Riwayat insiden dibersihkan"
        }
    }

    fun updateBackgroundMonitoring(enabled: Boolean, intervalMinutes: Int) {
        viewModelScope.launch {
            preferences.setBackgroundMonitoringEnabled(enabled)
            preferences.setBackgroundIntervalMinutes(intervalMinutes)
            workScheduler.scheduleOrUpdate(enabled, intervalMinutes)
        }
    }

    fun updateLiveRefresh(seconds: Int) {
        viewModelScope.launch {
            preferences.setLiveRefreshSeconds(seconds)
        }
    }

    fun updateNotifyOnRecovery(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setNotifyOnRecovery(enabled)
        }
    }

    fun updateSoundAndVibrate(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setSoundAndVibrate(enabled)
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun sendTestNotification() {
        val sent = notificationManager.sendTestNotification()
        snackbarFlow.value = if (sent) {
            "Notifikasi uji dikirim!"
        } else {
            "Izin notifikasi belum diberikan di sistem"
        }
    }

    fun triggerBackgroundCheckNow() {
        workScheduler.triggerImmediateBackgroundCheck()
        snackbarFlow.value = "Pengecekan latar belakang dijadwalkan"
    }

    fun refreshDeviceDiscovery() {
        if (_discoveryState.value.isScanning) return
        viewModelScope.launch {
            _discoveryState.update { it.copy(isScanning = true) }
            try {
                val snapshot = deviceDiscovery.scanDeviceNetworkAndApps()
                _discoveryState.update { it.copy(snapshot = snapshot, isScanning = false) }
            } catch (_: Exception) {
                _discoveryState.update { it.copy(isScanning = false) }
            }
        }
    }

    fun setDiscoverySearchQuery(query: String) {
        _discoveryState.update { it.copy(searchQuery = query) }
    }

    fun quickAddDiscoveredTarget(
        name: String,
        address: String,
        method: CheckMethod,
        port: Int
    ) {
        viewModelScope.launch {
            repository.addOrUpdateServer(
                id = 0L,
                name = name,
                address = address,
                checkMethod = method,
                port = port,
                timeoutMs = 5000,
                failureThreshold = 1,
                notifyOnDown = true
            )
            snackbarFlow.value = "$name ditambahkan ke monitor & diperiksa"
        }
    }

    companion object {
        fun provideFactory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MonitorViewModel(container) as T
                }
            }
    }
}
