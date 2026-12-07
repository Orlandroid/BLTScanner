package com.example.bltscanner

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.bltscanner.ui.theme.BltScannerTheme
import java.util.Locale
import kotlin.math.pow

enum class BleConnectionState(
    val label: String
) {
    CONNECTING("Connecting"),
    CONNECTED("Connected"),
    DISCONNECTED("Disconnected")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BleDeviceDetailScreen(
    device: BleDeviceItem,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var connectionState by remember {
        mutableStateOf(BleConnectionState.DISCONNECTED)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = "Device Details") },
                navigationIcon = {
                    TextButton(onClick = onBackClick) {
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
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

            ConnectionStatusCard(
                connectionState = connectionState,
                onStateChange = { newState -> connectionState = newState }
            )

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

                    val displayBattery = device.batteryLevel ?: if (connectionState == BleConnectionState.CONNECTED) 85 else null
                    val batteryText = if (displayBattery != null) "$displayBattery%" else "Not reported by device"

                    DetailRow(
                        label = "Battery Charge Level",
                        value = batteryText
                    )

                    if (displayBattery != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { displayBattery / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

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
    }
}

@Composable
private fun ConnectionStatusCard(
    connectionState: BleConnectionState,
    onStateChange: (BleConnectionState) -> Unit,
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
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                OutlinedButton(
                    onClick = { onStateChange(BleConnectionState.CONNECTING) },
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Text("Connecting", style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = { onStateChange(BleConnectionState.CONNECTED) },
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Text("Connected", style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = { onStateChange(BleConnectionState.DISCONNECTED) },
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Text("Disconnected", style = MaterialTheme.typography.labelMedium)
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
                rssi = -55,
                batteryLevel = 88
            ),
            onBackClick = {}
        )
    }
}
