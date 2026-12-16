package com.example.bltscanner.presentation.detail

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.bltscanner.R
import com.example.bltscanner.model.BleConnectionState
import com.example.bltscanner.model.BleDeviceItem
import com.example.bltscanner.model.GattCharacteristicInfo
import com.example.bltscanner.model.GattServiceInfo
import com.example.bltscanner.ui.theme.BltScannerTheme
import java.util.Locale
import kotlin.math.pow

@Composable
fun BleDeviceDetailScreen(
    device: BleDeviceItem,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    BackHandler {
        viewModel.processIntent(DetailIntent.Disconnect)
        onBackClick()
    }

    DisposableEffect(device.address) {
        onDispose {
            viewModel.processIntent(DetailIntent.Disconnect)
        }
    }

    BleDeviceDetailScreenContent(
        device = device,
        uiState = uiState,
        onBackClick = {
            viewModel.processIntent(DetailIntent.Disconnect)
            onBackClick()
        },
        onConnectClick = { address ->
            viewModel.processIntent(DetailIntent.Connect(address))
        },
        onDisconnectClick = {
            viewModel.processIntent(DetailIntent.Disconnect)
        },
        onReadClick = { charInfo ->
            viewModel.processIntent(DetailIntent.ReadCharacteristic(charInfo))
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BleDeviceDetailScreenContent(
    device: BleDeviceItem,
    uiState: DetailUiState,
    onBackClick: () -> Unit,
    onConnectClick: (String) -> Unit,
    onDisconnectClick: () -> Unit,
    onReadClick: (GattCharacteristicInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.device_details_title)) },
                navigationIcon = {
                    TextButton(onClick = onBackClick) {
                        Text(
                            text = stringResource(R.string.back_button),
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
                DeviceInfoCard(
                    name = device.name,
                    address = device.address
                )
            }

            item {
                ConnectionStatusCard(
                    connectionState = uiState.connectionState,
                    isConnecting = uiState.isConnecting,
                    onConnectClick = { onConnectClick(device.address) },
                    onDisconnectClick = onDisconnectClick
                )
            }

            uiState.batteryLevel?.let { level ->
                item {
                    BatteryInfoCard(level = level)
                }
            }

            item {
                SignalInfoCard(rssi = device.rssi)
            }

            if (uiState.discoveredServices.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.discovered_services_title, uiState.discoveredServices.size),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                items(uiState.discoveredServices) { service ->
                    GattServiceCard(
                        service = service,
                        readValues = uiState.readValues,
                        onReadClick = onReadClick
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceInfoCard(
    name: String,
    address: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.mac_address_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.outline
            )
            Text(
                text = address,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun BatteryInfoCard(
    level: Int,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.battery_info_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))
            DetailRow(
                label = stringResource(R.string.battery_level_label),
                value = stringResource(R.string.battery_level_value, level)
            )
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { level / 100f },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SignalInfoCard(
    rssi: Int,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.signal_info_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))

            DetailRow(
                label = stringResource(R.string.signal_strength_label),
                value = stringResource(R.string.signal_strength_value, rssi)
            )

            val signalQuality = when {
                rssi >= -60 -> stringResource(R.string.signal_quality_strong)
                rssi >= -80 -> stringResource(R.string.signal_quality_medium)
                else -> stringResource(R.string.signal_quality_weak)
            }
            DetailRow(
                label = stringResource(R.string.signal_quality_label),
                value = signalQuality
            )

            val estimatedDistanceMeters = calculateDistance(rssi)
            val distanceText = String.format(
                Locale.US,
                "%.2f m (~%.1f ft)",
                estimatedDistanceMeters,
                estimatedDistanceMeters * 3.28084
            )
            DetailRow(
                label = stringResource(R.string.estimated_distance_label),
                value = distanceText
            )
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
                text = stringResource(R.string.uuid_label, service.uuid),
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
    onReadClick: (GattCharacteristicInfo) -> Unit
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
                    text = stringResource(R.string.properties_label, charInfo.properties),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            if (charInfo.canRead) {
                OutlinedButton(
                    onClick = { onReadClick(charInfo) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(stringResource(R.string.read), style = MaterialTheme.typography.labelSmall)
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
                    text = stringResource(R.string.value_label, valStr),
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
                text = stringResource(R.string.connection_status_title),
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
                        text = stringResource(connectionState.labelResId),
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
                        Text(stringResource(R.string.connect))
                    }
                } else {
                    OutlinedButton(onClick = onDisconnectClick) {
                        Text(stringResource(R.string.disconnect))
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
        BleDeviceDetailScreenContent(
            device = BleDeviceItem(
                name = "Smart Fitness Watch",
                address = "00:11:22:33:44:55",
                rssi = -55
            ),
            uiState = DetailUiState(
                connectionState = BleConnectionState.CONNECTED,
                batteryLevel = 85
            ),
            onBackClick = {},
            onConnectClick = {},
            onDisconnectClick = {},
            onReadClick = {}
        )
    }
}


