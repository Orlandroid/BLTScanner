package com.example.bltscanner.bluetooth

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidBluetoothAdapterProvider @Inject constructor(
    @param:ApplicationContext private val context: Context
) : BluetoothAdapterProvider {
    private val bluetoothManager by lazy {
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    }

    override fun getAdapter(): BluetoothAdapter? = bluetoothManager?.adapter
}
