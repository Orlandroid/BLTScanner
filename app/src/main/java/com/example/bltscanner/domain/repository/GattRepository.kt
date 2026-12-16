package com.example.bltscanner.domain.repository

import com.example.bltscanner.model.BleConnectionState
import com.example.bltscanner.model.GattCharacteristicInfo
import com.example.bltscanner.model.GattServiceInfo
import kotlinx.coroutines.flow.Flow

sealed interface GattEvent {
    data class ConnectionStateChanged(
        val connectionState: BleConnectionState,
        val isConnecting: Boolean
    ) : GattEvent

    data class ServicesDiscovered(
        val services: List<GattServiceInfo>
    ) : GattEvent

    data class BatteryLevelRead(
        val level: Int
    ) : GattEvent

    data class CharacteristicRead(
        val uuid: String,
        val value: String
    ) : GattEvent

    object Disconnected : GattEvent
}

interface GattRepository {
    fun connect(address: String): Flow<GattEvent>
    fun disconnect()
    fun readCharacteristic(charInfo: GattCharacteristicInfo)
}

