package com.example.bltscanner.data.repository

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import android.util.Log
import com.example.bltscanner.bluetooth.BleConstants
import com.example.bltscanner.bluetooth.BleUtils
import com.example.bltscanner.bluetooth.BluetoothAdapterProvider
import com.example.bltscanner.domain.repository.GattEvent
import com.example.bltscanner.domain.repository.GattRepository
import com.example.bltscanner.model.BleConnectionState
import com.example.bltscanner.model.GattCharacteristicInfo
import com.example.bltscanner.model.GattServiceInfo
import com.example.bltscanner.utils.PermissionChecker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

@SuppressLint("MissingPermission")
@Singleton
class AndroidGattRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val permissionChecker: PermissionChecker,
    private val bluetoothAdapter: BluetoothAdapterProvider
) : GattRepository {

    private var activeGatt: BluetoothGatt? = null


    override fun connect(address: String): Flow<GattEvent> = callbackFlow {
        val adapter = bluetoothAdapter.getAdapter()
        if (adapter == null || !adapter.isEnabled || !permissionChecker.hasBluetoothPermissions()) {
            Log.w("GattRepo", "Cannot connect: Bluetooth unavailable or permissions missing")
            trySend(GattEvent.Disconnected)
            close()
            return@callbackFlow
        }

        trySend(
            GattEvent.ConnectionStateChanged(
                connectionState = BleConnectionState.CONNECTING,
                isConnecting = true
            )
        )

        val gattCallback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt?, status: Int, newState: Int) {
                Log.d("GattRepo", "onConnectionStateChange status: $status, newState: $newState")
                when (newState) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        if (status == BluetoothGatt.GATT_SUCCESS) {
                            Log.d("GattRepo", "Connected to GATT server: $address")
                            trySend(
                                GattEvent.ConnectionStateChanged(
                                    connectionState = BleConnectionState.CONNECTED,
                                    isConnecting = false
                                )
                            )
                            gatt?.discoverServices()
                        } else {
                            Log.e("GattRepo", "Connection failed with GATT status: $status")
                            trySend(GattEvent.Disconnected)
                        }
                    }

                    BluetoothProfile.STATE_DISCONNECTED -> {
                        Log.d(
                            "GattRepo",
                            "Disconnected from GATT server: $address (Status: $status)"
                        )
                        trySend(GattEvent.Disconnected)
                    }
                }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt?, status: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS && gatt != null) {
                    val serviceList = gatt.services.map { service ->
                        val charList = service.characteristics.map { char ->
                            val canRead =
                                (char.properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0
                            GattCharacteristicInfo(
                                uuid = char.uuid.toString(),
                                name = BleUtils.getCharacteristicFriendlyName(char.uuid.toString()),
                                properties = BleUtils.getCharacteristicPropertiesString(char.properties),
                                canRead = canRead,
                                rawCharacteristic = char
                            )
                        }
                        GattServiceInfo(
                            uuid = service.uuid.toString(),
                            name = BleUtils.getServiceFriendlyName(service.uuid.toString()),
                            characteristics = charList
                        )
                    }

                    trySend(GattEvent.ServicesDiscovered(serviceList))

                    val batteryService = gatt.getService(BleConstants.BATTERY_SERVICE_UUID)
                    val batteryChar =
                        batteryService?.getCharacteristic(BleConstants.BATTERY_LEVEL_CHAR_UUID)
                    if (batteryChar != null) {
                        gatt.readCharacteristic(batteryChar)
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onCharacteristicRead(
                gatt: BluetoothGatt?,
                characteristic: BluetoothGattCharacteristic?,
                status: Int
            ) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && characteristic != null) {
                    @Suppress("DEPRECATION")
                    handleCharacteristicRead(
                        characteristic.uuid.toString(),
                        characteristic.value,
                        status
                    )
                }
            }

            override fun onCharacteristicRead(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray,
                status: Int
            ) {
                handleCharacteristicRead(characteristic.uuid.toString(), value, status)
            }

            private fun handleCharacteristicRead(
                uuidStr: String,
                rawBytes: ByteArray?,
                status: Int
            ) {
                if (status != BluetoothGatt.GATT_SUCCESS) return

                if (uuidStr.equals(
                        BleConstants.BATTERY_LEVEL_CHAR_UUID.toString(),
                        ignoreCase = true
                    )
                ) {
                    val level = rawBytes?.getOrNull(0)?.toInt()?.and(0xFF)
                    if (level != null) {
                        trySend(GattEvent.BatteryLevelRead(level))
                    }
                }

                val displayValue = if (rawBytes != null && rawBytes.isNotEmpty()) {
                    try {
                        String(rawBytes, Charsets.UTF_8).trim()
                            .ifEmpty { rawBytes.joinToString(" ") { "%02X".format(it) } }
                    } catch (_: Exception) {
                        rawBytes.joinToString(" ") { "%02X".format(it) }
                    }
                } else {
                    "Empty"
                }

                trySend(GattEvent.CharacteristicRead(uuidStr, displayValue))
            }
        }

        try {
            val remoteDevice = adapter.getRemoteDevice(address)
            val gattInstance =
                remoteDevice.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
            activeGatt = gattInstance
        } catch (e: Exception) {
            Log.e("GattRepo", "Error connecting to device", e)
            trySend(GattEvent.Disconnected)
        }

        awaitClose {
            Log.d("GattRepo", "Closing GATT connection for $address")
            try {
                activeGatt?.disconnect()
                activeGatt?.close()
            } catch (e: Exception) {
                Log.e("GattRepo", "Error closing GATT in awaitClose", e)
            }
            activeGatt = null
        }
    }

    override fun readCharacteristic(charInfo: GattCharacteristicInfo) {
        if (!permissionChecker.hasBluetoothPermissions()) {
            Log.w(
                "GattRepo",
                "Cannot read characteristic: BLUETOOTH_CONNECT permission not granted"
            )
            return
        }

        try {
            activeGatt?.readCharacteristic(charInfo.rawCharacteristic)
        } catch (e: Exception) {
            Log.e("GattRepo", "Error reading characteristic", e)
        }
    }

    override fun disconnect() {
        try {
            activeGatt?.disconnect()
            activeGatt?.close()
            activeGatt = null
        } catch (e: Exception) {
            Log.e("GattRepo", "Error disconnecting GATT", e)
        }
    }
}


