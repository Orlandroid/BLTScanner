package com.example.bltscanner

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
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
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.bltscanner.utils.getRequiredBluetoothPermissions
import com.example.bltscanner.utils.hasRequiredBluetoothPermissions

data class BleDeviceItem(
    val name: String,
    val address: String,
    val rssi: Int
)

@SuppressLint("MissingPermission")
@Composable
fun HomeScannerScreen(
    modifier: Modifier = Modifier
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

    val discoveredDevices = remember { mutableStateListOf<BleDeviceItem>() }
    var isScanningRequested by remember { mutableStateOf(true) }
    var isScanning by remember { mutableStateOf(false) }

    DisposableEffect(hasPermissions, isScanningRequested) {
        if (!hasPermissions || !isScanningRequested) return@DisposableEffect onDispose {}

        val bluetoothManager =
            context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val scanner = bluetoothManager?.adapter?.bluetoothLeScanner

        val scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult?) {
                result?.device?.let { device ->
                    val deviceName = try {
                        device.name ?: "Unknown Device"
                    } catch (_: SecurityException) {
                        "Unknown Device"
                    }

                    val newItem = BleDeviceItem(
                        name = deviceName,
                        address = device.address ?: "N/A",
                        rssi = result.rssi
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

        scanner?.startScan(scanCallback)
        isScanning = true

        onDispose {
            scanner?.stopScan(scanCallback)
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

            BleDevices(discoveredDevices = discoveredDevices)

        }
    }
}


@Composable
private fun BleDevices(
    discoveredDevices: SnapshotStateList<BleDeviceItem>
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(
            items = discoveredDevices,
            key = { it.address }
        ) { device ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(text = device.name, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Address: ${device.address}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "RSSI: ${device.rssi} dBm",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
