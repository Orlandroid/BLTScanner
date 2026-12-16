package com.example.bltscanner.model

import androidx.annotation.StringRes
import com.example.bltscanner.R

enum class BleConnectionState(
    @param:StringRes val labelResId: Int
) {
    CONNECTING(R.string.connection_state_connecting),
    CONNECTED(R.string.connection_state_connected),
    DISCONNECTED(R.string.connection_state_disconnected)
}


