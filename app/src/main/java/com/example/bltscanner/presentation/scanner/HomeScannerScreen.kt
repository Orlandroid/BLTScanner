package com.example.bltscanner.presentation.scanner

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.bltscanner.R
import com.example.bltscanner.model.BleDeviceItem
import com.example.bltscanner.ui.theme.BltScannerTheme
import com.example.bltscanner.utils.getRequiredBluetoothPermissions
import com.example.bltscanner.utils.hasRequiredBluetoothPermissions

@SuppressLint("MissingPermission")
@Composable
fun HomeScannerScreen(
    modifier: Modifier = Modifier,
    viewModel: ScannerViewModel = hiltViewModel(),
    onDeviceClick: (BleDeviceItem) -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    var hasPermissions by remember {
        mutableStateOf(context.hasRequiredBluetoothPermissions())
    }

    LaunchedEffect(hasPermissions) {
        viewModel.processIntent(ScannerIntent.PermissionsChanged(hasPermissions))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermissions = context.hasRequiredBluetoothPermissions()
        viewModel.processIntent(ScannerIntent.PermissionsChanged(hasPermissions))
    }

    val bluetoothManager = remember(context) {
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    }
    val bluetoothAdapter = bluetoothManager?.adapter

    var isBluetoothEnabled by remember {
        mutableStateOf(bluetoothAdapter?.isEnabled == true)
    }

    LaunchedEffect(isBluetoothEnabled) {
        viewModel.processIntent(ScannerIntent.BluetoothStateChanged(isBluetoothEnabled))
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                    val enabled = bluetoothAdapter?.isEnabled == true
                    isBluetoothEnabled = enabled
                    viewModel.processIntent(ScannerIntent.BluetoothStateChanged(enabled))
                }
            }
        }
        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        context.registerReceiver(receiver, filter)

        onDispose {
            context.unregisterReceiver(receiver)
        }
    }

    DisposableEffect(hasPermissions, isBluetoothEnabled) {
        if (hasPermissions && isBluetoothEnabled) {
            viewModel.startScan()
        } else {
            viewModel.stopScan()
        }

        onDispose {
            viewModel.stopScan()
        }
    }

    HomeScannerScreenContent(
        uiState = uiState,
        hasPermissions = hasPermissions,
        isBluetoothEnabled = isBluetoothEnabled,
        onRequestPermissions = { permissionLauncher.launch(getRequiredBluetoothPermissions()) },
        onToggleScan = { viewModel.processIntent(ScannerIntent.ToggleScan) },
        onDeviceClick = onDeviceClick,
        modifier = modifier
    )
}

@Composable
private fun HomeScannerScreenContent(
    uiState: ScannerUiState,
    hasPermissions: Boolean,
    isBluetoothEnabled: Boolean,
    onRequestPermissions: () -> Unit,
    onToggleScan: () -> Unit,
    onDeviceClick: (BleDeviceItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.scanner_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(16.dp))

        when {
            !hasPermissions -> {
                PermissionRequestBanner(onRequestPermissions = onRequestPermissions)
            }
            !isBluetoothEnabled -> {
                BluetoothDisabledBanner()
            }
            else -> {
                ScanHeaderSection(
                    isScanning = uiState.isScanning,
                    onToggleScan = onToggleScan
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (uiState.discoveredDevices.isEmpty()) {
                    EmptyDevicesState()
                } else {
                    BleDeviceList(
                        discoveredDevices = uiState.discoveredDevices,
                        onDeviceClick = onDeviceClick
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRequestBanner(
    onRequestPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onRequestPermissions,
        modifier = modifier
    ) {
        Text(stringResource(R.string.grant_permissions))
    }
}

@Composable
private fun BluetoothDisabledBanner(
    modifier: Modifier = Modifier
) {
    Text(
        text = stringResource(R.string.bluetooth_disabled_warning),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.error,
        modifier = modifier
    )
}

@Composable
private fun ScanHeaderSection(
    isScanning: Boolean,
    onToggleScan: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (isScanning) {
                stringResource(R.string.scanning_devices)
            } else {
                stringResource(R.string.scan_stopped)
            },
            style = MaterialTheme.typography.bodyLarge
        )

        Button(onClick = onToggleScan) {
            Text(
                if (isScanning) {
                    stringResource(R.string.stop_scan)
                } else {
                    stringResource(R.string.start_scan)
                }
            )
        }
    }
}

@Composable
private fun EmptyDevicesState(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.no_devices_found),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.outline
        )
    }
}

@Composable
private fun BleDeviceList(
    discoveredDevices: List<BleDeviceItem>,
    onDeviceClick: (BleDeviceItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val sortedDevices = remember(discoveredDevices) {
        discoveredDevices.sortedByDescending { it.rssi }
    }

    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(
            items = sortedDevices,
            key = { it.address }
        ) { device ->
            BleDeviceCard(
                device = device,
                onClick = { onDeviceClick(device) }
            )
        }
    }
}

@Composable
private fun BleDeviceCard(
    device: BleDeviceItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = device.name, fontWeight = FontWeight.Bold)
            Text(
                text = stringResource(R.string.device_address, device.address),
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = stringResource(R.string.device_rssi, device.rssi),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun HomeScannerScreenContentPreview() {
    BltScannerTheme {
        HomeScannerScreenContent(
            uiState = ScannerUiState(
                isScanning = true,
                discoveredDevices = listOf(
                    BleDeviceItem("Smart Fitness Watch", "00:11:22:33:44:55", -52),
                    BleDeviceItem("Wireless Earbuds", "AA:BB:CC:DD:EE:FF", -68),
                    BleDeviceItem("Unknown Device", "12:34:56:78:90:AB", -85)
                )
            ),
            hasPermissions = true,
            isBluetoothEnabled = true,
            onRequestPermissions = {},
            onToggleScan = {},
            onDeviceClick = {}
        )
    }
}


