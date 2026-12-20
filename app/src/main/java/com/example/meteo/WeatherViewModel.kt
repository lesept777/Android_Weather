package com.example.meteo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.meteo.data.Weather
import com.example.meteo.data.WeatherRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface UiState {
    data object Loading : UiState
    data class Success(val weather: Weather) : UiState
    data class Error(val message: String) : UiState
}

class WeatherViewModel : ViewModel() {

    private val _state = MutableStateFlow<UiState>(UiState.Loading)
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        refresh()
    }

    /** Recharge la météo. Appelée au démarrage et par les boutons « Actualiser ». */
    fun refresh() {
        viewModelScope.launch {
            _state.value = UiState.Loading
            _state.value = try {
                UiState.Success(WeatherRepository.fetch(Ville.LAT, Ville.LON))
            } catch (e: Exception) {
                UiState.Error(e.message ?: "Erreur réseau")
            }
        }
    }
}
