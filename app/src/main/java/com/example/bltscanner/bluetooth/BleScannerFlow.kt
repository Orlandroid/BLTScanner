package com.example.bltscanner.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.util.Log
import com.example.bltscanner.model.BleDeviceItem
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

@SuppressLint("MissingPermission")
fun BluetoothAdapter.scanBleDevices(): Flow<BleDeviceItem> = callbackFlow {
    val scanner = bluetoothLeScanner
    if (scanner == null || !isEnabled) {
        close()
        return@callbackFlow
    }

    val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult?) {
            result?.device?.let { device ->
                val deviceName = try {
                    device.name ?: "Unknown Device"
                } catch (_: SecurityException) {
                    "Unknown Device"
                }

                val item = BleDeviceItem(
                    name = deviceName,
                    address = device.address ?: "N/A",
                    rssi = result.rssi,
                    lastSeen = System.currentTimeMillis()
                )
                trySend(item)
            }
        }

        override fun onScanFailed(errorCode: Int) {
            Log.e("BLE_FLOW", "BLE Scan failed with error code: $errorCode")
        }
    }

    try {
        scanner.startScan(scanCallback)
    } catch (e: Exception) {
        Log.e("BLE_FLOW", "Failed to start BLE scan", e)
        close(e)
    }

    awaitClose {
        try {
            scanner.stopScan(scanCallback)
        } catch (e: Exception) {
            Log.e("BLE_FLOW", "Failed to stop BLE scan", e)
        }
    }
}
