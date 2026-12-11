package com.example.bltscanner.model

import kotlinx.serialization.Serializable

@Serializable
data class BleDeviceItem(
    val name: String,
    val address: String,
    val rssi: Int,
    val lastSeen: Long = System.currentTimeMillis()
)
