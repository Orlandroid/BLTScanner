package com.example.bltscanner.presentation.scanner

import com.example.bltscanner.model.BleDeviceItem

data class ScannerUiState(
    val isScanning: Boolean = false,
    val isBluetoothEnabled: Boolean = true,
    val hasPermissions: Boolean = false,
    val discoveredDevices: List<BleDeviceItem> = emptyList()
)

sealed interface ScannerIntent {
    data class PermissionsChanged(val granted: Boolean) : ScannerIntent
    data class BluetoothStateChanged(val enabled: Boolean) : ScannerIntent
    object ToggleScan : ScannerIntent
}
