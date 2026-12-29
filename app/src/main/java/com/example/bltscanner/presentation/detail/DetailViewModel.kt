package com.example.bltscanner.presentation.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bltscanner.domain.repository.BleConnectionEvent
import com.example.bltscanner.domain.repository.BleConnectionRepository
import com.example.bltscanner.model.BleConnectionState
import com.example.bltscanner.model.GattCharacteristicInfo
import com.example.bltscanner.model.GattServiceInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DetailUiState(
    val connectionState: BleConnectionState = BleConnectionState.DISCONNECTED,
    val batteryLevel: Int? = null,
    val discoveredServices: List<GattServiceInfo> = emptyList(),
    val readValues: Map<String, String> = emptyMap(),
    val isConnecting: Boolean = false
)

sealed interface DetailIntent {
    data class Connect(val address: String) : DetailIntent
    object Disconnect : DetailIntent
    data class ReadCharacteristic(val charInfo: GattCharacteristicInfo) : DetailIntent
}

@HiltViewModel
class DetailViewModel @Inject constructor(
    private val bleConnectionRepository: BleConnectionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    private var connectionJob: Job? = null

    fun processIntent(intent: DetailIntent) {
        when (intent) {
            is DetailIntent.Connect -> connect(intent.address)
            is DetailIntent.Disconnect -> disconnect()
            is DetailIntent.ReadCharacteristic -> readCharacteristic(intent.charInfo)
        }
    }

    fun connect(address: String) {
        disconnect()

        _uiState.value = DetailUiState(
            connectionState = BleConnectionState.CONNECTING,
            isConnecting = true
        )

        connectionJob = viewModelScope.launch {
            bleConnectionRepository.connect(address).collect { event ->
                _uiState.update { currentState ->
                    when (event) {
                        is BleConnectionEvent.ConnectionStateChanged -> currentState.copy(
                            connectionState = event.connectionState,
                            isConnecting = event.isConnecting
                        )
                        is BleConnectionEvent.ServicesDiscovered -> currentState.copy(
                            discoveredServices = event.services
                        )
                        is BleConnectionEvent.BatteryLevelRead -> currentState.copy(
                            batteryLevel = event.level
                        )
                        is BleConnectionEvent.CharacteristicRead -> currentState.copy(
                            readValues = currentState.readValues + (event.uuid to event.value)
                        )
                        BleConnectionEvent.Disconnected -> currentState.copy(
                            connectionState = BleConnectionState.DISCONNECTED,
                            isConnecting = false,
                            discoveredServices = emptyList()
                        )
                    }
                }
            }
        }
    }

    fun readCharacteristic(charInfo: GattCharacteristicInfo) {
        bleConnectionRepository.readCharacteristic(charInfo)
    }

    fun disconnect() {
        connectionJob?.cancel()
        connectionJob = null
        bleConnectionRepository.disconnect()
        _uiState.update {
            it.copy(
                connectionState = BleConnectionState.DISCONNECTED,
                isConnecting = false,
                discoveredServices = emptyList()
            )
        }
    }

    override fun onCleared() {
        disconnect()
    }
}
