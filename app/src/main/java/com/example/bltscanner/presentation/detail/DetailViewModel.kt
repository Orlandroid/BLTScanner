package com.example.bltscanner.presentation.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bltscanner.domain.repository.GattEvent
import com.example.bltscanner.domain.repository.GattRepository
import com.example.bltscanner.model.BleConnectionState
import com.example.bltscanner.model.GattCharacteristicInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DetailViewModel @Inject constructor(
    private val gattRepository: GattRepository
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
            gattRepository.connect(address).collect { event ->
                _uiState.update { currentState ->
                    when (event) {
                        is GattEvent.ConnectionStateChanged -> currentState.copy(
                            connectionState = event.connectionState,
                            isConnecting = event.isConnecting
                        )
                        is GattEvent.ServicesDiscovered -> currentState.copy(
                            discoveredServices = event.services
                        )
                        is GattEvent.BatteryLevelRead -> currentState.copy(
                            batteryLevel = event.level
                        )
                        is GattEvent.CharacteristicRead -> currentState.copy(
                            readValues = currentState.readValues + (event.uuid to event.value)
                        )
                        GattEvent.Disconnected -> currentState.copy(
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
        gattRepository.readCharacteristic(charInfo)
    }

    fun disconnect() {
        connectionJob?.cancel()
        connectionJob = null
        gattRepository.disconnect()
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

