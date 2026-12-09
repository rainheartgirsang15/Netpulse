package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CheckMethod
import com.example.network.ActiveNetworkSnapshot
import com.example.network.DiscoveredAppEndpoint
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusOnlineColor
import com.example.ui.viewmodel.DiscoveryUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscoveryScreen(
    discoveryState: DiscoveryUiState,
    monitoredAddresses: Set<String>,
    onRescan: () -> Unit,
    onSearchChange: (String) -> Unit,
    onQuickAddTarget: (name: String, address: String, method: CheckMethod, port: Int) -> Unit,
    onManualAddForApp: (suggestedName: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = discoveryState.snapshot
    val query = discoveryState.searchQuery.trim()
    var onlyWithDomains by remember { mutableStateOf(false) }

    val appsWithDomainsCount = snapshot.internetApps.count { it.registeredDomains.isNotEmpty() }
    val totalDomainsCount = snapshot.internetApps.sumOf { it.registeredDomains.size }

    val filteredApps = snapshot.internetApps.filter { app ->
        val matchesDomainToggle = !onlyWithDomains || app.registeredDomains.isNotEmpty()
        val matchesQuery = query.isEmpty() ||
            app.appName.contains(query, ignoreCase = true) ||
            app.packageName.contains(query, ignoreCase = true) ||
            app.registeredDomains.any { it.contains(query, ignoreCase = true) }
        matchesDomainToggle && matchesQuery
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Deteksi Jaringan & Aplikasi",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$appsWithDomainsCount aplikasi berdomain ($totalDomainsCount domain) dari ${snapshot.internetApps.size} aplikasi internet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = onRescan,
                    enabled = !discoveryState.isScanning,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("rescan_discovery_button")
                ) {
                    if (discoveryState.isScanning) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Memindai...")
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "Pindai ulang")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pindai")
                    }
                }
            }
        }

        // Honest Android Sandbox Transparency Banner
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                        RoundedCornerShape(14.dp)
                    )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "NetPulse otomatis mengekstrak Gateway/DNS jaringan aktif serta domain HTTPS/App Links dan konfigurasi domain yang terdaftar di setiap aplikasi HP. Untuk endpoint backend privat, Anda dapat menambahkannya manual atau Share Link ke NetPulse.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Active Network Card (Gateway & DNS auto-detected)
        item {
            ActiveNetworkCard(
                network = snapshot.network,
                monitoredAddresses = monitoredAddresses,
                onQuickAddTarget = onQuickAddTarget
            )
        }

        // Search Internet Apps + Domain filter
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Aplikasi Pengguna Internet (${filteredApps.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !onlyWithDomains,
                        onClick = { onlyWithDomains = false },
                        label = { Text("Semua (${snapshot.internetApps.size})") }
                    )
                    FilterChip(
                        selected = onlyWithDomains,
                        onClick = { onlyWithDomains = true },
                        label = { Text("Ada Domain ($appsWithDomainsCount)") }
                    )
                }
                OutlinedTextField(
                    value = discoveryState.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Cari aplikasi atau domain (mis. youtube, google)...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (discoveryState.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchChange("") },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Clear, contentDescription = "Hapus pencarian")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_discovery_input")
                )
            }
        }

        if (filteredApps.isEmpty() && !discoveryState.isScanning) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Apps,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Tidak ada aplikasi ditemukan",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        } else {
            items(filteredApps, key = { it.packageName }) { app ->
                DiscoveredAppCard(
                    app = app,
                    monitoredAddresses = monitoredAddresses,
                    onAddDomain = { domain ->
                        onQuickAddTarget(
                            "${app.appName} ($domain)",
                            "https://$domain",
                            CheckMethod.HTTP_GET,
                            443
                        )
                    },
                    onManualAdd = { onManualAddForApp(app.appName) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveNetworkCard(
    network: ActiveNetworkSnapshot,
    monitoredAddresses: Set<String>,
    onQuickAddTarget: (name: String, address: String, method: CheckMethod, port: Int) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                RoundedCornerShape(18.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Router,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Jaringan Aktif: ${network.transportLabel}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val ipMeta = buildString {
                        network.localIp?.let { append("IP Lokal: $it") }
                        network.interfaceName?.let {
                            if (isNotEmpty()) append(" • ")
                            append(it)
                        }
                    }.ifEmpty { if (network.isConnected) "Terhubung" else "Offline" }
                    Text(
                        text = ipMeta,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (network.gatewayIp != null || network.dnsServers.isNotEmpty()) {
                Text(
                    text = "Ketuk IP terdeteksi untuk langsung memantau:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    network.gatewayIp?.let { gw ->
                        val added = monitoredAddresses.contains(gw.lowercase())
                        AssistChip(
                            onClick = {
                                if (!added) {
                                    onQuickAddTarget("Gateway Router", gw, CheckMethod.ICMP_PING, 80)
                                }
                            },
                            label = {
                                Text(
                                    text = if (added) "Gateway $gw (Dipantau)" else "+ Gateway $gw",
                                    fontFamily = JetBrainsMonoFamily
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (added) Icons.Default.Check else Icons.Default.Add,
                                    contentDescription = null,
                                    tint = if (added) StatusOnlineColor else MaterialTheme.colorScheme.primary
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = if (added) StatusOnlineColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                    }

                    network.dnsServers.forEachIndexed { idx, dns ->
                        val added = monitoredAddresses.contains(dns.lowercase())
                        AssistChip(
                            onClick = {
                                if (!added) {
                                    onQuickAddTarget("DNS ${idx + 1} (${network.transportLabel})", dns, CheckMethod.TCP_PORT, 53)
                                }
                            },
                            label = {
                                Text(
                                    text = if (added) "DNS $dns (Dipantau)" else "+ DNS $dns:53",
                                    fontFamily = JetBrainsMonoFamily
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (added) Icons.Default.Check else Icons.Default.Add,
                                    contentDescription = null,
                                    tint = if (added) StatusOnlineColor else MaterialTheme.colorScheme.primary
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = if (added) StatusOnlineColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiscoveredAppCard(
    app: DiscoveredAppEndpoint,
    monitoredAddresses: Set<String>,
    onAddDomain: (String) -> Unit,
    onManualAdd: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                RoundedCornerShape(16.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (app.icon != null) {
                    Image(
                        bitmap = app.icon,
                        contentDescription = "Ikon ${app.appName}",
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Apps, contentDescription = null)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = app.packageName,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (app.registeredDomains.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    app.registeredDomains.forEach { domain ->
                        val urlLower = "https://$domain".lowercase()
                        val added = monitoredAddresses.contains(urlLower) || monitoredAddresses.contains(domain.lowercase())
                        AssistChip(
                            onClick = { if (!added) onAddDomain(domain) },
                            label = {
                                Text(
                                    text = if (added) "$domain (Dipantau)" else "+ Pantau $domain",
                                    fontFamily = JetBrainsMonoFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (added) Icons.Default.Check else Icons.Default.Language,
                                    contentDescription = null,
                                    tint = if (added) StatusOnlineColor else MaterialTheme.colorScheme.primary
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = if (added) StatusOnlineColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Izin Internet aktif • Endpoint internal",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onManualAdd,
                        modifier = Modifier.height(40.dp)
                    ) {
                        Text("Tambah URL")
                    }
                }
            }
        }
    }
}
