package com.example.bltscanner.presentation.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bltscanner.domain.repository.GattRepository
import com.example.bltscanner.model.GattCharacteristicInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class DetailViewModel @Inject constructor(
    private val gattRepository: GattRepository
) : ViewModel() {

    val uiState: StateFlow<DetailUiState> = gattRepository.gattState.map { state ->
        DetailUiState(
            connectionState = state.connectionState,
            batteryLevel = state.batteryLevel,
            discoveredServices = state.discoveredServices,
            readValues = state.readValues,
            isConnecting = state.isConnecting
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DetailUiState()
    )

    fun processIntent(intent: DetailIntent) {
        when (intent) {
            is DetailIntent.Connect -> connect(intent.address)
            is DetailIntent.Disconnect -> disconnect()
            is DetailIntent.ReadCharacteristic -> readCharacteristic(intent.charInfo)
        }
    }

    fun connect(address: String) {
        gattRepository.connect(address)
    }

    fun readCharacteristic(charInfo: GattCharacteristicInfo) {
        gattRepository.readCharacteristic(charInfo)
    }

    fun disconnect() {
        gattRepository.disconnect()
    }

    override fun onCleared() {
        gattRepository.disconnect()
    }
}
