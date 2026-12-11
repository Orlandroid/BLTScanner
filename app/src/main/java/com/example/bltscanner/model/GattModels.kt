package com.example.bltscanner.model

import android.bluetooth.BluetoothGattCharacteristic

data class GattServiceInfo(
    val uuid: String,
    val name: String,
    val characteristics: List<GattCharacteristicInfo>
)

data class GattCharacteristicInfo(
    val uuid: String,
    val name: String,
    val properties: String,
    val canRead: Boolean,
    val rawCharacteristic: BluetoothGattCharacteristic
)
