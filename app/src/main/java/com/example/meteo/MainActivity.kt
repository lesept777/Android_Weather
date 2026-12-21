package com.example.meteo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.meteo.data.ThemeChoix
import com.example.meteo.ui.LocalPackIcones
import com.example.meteo.ui.WeatherScreen

class MainActivity : ComponentActivity() {

    private val vm: WeatherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val etat by vm.state.collectAsStateWithLifecycle()
            val sombre = when (etat.reglages.theme) {
                ThemeChoix.CLAIR -> false
                ThemeChoix.SOMBRE -> true
                ThemeChoix.SYSTEME -> isSystemInDarkTheme()
            }
            MaterialTheme(colorScheme = if (sombre) darkColorScheme() else lightColorScheme()) {
                CompositionLocalProvider(LocalPackIcones provides etat.reglages.icones) {
                    WeatherScreen(vm)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.rafraichirSiBesoin()
    }
}
