package com.example.meteo.ui

import androidx.compose.foundation.layout.*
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
import com.example.meteo.climate.AnneeEcart
import com.example.meteo.climate.ClimatStore
import com.example.meteo.climate.Ecarts
import com.example.meteo.climate.PeriodeDouce
import com.example.meteo.climate.tranches
import java.time.LocalDate
import java.io.File
import com.example.meteo.climate.Stations
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Périodes durablement au-dessus des normales de saison. */
@Composable
fun VueEcarts(ville: Ville) {
    val lg = LocalLangue.current
    val un = LocalUnites.current
    val contexte = LocalContext.current
    val prefs = remember { contexte.getSharedPreferences("ecarts", 0) }
    var seuil by remember { mutableStateOf(prefs.getInt("seuil", 3)) }    // °C au-dessus de la normale
    var duree by remember { mutableStateOf(prefs.getInt("duree", 5)) }
    var portee by remember(ville.cle) { mutableStateOf(0) }    // 0 ville, 1 pays
    val enFrance = estEnFrance(ville)
    var mesure by remember { mutableStateOf(0) }
    var pas by remember { mutableStateOf(1) }
    var choisi by remember(pas, portee, ville.cle) { mutableStateOf(-1) }
    var infos by remember { mutableStateOf(false) }
    var essai by remember { mutableStateOf(0) }
    var erreur by remember { mutableStateOf(false) }
    val anomalies by produceState<Map<LocalDate, Double>?>(null, ville.cle, portee, essai) {
        value = null
        erreur = false
        try {
            value = if (portee == 0) {
                val data = ClimatStore.quotidien(contexte, ville, false)
                withContext(Dispatchers.Default) { Ecarts.anomalies(data.mapValues { it.value.tmax }) }
            } else withContext(Dispatchers.IO) {
                val dossier = File(contexte.filesDir, "climat")
                // hors de France, le pays est celui de la station la plus proche
                val suffixe = if (enFrance) "" else "_" + Stations.proche(dossier, ville.lat, ville.lon)!!.libelle.substringBefore('|')
                Stations.ecartsPays(dossier, suffixe)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            erreur = true
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(lg.t(R.string.a_titre), Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        IconButton({ infos = true }) { Text("ⓘ", fontSize = 22.sp) }
    }
    if (infos) DialogueInfo(lg.t(R.string.a_info)) { infos = false }
    Puces(listOf(R.string.g_ville, R.string.a_pays), portee) { portee = it }
    fun degres(v: Double, decimales: Int) =
        String.format(lg.locale, "+%.${decimales}f %s", if (un.imperial) v * 1.8 else v, if (un.imperial) "°F" else "°C")
    Curseur({ lg.t(R.string.a_seuil, degres(it.toDouble(), if (un.imperial) 1 else 0)) }, seuil, 1, 10, Color(0xFFE08A00)) {
        seuil = it
        prefs.edit().putInt("seuil", it).apply()
    }
    Curseur({ lg.t(R.string.a_duree, it) }, duree, 2, 15, Color(0xFF3C9BD6)) {
        duree = it
        prefs.edit().putInt("duree", it).apply()
    }
    val a = anomalies
    if (a == null) {
        if (erreur) {
            Text(lg.t(if (portee == 1) R.string.a_pays_manque else R.string.climat_erreur))
            Button({ essai++ }) { Text(lg.t(R.string.climat_reessayer)) }
        } else CircularProgressIndicator()
        return
    }
    val liste = remember(a, seuil, duree) { Ecarts.periodes(a, seuil.toDouble(), duree) }
    val annees = remember(a, liste) { Ecarts.parAnnee(a, liste) }
    val format = DateTimeFormatter.ofPattern("d MMM yyyy", lg.locale)
    fun dates(p: PeriodeDouce) = "${p.debut.format(format)} → ${p.fin.format(format)}"

    // période encore en cours à la dernière date de l'historique
    val derniere = a.keys.maxOfOrNull { it }
    liste.lastOrNull()?.takeIf { it.fin == derniere }?.let { p ->
        Carton(teinte = 1) {
            Column(Modifier.padding(12.dp)) {
                Text(lg.t(R.string.a_en_cours, p.jours), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("${dates(p)} · ${degres(p.ecartMoyen, 1)}", fontSize = 13.sp)
            }
        }
    }

    Puces(listOf(R.string.a_longue, R.string.a_total), mesure) { mesure = it }
    Puces(listOf(R.string.c_annuel, R.string.c_5ans), if (pas == 1) 0 else 1) { pas = if (it == 0) 1 else 5 }
    val groupes = tranches(annees, pas) { it.an }
    fun moyenne(v: Double) = String.format(lg.locale, "%.1f", v)
    fun valeur(l: List<AnneeEcart>) =
        if (l.isEmpty()) 0.0 else l.sumOf { if (mesure == 0) it.plusLongue else it.total }.toDouble() / l.size
    fun libelle(l: List<AnneeEcart>) =
        if (l.first().an == l.last().an) "${l.first().an}" else "${l.first().an}-${l.last().an}"
    val touche = groupes.getOrNull(choisi)?.elements?.ifEmpty { null }
    Carton(teinte = 2) {
        Column(Modifier.padding(12.dp)) {
            // année (ou période) et valeur de la barre touchée
            Text(touche?.let {
                val v = valeur(it)
                "${libelle(it)} : ${if (v % 1.0 == 0.0) String.format(lg.locale, "%.0f", v) else moyenne(v)} ${lg.t(R.string.p_jours)}"
            } ?: " ", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFFE08A00))
            Histogramme(groupes.map { it.debut to it.fin },
                groupes.map { valeur(it.elements) }, choisi, pasAnnees = 20) { choisi = it }
            Incomplet(groupes)
        }
    }
    val selection = groupes.getOrNull(choisi)?.elements?.ifEmpty { null } ?: annees
    if (selection.isEmpty()) return
    @Composable
    fun statistiques(l: List<AnneeEcart>, titre: String, teinte: Int) {
        Carton(teinte = teinte) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(titre, fontWeight = FontWeight.Bold)
                Text(lg.t(R.string.a_nombre, moyenne(l.sumOf { it.periodes.size }.toDouble() / l.size)), fontSize = 14.sp)
                Text(lg.t(R.string.a_jours, moyenne(l.sumOf { it.total }.toDouble() / l.size)), fontSize = 14.sp)
                val toutes = l.flatMap { it.periodes }
                toutes.maxByOrNull { it.jours }?.let { p ->
                    Text("${lg.t(R.string.a_longue)} : ${p.jours} ${lg.t(R.string.p_jours)} · ${dates(p)}", fontSize = 13.sp)
                }
                toutes.maxByOrNull { it.pic }?.let { p ->
                    Text("${lg.t(R.string.a_pic)} : ${degres(p.pic, 1)} · ${p.datePic.format(format)}", fontSize = 13.sp)
                }
            }
        }
    }
    // la barre touchée, puis toujours la période complète
    touche?.let { statistiques(it, libelle(it), 1) }
    statistiques(annees, lg.t(R.string.a_globale, libelle(annees)), 3)
    if (pas == 5) {
        val toutes = selection.flatMap { it.periodes }
        if (toutes.isEmpty()) return
        Carton(teinte = 4) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(lg.t(R.string.a_records), fontWeight = FontWeight.Bold)
                toutes.sortedByDescending { it.jours }.take(5).forEachIndexed { i, p ->
                    Text("${i + 1}. ${p.jours} ${lg.t(R.string.p_jours)} · ${dates(p)} · ${degres(p.ecartMoyen, 1)}", fontSize = 13.sp)
                }
            }
        }
        Carton(teinte = 5) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(lg.t(R.string.a_pics), fontWeight = FontWeight.Bold)
                toutes.sortedByDescending { it.pic }.take(5).forEachIndexed { i, p ->
                    Text("${i + 1}. ${degres(p.pic, 1)} · ${p.datePic.format(format)} · ${p.jours} ${lg.t(R.string.p_jours)}", fontSize = 13.sp)
                }
            }
        }
    }
}
