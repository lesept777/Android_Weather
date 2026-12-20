package com.example.meteo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meteo.UiState
import com.example.meteo.Ville
import com.example.meteo.WeatherViewModel
import com.example.meteo.data.DayPoint
import com.example.meteo.data.Weather
import com.example.meteo.data.periodeNeige
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor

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

    if (w.previsions.isNotEmpty()) {
        GraphiqueTemperatures(w.previsions)
        GraphiquePrecipitations(w.previsions)
    }
}

// ---------------------------------------------------------------------------
// Graphiques sur 7 jours
// ---------------------------------------------------------------------------

private val CouleurMax = Color(0xFFE53935)    // rouge
private val CouleurMin = Color(0xFF1E88E5)    // bleu
private val CouleurPluie = Color(0xFF3949AB)  // indigo
private val CouleurNeige = Color(0xFF4DD0E1)  // cyan

/** Étiquettes de l'axe horizontal : « Auj. », puis lun., mar., … */
private fun etiquettesJours(previsions: List<DayPoint>): List<String> =
    previsions.mapIndexed { i, p ->
        if (i == 0) "Auj."
        else LocalDate.parse(p.dateIso).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.FRENCH)
    }

/** Graphique 1 : courbes des températures min et max. */
@Composable
fun GraphiqueTemperatures(previsions: List<DayPoint>) {
    val mins = previsions.map { it.tMin }
    val maxs = previsions.map { it.tMax }
    var bas = floor(mins.min()) - 1
    var haut = ceil(maxs.max()) + 1
    if ((haut - bas).toInt() % 2 != 0) haut += 1   // milieu de l'axe = nombre entier

    Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Températures sur 7 jours", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Legende(listOf("Max" to CouleurMax, "Min" to CouleurMin))
            Graphique(
                labelsX = etiquettesJours(previsions),
                courbes = listOf(
                    Serie(maxs, CouleurMax),
                    Serie(mins, CouleurMin)
                ),
                yMin = bas,
                yMax = haut,
                formatY = { "%.0f°".format(it) }
            )
        }
    }
}

/** Graphique 2 : courbe de pluie ; bâtons de neige entre le 1er novembre et le 30 avril. */
@Composable
fun GraphiquePrecipitations(previsions: List<DayPoint>) {
    val neige = periodeNeige()

    Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (neige) "Pluie et neige sur 7 jours" else "Pluie sur 7 jours",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Legende(
                buildList {
                    add("Probabilité de pluie" to CouleurPluie)
                    if (neige) add("Probabilité de neige" to CouleurNeige)
                }
            )
            Graphique(
                labelsX = etiquettesJours(previsions),
                courbes = listOf(Serie(previsions.map { it.pluiePct.toDouble() }, CouleurPluie)),
                barres = if (neige) Serie(previsions.map { it.neigePct.toDouble() }, CouleurNeige) else null,
                yMin = 0.0,
                yMax = 100.0,
                formatY = { "%.0f %%".format(it) }
            )
        }
    }
}

/** Une série de valeurs (une par jour) et sa couleur. */
data class Serie(val valeurs: List<Double>, val couleur: Color)

/** Légende : petits carrés de couleur + noms. */
@Composable
fun Legende(items: List<Pair<String, Color>>) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        items.forEach { (nom, couleur) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(couleur))
                Spacer(Modifier.width(6.dp))
                Text(nom, fontSize = 13.sp)
            }
        }
    }
}

/**
 * Graphique générique dessiné avec un Canvas : des bâtons (optionnels) et des courbes lissées.
 * Un point (ou un bâton) par étiquette de l'axe horizontal.
 */
@Composable
fun Graphique(
    labelsX: List<String>,
    courbes: List<Serie>,
    barres: Serie? = null,
    yMin: Double,
    yMax: Double,
    formatY: (Double) -> String
) {
    val grille = MaterialTheme.colorScheme.outlineVariant
    val n = labelsX.size

    Column {
        Row(Modifier.fillMaxWidth().height(180.dp)) {
            // Axe vertical : valeurs max, milieu, min
            Column(
                Modifier.width(44.dp).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(formatY(yMax), fontSize = 11.sp, lineHeight = 16.sp)
                Text(formatY((yMin + yMax) / 2), fontSize = 11.sp, lineHeight = 16.sp)
                Text(formatY(yMin), fontSize = 11.sp, lineHeight = 16.sp)
            }
            Spacer(Modifier.width(4.dp))

            Canvas(Modifier.weight(1f).fillMaxHeight()) {
                if (n == 0) return@Canvas
                val padV = 8.dp.toPx()
                val hauteurUtile = size.height - 2 * padV
                val plage = if (yMax - yMin == 0.0) 1.0 else yMax - yMin
                val largeurCase = size.width / n

                fun yPos(v: Double): Float {
                    val r = ((v.coerceIn(yMin, yMax) - yMin) / plage).toFloat()
                    return padV + hauteurUtile * (1f - r)
                }
                fun xPos(i: Int): Float = (i + 0.5f) * largeurCase

                // Lignes de grille (max, milieu, min)
                for (v in listOf(yMin, (yMin + yMax) / 2, yMax)) {
                    drawLine(grille, Offset(0f, yPos(v)), Offset(size.width, yPos(v)), 1.dp.toPx())
                }

                // Bâtons
                barres?.let { b ->
                    val largeurBaton = largeurCase * 0.5f
                    val base = yPos(yMin)
                    b.valeurs.forEachIndexed { i, v ->
                        val haut = yPos(v)
                        drawRect(
                            color = b.couleur,
                            topLeft = Offset(xPos(i) - largeurBaton / 2, haut),
                            size = Size(largeurBaton, base - haut)
                        )
                    }
                }

                // Courbes lissées + points
                courbes.forEach { c ->
                    val chemin = Path()
                    c.valeurs.forEachIndexed { i, v ->
                        val x = xPos(i)
                        val y = yPos(v)
                        if (i == 0) {
                            chemin.moveTo(x, y)
                        } else {
                            val xm = (xPos(i - 1) + x) / 2f
                            chemin.cubicTo(xm, yPos(c.valeurs[i - 1]), xm, y, x, y)
                        }
                    }
                    drawPath(
                        chemin,
                        c.couleur,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    c.valeurs.forEachIndexed { i, v ->
                        drawCircle(c.couleur, 4.dp.toPx(), Offset(xPos(i), yPos(v)))
                    }
                }
            }
        }

        // Axe horizontal : jours
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(48.dp))
            Row(Modifier.weight(1f)) {
                labelsX.forEach {
                    Text(
                        it,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 11.sp
                    )
                }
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
