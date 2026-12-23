@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.meteo.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.meteo.UiState
import com.example.meteo.WeatherViewModel
import com.example.meteo.data.DayPoint
import com.example.meteo.data.Langue
import com.example.meteo.data.Weather
import com.example.meteo.data.directionVent
import com.example.meteo.data.libelleAqi
import com.example.meteo.data.libelleMeteo
import com.example.meteo.data.niveauUv
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val FORMAT_HEURE: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** Écran principal : barre du haut (favori, villes, menu) + contenu météo à tirer pour actualiser. */
@Composable
fun WeatherScreen(vm: WeatherViewModel) {
    val etat by vm.state.collectAsStateWithLifecycle()
    val lg = LocalLangue.current
    val contexte = LocalContext.current

    var menuOuvert by remember { mutableStateOf(false) }
    var dialogVilles by remember { mutableStateOf(false) }
    var dialogReglages by remember { mutableStateOf(false) }
    var dialogApropos by remember { mutableStateOf(false) }

    val lanceurPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { accordee ->
        if (accordee) {
            vm.utiliserPosition()
        } else {
            vm.signaler(lg.t("Permission de localisation refusée.", "Location permission denied."))
        }
    }
    val demanderPosition = {
        if (contexte.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            vm.utiliserPosition()
        } else {
            lanceurPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(etat.ville.nom, maxLines = 1) },
                actions = {
                    // Ajouter / retirer la ville des favoris
                    IconButton(onClick = { vm.basculerFavori() }) {
                        Icon(
                            if (etat.estFavori) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = lg.t("Favori", "Favorite")
                        )
                    }
                    // Choisir une autre ville
                    IconButton(onClick = { dialogVilles = true }) {
                        Icon(Icons.Default.LocationOn, contentDescription = lg.t("Villes", "Cities"))
                    }
                    // Menu « trois points » : ajoute tes entrées ici
                    IconButton(onClick = { menuOuvert = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Menu")
                    }
                    DropdownMenu(expanded = menuOuvert, onDismissRequest = { menuOuvert = false }) {
                        DropdownMenuItem(
                            text = { Text(lg.t("Actualiser", "Refresh")) },
                            onClick = { menuOuvert = false; vm.refresh() }
                        )
                        DropdownMenuItem(
                            text = { Text(lg.t("Ma position", "My location")) },
                            onClick = { menuOuvert = false; demanderPosition() }
                        )
                        DropdownMenuItem(
                            text = { Text(lg.t("Réglages", "Settings")) },
                            onClick = { menuOuvert = false; dialogReglages = true }
                        )
                        // Bascule rapide de langue : affiche l'autre langue
                        DropdownMenuItem(
                            text = { Text(if (lg == Langue.FR) "English" else "Français") },
                            onClick = {
                                menuOuvert = false
                                vm.changerReglages(
                                    etat.reglages.copy(langue = if (lg == Langue.FR) Langue.EN else Langue.FR)
                                )
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(lg.t("À propos", "About")) },
                            onClick = { menuOuvert = false; dialogApropos = true }
                        )
                    }
                }
            )
        }
    ) { padding ->
        val w = etat.weather
        val erreur = etat.erreur

        PullToRefreshBox(
            isRefreshing = etat.chargement,
            onRefresh = { vm.refresh() },
            modifier = Modifier.padding(padding).fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (w != null) Arrangement.Top else Arrangement.Center
            ) {
                if (w != null) {
                    if (erreur != null) Bandeau(erreur) { vm.effacerErreur() }
                    WeatherContent(w, etat)
                } else if (etat.chargement) {
                    CircularProgressIndicator()
                    Text(
                        lg.t("Chargement…", "Loading…"),
                        fontSize = 18.sp,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                } else {
                    Text(erreur ?: lg.t("Aucune donnée", "No data"), fontSize = 16.sp)
                    Button(onClick = { vm.refresh() }) { Text(lg.t("Réessayer", "Retry")) }
                }
            }
        }
    }

    if (dialogVilles) {
        DialogueVilles(
            etat = etat,
            onChoisir = { vm.choisirVille(it); dialogVilles = false },
            onPosition = { dialogVilles = false; demanderPosition() },
            onSupprimer = { vm.supprimerFavori(it) },
            onFermer = { dialogVilles = false }
        )
    }
    if (dialogReglages) {
        DialogueReglages(
            r = etat.reglages,
            onChange = { vm.changerReglages(it) },
            onFermer = { dialogReglages = false }
        )
    }
    if (dialogApropos) {
        AlertDialog(
            onDismissRequest = { dialogApropos = false },
            title = { Text(lg.t("À propos", "About")) },
            text = {
                Text(
                    "SkyPulse 2.4 — by Lesept\n\n" +
                        lg.t(
                            "Données : Open-Meteo.com (météo, qualité de l'air, recherche de villes).",
                            "Data: Open-Meteo.com (weather, air quality, city search)."
                        ) + "\n\n" +
                        lg.t("Icônes : ", "Icons: ") +
                        "Meteocons © Bas Milius (MIT) ; Weather Icons © Erik Flowers (SIL OFL 1.1) ; " +
                        lg.t("jeux « réaliste » et « widget » : ", "\"Realistic\" and \"Widget\" sets: ") +
                        "macrovector (Magnific/Freepik)."
                )
            },
            confirmButton = { TextButton(onClick = { dialogApropos = false }) { Text("OK") } }
        )
    }
}

/** Bandeau d'erreur (toucher pour le masquer). */
@Composable
fun Bandeau(message: String, onMasquer: () -> Unit) {
    val lg = LocalLangue.current
    Card(
        onClick = onMasquer,
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Text(
            message + lg.t(" (toucher pour masquer)", " (tap to dismiss)"),
            modifier = Modifier.padding(12.dp),
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onErrorContainer
        )
    }
}

/** Contenu affiché quand la météo est chargée : ajoute tes nouveaux affichages ici. */
@Composable
fun WeatherContent(w: Weather, etat: UiState) {
    val r = etat.reglages
    val lg = LocalLangue.current

    DateHeure()
    if (etat.majMillis > 0) {
        val maj = Instant.ofEpochMilli(etat.majMillis)
            .atZone(ZoneId.systemDefault())
            .format(FORMAT_HEURE)
        Text(
            lg.t("Mis à jour à $maj", "Updated at $maj"),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    // Icône (grande) + températures
    IconeMeteo(w.codeMeteo, w.estJour, 140.dp)
    Text(libelleMeteo(w.codeMeteo, lg), fontSize = 20.sp)
    Text(r.tempTxt(w.temperature), fontSize = 48.sp, fontWeight = FontWeight.Bold)
    Text(lg.t("Ressentie ", "Feels like ") + r.tempTxt(w.ressentie), fontSize = 20.sp)

    // Bloc 1 : conditions actuelles
    Card(modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(lg.t("Maintenant", "Now"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Ligne(lg.t("Humidité", "Humidity"), "${w.humiditePct} %")
            Ligne(lg.t("Risque de pluie", "Chance of rain"), "${w.pluiePct} %")
            Ligne(lg.t("Pression", "Pressure"), r.pressionTxt(w.pressionHpa))
            Ligne(lg.t("Vent", "Wind"), r.ventTxt(w.ventKmh))
            Ligne(lg.t("Direction du vent", "Wind direction"), "${directionVent(w.ventDegres, lg)} (${w.ventDegres}°)")
        }
    }

    // Bloc 2 : prochaines 24 heures (défile horizontalement)
    if (w.heures.isNotEmpty()) {
        Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(lg.t("Prochaines 24 heures", "Next 24 hours"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    items(w.heures) { h ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(h.heure, fontSize = 13.sp)
                            IconeMeteo(h.codeMeteo, h.estJour, 32.dp)
                            Text(r.tempTxt(h.temperature, 0), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("${h.pluiePct} %", fontSize = 12.sp, color = CouleurPluie)
                        }
                    }
                }
            }
        }
    }

    // Bloc 3 : soleil, UV, qualité de l'air
    Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(lg.t("Soleil et air", "Sun and air"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Ligne(lg.t("Lever du soleil", "Sunrise"), w.lever)
            Ligne(lg.t("Coucher du soleil", "Sunset"), w.coucher)
            Ligne(lg.t("Indice UV max", "Max UV index"), "%.0f (%s)".format(w.uvMax, niveauUv(w.uvMax, lg)))
            val aqi = w.aqi
            if (aqi != null) Ligne(lg.t("Qualité de l'air", "Air quality"), "$aqi (${libelleAqi(aqi, lg)})")
        }
    }

    // Bloc 4 : prévision du lendemain
    Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(lg.t("Demain", "Tomorrow"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(lg.t("Météo", "Weather"), fontSize = 18.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconeMeteo(w.demain.codeMeteo, true, 32.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(libelleMeteo(w.demain.codeMeteo, lg), fontSize = 18.sp, fontWeight = FontWeight.Medium)
                }
            }
            Ligne(lg.t("Température min", "Min temperature"), r.tempTxt(w.demain.tMin))
            Ligne(lg.t("Température max", "Max temperature"), r.tempTxt(w.demain.tMax))
            Ligne(lg.t("Risque de pluie", "Chance of rain"), "${w.demain.pluiePct} %")
        }
    }

    // 7 jours : icônes, puis graphiques
    if (w.previsions.isNotEmpty()) {
        ProchainsJours(w.previsions)
        GraphiqueTemperatures(w.previsions, r)
        GraphiquePrecipitations(w.previsions)
    }
}

/** Taille des icônes du bloc « 7 prochains jours » (ligne de 3, puis ligne de 4 plus petites). */
private val TAILLE_ICONE_LIGNE_DE_3 = 56.dp
private val TAILLE_ICONE_LIGNE_DE_4 = 44.dp

/** Bloc des 7 jours : une ligne de 3 icônes, puis une ligne de 4 plus petites, avec les dates. */
@Composable
fun ProchainsJours(previsions: List<DayPoint>) {
    val lg = LocalLangue.current
    val formatJour = remember(lg) { DateTimeFormatter.ofPattern("EEE d MMM", lg.locale) }
    val formatSansNom = remember(lg) { DateTimeFormatter.ofPattern("d MMM", lg.locale) }
    val jours = previsions.take(7)

    Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(lg.t("7 prochains jours", "Next 7 days"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            LigneDeJours(jours.take(3), 0, TAILLE_ICONE_LIGNE_DE_3, lg, formatJour, formatSansNom)
            LigneDeJours(jours.drop(3), 3, TAILLE_ICONE_LIGNE_DE_4, lg, formatJour, formatSansNom)
        }
    }
}

@Composable
private fun LigneDeJours(
    jours: List<DayPoint>,
    premier: Int,
    taille: Dp,
    lg: Langue,
    formatJour: DateTimeFormatter,
    formatSansNom: DateTimeFormatter
) {
    Row(Modifier.fillMaxWidth()) {
        jours.forEachIndexed { i, p ->
            val d = LocalDate.parse(p.dateIso)
            val libelle = if (premier + i == 0) {
                lg.t("Auj. ", "Today ") + d.format(formatSansNom)
            } else {
                d.format(formatJour).replaceFirstChar { it.uppercase() }
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                IconeMeteo(p.codeMeteo, true, taille)
                Text(libelle, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 2)
            }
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

/** Date et heure du téléphone : mise à jour à chaque minute, et seulement quand l'écran est visible. */
@Composable
fun DateHeure() {
    val lg = LocalLangue.current
    var maintenant by remember { mutableStateOf(LocalDateTime.now()) }
    val cycleDeVie = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(cycleDeVie) {
        cycleDeVie.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val t = LocalDateTime.now()
                maintenant = t
                // attend le début de la minute suivante
                delay(60_000L - t.second * 1000L - t.nano / 1_000_000L + 50L)
            }
        }
    }
    val formatDate = remember(lg) { DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", lg.locale) }
    Text(
        maintenant.format(formatDate).replaceFirstChar { it.uppercase() },
        fontSize = 18.sp
    )
    Text(maintenant.format(FORMAT_HEURE), fontSize = 28.sp, fontWeight = FontWeight.Medium)
}
