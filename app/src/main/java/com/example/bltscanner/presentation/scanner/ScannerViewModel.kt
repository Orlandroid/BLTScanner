package com.example.bltscanner.presentation.scanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bltscanner.domain.repository.BleScannerRepository
import com.example.bltscanner.model.BleDeviceItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
    data class BluetoothStateChanged(val enabled: Boolean) : ScannerIntent
    object ToggleScan : ScannerIntent
}

@HiltViewModel
class ScannerViewModel @Inject constructor(
    private val scannerRepository: BleScannerRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ScannerUiState())
    val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

    private var scanJob: Job? = null

    fun processIntent(intent: ScannerIntent) {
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
                    startScan()
                }
            }
        }
    }

    fun startScan() {
        if (!_uiState.value.hasPermissions || !_uiState.value.isBluetoothEnabled || _uiState.value.isScanning) return

        _uiState.update { it.copy(isScanning = true) }

        scanJob = viewModelScope.launch {
            scannerRepository.scanBleDevices().collect { devices ->
                _uiState.update { it.copy(discoveredDevices = devices) }
            }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        _uiState.update { it.copy(isScanning = false) }
    }
}

