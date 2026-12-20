package com.example.meteo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meteo.UiState
import com.example.meteo.Ville
import com.example.meteo.WeatherViewModel
import com.example.meteo.data.Weather
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Écran principal : barre du haut (avec menu) + contenu météo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(vm: WeatherViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var menuOuvert by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(Ville.NOM) },
                actions = {
                    // Bouton d'actualisation
                    IconButton(onClick = { vm.refresh() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualiser")
                    }
                    // Menu « trois points » : ajoute tes entrées ici
                    IconButton(onClick = { menuOuvert = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Menu")
                    }
                    DropdownMenu(expanded = menuOuvert, onDismissRequest = { menuOuvert = false }) {
                        DropdownMenuItem(
                            text = { Text("Actualiser") },
                            onClick = { menuOuvert = false; vm.refresh() }
                        )
                        DropdownMenuItem(
                            text = { Text("À propos") },
                            onClick = { menuOuvert = false /* TODO : ton action */ }
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (state is UiState.Success) Arrangement.Top else Arrangement.Center
        ) {
            when (val s = state) {
                UiState.Loading -> CircularProgressIndicator()
                is UiState.Error -> {
                    Text("Erreur : ${s.message}")
                    Button(onClick = { vm.refresh() }) { Text("Réessayer") }
                }
                is UiState.Success -> WeatherContent(s.weather)
            }
        }
    }
}

/** Contenu affiché quand la météo est chargée : ajoute tes nouveaux affichages ici. */
@Composable
fun WeatherContent(w: Weather) {
    DateHeure()

    // Icône (grande) + températures
    Text(w.icone, fontSize = 140.sp)
    Text(w.libelle, fontSize = 20.sp)
    Text("%.1f °C".format(w.temperature), fontSize = 48.sp, fontWeight = FontWeight.Bold)
    Text("Ressentie %.1f °C".format(w.ressentie), fontSize = 20.sp)

    // Bloc 1 : conditions actuelles
    Card(modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Maintenant", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Ligne("Humidité", "${w.humiditePct} %")
            Ligne("Risque de pluie", "${w.pluiePct} %")
            Ligne("Pression", "%.0f hPa".format(w.pressionHpa))
            Ligne("Vent", "%.0f km/h".format(w.ventKmh))
            Ligne("Direction du vent", "${w.ventDirection} (${w.ventDegres}°)")
        }
    }

    // Bloc 2 : prévision du lendemain
    Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Demain", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Ligne("Météo", "${w.demain.icone} ${w.demain.libelle}")
            Ligne("Température min", "%.1f °C".format(w.demain.tMin))
            Ligne("Température max", "%.1f °C".format(w.demain.tMax))
            Ligne("Risque de pluie", "${w.demain.pluiePct} %")
        }
    }
}

/** Une ligne « libellé ........ valeur » réutilisable dans les blocs. */
@Composable
fun Ligne(libelle: String, valeur: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(libelle, fontSize = 18.sp)
        Text(valeur, fontSize = 18.sp, fontWeight = FontWeight.Medium)
    }
}

/** Date et heure du téléphone, mises à jour toutes les 10 secondes. */
@Composable
fun DateHeure() {
    var maintenant by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            maintenant = LocalDateTime.now()
            delay(10_000)
        }
    }
    val dateFmt = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH)
    val heureFmt = DateTimeFormatter.ofPattern("HH:mm")
    Text(
        maintenant.format(dateFmt).replaceFirstChar { it.uppercase() },
        fontSize = 18.sp
    )
    Text(maintenant.format(heureFmt), fontSize = 28.sp, fontWeight = FontWeight.Medium)
}
