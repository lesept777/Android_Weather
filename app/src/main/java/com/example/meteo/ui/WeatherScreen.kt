package com.example.meteo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meteo.UiState
import com.example.meteo.Ville
import com.example.meteo.WeatherViewModel
import com.example.meteo.data.Weather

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
            modifier = Modifier.padding(padding).fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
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
    Text(w.icone, fontSize = 96.sp)
    Text("%.1f °C".format(w.temperature), fontSize = 48.sp)

    Card(modifier = Modifier.fillMaxWidth().padding(top = 24.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Pression : %.0f hPa".format(w.pressionHpa), fontSize = 20.sp)
            Text("Risque de pluie : ${w.pluiePct} %", fontSize = 20.sp)
        }
    }
}
