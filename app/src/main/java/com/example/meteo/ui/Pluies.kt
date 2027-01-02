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
import com.example.meteo.climate.tranches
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
    val un = LocalUnites.current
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
    val prefs = remember { contexte.getSharedPreferences("pluie", 0) }
    var seuil by remember { mutableStateOf(prefs.getInt("fort", 20)) }    // mm, au moins
    var sec by remember { mutableStateOf(prefs.getInt("secDemi", 2)) }    // demi-mm, au plus
    var duree by remember { mutableStateOf(prefs.getInt("duree", Eau.SERIE)) }    // jours secs d'affilée
    var mesure by remember { mutableStateOf(0) }    // pluies : jours ou mm ; sécheresse : secs ou en sécheresse
    var mode by remember { mutableStateOf(0) }    // 0 cumul, 1 moyenne annuelle, 2 record
    val record = mode == 2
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
    val annees by produceState<List<AnneeEau>?>(null, s, seuil, sec, duree) {
        value = withContext(Dispatchers.Default) { Eau.annuel(s.pluie, seuil.toDouble(), maxSec = sec / 2.0, duree_min = duree) }
    }
    val liste = annees ?: return

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(lg.t(if (secheresse) R.string.w_secheresse else R.string.w_pluies), Modifier.weight(1f),
            fontSize = 18.sp, fontWeight = FontWeight.Bold)
        IconButton({ infos = true }) { Text("ⓘ", fontSize = 22.sp) }
    }
    val bleu = Color(0xFF3C9BD6)
    if (secheresse) Curseur({ lg.t(R.string.w_seuil_sec, un.pluieTxt(it / 2.0, lg.locale, 1)) }, sec, 0, 6, bleu) {
        sec = it
        prefs.edit().putInt("secDemi", it).apply()
    } else Curseur({ lg.t(R.string.w_seuil_fort, un.pluieTxt(it * 5.0, lg.locale)) }, seuil / 5, 2, 20, bleu) {    // pas de 5 mm
        seuil = it * 5
        prefs.edit().putInt("fort", it * 5).apply()
    }
    if (secheresse) Curseur({ lg.t(R.string.w_duree, it) }, duree, 5, 15, bleu) {
        duree = it
        prefs.edit().putInt("duree", it).apply()
    }
    Puces(if (secheresse) listOf(R.string.w_secs, R.string.w_en_secheresse) else listOf(R.string.w_jours, R.string.w_mm), mesure) { mesure = it }
    // à l'année, la moyenne annuelle ferait doublon avec le cumul
    if (pas == 1) Puces(listOf(R.string.w_cumul, R.string.w_record), if (record) 1 else 0) { mode = if (it == 1) 2 else 0 }
    else Puces(listOf(R.string.w_cumul, R.string.w_moyenne, R.string.w_record), mode) { mode = it }
    val moyenne = mode == 1 && pas > 1
    Puces(listOf(R.string.c_annuel, R.string.c_5ans), if (pas == 1) 0 else 1) { pas = if (it == 0) 1 else 5 }

    fun valeur(a: AnneeEau): Double = when {
        secheresse && record -> a.plusLongue.toDouble()
        secheresse -> (if (mesure == 0) a.joursSecs else a.joursSecheresse).toDouble()
        mesure == 0 -> a.joursForts.toDouble()
        record -> a.maxJour
        else -> a.mmForts
    }
    val periodes = tranches(liste, pas) { it.annee }
    val groupes = periodes.map { it.elements }
    val valeurs = groupes.map { g -> if (record) g.maxOfOrNull { valeur(it) } ?: 0.0 else g.sumOf { valeur(it) } / (if (moyenne) g.size.coerceAtLeast(1) else 1) }
    Carton(teinte = 2) {
        Column(Modifier.padding(12.dp)) {
            Histogramme(periodes.map { it.debut to it.fin },
                if (!secheresse && mesure == 1) valeurs.map { un.pluie(it) } else valeurs, choisi) { choisi = it }
            Incomplet(periodes)
            val enMm = !secheresse && mesure == 1
            val unite = (if (!enMm) lg.t(R.string.p_jours) else if (un.imperial) "in" else "mm") +
                if (pas > 1 && !moyenne && !record) " " + lg.t(R.string.te_par, pas) else ""
            Tendance(ville.nom, periodes, valeurs.map { if (enMm) un.pluie(it) else it }, unite)
        }
    }
    // la période totale reste affichée ; la barre touchée ajoute un bloc
    BlocEau(liste, secheresse, moyenne)
    groupes.getOrNull(choisi)?.let { if (it.isNotEmpty()) BlocEau(it, secheresse, moyenne) }
    // 5 lieux du pays les plus arrosés, sur la barre touchée ou toute la période
    if (!secheresse) {
        val g = groupes.getOrNull(choisi)?.ifEmpty { null } ?: liste
        if (estEnFrance(ville)) PluiesPays(g.first().annee, g.last().annee) else FranceSeulement()
    }
    // la comparaison à la normale suit la barre touchée
    if (secheresse) PluieMensuelle(s.pluie, groupes.getOrNull(choisi)?.map { it.annee }?.ifEmpty { null })
    Text(s.station?.let { lg.t(R.string.w_station, it) } ?: lg.t(R.string.w_era5), fontSize = 12.sp)
    if (infos) DialogueInfo(lg.t(if (secheresse) R.string.w_info_sec else R.string.w_info_pluie)) { infos = false }
}

@Composable
private fun BlocEau(selection: List<AnneeEau>, secheresse: Boolean, moyenne: Boolean) {
    val un = LocalUnites.current
    val lg = LocalLangue.current
    val format = DateTimeFormatter.ofPattern("d MMM yyyy", lg.locale)
    fun nombre(v: Double) = String.format(lg.locale, "%,.0f", v)
    // total de la période, ou moyenne par année
    fun quantite(v: Double) = if (moyenne) String.format(lg.locale, "%,.1f", v / selection.size) else nombre(v)
    val debut = selection.firstOrNull()?.annee ?: return
    val fin = selection.last().annee
    Carton(teinte = if (selection.size > 10) 3 else 4) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text((if (debut == fin) "$debut" else "$debut-$fin") +
                if (moyenne) " · " + lg.t(R.string.w_moyenne) else "", fontWeight = FontWeight.Bold)
            if (secheresse) {
                LigneEau(lg.t(R.string.w_secs), quantite(selection.sumOf { it.joursSecs }.toDouble()))
                LigneEau(lg.t(R.string.w_en_secheresse), quantite(selection.sumOf { it.joursSecheresse }.toDouble()))
                val a = selection.maxByOrNull { it.plusLongue }!!
                LigneEau(lg.t(R.string.w_longue), "${a.plusLongue}")
                a.debutLongue?.let {
                    Text("${it.format(format)} – ${it.plusDays(a.plusLongue - 1L).format(format)}", fontSize = 12.sp)
                }
            } else {
                LigneEau(lg.t(R.string.w_jours), quantite(selection.sumOf { it.joursForts }.toDouble()))
                LigneEau(lg.t(R.string.w_mm), quantite(un.pluie(selection.sumOf { it.mmForts })) + " " + un.unitePluie)
                val a = selection.maxByOrNull { it.maxJour }!!
                LigneEau(lg.t(R.string.w_max), un.pluieTxt(a.maxJour, lg.locale))
                a.dateMax?.let { Text(it.format(format), fontSize = 12.sp) }
            }
        }
    }
}

@Composable
private fun LigneEau(libelle: String, valeur: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(libelle, Modifier.weight(1f), fontSize = 14.sp)
        Text(valeur, color = Color(0xFF3C9BD6), fontWeight = FontWeight.Bold)
    }
}
