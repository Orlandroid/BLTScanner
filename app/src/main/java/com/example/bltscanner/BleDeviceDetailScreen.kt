package com.example.bltscanner

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bltscanner.model.BleConnectionState
import com.example.bltscanner.model.BleDeviceItem
import com.example.bltscanner.model.GattCharacteristicInfo
import com.example.bltscanner.model.GattServiceInfo
import com.example.bltscanner.presentation.detail.DetailViewModel
import com.example.bltscanner.ui.theme.BltScannerTheme
import java.util.Locale
import kotlin.math.pow

@SuppressLint("MissingPermission")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BleDeviceDetailScreen(
    device: BleDeviceItem,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DetailViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    val bluetoothManager = remember(context) {
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    }
    val bluetoothAdapter = bluetoothManager?.adapter

    BackHandler {
        viewModel.disconnect(context)
        onBackClick()
    }

    DisposableEffect(device.address) {
        onDispose {
            viewModel.disconnect(context)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = "Device Details") },
                navigationIcon = {
                    TextButton(onClick = {
                        viewModel.disconnect(context)
                        onBackClick()
                    }) {
                        Text(
                            text = "← Back",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = device.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "MAC Address",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = device.address,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            item {
                ConnectionStatusCard(
                    connectionState = uiState.connectionState,
                    isConnecting = uiState.isConnecting,
                    onConnectClick = {
                        viewModel.connect(context, bluetoothAdapter, device.address)
                    },
                    onDisconnectClick = {
                        viewModel.disconnect(context)
                    }
                )
            }

            uiState.batteryLevel?.let { level ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Battery Information",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            DetailRow(label = "Battery Level", value = "$level%")
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { level / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Signal Information",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        DetailRow(
                            label = "Signal Strength (RSSI)",
                            value = "${device.rssi} dBm"
                        )

                        val signalQuality = when {
                            device.rssi >= -60 -> "Strong Signal (Very Close)"
                            device.rssi >= -80 -> "Medium Signal (Nearby)"
                            else -> "Weak Signal (Far away)"
                        }
                        DetailRow(
                            label = "Signal Quality",
                            value = signalQuality
                        )

                        val estimatedDistanceMeters = calculateDistance(device.rssi)
                        val distanceText = String.format(
                            Locale.US,
                            "%.2f m (~%.1f ft)",
                            estimatedDistanceMeters,
                            estimatedDistanceMeters * 3.28084
                        )
                        DetailRow(
                            label = "Estimated Distance",
                            value = distanceText
                        )
                    }
                }
            }

            if (uiState.discoveredServices.isNotEmpty()) {
                item {
                    Text(
                        text = "Discovered GATT Services (${uiState.discoveredServices.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                items(uiState.discoveredServices) { service ->
                    GattServiceCard(
                        service = service,
                        readValues = uiState.readValues,
                        onReadClick = { charInfo ->
                            viewModel.readCharacteristic(context, charInfo)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun GattServiceCard(
    service: GattServiceInfo,
    readValues: Map<String, String>,
    onReadClick: (GattCharacteristicInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = service.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "UUID: ${service.uuid}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )

            Spacer(modifier = Modifier.height(12.dp))

            service.characteristics.forEachIndexed { index, charInfo ->
                if (index > 0) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                }
                GattCharacteristicRow(
                    charInfo = charInfo,
                    readValue = readValues[charInfo.uuid],
                    onReadClick = { onReadClick(charInfo) }
                )
            }
        }
    }
}

@Composable
private fun GattCharacteristicRow(
    charInfo: GattCharacteristicInfo,
    readValue: String?,
    onReadClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = charInfo.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = charInfo.uuid,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Text(
                    text = "Properties: ${charInfo.properties}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            if (charInfo.canRead) {
                OutlinedButton(
                    onClick = onReadClick,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("Read", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        readValue?.let { valStr ->
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Value: $valStr",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(6.dp)
                )
            }
        }
    }
}

@Composable
private fun ConnectionStatusCard(
    connectionState: BleConnectionState,
    isConnecting: Boolean,
    onConnectClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (backgroundColor, textColor) = when (connectionState) {
        BleConnectionState.CONNECTING -> Color(0xFFFFF3CD) to Color(0xFF856404)
        BleConnectionState.CONNECTED -> Color(0xFFD4EDDA) to Color(0xFF155724)
        BleConnectionState.DISCONNECTED -> Color(0xFFF8D7DA) to Color(0xFF721C24)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Connection Status",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                color = backgroundColor,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = connectionState.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (connectionState == BleConnectionState.DISCONNECTED && !isConnecting) {
                    Button(onClick = onConnectClick) {
                        Text("Connect")
                    }
                } else {
                    OutlinedButton(onClick = onDisconnectClick) {
                        Text("Disconnect")
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.outline
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun calculateDistance(rssi: Int, txPowerAt1m: Int = -59): Double {
    if (rssi == 0) return -1.0
    val ratio = (txPowerAt1m - rssi) / (10.0 * 2.0)
    return 10.0.pow(ratio)
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun BleDeviceDetailScreenPreview() {
    BltScannerTheme {
        BleDeviceDetailScreen(
            device = BleDeviceItem(
                name = "Smart Fitness Watch",
                address = "00:11:22:33:44:55",
                rssi = -55
            ),
            onBackClick = {}
        )
    }
}
