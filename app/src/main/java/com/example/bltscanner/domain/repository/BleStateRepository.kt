package com.example.bltscanner.domain.repository

import kotlinx.coroutines.flow.Flow

interface BleStateRepository {
    val isBluetoothEnabled: Flow<Boolean>
}
