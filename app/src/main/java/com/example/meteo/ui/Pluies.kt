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

private class Source(val station: String?, val pluie: Map<LocalDate, Double>)

/** Fortes pluies ou sécheresse de la ville : station proche, sinon ERA5-Land. */
@Composable
fun Pluies(ville: Ville, secheresse: Boolean) {
    val lg = LocalLangue.current
    val contexte = LocalContext.current
    var essai by remember { mutableStateOf(0) }
    var erreur by remember { mutableStateOf(false) }
    val source by produceState<Source?>(null, ville.cle, essai) {
        value = null
        erreur = false
        value = try {
            withContext(Dispatchers.IO) {
                val dossier = File(contexte.filesDir, "climat")
                val st = runCatching { Stations.proche(dossier, ville.lat, ville.lon) }.getOrNull()
                if (st != null && st.pluie.size > 3650) Source(st.libelle.substringAfter('|'), st.pluie)
                else Source(null, pluieEra5(dossier, ville.lat, ville.lon))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            erreur = true
            null
        }
    }
    var seuil by remember { mutableStateOf(20) }
    var mesure by remember { mutableStateOf(0) }    // pluies : jours ou mm ; sécheresse : secs ou en sécheresse
    var record by remember { mutableStateOf(false) }
    var pas by remember { mutableStateOf(1) }
    var choisi by remember(pas, secheresse) { mutableStateOf(-1) }
    var infos by remember { mutableStateOf(false) }
    val s = source
    if (s == null) {
        if (erreur) {
            Text(lg.t(R.string.climat_erreur))
            Button({ essai++ }) { Text(lg.t(R.string.climat_reessayer)) }
        } else CircularProgressIndicator()
        return
    }
    val annees by produceState<List<AnneeEau>?>(null, s, seuil) {
        value = withContext(Dispatchers.Default) { Eau.annuel(s.pluie, seuil.toDouble()) }
    }
    val liste = annees ?: return

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(lg.t(if (secheresse) R.string.w_secheresse else R.string.w_pluies), Modifier.weight(1f),
            fontSize = 18.sp, fontWeight = FontWeight.Bold)
        IconButton({ infos = true }) { Text("ⓘ", fontSize = 22.sp) }
    }
    if (!secheresse) Puces(listOf(R.string.w_20, R.string.w_50), if (seuil == 20) 0 else 1) { seuil = if (it == 0) 20 else 50 }
    Puces(if (secheresse) listOf(R.string.w_secs, R.string.w_en_secheresse) else listOf(R.string.w_jours, R.string.w_mm), mesure) { mesure = it }
    Puces(listOf(R.string.w_cumul, R.string.w_record), if (record) 1 else 0) { record = it == 1 }
    Puces(listOf(R.string.c_annuel, R.string.c_5ans, R.string.c_10ans), listOf(1, 5, 10).indexOf(pas)) { pas = listOf(1, 5, 10)[it] }

    fun valeur(a: AnneeEau): Double = when {
        secheresse && record -> a.plusLongue.toDouble()
        secheresse -> (if (mesure == 0) a.joursSecs else a.joursSecheresse).toDouble()
        mesure == 0 -> a.joursForts.toDouble()
        record -> a.maxJour
        else -> a.mmForts
    }
    val groupes = liste.drop(liste.size % pas).chunked(pas)
    val valeurs = groupes.map { g -> if (record) g.maxOfOrNull { valeur(it) } ?: 0.0 else g.sumOf { valeur(it) } }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Histogramme(groupes.map { it.first().annee to it.last().annee }, valeurs, choisi) { choisi = it }
        }
    }
    val selection = groupes.getOrNull(choisi) ?: liste
    val format = DateTimeFormatter.ofPattern("d MMM yyyy", lg.locale)
    fun nombre(v: Double) = String.format(lg.locale, "%,.0f", v)
    val debut = selection.firstOrNull()?.annee ?: return
    val fin = selection.last().annee
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (debut == fin) "$debut" else "$debut-$fin", fontWeight = FontWeight.Bold)
            if (secheresse) {
                LigneEau(lg.t(R.string.w_secs), nombre(selection.sumOf { it.joursSecs }.toDouble()))
                LigneEau(lg.t(R.string.w_en_secheresse), nombre(selection.sumOf { it.joursSecheresse }.toDouble()))
                val a = selection.maxByOrNull { it.plusLongue }!!
                LigneEau(lg.t(R.string.w_longue), "${a.plusLongue}")
                a.debutLongue?.let {
                    Text("${it.format(format)} – ${it.plusDays(a.plusLongue - 1L).format(format)}", fontSize = 12.sp)
                }
            } else {
                LigneEau(lg.t(R.string.w_jours), nombre(selection.sumOf { it.joursForts }.toDouble()))
                LigneEau(lg.t(R.string.w_mm), nombre(selection.sumOf { it.mmForts }) + " mm")
                val a = selection.maxByOrNull { it.maxJour }!!
                LigneEau(lg.t(R.string.w_max), nombre(a.maxJour) + " mm")
                a.dateMax?.let { Text(it.format(format), fontSize = 12.sp) }
            }
        }
    }
    Text(s.station?.let { lg.t(R.string.w_station, it) } ?: lg.t(R.string.w_era5), fontSize = 12.sp)
    if (infos) AlertDialog(
        onDismissRequest = { infos = false },
        text = {
            Text(lg.t(if (secheresse) R.string.w_info_sec else R.string.w_info_pluie),
                Modifier.verticalScroll(rememberScrollState()), fontSize = 14.sp)
        },
        confirmButton = { TextButton({ infos = false }) { Text(lg.t(R.string.c_fermer)) } }
    )
}

@Composable
private fun LigneEau(libelle: String, valeur: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(libelle, Modifier.weight(1f), fontSize = 14.sp)
        Text(valeur, color = Color(0xFF3C9BD6), fontWeight = FontWeight.Bold)
    }
}
