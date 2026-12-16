package com.example.bltscanner.bluetooth

import android.bluetooth.BluetoothAdapter

interface BluetoothAdapterProvider {
    fun getAdapter(): BluetoothAdapter?
}
