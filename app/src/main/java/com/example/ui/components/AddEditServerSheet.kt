package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CheckMethod
import com.example.data.model.ServerTargetEntity

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditServerSheet(
    initialServer: ServerTargetEntity?,
    prefillName: String = "",
    prefillAddress: String = "",
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        name: String,
        address: String,
        checkMethod: CheckMethod,
        port: Int,
        timeoutMs: Int,
        failureThreshold: Int,
        notifyOnDown: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(initialServer, prefillName) {
        mutableStateOf(initialServer?.name ?: prefillName)
    }
    var address by remember(initialServer, prefillAddress) {
        mutableStateOf(initialServer?.address ?: prefillAddress)
    }
    var method by remember(initialServer) { mutableStateOf(initialServer?.checkMethod ?: CheckMethod.HTTP_GET) }
    var portText by remember(initialServer) { mutableStateOf((initialServer?.port ?: 443).toString()) }
    var timeoutSec by remember(initialServer) { mutableIntStateOf((initialServer?.timeoutMs ?: 5000) / 1000) }
    var threshold by remember(initialServer) { mutableIntStateOf(initialServer?.failureThreshold ?: 1) }
    var notifyOnDown by remember(initialServer) { mutableStateOf(initialServer?.notifyOnDown ?: true) }
    var addressError by remember { mutableStateOf<String?>(null) }
    var nameError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (initialServer == null) "Tambah Target Server" else "Edit Target Server",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            if (initialServer == null) {
                Text(
                    text = "Isi cepat contoh target (opsional):",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssistChip(
                        onClick = {
                            name = "Cloudflare DNS"
                            address = "1.1.1.1"
                            method = CheckMethod.ICMP_PING
                            addressError = null
                            nameError = null
                        },
                        label = { Text("1.1.1.1 (Ping)") }
                    )
                    AssistChip(
                        onClick = {
                            name = "Google Web"
                            address = "https://www.google.com"
                            method = CheckMethod.HTTP_GET
                            addressError = null
                            nameError = null
                        },
                        label = { Text("google.com (HTTP)") }
                    )
                    AssistChip(
                        onClick = {
                            name = "Router Lokal"
                            address = "192.168.1.1"
                            method = CheckMethod.TCP_PORT
                            portText = "80"
                            addressError = null
                            nameError = null
                        },
                        label = { Text("192.168.1.1:80 (TCP)") }
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    nameError = null
                },
                label = { Text("Nama Server / Aplikasi") },
                placeholder = { Text("Contoh: API Produksi, Gateway Kantor") },
                isError = nameError != null,
                supportingText = nameError?.let { msg -> { Text(msg) } },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("server_name_input")
            )

            OutlinedTextField(
                value = address,
                onValueChange = {
                    address = it
                    addressError = null
                },
                label = { Text("Alamat IP atau URL") },
                placeholder = { Text("https://api.domain.com atau 192.168.1.10") },
                isError = addressError != null,
                supportingText = addressError?.let { msg -> { Text(msg) } },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("server_address_input")
            )

            Text(
                text = "Metode Pemantauan",
                style = MaterialTheme.typography.titleSmall
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CheckMethod.entries.forEach { item ->
                    val icon = when (item) {
                        CheckMethod.HTTP_GET -> Icons.Default.Http
                        CheckMethod.TCP_PORT -> Icons.Default.Lan
                        CheckMethod.ICMP_PING -> Icons.Default.Dns
                    }
                    FilterChip(
                        selected = method == item,
                        onClick = {
                            method = item
                            if (item == CheckMethod.TCP_PORT && portText.isBlank()) {
                                portText = "80"
                            }
                        },
                        label = { Text(item.label) },
                        leadingIcon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null
                            )
                        },
                        modifier = Modifier.testTag("method_chip_${item.name.lowercase()}")
                    )
                }
            }

            if (method == CheckMethod.TCP_PORT) {
                OutlinedTextField(
                    value = portText,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() } && input.length <= 5) {
                            portText = input
                        }
                    },
                    label = { Text("Port TCP (1–65535)") },
                    placeholder = { Text("80, 443, 22, 5432, 8080") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("server_port_input")
                )
            }

            Text(
                text = "Batas Timeout Koneksi",
                style = MaterialTheme.typography.titleSmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(3, 5, 10).forEach { sec ->
                    FilterChip(
                        selected = timeoutSec == sec,
                        onClick = { timeoutSec = sec },
                        label = { Text("${sec} detik") }
                    )
                }
            }

            Text(
                text = "Notifikasi Down Setelah Gagal Berturut-turut",
                style = MaterialTheme.typography.titleSmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 2, 3).forEach { count ->
                    FilterChip(
                        selected = threshold == count,
                        onClick = { threshold = count },
                        label = { Text(if (count == 1) "1x (Langsung)" else "${count}x gagal") }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Notifikasi Otomatis Saat Down",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Kirim peringatan sistem segera saat server down",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = notifyOnDown,
                    onCheckedChange = { notifyOnDown = it },
                    modifier = Modifier.testTag("notify_on_down_switch")
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("cancel_server_button")
                ) {
                    Text("Batal")
                }
                Button(
                    onClick = {
                        val trimmedName = name.trim()
                        val trimmedAddress = address.trim()
                        var valid = true
                        if (trimmedName.isEmpty()) {
                            nameError = "Nama server wajib diisi"
                            valid = false
                        }
                        if (trimmedAddress.isEmpty() || trimmedAddress.contains(" ")) {
                            addressError = "Masukkan alamat IP atau URL yang valid"
                            valid = false
                        }
                        val parsedPort = portText.toIntOrNull()?.coerceIn(1, 65535) ?: 443
                        if (valid) {
                            onSave(
                                initialServer?.id ?: 0L,
                                trimmedName,
                                trimmedAddress,
                                method,
                                parsedPort,
                                timeoutSec * 1000,
                                threshold,
                                notifyOnDown
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_server_button")
                ) {
                    Text(if (initialServer == null) "Simpan & Cek" else "Perbarui")
                }
            }
        }
    }
}
