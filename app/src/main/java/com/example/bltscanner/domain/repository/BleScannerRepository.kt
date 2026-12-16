package com.example.bltscanner.domain.repository

import com.example.bltscanner.model.BleDeviceItem
import kotlinx.coroutines.flow.Flow

interface BleScannerRepository {
    fun scanBleDevices(): Flow<List<BleDeviceItem>>
}
