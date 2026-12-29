package com.example.bltscanner.domain.repository

import com.example.bltscanner.model.BleConnectionState
import com.example.bltscanner.model.GattCharacteristicInfo
import com.example.bltscanner.model.GattServiceInfo
import kotlinx.coroutines.flow.Flow

sealed interface BleConnectionEvent {
    data class ConnectionStateChanged(
        val connectionState: BleConnectionState,
        val isConnecting: Boolean
    ) : BleConnectionEvent

    data class ServicesDiscovered(
        val services: List<GattServiceInfo>
    ) : BleConnectionEvent

    data class BatteryLevelRead(
        val level: Int
    ) : BleConnectionEvent

    data class CharacteristicRead(
        val uuid: String,
        val value: String
    ) : BleConnectionEvent

    object Disconnected : BleConnectionEvent
}

interface BleConnectionRepository {
    fun connect(address: String): Flow<BleConnectionEvent>
    fun disconnect()
    fun readCharacteristic(charInfo: GattCharacteristicInfo)
}
