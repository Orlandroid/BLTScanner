package com.example.bltscanner.data.repository

import android.annotation.SuppressLint
import android.util.Log
import com.example.bltscanner.bluetooth.BluetoothAdapterProvider
import com.example.bltscanner.bluetooth.scanBleDevices
import com.example.bltscanner.domain.repository.BleScannerRepository
import com.example.bltscanner.model.BleDeviceItem
import com.example.bltscanner.utils.PermissionChecker
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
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
        if (adapter == null || !adapter.isEnabled || !permissionChecker.hasBluetoothPermissions()) {
            Log.w("BleScannerRepo", "Cannot scan: Bluetooth unavailable or permissions missing")
            return emptyFlow()
        }

        return channelFlow {
            val deviceList = mutableListOf<BleDeviceItem>()

            val cleanupJob = launch {
                while (isActive) {
                    delay(2000L.milliseconds)
                    val now = System.currentTimeMillis()
                    val hasChanged = deviceList.removeAll { (now - it.lastSeen) > 10000L }
                    if (hasChanged) {
                        send(deviceList.toList())
                    }
                }
            }

            adapter.scanBleDevices().collect { newItem ->
                val index = deviceList.indexOfFirst { it.address == newItem.address }
                if (index >= 0) {
                    deviceList[index] = newItem
                } else {
                    deviceList.add(newItem)
                }
                send(deviceList.toList())
            }

            cleanupJob.cancel()
        }
    }
}
