package com.example.bltscanner.presentation.detail

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.lifecycle.ViewModel
import com.example.bltscanner.bluetooth.BleConstants
import com.example.bltscanner.bluetooth.BleUtils
import com.example.bltscanner.model.BleConnectionState
import com.example.bltscanner.model.GattCharacteristicInfo
import com.example.bltscanner.model.GattServiceInfo
import com.example.bltscanner.utils.hasRequiredBluetoothPermissions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@SuppressLint("MissingPermission")
class DetailViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    private var activeGatt: BluetoothGatt? = null

    fun connect(context: Context, adapter: BluetoothAdapter?, address: String) {
        if (adapter == null || !adapter.isEnabled || _uiState.value.isConnecting) return

        _uiState.update {
            it.copy(
                isConnecting = true,
                connectionState = BleConnectionState.CONNECTING
            )
        }

        val gattCallback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt?, status: Int, newState: Int) {
                Log.d("BLE_GATT", "onConnectionStateChange status: $status, newState: $newState")
                when (newState) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        if (status == BluetoothGatt.GATT_SUCCESS) {
                            Log.d("BLE_GATT", "Connected to GATT server: $address")
                            _uiState.update {
                                it.copy(
                                    connectionState = BleConnectionState.CONNECTED,
                                    isConnecting = false
                                )
                            }
                            gatt?.discoverServices()
                        } else {
                            Log.e("BLE_GATT", "Connection failed with GATT status: $status")
                            disconnectInternal()
                        }
                    }
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        Log.d("BLE_GATT", "Disconnected from GATT server: $address (Status: $status)")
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

                    _uiState.update { it.copy(discoveredServices = serviceList) }

                    val batteryService = gatt.getService(BleConstants.BATTERY_SERVICE_UUID)
                    val batteryChar = batteryService?.getCharacteristic(BleConstants.BATTERY_LEVEL_CHAR_UUID)
                    if (batteryChar != null) {
                        gatt.readCharacteristic(batteryChar)
                    }
                }
            }

            @Deprecated("Used for compatibility across SDK levels")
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
                            _uiState.update { it.copy(batteryLevel = level) }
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

                    _uiState.update { currentState ->
                        val newValues = currentState.readValues.toMutableMap().apply {
                            put(uuidStr, displayValue)
                        }
                        currentState.copy(readValues = newValues)
                    }
                }
            }
        }

        try {
            if (context.hasRequiredBluetoothPermissions()) {
                val remoteDevice = adapter.getRemoteDevice(address)
                val gattInstance = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    remoteDevice.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
                } else {
                    remoteDevice.connectGatt(context, false, gattCallback)
                }
                activeGatt = gattInstance
            }
        } catch (e: Exception) {
            Log.e("BLE_GATT", "Error connecting to device", e)
            disconnectInternal()
        }
    }

    fun readCharacteristic(context: Context, charInfo: GattCharacteristicInfo) {
        try {
            if (context.hasRequiredBluetoothPermissions()) {
                activeGatt?.readCharacteristic(charInfo.rawCharacteristic)
            }
        } catch (e: Exception) {
            Log.e("BLE_GATT", "Error reading characteristic", e)
        }
    }

    fun disconnect(context: Context) {
        try {
            if (context.hasRequiredBluetoothPermissions()) {
                activeGatt?.disconnect()
                activeGatt?.close()
                activeGatt = null
            }
        } catch (e: Exception) {
            Log.e("BLE_GATT", "Error disconnecting", e)
        }
        disconnectInternal()
    }

    private fun disconnectInternal() {
        _uiState.update {
            it.copy(
                connectionState = BleConnectionState.DISCONNECTED,
                isConnecting = false,
                discoveredServices = emptyList()
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            activeGatt?.disconnect()
            activeGatt?.close()
            activeGatt = null
        } catch (_: Exception) {}
    }
}
