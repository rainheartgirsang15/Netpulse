package com.example

import com.example.data.model.ServerTargetEntity
import com.example.network.DeviceNetworkDiscovery
import com.example.network.NetworkMonitorEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun normalizeHttpUrl_prependsHttpsWhenMissing() {
        assertEquals("https://api.example.com", NetworkMonitorEngine.normalizeHttpUrl("api.example.com"))
        assertEquals("http://192.168.1.1:8080/health", NetworkMonitorEngine.normalizeHttpUrl("http://192.168.1.1:8080/health"))
        assertEquals("https://status.example.org", NetworkMonitorEngine.normalizeHttpUrl("https://status.example.org"))
    }

    @Test
    fun extractHost_handlesUrlsIpsAndPorts() {
        assertEquals("192.168.1.1", NetworkMonitorEngine.extractHost("http://192.168.1.1:8080/api"))
        assertEquals("api.example.com", NetworkMonitorEngine.extractHost("https://api.example.com/v1/ping"))
        assertEquals("8.8.8.8", NetworkMonitorEngine.extractHost("8.8.8.8:53"))
    }

    @Test
    fun serverUptimePercentage_computesCorrectly() {
        val fresh = ServerTargetEntity(name = "Test", address = "1.1.1.1")
        assertEquals(100.0, fresh.uptimePercentage, 0.001)

        val partial = fresh.copy(totalChecks = 10, successfulChecks = 8)
        assertEquals(80.0, partial.uptimePercentage, 0.001)
    }

    @Test
    fun extractFirstUrl_parsesSharedText() {
        assertEquals(
            "https://api.myapp.com/status",
            DeviceNetworkDiscovery.extractFirstUrl("Cek server ini: https://api.myapp.com/status.")
        )
        assertNull(DeviceNetworkDiscovery.extractFirstUrl("teks biasa tanpa domain"))
    }
}
