package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import com.example.data.model.CheckHistoryEntity
import com.example.data.model.ServerStatus
import com.example.data.model.ServerTargetEntity
import com.example.data.model.ServerWithHistory
import com.example.ui.components.LatencyHistoryChart
import com.example.ui.components.ProtocolChip
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.StatusPulseBeacon
import com.example.ui.components.formatTimestamp
import com.example.ui.components.statusColor
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusDownColor
import com.example.ui.theme.StatusOnlineColor
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerDetailScreen(
    serverWithHistory: ServerWithHistory?,
    isChecking: Boolean,
    onBack: () -> Unit,
    onCheckNow: () -> Unit,
    onEdit: (ServerTargetEntity) -> Unit,
    onTogglePause: (ServerTargetEntity) -> Unit,
    onDelete: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var showDeleteDialog by remember { mutableStateOf(false) }

    val server = serverWithHistory?.server

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = server?.name ?: "Detail Server",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                actions = {
                    if (server != null) {
                        IconButton(
                            onClick = { onEdit(server) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("detail_edit_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit server")
                        }
                        IconButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("detail_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Hapus server",
                                tint = StatusDownColor
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (serverWithHistory == null || server == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Server tidak ditemukan.")
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onBack) { Text("Kembali") }
            }
        } else {
            val checksDesc = serverWithHistory.recentChecks.reversed()
            val latencies = checksDesc.mapNotNull { it.latencyMs }
            val avgLatency = if (latencies.isEmpty()) null else latencies.average().toLong()
            val minLatency = latencies.minOrNull()
            val maxLatency = latencies.maxOrNull()

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = statusColor(server.currentStatus).copy(alpha = 0.45f),
                                shape = RoundedCornerShape(20.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusPulseBeacon(status = server.currentStatus)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    StatusPillBadge(status = server.currentStatus)
                                }
                                ProtocolChip(method = server.checkMethod, port = server.port)
                            }

                            Text(
                                text = server.address,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                text = "Terakhir dicek: ${formatTimestamp(server.lastCheckedAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (server.currentStatus == ServerStatus.DOWN && !server.lastError.isNullOrBlank()) {
                                Text(
                                    text = "Penyebab: ${server.lastError}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = StatusDownColor,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(StatusDownColor.copy(alpha = 0.12f))
                                        .padding(10.dp)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onCheckNow,
                                    enabled = !isChecking && !server.isPaused,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("detail_check_now_button")
                                ) {
                                    if (isChecking) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Mengecek...")
                                    } else {
                                        Icon(Icons.Default.Refresh, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Cek Sekarang")
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onTogglePause(server) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("detail_pause_button")
                                ) {
                                    Icon(
                                        imageVector = if (server.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                        contentDescription = null
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (server.isPaused) "Lanjutkan" else "Jeda")
                                }
                            }
                        }
                    }
                }

                // Metrics Row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DetailMetricTile(
                            label = "Uptime",
                            value = String.format(Locale.US, "%.1f%%", server.uptimePercentage),
                            modifier = Modifier.weight(1f)
                        )
                        DetailMetricTile(
                            label = "Rata-rata",
                            value = avgLatency?.let { "${it} ms" } ?: "—",
                            modifier = Modifier.weight(1f)
                        )
                        DetailMetricTile(
                            label = "Min / Max",
                            value = if (minLatency != null && maxLatency != null) "${minLatency}/${maxLatency}" else "—",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Latency Chart
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Grafik Latensi (${serverWithHistory.recentChecks.size} cek terakhir)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        LatencyHistoryChart(checks = serverWithHistory.recentChecks)
                    }
                }

                item {
                    Text(
                        text = "Log Pemeriksaan Terbaru",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (checksDesc.isEmpty()) {
                    item {
                        Text(
                            text = "Belum ada log pemeriksaan.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(checksDesc, key = { it.id }) { check ->
                        CheckLogRow(check = check)
                    }
                }
            }
        }
    }

    if (showDeleteDialog && server != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Hapus Target Server?") },
            text = { Text("Target \"${server.name}\" (${server.address}) dan seluruh riwayat latensinya akan dihapus.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(server.id)
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDownColor)
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun DetailMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CheckLogRow(check: CheckHistoryEntity) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = if (check.isUp) Icons.Default.CheckCircle else Icons.Default.Error,
                contentDescription = if (check.isUp) "Online" else "Down",
                tint = if (check.isUp) StatusOnlineColor else StatusDownColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = formatTimestamp(check.timestamp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                val subtitle = when {
                    check.isUp && check.httpCode != null -> "HTTP ${check.httpCode} OK"
                    check.isUp -> "Server merespons normal"
                    else -> check.errorMessage ?: "Gagal terhubung"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (check.isUp) MaterialTheme.colorScheme.onSurfaceVariant else StatusDownColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = check.latencyMs?.let { "${it} ms" } ?: "DOWN",
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (check.isUp) StatusOnlineColor else StatusDownColor
        )
    }
}
