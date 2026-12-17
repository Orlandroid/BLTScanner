package com.example.bltscanner.data.repository

import android.annotation.SuppressLint
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.util.Log
import com.example.bltscanner.bluetooth.BluetoothAdapterProvider
import com.example.bltscanner.domain.repository.BleScannerRepository
import com.example.bltscanner.model.BleDeviceItem
import com.example.bltscanner.utils.PermissionChecker
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds

@SuppressLint("MissingPermission")
@Singleton
class AndroidBleScannerRepositoryImpl @Inject constructor(
    private val permissionChecker: PermissionChecker,
    private val bluetoothAdapterProvider: BluetoothAdapterProvider
) : BleScannerRepository {

    override fun scanBleDevices(): Flow<List<BleDeviceItem>> {
        val adapter = bluetoothAdapterProvider.getAdapter()
        val scanner = adapter?.bluetoothLeScanner

        if (adapter == null || !adapter.isEnabled || scanner == null || !permissionChecker.hasBluetoothPermissions()) {
            Log.w("BleScannerRepo", "Cannot scan: Bluetooth unavailable, scanner null, or permissions missing")
            return emptyFlow()
        }

        return channelFlow {
            val listMutex = Mutex()
            val deviceList = mutableListOf<BleDeviceItem>()

            val cleanupJob = launch {
                while (isActive) {
                    delay(2000L.milliseconds)
                    val now = System.currentTimeMillis()

                    listMutex.withLock {
                        val initialSize = deviceList.size
                        deviceList.removeAll { (now - it.lastSeen) > 10000L }

                        if (deviceList.size != initialSize) {
                            trySend(deviceList.toList())
                        }
                    }
                }
            }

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
                            rssi = result.rssi,
                            lastSeen = System.currentTimeMillis()
                        )

                        launch {
                            listMutex.withLock {
                                val index = deviceList.indexOfFirst { it.address == newItem.address }
                                if (index >= 0) {
                                    deviceList[index] = newItem
                                } else {
                                    deviceList.add(newItem)
                                }
                                trySend(deviceList.toList())
                            }
                        }
                    }
                }

                override fun onScanFailed(errorCode: Int) {
                    Log.e("BleScannerRepo", "BLE Scan failed with error code: $errorCode")
                }
            }

            try {
                scanner.startScan(scanCallback)
            } catch (e: Exception) {
                Log.e("BleScannerRepo", "Failed to start BLE scan", e)
                close(e)
            }

            awaitClose {
                cleanupJob.cancel()
                try {
                    scanner.stopScan(scanCallback)
                } catch (e: Exception) {
                    Log.e("BleScannerRepo", "Failed to stop BLE scan", e)
                }
            }
        }
    }
}
