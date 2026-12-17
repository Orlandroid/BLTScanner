package com.example.bltscanner.data.repository

import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.example.bltscanner.bluetooth.BluetoothAdapterProvider
import com.example.bltscanner.domain.repository.BluetoothStateRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidBluetoothStateRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val bluetoothAdapterProvider: BluetoothAdapterProvider
) : BluetoothStateRepository {


    override val isBluetoothEnabled: Flow<Boolean> = callbackFlow {
        val adapter = bluetoothAdapterProvider.getAdapter()

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                    val enabled = adapter?.isEnabled == true
                    trySend(enabled)
                }
            }
        }

        trySend(adapter?.isEnabled == true)

        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)

        awaitClose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
    }
}

