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
import com.example.bltscanner.domain.repository.BleConnectionEvent
import com.example.bltscanner.domain.repository.BleConnectionRepository
import com.example.bltscanner.model.BleConnectionState
import com.example.bltscanner.model.GattCharacteristicInfo
import com.example.bltscanner.model.GattServiceInfo
import com.example.bltscanner.utils.PermissionChecker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

@SuppressLint("MissingPermission")
@Singleton
class AndroidBleConnectionRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val permissionChecker: PermissionChecker,
    private val bluetoothAdapter: BluetoothAdapterProvider
) : BleConnectionRepository {

    private var activeGatt: BluetoothGatt? = null

    private companion object {
        private const val UNSIGNED_BYTE_MASK = 0xFF
    }

    override fun connect(address: String): Flow<BleConnectionEvent> = callbackFlow {
        if (!isBluetoothReady()) {
            Log.w("BleConnRepo", "Cannot connect: Bluetooth unavailable or permissions missing")
            trySend(BleConnectionEvent.Disconnected)
            close()
            return@callbackFlow
        }

        trySend(
            BleConnectionEvent.ConnectionStateChanged(
                connectionState = BleConnectionState.CONNECTING,
                isConnecting = true
            )
        )

        val gattCallback = createGattCallback(address)
        initiateConnection(address, gattCallback)

        awaitClose {
            closeConnection()
        }
    }

    override fun readCharacteristic(charInfo: GattCharacteristicInfo) {
        if (!permissionChecker.hasBluetoothPermissions()) {
            Log.w(
                "BleConnRepo",
                "Cannot read characteristic: BLUETOOTH_CONNECT permission not granted"
            )
            return
        }

        try {
            activeGatt?.readCharacteristic(charInfo.rawCharacteristic)
        } catch (e: Exception) {
            Log.e("BleConnRepo", "Error reading characteristic", e)
        }
    }

    override fun disconnect() {
        closeConnection()
    }

    private fun isBluetoothReady(): Boolean {
        val adapter = bluetoothAdapter.getAdapter()
        return adapter != null && adapter.isEnabled && permissionChecker.hasBluetoothPermissions()
    }

    private fun ProducerScope<BleConnectionEvent>.initiateConnection(
        address: String,
        gattCallback: BluetoothGattCallback
    ) {
        try {
            val adapter = bluetoothAdapter.getAdapter() ?: return
            val remoteDevice = adapter.getRemoteDevice(address)
            activeGatt =
                remoteDevice.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } catch (e: Exception) {
            Log.e("BleConnRepo", "Error connecting to device", e)
            trySend(BleConnectionEvent.Disconnected)
        }
    }

    private fun ProducerScope<BleConnectionEvent>.createGattCallback(address: String): BluetoothGattCallback {
        return object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt?, status: Int, newState: Int) {
                handleConnectionStateChange(gatt, status, newState, address)
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt?, status: Int) {
                handleServicesDiscovered(gatt, status)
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
        }
    }

    private fun ProducerScope<BleConnectionEvent>.handleConnectionStateChange(
        gatt: BluetoothGatt?,
        status: Int,
        newState: Int,
        address: String
    ) {
        Log.d("BleConnRepo", "onConnectionStateChange status: $status, newState: $newState")
        when (newState) {
            BluetoothProfile.STATE_CONNECTED -> {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    Log.d("BleConnRepo", "Connected to GATT server: $address")
                    trySend(
                        BleConnectionEvent.ConnectionStateChanged(
                            connectionState = BleConnectionState.CONNECTED,
                            isConnecting = false
                        )
                    )
                    gatt?.discoverServices()
                } else {
                    Log.e("BleConnRepo", "Connection failed with GATT status: $status")
                    trySend(BleConnectionEvent.Disconnected)
                }
            }

            BluetoothProfile.STATE_DISCONNECTED -> {
                Log.d("BleConnRepo", "Disconnected from GATT server: $address (Status: $status)")
                trySend(BleConnectionEvent.Disconnected)
            }
        }
    }

    private fun ProducerScope<BleConnectionEvent>.handleServicesDiscovered(
        gatt: BluetoothGatt?,
        status: Int
    ) {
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

            trySend(BleConnectionEvent.ServicesDiscovered(serviceList))

            val batteryService = gatt.getService(BleConstants.BATTERY_SERVICE_UUID)
            val batteryChar =
                batteryService?.getCharacteristic(BleConstants.BATTERY_LEVEL_CHAR_UUID)
            if (batteryChar != null) {
                gatt.readCharacteristic(batteryChar)
            }
        }
    }

    private fun ProducerScope<BleConnectionEvent>.handleCharacteristicRead(
        uuidStr: String,
        rawBytes: ByteArray?,
        status: Int
    ) {
        if (status != BluetoothGatt.GATT_SUCCESS) return

        if (uuidStr.equals(BleConstants.BATTERY_LEVEL_CHAR_UUID.toString(), ignoreCase = true)) {
            val level = rawBytes?.getOrNull(0)?.toInt()?.and(UNSIGNED_BYTE_MASK)
            if (level != null) {
                trySend(BleConnectionEvent.BatteryLevelRead(level))
            }
        }

        val formattedValue = if (rawBytes != null && rawBytes.isNotEmpty()) {
            try {
                String(rawBytes, Charsets.UTF_8).trim()
                    .ifEmpty { rawBytes.joinToString(" ") { "%02X".format(it) } }
            } catch (_: Exception) {
                rawBytes.joinToString(" ") { "%02X".format(it) }
            }
        } else {
            "Empty"
        }

        trySend(BleConnectionEvent.CharacteristicRead(uuidStr, formattedValue))
    }

    private fun closeConnection() {
        Log.d("BleConnRepo", "Closing GATT connection")
        try {
            activeGatt?.disconnect()
            activeGatt?.close()
        } catch (e: Exception) {
            Log.e("BleConnRepo", "Error closing GATT connection", e)
        }
        activeGatt = null
    }
}
