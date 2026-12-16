package com.example.bltscanner.presentation.scanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bltscanner.domain.repository.BleScannerRepository
import com.example.bltscanner.domain.repository.BluetoothStateRepository
import com.example.bltscanner.model.BleDeviceItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ScannerUiState(
    val isScanning: Boolean = false,
    val isBluetoothEnabled: Boolean = true,
    val hasPermissions: Boolean = false,
    val discoveredDevices: List<BleDeviceItem> = emptyList()
)

sealed interface ScannerIntent {
    data class PermissionsChanged(val granted: Boolean) : ScannerIntent
    object ToggleScan : ScannerIntent
}

@HiltViewModel
class ScannerViewModel @Inject constructor(
    private val scannerRepository: BleScannerRepository,
    private val bluetoothStateRepository: BluetoothStateRepository
) : ViewModel() {

    private val _isScanning = MutableStateFlow(false)
    private val _hasPermissions = MutableStateFlow(false)
    private val _discoveredDevices = MutableStateFlow<List<BleDeviceItem>>(emptyList())

    private var scanJob: Job? = null

    val uiState: StateFlow<ScannerUiState> = combine(
        _isScanning,
        bluetoothStateRepository.isBluetoothEnabled.onEach { isEnabled ->
            if (!isEnabled) stopScan()
        },
        _hasPermissions,
        _discoveredDevices
    ) { isScanning, isBluetoothEnabled, hasPermissions, discoveredDevices ->
        ScannerUiState(
            isScanning = isScanning && isBluetoothEnabled && hasPermissions,
            isBluetoothEnabled = isBluetoothEnabled,
            hasPermissions = hasPermissions,
            discoveredDevices = discoveredDevices
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ScannerUiState()
    )

    fun processIntent(intent: ScannerIntent) {
        when (intent) {
            is ScannerIntent.PermissionsChanged -> {
                _hasPermissions.value = intent.granted
                if (!intent.granted) stopScan()
            }
            is ScannerIntent.ToggleScan -> {
                if (_isScanning.value) {
                    stopScan()
                } else {
                    startScan()
                }
            }
        }
    }

    fun startScan() {
        if (!_hasPermissions.value || !uiState.value.isBluetoothEnabled || _isScanning.value) return

        _isScanning.value = true

        scanJob = viewModelScope.launch {
            scannerRepository.scanBleDevices().collect { devices ->
                _discoveredDevices.value = devices
            }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        _isScanning.value = false
    }
}



