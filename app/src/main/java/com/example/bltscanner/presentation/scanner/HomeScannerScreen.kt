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

        if (!hasPermissions) {
            Button(onClick = { permissionLauncher.launch(getRequiredBluetoothPermissions()) }) {
                Text(stringResource(R.string.grant_permissions))
            }
        } else if (!isBluetoothEnabled) {
            Text(
                text = stringResource(R.string.bluetooth_disabled_warning),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (uiState.isScanning) {
                        stringResource(R.string.scanning_devices)
                    } else {
                        stringResource(R.string.scan_stopped)
                    },
                    style = MaterialTheme.typography.bodyLarge
                )

                Button(onClick = { viewModel.processIntent(ScannerIntent.ToggleScan) }) {
                    Text(
                        if (uiState.isScanning) {
                            stringResource(R.string.stop_scan)
                        } else {
                            stringResource(R.string.start_scan)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            BleDevices(
                discoveredDevices = uiState.discoveredDevices,
                onDeviceClick = onDeviceClick
            )
        }
    }
}

@Composable
private fun BleDevices(
    discoveredDevices: List<BleDeviceItem>,
    onDeviceClick: (BleDeviceItem) -> Unit
) {
    val sortedDevices = discoveredDevices.sortedByDescending { it.rssi }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(
            items = sortedDevices,
            key = { it.address }
        ) { device ->
            Card(
                onClick = { onDeviceClick(device) },
                modifier = Modifier.fillMaxWidth()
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
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun BleDevicesPreview() {
    BltScannerTheme {
        BleDevices(
            discoveredDevices = listOf(
                BleDeviceItem("Smart Fitness Watch", "00:11:22:33:44:55", -52),
                BleDeviceItem("Wireless Earbuds", "AA:BB:CC:DD:EE:FF", -68),
                BleDeviceItem("Unknown Device", "12:34:56:78:90:AB", -85)
            ),
            onDeviceClick = {}
        )
    }
}

