package com.example.bltscanner.data.repository

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.util.Log
import com.example.bltscanner.bluetooth.BleConstants
import com.example.bltscanner.bluetooth.BleUtils
import com.example.bltscanner.domain.repository.GattRepository
import com.example.bltscanner.domain.repository.GattState
import com.example.bltscanner.model.BleConnectionState
import com.example.bltscanner.model.GattCharacteristicInfo
import com.example.bltscanner.model.GattServiceInfo
import com.example.bltscanner.utils.PermissionChecker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@SuppressLint("MissingPermission")
@Singleton
class AndroidGattRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val permissionChecker: PermissionChecker
) : GattRepository {

    private val _gattState = MutableStateFlow(GattState())
    override val gattState: StateFlow<GattState> = _gattState.asStateFlow()

    private var activeGatt: BluetoothGatt? = null

    private val bluetoothManager by lazy {
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    }
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    override fun connect(address: String) {
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled || _gattState.value.isConnecting) return

        if (!permissionChecker.hasBluetoothPermissions()) {
            Log.w("GattRepo", "Cannot connect: BLUETOOTH_CONNECT permission not granted")
            return
        }

        _gattState.update {
            it.copy(
                isConnecting = true,
                connectionState = BleConnectionState.CONNECTING
            )
        }

        val gattCallback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt?, status: Int, newState: Int) {
                Log.d("GattRepo", "onConnectionStateChange status: $status, newState: $newState")
                when (newState) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        if (status == BluetoothGatt.GATT_SUCCESS) {
                            Log.d("GattRepo", "Connected to GATT server: $address")
                            _gattState.update {
                                it.copy(
                                    connectionState = BleConnectionState.CONNECTED,
                                    isConnecting = false
                                )
                            }
                            gatt?.discoverServices()
                        } else {
                            Log.e("GattRepo", "Connection failed with GATT status: $status")
                            disconnectInternal()
                        }
                    }
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        Log.d("GattRepo", "Disconnected from GATT server: $address (Status: $status)")
                        disconnectInternal()
                    }
                }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt?, status: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS && gatt != null) {
                    val serviceList = gatt.services.map { service ->
                        val charList = service.characteristics.map { char ->
                            val canRead = (char.properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0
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

                    _gattState.update { it.copy(discoveredServices = serviceList) }

                    val batteryService = gatt.getService(BleConstants.BATTERY_SERVICE_UUID)
                    val batteryChar = batteryService?.getCharacteristic(BleConstants.BATTERY_LEVEL_CHAR_UUID)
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
                if (status == BluetoothGatt.GATT_SUCCESS && characteristic != null) {
                    @Suppress("DEPRECATION")
                    val rawBytes = characteristic.value
                    val uuidStr = characteristic.uuid.toString()

                    if (characteristic.uuid == BleConstants.BATTERY_LEVEL_CHAR_UUID) {
                        val level = rawBytes?.getOrNull(0)?.toInt()?.and(0xFF)
                        if (level != null) {
                            _gattState.update { it.copy(batteryLevel = level) }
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

                    _gattState.update { currentState ->
                        val newValues = currentState.readValues.toMutableMap().apply {
                            put(uuidStr, displayValue)
                        }
                        currentState.copy(readValues = newValues)
                    }
                }
            }
        }

        try {
            val remoteDevice = adapter.getRemoteDevice(address)
            val gattInstance = remoteDevice.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
            activeGatt = gattInstance
        } catch (e: Exception) {
            Log.e("GattRepo", "Error connecting to device", e)
            disconnectInternal()
        }
    }

    override fun readCharacteristic(charInfo: GattCharacteristicInfo) {
        if (!permissionChecker.hasBluetoothPermissions()) {
            Log.w("GattRepo", "Cannot read characteristic: BLUETOOTH_CONNECT permission not granted")
            return
        }

        try {
            activeGatt?.readCharacteristic(charInfo.rawCharacteristic)
        } catch (e: Exception) {
            Log.e("GattRepo", "Error reading characteristic", e)
        }
    }

    override fun disconnect() {
        if (!permissionChecker.hasBluetoothPermissions()) {
            disconnectInternal()
            return
        }

        try {
            activeGatt?.disconnect()
            activeGatt?.close()
            activeGatt = null
        } catch (e: Exception) {
            Log.e("GattRepo", "Error disconnecting", e)
        }
        disconnectInternal()
    }

    private fun disconnectInternal() {
        _gattState.update {
            it.copy(
                connectionState = BleConnectionState.DISCONNECTED,
                isConnecting = false,
                discoveredServices = emptyList()
            )
        }
    }
}
