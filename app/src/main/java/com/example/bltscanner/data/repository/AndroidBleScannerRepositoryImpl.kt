package com.example.bltscanner.data.repository

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.util.Log
import com.example.bltscanner.bluetooth.BluetoothAdapterProvider
import com.example.bltscanner.domain.repository.BleScannerRepository
import com.example.bltscanner.model.BleDeviceItem
import com.example.bltscanner.utils.PermissionChecker
import kotlinx.coroutines.channels.ProducerScope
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
import kotlinx.coroutines.Job
import kotlin.time.Duration.Companion.seconds

@SuppressLint("MissingPermission")
@Singleton
class AndroidBleScannerRepositoryImpl @Inject constructor(
    private val permissionChecker: PermissionChecker,
    private val bluetoothAdapterProvider: BluetoothAdapterProvider
) : BleScannerRepository {

    private companion object {
        private val CLEANUP_INTERVAL = 2.seconds
        private const val STALE_DEVICE_THRESHOLD_MS = 10000L
    }

    override fun scanBleDevices(): Flow<List<BleDeviceItem>> {
        val adapter = bluetoothAdapterProvider.getAdapter()
        val scanner = adapter?.bluetoothLeScanner

        if (!isScannerReady(adapter, scanner)) {
            Log.w(
                "BleScannerRepo",
                "Cannot scan: Bluetooth unavailable, scanner null, or permissions missing"
            )
            return emptyFlow()
        }

        return channelFlow {
            val listMutex = Mutex()
            val deviceList = mutableListOf<BleDeviceItem>()

            val cleanupJob = launchCleanupJob(listMutex, deviceList)
            val scanCallback = createScanCallback(listMutex, deviceList)

            startScanSafely(scanner!!, scanCallback)

            awaitClose {
                stopScanSafely(scanner, scanCallback, cleanupJob)
            }
        }
    }

    private fun isScannerReady(
        adapter: android.bluetooth.BluetoothAdapter?,
        scanner: BluetoothLeScanner?
    ): Boolean {
        return adapter != null && adapter.isEnabled && scanner != null && permissionChecker.hasBluetoothPermissions()
    }

    private fun ProducerScope<List<BleDeviceItem>>.launchCleanupJob(
        listMutex: Mutex,
        deviceList: MutableList<BleDeviceItem>
    ) = launch {
        while (isActive) {
            delay(CLEANUP_INTERVAL)
            val now = System.currentTimeMillis()

            listMutex.withLock {
                val initialSize = deviceList.size
                deviceList.removeAll { (now - it.lastSeen) > STALE_DEVICE_THRESHOLD_MS }

                if (deviceList.size != initialSize) {
                    trySend(deviceList.toList())
                }
            }
        }
    }

    private fun ProducerScope<List<BleDeviceItem>>.createScanCallback(
        listMutex: Mutex,
        deviceList: MutableList<BleDeviceItem>
    ): ScanCallback {
        return object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult?) {
                result?.device?.let { device ->
                    val newItem = createDeviceItem(device, result.rssi)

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
    }

    private fun createDeviceItem(device: BluetoothDevice, rssi: Int): BleDeviceItem {
        val deviceName = try {
            device.name ?: "Unknown Device"
        } catch (_: SecurityException) {
            "Unknown Device"
        }

        return BleDeviceItem(
            name = deviceName,
            address = device.address ?: "N/A",
            rssi = rssi,
            lastSeen = System.currentTimeMillis()
        )
    }

    private fun startScanSafely(
        scanner: BluetoothLeScanner,
        scanCallback: ScanCallback
    ) {
        try {
            scanner.startScan(scanCallback)
        } catch (e: Exception) {
            Log.e("BleScannerRepo", "Failed to start BLE scan", e)
        }
    }

    private fun stopScanSafely(
        scanner: BluetoothLeScanner,
        scanCallback: ScanCallback,
        cleanupJob: Job
    ) {
        cleanupJob.cancel()
        try {
            scanner.stopScan(scanCallback)
        } catch (e: Exception) {
            Log.e("BleScannerRepo", "Failed to stop BLE scan", e)
        }
    }
}
