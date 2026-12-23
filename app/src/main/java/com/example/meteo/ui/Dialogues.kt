@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.meteo.ui

import com.example.meteo.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meteo.UiState
import com.example.meteo.Ville
import com.example.meteo.data.Langue
import com.example.meteo.data.PackIcones
import com.example.meteo.data.Reglages
import com.example.meteo.data.ThemeChoix
import com.example.meteo.data.UniteTemp
import com.example.meteo.data.UnitePression
import com.example.meteo.data.UniteVent
import com.example.meteo.data.WeatherRepository
import kotlinx.coroutines.launch

/** Fenêtre « Choisir une ville » : position, favoris et recherche par nom. */
@Composable
fun DialogueVilles(
    etat: UiState,
    onChoisir: (Ville) -> Unit,
    onPosition: () -> Unit,
    onSupprimer: (Ville) -> Unit,
    onFermer: () -> Unit
) {
    val lg = LocalLangue.current
    var texte by remember { mutableStateOf("") }
    var resultats by remember { mutableStateOf<List<Ville>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    var enCours by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun chercher() {
        if (texte.isBlank()) return
        scope.launch {
            enCours = true
            message = null
            try {
                resultats = WeatherRepository.chercherVilles(texte, lg)
                if (resultats.isEmpty()) message = lg.t(R.string.no_city_found)
            } catch (e: Exception) {
                resultats = emptyList()
                message = lg.t(R.string.search_failed_network)
            }
            enCours = false
        }
    }

    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text(lg.t(R.string.choose_a_city)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = onPosition, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.LocationOn, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(lg.t(R.string.my_location))
                }

                if (etat.favoris.isNotEmpty()) {
                    Text(lg.t(R.string.favorites), fontWeight = FontWeight.Bold)
                    etat.favoris.forEach { v ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onChoisir(v) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(v.nom)
                                if (v.detail.isNotBlank()) {
                                    Text(
                                        v.detail,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = { onSupprimer(v) }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = lg.t(R.string.remove_from_favorites)
                                )
                            }
                        }
                    }
                }

                Text(lg.t(R.string.search_for_a_city), fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = texte,
                    onValueChange = { texte = it },
                    label = { Text(lg.t(R.string.city_name)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { chercher() }),
                    trailingIcon = {
                        IconButton(onClick = { chercher() }) {
                            Icon(Icons.Default.Search, contentDescription = lg.t(R.string.search))
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (enCours) Text(lg.t(R.string.searching))
                message?.let { Text(it) }
                resultats.forEach { v ->
                    Column(
                        Modifier.fillMaxWidth().clickable { onChoisir(v) }.padding(vertical = 6.dp)
                    ) {
                        Text(v.nom)
                        if (v.detail.isNotBlank()) {
                            Text(
                                v.detail,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onFermer) { Text(lg.t(R.string.close)) } }
    )
}

/** Fenêtre « Réglages » : langue, unités, icônes et thème (appliqués immédiatement). */
@Composable
fun DialogueReglages(r: Reglages, onChange: (Reglages) -> Unit, onFermer: () -> Unit) {
    val lg = LocalLangue.current
    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text(lg.t(R.string.settings)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Choix(
                    "Langue / Language / Idioma",
                    Langue.entries.map { it.nom to it },
                    r.langue
                ) { onChange(r.copy(langue = it)) }
                Choix(
                    lg.t(R.string.temperature),
                    listOf("°C" to UniteTemp.C, "°F" to UniteTemp.F),
                    r.uTemp
                ) { onChange(r.copy(uTemp = it)) }
                Choix(
                    lg.t(R.string.wind_speed),
                    listOf("km/h" to UniteVent.KMH, "mph" to UniteVent.MPH),
                    r.uVent
                ) { onChange(r.copy(uVent = it)) }
                Choix(
                    lg.t(R.string.pressure),
                    listOf("hPa" to UnitePression.HPA, "inHg" to UnitePression.INHG),
                    r.uPression
                ) { onChange(r.copy(uPression = it)) }
                Choix(
                    lg.t(R.string.weather_icons),
                    listOf(
                        "Meteocons" to PackIcones.METEOCONS,
                        "Erik Flowers" to PackIcones.ERIK_FLOWERS,
                        lg.t(R.string.realistic) to PackIcones.REALISTE,
                        "Widget" to PackIcones.WIDGET
                    ),
                    r.icones
                ) { onChange(r.copy(icones = it)) }
                Choix(
                    lg.t(R.string.theme),
                    listOf(
                        lg.t(R.string.system) to ThemeChoix.SYSTEME,
                        lg.t(R.string.light) to ThemeChoix.CLAIR,
                        lg.t(R.string.dark) to ThemeChoix.SOMBRE
                    ),
                    r.theme
                ) { onChange(r.copy(theme = it)) }
            }
        },
        confirmButton = { TextButton(onClick = onFermer) { Text("OK") } }
    )
}

/** Une ligne de choix (puces) : titre + options, une seule sélectionnée. */
@Composable
private fun <T> Choix(
    titre: String,
    options: List<Pair<String, T>>,
    selection: T,
    onChoix: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(titre, fontWeight = FontWeight.Bold)
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (nom, valeur) ->
                FilterChip(
                    selected = valeur == selection,
                    onClick = { onChoix(valeur) },
                    label = { Text(nom) }
                )
            }
        }
    }
}
