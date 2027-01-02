package com.example.meteo.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meteo.R
import com.example.meteo.Ville
import com.example.meteo.climate.*
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val BleuFroid = Color(0xFF3C9BD6)

private class Releves(val station: String?, val data: Map<LocalDate, Jour>)

@Composable
private fun extremes(): List<StationExtreme>? {
    val contexte = LocalContext.current
    val liste by produceState<List<StationExtreme>?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching { Stations.extremes(File(contexte.filesDir, "climat")) }.getOrDefault(emptyList())
        }
    }
    return liste
}

@Composable
fun Froid(ville: Ville) {
    val un = LocalUnites.current
    val lg = LocalLangue.current
    val contexte = LocalContext.current
    var essai by remember { mutableStateOf(0) }
    var erreur by remember { mutableStateOf(false) }
    val releves by produceState<Releves?>(null, ville.cle, essai) {
        value = null
        erreur = false
        value = try {
            withContext(Dispatchers.IO) {
                val dossier = File(contexte.filesDir, "climat")
                val st = runCatching { Stations.proche(dossier, ville.lat, ville.lon) }.getOrNull()
                if (st != null && st.data.size > 3650) Releves(st.libelle.substringAfter('|'), st.data)
                else Releves(null, ClimateDataManager(dossier).historique(ville.lat, ville.lon) {})
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            erreur = true
            null
        }
    }
    val pays = extremes()
    val prefs = remember { contexte.getSharedPreferences("froid", 0) }
    var cran by remember { mutableStateOf(prefs.getInt("cran", -1)) }    // seuil = cran × 5 °C
    var france by remember(ville.cle) { mutableStateOf(0) }
    val enFrance = estEnFrance(ville)
    var pas by remember { mutableStateOf(1) }
    var choisi by remember(pas, france) { mutableStateOf(-1) }
    var infos by remember { mutableStateOf(false) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(lg.t(R.string.g_titre), Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        IconButton({ infos = true }) { Text("ⓘ", fontSize = 22.sp) }
    }
    if (infos) DialogueInfo(lg.t(R.string.g_info)) { infos = false }
    Curseur({ lg.t(R.string.g_seuil, un.temp(it * 5.0, lg.locale, 0)) }, cran, -6, 0, BleuFroid) {
        cran = it
        prefs.edit().putInt("cran", it).apply()
    }
    val r = releves
    if (r == null) {
        if (erreur) {
            Text(lg.t(R.string.climat_erreur))
            Button({ essai++ }) { Text(lg.t(R.string.climat_reessayer)) }
        } else CircularProgressIndicator()
        return
    }
    val ici = remember(r, cran) { GrandFroid.local(r.data, cran * 5) }
    val national = remember(pays, cran) { GrandFroid.national(pays.orEmpty(), cran * 5) }

    if (enFrance) Puces(listOf(R.string.g_ville, R.string.g_france), france) { france = it }
    Puces(listOf(R.string.c_annuel, R.string.c_5ans), if (pas == 1) 0 else 1) { pas = if (it == 0) 1 else 5 }
    val periodes = tranches(if (france == 0) ici else national, pas) { it.an }
    Carton(teinte = 2) {
        Column(Modifier.padding(12.dp)) {
            Histogramme(periodes.map { it.debut to it.fin },
                periodes.map { p -> if (p.elements.isEmpty()) 0.0 else p.elements.sumOf { it.jours } / p.elements.size },
                choisi) { choisi = it }
            Incomplet(periodes)
            Tendance(if (france == 0) ville.nom else "France", periodes,
                periodes.map { p -> p.elements.takeIf { it.isNotEmpty() }?.let { l -> l.sumOf { it.jours } / l.size } },
                lg.t(R.string.p_jours))
        }
    }
    val selection = periodes.getOrNull(choisi)?.elements?.map { it.an }
    fun filtre(l: List<AnneeFroid>) = if (selection == null) l else l.filter { it.an in selection }
    BlocFroid(ville.nom, filtre(ici), 3)
    Text(r.station?.let { lg.t(R.string.w_station, it) } ?: lg.t(R.string.w_era5), fontSize = 12.sp)
    if (!enFrance) FranceSeulement()
    else if (pays == null) CircularProgressIndicator()
    else if (pays.isEmpty()) Text(lg.t(R.string.g_manque), fontSize = 13.sp)
    else {
        BlocFroid("France", filtre(national), 4)
        if (france == 1) FroidPays(pays, selection)
    }
    Text(lg.t(R.string.g_heure), fontSize = 11.sp)
}

@Composable
private fun BlocFroid(titre: String, l: List<AnneeFroid>, teinte: Int) {
    val un = LocalUnites.current
    val lg = LocalLangue.current
    if (l.isEmpty()) return
    val format = DateTimeFormatter.ofPattern("d MMM yyyy", lg.locale)
    val debut = l.first().an
    val fin = l.last().an
    @Composable
    fun ligne(libelle: Int, valeur: String, detail: String? = null) {
        Row(Modifier.fillMaxWidth()) {
            Text(lg.t(libelle), Modifier.weight(1f), fontSize = 14.sp)
            Text(valeur, color = BleuFroid, fontWeight = FontWeight.Bold)
        }
        detail?.let { Text(it, fontSize = 12.sp) }
    }
    Carton(teinte = teinte) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("$titre · " + if (debut == fin) "$debut" else "$debut-$fin", fontWeight = FontWeight.Bold)
            ligne(R.string.g_an, String.format(lg.locale, "%.1f", l.sumOf { it.jours } / l.size))
            val m = l.minByOrNull { it.tmin }!!
            ligne(R.string.g_min, un.temp(m.tmin, lg.locale),
                listOfNotNull(m.date?.format(format), m.lieu).joinToString(" · "))
            if (l.first().lieu == null) {
                ligne(R.string.g_total, String.format(lg.locale, "%.0f", l.sumOf { it.jours }))
                val s = l.maxByOrNull { it.serie }!!
                ligne(R.string.g_serie, "${s.serie}", s.debutSerie?.format(format))
                l.mapNotNull { it.dernier }.maxOrNull()?.let { ligne(R.string.g_dernier, it.format(format)) }
            }
        }
    }
}

/** Les 5 stations ayant relevé les températures les plus basses sur la période. */
@Composable
private fun FroidPays(pays: List<StationExtreme>, ans: List<Int>?) {
    val un = LocalUnites.current
    val lg = LocalLangue.current
    val format = DateTimeFormatter.ofPattern("d MMM yyyy", lg.locale)
    val premiers = pays.mapNotNull { s ->
        s.annees.filter { (ans == null || it.an in ans) && it.tmin != null }.minByOrNull { it.tmin!! }?.let { s to it }
    }.sortedBy { it.second.tmin }.take(5)
    Carton(teinte = 5) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(lg.t(R.string.g_top_froid), fontWeight = FontWeight.Bold)
            premiers.forEachIndexed { i, (s, a) ->
                Row(Modifier.fillMaxWidth()) {
                    Text("${i + 1}. ${s.nom} (${s.dep}) · ${a.dateMin?.format(format)}", Modifier.weight(1f), fontSize = 14.sp)
                    Text(un.temp(a.tmin!!, lg.locale), color = BleuFroid, fontWeight = FontWeight.Bold)
                }
            }
            CarteFrance(premiers.mapIndexed { i, (s, _) -> Repere(i + 1, s.lon, s.lat, 1.0) }, flocon = true)
        }
    }
}

/** Record de pluie en un jour : les 5 stations les plus touchées sur la période. */
@Composable
fun PluiesPays(debut: Int, fin: Int) {
    val un = LocalUnites.current
    val lg = LocalLangue.current
    val pays = extremes() ?: return
    if (pays.isEmpty()) {
        Text(lg.t(R.string.g_manque), fontSize = 13.sp)
        return
    }
    val format = DateTimeFormatter.ofPattern("d MMM yyyy", lg.locale)
    val premiers = pays.mapNotNull { s ->
        s.annees.filter { it.an in debut..fin && it.pluie != null }.maxByOrNull { it.pluie!! }?.let { s to it }
    }.sortedByDescending { it.second.pluie }.take(5)
    Carton(teinte = 5) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(lg.t(R.string.g_top) + " · " + if (debut == fin) "$debut" else "$debut-$fin", fontWeight = FontWeight.Bold)
            premiers.forEachIndexed { i, (s, a) ->
                Row(Modifier.fillMaxWidth()) {
                    Text("${i + 1}. ${s.nom} (${s.dep}) · ${a.datePluie?.format(format)}", Modifier.weight(1f), fontSize = 14.sp)
                    Text(un.pluieTxt(a.pluie!!, lg.locale), color = BleuFroid, fontWeight = FontWeight.Bold)
                }
            }
            CarteFrance(premiers.mapIndexed { i, (s, a) -> Repere(i + 1, s.lon, s.lat, a.pluie!!) }, eau = true)
            Text(lg.t(R.string.g_points), fontSize = 11.sp)
        }
    }
}
