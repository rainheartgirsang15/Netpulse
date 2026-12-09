package com.example

import android.app.Application
import com.example.data.local.MonitorPreferences
import com.example.data.local.NetPulseDatabase
import com.example.data.repository.MonitorRepository
import com.example.network.DeviceNetworkDiscovery
import com.example.network.NetworkMonitorEngine
import com.example.notifications.AlertNotificationManager
import com.example.worker.WorkScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val database: NetPulseDatabase by lazy { NetPulseDatabase.getInstance(application) }
    val preferences: MonitorPreferences by lazy { MonitorPreferences(application) }
    val networkEngine: NetworkMonitorEngine by lazy { NetworkMonitorEngine() }
    val deviceDiscovery: DeviceNetworkDiscovery by lazy { DeviceNetworkDiscovery(application) }
    val notificationManager: AlertNotificationManager by lazy { AlertNotificationManager(application) }
    val workScheduler: WorkScheduler by lazy { WorkScheduler(application) }
    val repository: MonitorRepository by lazy {
        MonitorRepository(
            serverDao = database.serverDao(),
            networkEngine = networkEngine,
            notificationManager = notificationManager,
            preferences = preferences
        )
    }
}

class NetPulseApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationManager.ensureChannels()
        appScope.launch {
            val settings = container.preferences.getSettingsOnce()
            container.workScheduler.scheduleOrUpdate(
                enabled = settings.backgroundMonitoringEnabled,
                intervalMinutes = settings.backgroundIntervalMinutes
            )
        }
    }
}
