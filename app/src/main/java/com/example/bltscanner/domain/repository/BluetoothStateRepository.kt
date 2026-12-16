package com.example.bltscanner.domain.repository

import kotlinx.coroutines.flow.Flow

interface BluetoothStateRepository {
    val isBluetoothEnabled: Flow<Boolean>
}
