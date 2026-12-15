package com.example.bltscanner.presentation.scanner

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bltscanner.bluetooth.scanBleDevices
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds


@HiltViewModel
class ScannerViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(ScannerUiState())
    val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

    private var scanJob: Job? = null
    private var cleanupJob: Job? = null

    fun processIntent(intent: ScannerIntent, adapter: BluetoothAdapter? = null) {
        when (intent) {
            is ScannerIntent.PermissionsChanged -> {
                _uiState.update { it.copy(hasPermissions = intent.granted) }
                if (!intent.granted) stopScan()
            }
            is ScannerIntent.BluetoothStateChanged -> {
                _uiState.update { it.copy(isBluetoothEnabled = intent.enabled) }
                if (!intent.enabled) stopScan()
            }
            is ScannerIntent.ToggleScan -> {
                if (_uiState.value.isScanning) {
                    stopScan()
                } else {
                    startScan(adapter)
                }
            }
        }
    }

    fun startScan(bluetoothAdapter: BluetoothAdapter?) {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled || !_uiState.value.hasPermissions) return
        if (_uiState.value.isScanning) return

        _uiState.update { it.copy(isScanning = true) }

        scanJob = viewModelScope.launch {
            bluetoothAdapter.scanBleDevices().collect { newItem ->
                _uiState.update { currentState ->
                    val currentList = currentState.discoveredDevices
                    val index = currentList.indexOfFirst { it.address == newItem.address }
                    val updatedList = if (index >= 0) {
                        currentList.toMutableList().apply { set(index, newItem) }
                    } else {
                        currentList + newItem
                    }
                    currentState.copy(discoveredDevices = updatedList)
                }
            }
        }

        cleanupJob = viewModelScope.launch {
            while (isActive) {
                delay(2000L.milliseconds)
                val now = System.currentTimeMillis()
                _uiState.update { currentState ->
                    val filtered = currentState.discoveredDevices.filter { (now - it.lastSeen) <= 10000L }
                    currentState.copy(discoveredDevices = filtered)
                }
            }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        cleanupJob?.cancel()
        cleanupJob = null
        _uiState.update { it.copy(isScanning = false) }
    }
}
