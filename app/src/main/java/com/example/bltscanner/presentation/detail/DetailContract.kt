package com.example.bltscanner.presentation.detail

import com.example.bltscanner.model.BleConnectionState
import com.example.bltscanner.model.GattCharacteristicInfo
import com.example.bltscanner.model.GattServiceInfo

data class DetailUiState(
    val connectionState: BleConnectionState = BleConnectionState.DISCONNECTED,
    val batteryLevel: Int? = null,
    val discoveredServices: List<GattServiceInfo> = emptyList(),
    val readValues: Map<String, String> = emptyMap(),
    val isConnecting: Boolean = false
)

sealed interface DetailIntent {
    data class Connect(val address: String) : DetailIntent
    object Disconnect : DetailIntent
    data class ReadCharacteristic(val charInfo: GattCharacteristicInfo) : DetailIntent
}
