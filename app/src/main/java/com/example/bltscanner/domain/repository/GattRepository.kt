package com.example.bltscanner.domain.repository

import com.example.bltscanner.model.BleConnectionState
import com.example.bltscanner.model.GattCharacteristicInfo
import com.example.bltscanner.model.GattServiceInfo
import kotlinx.coroutines.flow.StateFlow

data class GattState(
    val connectionState: BleConnectionState = BleConnectionState.DISCONNECTED,
    val isConnecting: Boolean = false,
    val discoveredServices: List<GattServiceInfo> = emptyList(),
    val batteryLevel: Int? = null,
    val readValues: Map<String, String> = emptyMap()
)

interface GattRepository {
    val gattState: StateFlow<GattState>
    fun connect(address: String)
    fun disconnect()
    fun readCharacteristic(charInfo: GattCharacteristicInfo)
}
