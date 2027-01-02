package com.example.meteo

import android.os.Bundle
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.meteo.ui.ClimatScreen
import com.example.meteo.ui.ProjectionsScreen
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.res.painterResource
import com.example.meteo.R
import androidx.compose.ui.graphics.Color
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.meteo.data.ThemeChoix
import com.example.meteo.ui.LocalLangue
import com.example.meteo.ui.LocalPackIcones
import com.example.meteo.ui.SplashGeomia
import com.example.meteo.ui.WeatherScreen
import kotlinx.coroutines.delay

private val Sombre = darkColorScheme(
    primary = Color(0xFF69B9E9),
    onPrimary = Color(0xFF101923),
    secondaryContainer = Color(0xFF24577A),
    background = Color(0xFF101923),
    surface = Color(0xFF101923),
    surfaceContainer = Color(0xFF162230),
    surfaceContainerHighest = Color(0xD01C2938),
    onSurface = Color(0xFFEAF1F8),
    onBackground = Color(0xFFEAF1F8),
    onSurfaceVariant = Color(0xFFD6DFE8),
)
private val Clair = lightColorScheme(
    primary = Color(0xFF1F6FA8),
    secondaryContainer = Color(0xFFDCEEFF),
    background = Color(0xFFF2F6FA),
    surface = Color(0xFFF2F6FA),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xD8FFFFFF),
    onSurface = Color(0xFF173B60),
    onBackground = Color(0xFF173B60),
    onSurfaceVariant = Color(0xFF566B80),
)

@OptIn(ExperimentalLayoutApi::class)
class MainActivity : ComponentActivity() {

    private val vm: WeatherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Splash système (fond bleu, très bref) ; l'image GEOMIA prend le relais dans setContent.
        if (android.os.Build.VERSION.SDK_INT >= 31) installSplashScreen()
        super.onCreate(savedInstanceState)
        com.example.meteo.data.Textes.init(this)

        setContent {
            val etat by vm.state.collectAsStateWithLifecycle()
            val sombre = when (etat.reglages.theme) {
                ThemeChoix.CLAIR -> false
                ThemeChoix.SOMBRE -> true
                ThemeChoix.SYSTEME -> isSystemInDarkTheme()
            }
            MaterialTheme(colorScheme = if (sombre) Sombre else Clair,
                shapes = androidx.compose.material3.Shapes(medium = androidx.compose.foundation.shape.RoundedCornerShape(18.dp))) {
                CompositionLocalProvider(
                    LocalPackIcones provides etat.reglages.icones,
                    LocalLangue provides etat.reglages.langue,
                    com.example.meteo.ui.LocalUnites provides com.example.meteo.ui.Unites(etat.reglages.uTemp == com.example.meteo.data.UniteTemp.F),
                    LocalTextStyle provides LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                    com.example.meteo.ui.LocalStyleBlocs provides when {
                        sombre -> 0
                        etat.reglages.theme == ThemeChoix.CLAIR -> 1
                        else -> 2
                    }
                ) {
                    // Splash à chaque lancement, jusqu'à l'écran météo : 1,2 s au minimum, 10 s au maximum.
                    val debut = remember { SystemClock.elapsedRealtime() }
                    var splash by rememberSaveable { mutableStateOf(true) }
                    val pret = etat.weather != null || etat.erreur != null
                    LaunchedEffect(pret) {
                        if (pret && splash) {
                            delay(maxOf(0L, 1_200L - (SystemClock.elapsedRealtime() - debut)))
                            splash = false
                        }
                    }
                    LaunchedEffect(Unit) {
                        delay(10_000L)
                        splash = false
                    }

                    Box(Modifier.fillMaxSize()) {
                        var onglet by rememberSaveable { mutableIntStateOf(0) }
                        LaunchedEffect(etat.ville.cle) {
                            com.example.meteo.climate.ClimatStore.charger(applicationContext, etat.ville)
                        }
                        LaunchedEffect(etat.ville.cle) {
                            com.example.meteo.ui.DecodeurStore.actualiser(applicationContext, etat.ville)
                        }
                        com.example.meteo.ui.Fond(etat.ville, etat.weather?.codeMeteo ?: 0, onglet >= 1)
                        Scaffold(containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground, bottomBar = {
                            NavigationBar {
                                NavigationBarItem(
                                    selected = onglet == 0, onClick = { onglet = 0 },
                                    icon = { Icon(painterResource(R.drawable.ic_nav_meteo), null) },
                                    label = { Text(etat.reglages.langue.t(R.string.climat_onglet_meteo)) }
                                )
                                NavigationBarItem(
                                    selected = onglet == 1, onClick = { onglet = 1 },
                                    icon = { Icon(painterResource(R.drawable.ic_nav_climat), null) },
                                    label = { Text(etat.reglages.langue.t(R.string.climat_onglet_climat)) }
                                )
                                NavigationBarItem(
                                    selected = onglet == 2, onClick = { onglet = 2 },
                                    icon = { Icon(painterResource(R.drawable.ic_nav_2050), null) },
                                    label = { Text(etat.reglages.langue.t(R.string.p_onglet)) }
                                )
                            }
                        }) { marges ->
                            Box(Modifier.fillMaxSize().padding(marges).consumeWindowInsets(marges).pointerInput(Unit) {
                                var trajet = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { trajet = 0f },
                                    onDragEnd = {
                                        if (trajet < -80.dp.toPx()) onglet = (onglet + 1).coerceAtMost(2)
                                        else if (trajet > 80.dp.toPx()) onglet = (onglet - 1).coerceAtLeast(0)
                                    }
                                ) { _, dx -> trajet += dx }
                            }) {
                                if (onglet == 0) WeatherScreen(vm)
                                else if (onglet == 1) ClimatScreen(etat.ville, etat.reglages, etat.weather?.fuseau ?: "")
                                else ProjectionsScreen(etat.ville, etat.reglages, etat.weather?.fuseau ?: "")
                            }
                        }
                        AnimatedVisibility(visible = splash, exit = fadeOut(tween(400))) {
                            SplashGeomia()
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
