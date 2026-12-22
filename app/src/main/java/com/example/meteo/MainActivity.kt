package com.example.meteo

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.meteo.data.ThemeChoix
import com.example.meteo.ui.LocalLangue
import com.example.meteo.ui.LocalPackIcones
import com.example.meteo.ui.SplashSkyPulse
import com.example.meteo.ui.WeatherScreen
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val vm: WeatherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Splash système : sur Android 8-11 la fenêtre de démarrage montre déjà l'image SkyPulse ;
        // l'image plein écran prend ensuite le relais dans setContent.
        installSplashScreen()
        super.onCreate(savedInstanceState)

        setContent {
            val etat by vm.state.collectAsStateWithLifecycle()
            val sombre = when (etat.reglages.theme) {
                ThemeChoix.CLAIR -> false
                ThemeChoix.SOMBRE -> true
                ThemeChoix.SYSTEME -> isSystemInDarkTheme()
            }
            MaterialTheme(colorScheme = if (sombre) darkColorScheme() else lightColorScheme()) {
                CompositionLocalProvider(
                    LocalPackIcones provides etat.reglages.icones,
                    LocalLangue provides etat.reglages.langue
                ) {
                    // Splash SkyPulse : affiché à CHAQUE lancement, 1 s au minimum, puis dès que la météo
                    // (enregistrée ou fraîchement chargée) ou une erreur est disponible ; 10 s au maximum.
                    val debut = remember { SystemClock.elapsedRealtime() }
                    var splash by remember { mutableStateOf(true) }
                    val pret = etat.weather != null || etat.erreur != null
                    LaunchedEffect(pret) {
                        if (pret && splash) {
                            delay(maxOf(0L, 1_000L - (SystemClock.elapsedRealtime() - debut)))
                            splash = false
                        }
                    }
                    LaunchedEffect(Unit) {
                        delay(10_000L)
                        splash = false
                    }

                    Box(Modifier.fillMaxSize()) {
                        WeatherScreen(vm)
                        AnimatedVisibility(visible = splash, exit = fadeOut(tween(400))) {
                            SplashSkyPulse()
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.rafraichirSiBesoin()
    }
}
