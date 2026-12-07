package com.example.bltscanner

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.ParcelUuid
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.bltscanner.ui.theme.BltScannerTheme
import com.example.bltscanner.utils.getRequiredBluetoothPermissions
import com.example.bltscanner.utils.hasRequiredBluetoothPermissions
import kotlinx.serialization.Serializable

@Serializable
data class BleDeviceItem(
    val name: String,
    val address: String,
    val rssi: Int,
    val batteryLevel: Int? = null
)

private val BATTERY_SERVICE_UUID = ParcelUuid.fromString("0000180f-0000-1000-8000-00805f9b34fb")

@SuppressLint("MissingPermission")
@Composable
fun HomeScannerScreen(
    modifier: Modifier = Modifier,
    onDeviceClick: (BleDeviceItem) -> Unit = {}
) {
    val context = LocalContext.current

    var hasPermissions by remember {
        mutableStateOf(context.hasRequiredBluetoothPermissions())
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermissions = context.hasRequiredBluetoothPermissions()
    }

    val bluetoothManager = remember(context) {
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    }
    val bluetoothAdapter = bluetoothManager?.adapter

    var isBluetoothEnabled by remember {
        mutableStateOf(bluetoothAdapter?.isEnabled == true)
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                    isBluetoothEnabled = bluetoothAdapter?.isEnabled == true
                }
            }
        }
        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        context.registerReceiver(receiver, filter)

        onDispose {
            context.unregisterReceiver(receiver)
        }
    }

    val discoveredDevices = remember { mutableStateListOf<BleDeviceItem>() }
    var isScanningRequested by remember { mutableStateOf(true) }
    var isScanning by remember { mutableStateOf(false) }

    DisposableEffect(hasPermissions, isScanningRequested, isBluetoothEnabled) {
        if (!hasPermissions || !isScanningRequested || !isBluetoothEnabled) {
            isScanning = false
            return@DisposableEffect onDispose {}
        }

        val scanner = bluetoothAdapter?.bluetoothLeScanner
        if (scanner == null) {
            isScanning = false
            return@DisposableEffect onDispose {}
        }

        val scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult?) {
                result?.device?.let { device ->
                    val deviceName = try {
                        device.name ?: "Unknown Device"
                    } catch (_: SecurityException) {
                        "Unknown Device"
                    }

                    val batteryData = result.scanRecord?.getServiceData(BATTERY_SERVICE_UUID)
                    val battery = if (batteryData != null && batteryData.isNotEmpty()) {
                        batteryData[0].toInt() and 0xFF
                    } else {
                        null
                    }

                    val newItem = BleDeviceItem(
                        name = deviceName,
                        address = device.address ?: "N/A",
                        rssi = result.rssi,
                        batteryLevel = battery
                    )

                    val index = discoveredDevices.indexOfFirst { it.address == newItem.address }
                    if (index >= 0) {
                        discoveredDevices[index] = newItem
                    } else {
                        discoveredDevices.add(newItem)
                    }
                }
            }
        }

        try {
            if (context.hasRequiredBluetoothPermissions() && bluetoothAdapter.isEnabled) {
                scanner.startScan(scanCallback)
                isScanning = true
            }
        } catch (_: SecurityException) {
            isScanning = false
        } catch (_: Exception) {
            isScanning = false
        }

        onDispose {
            try {
                if (context.hasRequiredBluetoothPermissions() && bluetoothAdapter.isEnabled) {
                    scanner.stopScan(scanCallback)
                }
            } catch (_: Exception) {
            }
            isScanning = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "BLE Scanner",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (!hasPermissions) {
            Button(onClick = { permissionLauncher.launch(getRequiredBluetoothPermissions()) }) {
                Text("Grant Permissions")
            }
        } else if (!isBluetoothEnabled) {
            Text(
                text = "Bluetooth is turned OFF. Please turn on Bluetooth to scan.",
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
                    text = if (isScanning) "Scanning for devices..." else "Scan stopped",
                    style = MaterialTheme.typography.bodyLarge
                )

                Button(onClick = { isScanningRequested = !isScanningRequested }) {
                    Text(if (isScanningRequested) "Stop Scan" else "Start Scan")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            BleDevices(
                discoveredDevices = discoveredDevices,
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
                        text = "Address: ${device.address}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "RSSI: ${device.rssi} dBm" + if (device.batteryLevel != null) " • Battery: ${device.batteryLevel}%" else "",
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
                BleDeviceItem("Smart Fitness Watch", "00:11:22:33:44:55", -52, 88),
                BleDeviceItem("Wireless Earbuds", "AA:BB:CC:DD:EE:FF", -68, 45),
                BleDeviceItem("Unknown Device", "12:34:56:78:90:AB", -85, null)
            ),
            onDeviceClick = {}
        )
    }
}
