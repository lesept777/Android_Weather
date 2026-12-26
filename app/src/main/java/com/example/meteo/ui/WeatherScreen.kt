@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.meteo.ui

import com.example.meteo.R
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.saveable.rememberSaveable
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
            vm.signaler(lg.t(R.string.location_permission_denied))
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
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = {
                    Column {
                        Text(etat.ville.nom, maxLines = 1, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        SousTitre(etat.weather?.fuseau ?: "")
                    }
                },
                actions = {
                    // Ajouter / retirer la ville des favoris
                    IconButton(onClick = { vm.basculerFavori() }) {
                        Icon(
                            if (etat.estFavori) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = lg.t(R.string.favorite)
                        )
                    }
                    // Choisir une autre ville
                    IconButton(onClick = { dialogVilles = true }) {
                        Icon(Icons.Default.LocationOn, contentDescription = lg.t(R.string.cities))
                    }
                    // Menu « trois points » : ajoute tes entrées ici
                    IconButton(onClick = { menuOuvert = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Menu")
                    }
                    DropdownMenu(expanded = menuOuvert, onDismissRequest = { menuOuvert = false }) {
                        DropdownMenuItem(
                            text = { Text(lg.t(R.string.refresh)) },
                            onClick = { menuOuvert = false; vm.refresh() }
                        )
                        DropdownMenuItem(
                            text = { Text(lg.t(R.string.my_location)) },
                            onClick = { menuOuvert = false; demanderPosition() }
                        )
                        DropdownMenuItem(
                            text = { Text(lg.t(R.string.settings)) },
                            onClick = { menuOuvert = false; dialogReglages = true }
                        )
                        DropdownMenuItem(
                            text = { Text(lg.t(R.string.about)) },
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
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (w != null) Arrangement.Top else Arrangement.Center
            ) {
                if (w != null) {
                    if (erreur != null) Bandeau(erreur) { vm.effacerErreur() }
                    WeatherContent(w, etat)
                } else if (etat.chargement) {
                    CircularProgressIndicator()
                    Text(
                        lg.t(R.string.loading),
                        fontSize = 18.sp,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                } else {
                    Text(erreur ?: lg.t(R.string.no_data), fontSize = 16.sp)
                    Button(onClick = { vm.refresh() }) { Text(lg.t(R.string.retry)) }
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
            title = { Text(lg.t(R.string.about)) },
            text = {
                Text(
                    "SkyPulse 2.4 — by Lesept\n\n" +
                        lg.t(R.string.data_open_meteo_com_weather_air_quality_) + "\n\n" +
                        lg.t(R.string.icons) +
                        "Meteocons © Bas Milius (MIT) ; Weather Icons © Erik Flowers (SIL OFL 1.1) ; " +
                        lg.t(R.string.widget_set) + "macrovector (Magnific/Freepik).\n\n" +
                        lg.t(R.string.realistic_set) +
                        "Photo realistic weather icons v2 © ApexXx-SenSei, CC BY-NC-ND 3.0\n" +
                        "https://www.deviantart.com/apexxx-sensei/art/Photo-realistic-weather-icons-v2-1006799006\n" +
                        "https://creativecommons.org/licenses/by-nc-nd/3.0/"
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
            message + lg.t(R.string.tap_to_dismiss),
            modifier = Modifier.padding(12.dp),
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onErrorContainer
        )
    }
}

/** Contenu météo : carte actuelle, 24 h, soleil et air, 7 jours. */
@Composable
fun WeatherContent(w: Weather, etat: UiState) {
    val r = etat.reglages
    val lg = LocalLangue.current
    var graphiques by rememberSaveable { mutableStateOf(false) }
    val aujourdhui = w.previsions.firstOrNull()

    androidx.compose.foundation.layout.Spacer(Modifier.height(36.dp))

    Bloc {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(r.tempTxt(w.temperature), fontSize = 48.sp, fontWeight = FontWeight.Bold)
                Text(libelleMeteo(w.codeMeteo, lg), fontSize = 18.sp, fontWeight = FontWeight.Medium)
                Text(lg.t(R.string.feels_like) + r.tempTxt(w.ressentie), fontSize = 14.sp)
                if (aujourdhui != null) Text(
                    "↑ ${r.tempTxt(aujourdhui.tMax, 0)}   ↓ ${r.tempTxt(aujourdhui.tMin, 0)}",
                    fontSize = 14.sp
                )
            }
            IconeMeteo(w.codeMeteo, w.estJour, 112.dp)
        }
        Row(Modifier.fillMaxWidth()) {
            Mesure(lg.t(R.string.humidity), "${w.humiditePct} %")
            Mesure(lg.t(R.string.chance_of_rain), "${w.pluiePct} %")
        }
        Row(Modifier.fillMaxWidth()) {
            Mesure(lg.t(R.string.wind), "${r.ventTxt(w.ventKmh)} ${directionVent(w.ventDegres, lg)}")
            Mesure(lg.t(R.string.pressure), r.pressionTxt(w.pressionHpa))
        }
    }

    if (w.heures.isNotEmpty()) Bloc {
        Text(lg.t(R.string.next_24_hours), fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(w.heures) { h ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(h.heure, fontSize = 12.sp)
                    IconeMeteo(h.codeMeteo, h.estJour, 32.dp)
                    Text(r.tempTxt(h.temperature, 0), fontWeight = FontWeight.Bold)
                    Text("${h.pluiePct} %", fontSize = 12.sp, color = CouleurPluie)
                }
            }
        }
    }

    Bloc {
        ArcSolaire(w)
        Row(Modifier.fillMaxWidth()) {
            Mesure(lg.t(R.string.max_uv_index), "%.0f (%s)".format(w.uvMax, niveauUv(w.uvMax, lg)))
            w.aqi?.let { Mesure(lg.t(R.string.air_quality), "$it (${libelleAqi(it, lg)})") }
        }
    }

    // La liste commence demain : aujourd'hui est déjà dans la carte du haut
    val jours = w.previsions.drop(1).take(7)
    if (jours.isNotEmpty()) {
        Bloc {
            Text(lg.t(R.string.next_7_days), fontWeight = FontWeight.Bold)
            val format = remember(lg) { DateTimeFormatter.ofPattern("EEE d", lg.locale) }
            jours.forEach { p ->
                val neige = p.neigePct > p.pluiePct
                val pct = if (neige) p.neigePct else p.pluiePct
                val couleur = if (neige) CouleurNeige else CouleurPluie
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        LocalDate.parse(p.dateIso).format(format).replaceFirstChar { it.uppercase() },
                        Modifier.width(58.dp), fontSize = 13.sp
                    )
                    IconeMeteo(p.codeMeteo, true, 26.dp)
                    Text(
                        "${r.tempTxt(p.tMax, 0)} / ${r.tempTxt(p.tMin, 0)}",
                        Modifier.padding(start = 8.dp).width(96.dp), fontSize = 13.sp
                    )
                    LinearProgressIndicator(
                        progress = { pct / 100f }, color = couleur,
                        modifier = Modifier.weight(1f).height(5.dp)
                    )
                    Text(
                        (if (neige) "❄ " else "") + "$pct %",
                        Modifier.width(54.dp), fontSize = 12.sp, textAlign = TextAlign.End
                    )
                }
            }
            TextButton(onClick = { graphiques = !graphiques }) {
                Text(lg.t(if (graphiques) R.string.hide_charts else R.string.show_charts))
            }
        }
        if (graphiques) {
            GraphiqueTemperatures(w.previsions.take(7), r)
            GraphiquePrecipitations(w.previsions.take(7))
        }
    }
    CarteLune(etat.ville, w.fuseau)
        if (etat.majMillis > 0) {
            val maj = Instant.ofEpochMilli(etat.majMillis).atZone(ZoneId.systemDefault()).format(FORMAT_HEURE)
            Text(lg.t(R.string.updated_at_maj, maj), fontSize = 12.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
}

@Composable
private fun Bloc(contenu: @Composable () -> Unit) {
    // en thème clair, plus transparent pour laisser voir la photo
    val clair = MaterialTheme.colorScheme.background.red > .5f
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        colors = if (clair) androidx.compose.material3.CardDefaults.cardColors(
            containerColor = Color.White.copy(alpha = .55f),
            contentColor = MaterialTheme.colorScheme.onSurface
        ) else androidx.compose.material3.CardDefaults.cardColors()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { contenu() }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Mesure(libelle: String, valeur: String) {
    Column(Modifier.weight(1f)) {
        Text(libelle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(valeur, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

/** Heure courante dans le fuseau de la ville, rafraîchie chaque minute quand l'écran est visible. */
@Composable
private fun maintenantA(fuseau: String): LocalDateTime {
    val zone = remember(fuseau) {
        runCatching { ZoneId.of(fuseau) }.getOrDefault(ZoneId.systemDefault())
    }
    var maintenant by remember(zone) { mutableStateOf(LocalDateTime.now(zone)) }
    val cycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(cycle, zone) {
        cycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                maintenant = LocalDateTime.now(zone)
                delay(60_000L - maintenant.second * 1000L - maintenant.nano / 1_000_000L + 50L)
            }
        }
    }
    return maintenant
}

/** Date sous le nom de la ville ; avec l'heure locale. */
@Composable
internal fun SousTitre(fuseau: String) {
    val lg = LocalLangue.current
    val t = maintenantA(fuseau)
    val date = t.format(DateTimeFormatter.ofPattern("EEE d MMM", lg.locale)).replaceFirstChar { it.uppercase() }
    val heure = " · ${t.format(FORMAT_HEURE)} (${lg.t(R.string.local_time)})"
    Text(date + heure, fontSize = 12.sp, maxLines = 1)
}

/** Lever, coucher, durée du jour et position actuelle du soleil. */
@Composable
private fun ArcSolaire(w: Weather) {
    val lg = LocalLangue.current
    val t = maintenantA(w.fuseau).toLocalTime()
    fun minutes(s: String) = runCatching { java.time.LocalTime.parse(s).toSecondOfDay() / 60 }.getOrNull()
    val lever = minutes(w.lever)
    val coucher = minutes(w.coucher)
    val duree = if (lever != null && coucher != null && coucher > lever) coucher - lever else null
    val part = duree?.let { (t.toSecondOfDay() / 60 - lever!!).toFloat() / it }
    Row(verticalAlignment = Alignment.Bottom) {
        Column { Text(lg.t(R.string.sunrise), fontSize = 11.sp); Text(w.lever) }
        Column(Modifier.weight(1f).padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.fillMaxWidth().height(40.dp)) {
                val marge = 6.dp.toPx()
                val h = size.height - marge
                val arc = Path().apply {
                    moveTo(0f, size.height)
                    quadraticBezierTo(size.width / 2, marge - h, size.width, size.height)
                }
                drawPath(arc, CouleurSoleil, style = Stroke(2.dp.toPx()))
                if (part != null && part in 0f..1f) {
                    val y = size.height - 4 * part * (1 - part) * h
                    drawCircle(CouleurSoleil, marge, Offset(part * size.width, y))
                }
            }
            if (duree != null) Text("%d h %02d".format(duree / 60, duree % 60), fontSize = 12.sp)
        }
        Column { Text(lg.t(R.string.sunset), fontSize = 11.sp); Text(w.coucher) }
    }
}

private val CouleurSoleil = Color(0xFFE4A64A)

/** Une ligne « libellé ........ valeur » réutilisable. */
@Composable
fun Ligne(libelle: String, valeur: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(libelle, fontSize = 18.sp)
        Text(valeur, fontSize = 18.sp, fontWeight = FontWeight.Medium)
    }
}
