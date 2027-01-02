package com.example.meteo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meteo.R
import com.example.meteo.Ville
import com.example.meteo.climate.Analogues
import kotlin.math.roundToInt
import com.example.meteo.climate.Scenarios
import com.example.meteo.climate.Projections
import com.example.meteo.data.Reglages
import com.example.meteo.data.UniteTemp
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun VueProjections(ville: Ville, r: Reglages) {
    val un = LocalUnites.current
    val lg = LocalLangue.current
    val contexte = LocalContext.current
    val prefs = remember { contexte.getSharedPreferences("projections", 0) }
    fun cle(m: String) = "${ville.cle}|$m"
    // modèle -> 6 valeurs de référence puis 6 valeurs futures
    fun lus() = Projections.MODELES.mapNotNull { m -> prefs.getString(cle(m), null)?.split(";")?.map { it.toDouble() } }
    var resultats by remember(ville.cle) { mutableStateOf(lus()) }
    var lancer by remember(ville.cle) { mutableStateOf(0) }
    var message by remember(ville.cle) { mutableStateOf<Int?>(null) }
    var infos by remember { mutableStateOf(false) }
    val complet = resultats.size == Projections.MODELES.size

    LaunchedEffect(ville.cle, lancer) {
        if (lancer == 0) return@LaunchedEffect
        try {
            for (m in Projections.MODELES) {
                if (prefs.contains(cle(m))) continue
                val valeurs = mutableListOf<Double>()
                for (periode in Projections.PERIODES) {
                    var v: List<Double>? = null
                    var essais = 0
                    while (v == null) {
                        message = R.string.p_calcul
                        v = withContext(Dispatchers.IO) { Projections.telecharger(ville.lat, ville.lon, m, periode) }
                        if (v == null) {
                            check(++essais < 4)
                            message = R.string.p_attente
                            delay(65_000)
                        }
                    }
                    valeurs += v
                }
                prefs.edit().putString(cle(m), valeurs.joinToString(";")).apply()
                resultats = lus()
            }
            message = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = R.string.p_erreur
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(lg.t(R.string.p_titre), Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        IconButton({ infos = true }) { Text("ⓘ", fontSize = 22.sp) }
    }
    if (infos) DialogueInfo(lg.t(R.string.p_info)) { infos = false }
    // trois niveaux d'émissions si les fichiers préparés sont disponibles
    val enFrance = estEnFrance(ville)
    val lignes by produceState<List<String>?>(null, ville.cle) {
        value = withContext(Dispatchers.IO) { chargerScenarios(contexte, ville.lat, ville.lon, enFrance) }
    }
    var niveau by remember { mutableStateOf(1) }
    val local = remember(lignes, niveau, ville.cle) {
        Scenarios.lire(lignes.orEmpty(), ville.lat, ville.lon, Scenarios.NIVEAUX[niveau])
    }
    if (local.isNotEmpty()) {
        val noms = listOf(R.string.p_bas, R.string.p_moyen, R.string.p_eleve)
        Curseur({ lg.t(R.string.p_emissions, lg.t(noms[it])) }, niveau, 0, 2, Color(0xFF3C9BD6)) { niveau = it }
    } else {
        if (lignes == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        else {
            Text(lg.t(R.string.p_unique), fontSize = 12.sp)
            if (!complet) {
                // calcul lancé dès l'affichage ; bouton seulement pour réessayer après un échec
                LaunchedEffect(ville.cle) { message = R.string.p_calcul; lancer++ }
                if (message == R.string.p_erreur) TextButton({ message = R.string.p_calcul; lancer++ }) {
                    Text(lg.t(R.string.climat_reessayer))
                }
                else LinearProgressIndicator(progress = { resultats.size / 4f }, modifier = Modifier.fillMaxWidth())
                message?.let { Text(lg.t(it), fontSize = 13.sp) }
            }
        }
    }
    val affiches = local.ifEmpty { resultats }
    if (affiches.isEmpty()) return
    if (local.isEmpty() && !complet) Text(lg.t(R.string.p_partiel, resultats.size), fontSize = 13.sp)

    val f = r.uTemp == UniteTemp.F
    // synthèse et analogue : moyennes des modèles (°C, jours, mm)
    fun moy(i: Int) = affiches.map { it[i] }.average()
    fun ecart(i: Int) = moy(i + 6) - moy(i)
    fun degres(v: Double) = String.format(lg.locale, "%+.1f %s", if (f) v * 1.8 else v, if (f) "°F" else "°C")
    fun jours(v: Double) = String.format(lg.locale, "%+.0f", v)
    val pluiesEte = affiches.map { (it[11] - it[5]) / it[5].coerceAtLeast(1.0) * 100 }
    val reference = remember { contexte.assets.open("analogues.csv").bufferedReader().readLines() }
    // la ville jumelle du même hémisphère passe en premier ; l'autre est montrée ensuite
    val premiere = remember(affiches) {
        Analogues.chercher(reference, ville.lat, ville.lon, moy(6), moy(7), moy(10))
    }
    val proche = remember(affiches) {
        Analogues.chercher(reference, ville.lat, ville.lon, moy(6), moy(7), moy(10), memeHemisphere = true)
    }
    val analogue = proche ?: premiere
    val ailleurs = premiere?.takeIf { proche != null && (it.lat < 0) != (ville.lat < 0) }
    Carton(teinte = 3) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(lg.t(R.string.p_synthese), fontWeight = FontWeight.Bold)
            Text(lg.t(R.string.p_s_ete, ville.nom, degres(ecart(0)), jours(ecart(2)), un.temp(30.0, lg.locale, 0)), fontSize = 14.sp)
            Text(lg.t(R.string.p_s_hiver, degres(ecart(1)), jours(ecart(3))), fontSize = 14.sp)
            Text(if (pluiesEte.min() < 0 && pluiesEte.max() > 0) lg.t(R.string.p_s_pluie_incertaine)
                else lg.t(R.string.p_s_pluie, String.format(lg.locale, "%+.0f", pluiesEte.average())), fontSize = 14.sp)
        }
    }
    Carton(teinte = 4) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(lg.t(R.string.p_analogue), fontWeight = FontWeight.Bold)
            if (analogue == null) Text(lg.t(R.string.p_aucun), fontSize = 14.sp)
            else {
                Text(analogue.nom, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E88E5))
                Text(lg.t(R.string.p_ressemble, ville.nom, analogue.nom), fontSize = 14.sp)
                // décalage nord-sud seulement ; ignoré s'il est faible (analogue surtout à l'est ou à l'ouest)
                val km = (analogue.lat - ville.lat) * 111
                if (abs(km) >= 50) {
                    val imperial = LocalUnites.current.imperial
                    val d = (abs(km) / (if (imperial) 1.609 else 1.0) / 10).roundToInt() * 10
                    Text(lg.t(if (km < 0) R.string.p_sud else R.string.p_nord, ville.nom,
                        "$d " + if (imperial) "mi" else "km"), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Text(lg.t(R.string.p_compare, r.tempTxt(moy(6)), r.tempTxt(analogue.ete),
                    r.tempTxt(moy(7)), r.tempTxt(analogue.hiver)), fontSize = 12.sp)
                if (reference.none { it.startsWith("#") }) Text(lg.t(R.string.p_approx), fontSize = 11.sp)
            }
        }
    }

    if (ailleurs != null) Carton(teinte = 4) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(lg.t(R.string.p_ailleurs), fontWeight = FontWeight.Bold)
            Text(ailleurs.nom, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E88E5))
            Text(lg.t(R.string.p_compare, r.tempTxt(moy(6)), r.tempTxt(ailleurs.ete),
                r.tempTxt(moy(7)), r.tempTxt(ailleurs.hiver)), fontSize = 12.sp)
        }
    }

    val noms = listOf(R.string.p_ete, R.string.p_hiver, R.string.p_chauds, R.string.p_gel, R.string.p_pluie, R.string.p_pluie_ete)
    noms.forEachIndexed { i, nom ->
        fun absolu(v: Double) = if (i < 2) r.temperature(v) else if (i >= 4) un.pluie(v) else v
        val avant = affiches.map { absolu(it[i]) }.average()
        val apres = affiches.map { absolu(it[i + 6]) }.average()
        // pluie en %, températures dans l'unité choisie, sinon jours
        val ecarts = affiches.map {
            when {
                i >= 4 -> (it[i + 6] - it[i]) / it[i].coerceAtLeast(1.0) * 100
                i < 2 && f -> (it[i + 6] - it[i]) * 1.8
                else -> it[i + 6] - it[i]
            }
        }
        val unite = if (i < 2) (if (f) "°F" else "°C") else if (i < 4) lg.t(R.string.p_jours) else "%"
        val valeur = if (i < 2) "°" else if (i < 4) "" else " " + un.unitePluie
        fun n(v: Double, signe: Boolean = false) = String.format(lg.locale, if (signe) "%+.1f" else "%.1f", v)
        Carton(teinte = i) {
            Column(Modifier.padding(12.dp)) {
                Text(lg.t(nom, un.temp(30.0, lg.locale, 0)), fontWeight = FontWeight.Bold)
                Text("${n(ecarts.average(), true)} $unite", fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    color = Color(if (i < 4) 0xFFE08A00 else 0xFF1E88E5))
                Text("1995-2014 : ${n(avant)}$valeur → 2030-2049 : ${n(apres)}$valeur", fontSize = 13.sp)
                Text(lg.t(R.string.p_fourchette, n(ecarts.min(), true), n(ecarts.max(), true), unite), fontSize = 13.sp)
                // un point par modèle ; le trait vertical marque « aucun changement »
                val encre = MaterialTheme.colorScheme.onSurface
                Canvas(Modifier.fillMaxWidth().height(18.dp)) {
                    val borne = ecarts.maxOf { abs(it) }.coerceAtLeast(0.1) * 1.1
                    fun x(v: Double) = ((v / borne + 1) / 2 * size.width).toFloat()
                    val y = size.height / 2
                    drawLine(encre.copy(alpha = .3f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                    drawLine(encre, Offset(x(0.0), 0f), Offset(x(0.0), size.height), 2.dp.toPx())
                    ecarts.forEach { drawCircle(encre.copy(alpha = .7f), 4.dp.toPx(), Offset(x(it), y)) }
                }
                if (ecarts.min() < 0 && ecarts.max() > 0) Text(lg.t(R.string.p_desaccord), fontSize = 12.sp)
            }
        }
    }
}
