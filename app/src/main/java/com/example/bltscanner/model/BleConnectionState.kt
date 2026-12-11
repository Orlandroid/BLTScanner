package com.example.bltscanner.model

enum class BleConnectionState(
    val label: String
) {
    CONNECTING("Connecting"),
    CONNECTED("Connected"),
    DISCONNECTED("Disconnected")
}
