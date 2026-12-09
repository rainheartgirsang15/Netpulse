package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.MonitorSettings
import com.example.data.model.ThemeMode
import com.example.ui.theme.JetBrainsMonoFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: MonitorSettings,
    onToggleBackground: (Boolean) -> Unit,
    onChangeBackgroundInterval: (Int) -> Unit,
    onChangeLiveRefresh: (Int) -> Unit,
    onToggleRecoveryAlert: (Boolean) -> Unit,
    onToggleSoundVibrate: (Boolean) -> Unit,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onSendTestNotification: () -> Unit,
    onTriggerBackgroundCheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Column {
                Text(
                    text = "Pengaturan & Rilis",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Atur interval pemantauan latar belakang, notifikasi down, dan rilis",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Background Monitoring Card
        item {
            SettingsCard(title = "Pemantauan Latar Belakang (WorkManager)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Aktifkan Cek Otomatis Background",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Tetap memeriksa server & mengirim notifikasi saat aplikasi ditutup",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.backgroundMonitoringEnabled,
                        onCheckedChange = onToggleBackground,
                        modifier = Modifier.testTag("background_monitor_switch")
                    )
                }

                if (settings.backgroundMonitoringEnabled) {
                    Text(
                        text = "Interval Cek Latar Belakang",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 30, 60).forEach { minutes ->
                            FilterChip(
                                selected = settings.backgroundIntervalMinutes == minutes,
                                onClick = { onChangeBackgroundInterval(minutes) },
                                label = { Text("Tiap $minutes menit") }
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onTriggerBackgroundCheck,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("trigger_background_worker_button")
                ) {
                    Icon(Icons.Default.Schedule, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Jalankan Cek Background Sekarang")
                }
            }
        }

        // Live Refresh Card
        item {
            SettingsCard(title = "Pembaruan Langsung (Saat Aplikasi Dibuka)") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15 to "15 detik", 30 to "30 detik", 60 to "60 detik", 0 to "Manual").forEach { (sec, label) ->
                        FilterChip(
                            selected = settings.liveRefreshSeconds == sec,
                            onClick = { onChangeLiveRefresh(sec) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        // Alerts Card
        item {
            SettingsCard(title = "Notifikasi Peringatan") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Notifikasi Saat Pulih", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Beri tahu saat server yang down kembali online",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.notifyOnRecovery,
                        onCheckedChange = onToggleRecoveryAlert,
                        modifier = Modifier.testTag("notify_recovery_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Suara & Getar", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Aktifkan bunyi dan getaran pada notifikasi down",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.soundAndVibrate,
                        onCheckedChange = onToggleSoundVibrate,
                        modifier = Modifier.testTag("sound_vibrate_switch")
                    )
                }

                Button(
                    onClick = onSendTestNotification,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("test_notification_button")
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Kirim Notifikasi Uji")
                }
            }
        }

        // Theme Card
        item {
            SettingsCard(title = "Tampilan Aplikasi") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onChangeThemeMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }
        }

        // GitHub Release Readiness Card
        item {
            SettingsCard(title = "GitHub Release Workflow") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudUpload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Versi Aplikasi: v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Text(
                    text = "Workflow CI/CD otomatis telah disiapkan di .github/workflows/release.yml. Setelah Anda melakukan Push ke GitHub melalui menu Pengaturan AI Studio, buat tag versi (misal v1.0.0) atau jalankan workflow secara manual di tab Actions untuk membuild APK dan menerbitkan GitHub Release secara otomatis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                shape = RoundedCornerShape(18.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}
