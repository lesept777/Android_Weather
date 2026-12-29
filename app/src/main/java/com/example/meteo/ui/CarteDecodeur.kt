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
import com.example.meteo.data.Reglages
import java.net.URL
import java.time.LocalDate
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import com.example.meteo.data.Weather
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.flow.MutableStateFlow
import android.content.Context

/** Maximales du modèle de prévision : 92 jours passés et aujourd'hui (dernière date). */
private fun recentes(ville: Ville): Map<LocalDate, Double> {
    val c = URL("https://api.open-meteo.com/v1/forecast?latitude=${ville.lat}&longitude=${ville.lon}" +
        "&daily=temperature_2m_max&past_days=92&forecast_days=1&timezone=auto").openConnection()
    c.connectTimeout = 15_000
    c.readTimeout = 30_000
    val j = JSONObject(c.getInputStream().bufferedReader().use { it.readText() }).getJSONObject("daily")
    val dates = j.getJSONArray("time")
    val t = j.getJSONArray("temperature_2m_max")
    return (0 until dates.length()).filter { !t.isNull(it) }
        .associate { LocalDate.parse(dates.getString(it)) to t.getDouble(it) }
}

class EtatDecodeur(val cle: String = "", val analyse: Analyse? = null, val erreur: Boolean = false)

/** Préparé au lancement, gardé sur le téléphone, puis revérifié à chaque affichage. */
object DecodeurStore {
    val etat = MutableStateFlow(EtatDecodeur())
    private val verrou = Mutex()
    private var historique: Pair<String, Map<LocalDate, Double>>? = null
    private var vu = "" to 0L

    suspend fun actualiser(contexte: Context, ville: Ville): Unit = verrou.withLock {
        val cle = "${ville.cle}|${LocalDate.now()}"
        val prefs = contexte.getSharedPreferences("decodeur", Context.MODE_PRIVATE)
        if (etat.value.cle != cle) {
            val v = prefs.getString(cle, null)?.split(";")
            etat.value = EtatDecodeur(cle, v?.let {
                Analyse(it[0].toDouble(), it[1].toDouble(), it[2].toInt(), it[3].toInt(), it[4].toInt())
            })
        }
        // vérifié il y a moins d'une minute : inutile de recommencer
        if (vu.first == cle && System.currentTimeMillis() - vu.second < 60_000) return@withLock
        try {
            val recent = withContext(Dispatchers.IO) { recentes(ville) }
            val era = historique?.takeIf { it.first == ville.cle }?.second
                ?: ClimatStore.quotidien(contexte, ville, false).mapValues { it.value.tmax }
                    .also { historique = ville.cle to it }
            val a = withContext(Dispatchers.Default) { Decodeur.analyser(era, recent, recent.keys.maxOf { it }) }
                ?: throw IllegalStateException("données insuffisantes")
            val texte = "${a.maxi};${a.normale};${a.serie};${a.rangChaud};${a.rangFroid}"
            if (texte != prefs.getString(cle, null)) {
                prefs.edit().clear().putString(cle, texte).apply()
                etat.value = EtatDecodeur(cle, a)
            } else if (etat.value.analyse == null) etat.value = EtatDecodeur(cle, a)
            vu = cle to System.currentTimeMillis()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (etat.value.analyse == null) etat.value = EtatDecodeur(cle, erreur = true)
        }
    }
}

/** Carte « Décodeur Climat » : phrases assemblées sur le téléphone, questions facultatives à l'IA. */
@Composable
fun CarteDecodeur(ville: Ville, r: Reglages, w: Weather) {
    val lg = LocalLangue.current
    val contexte = LocalContext.current
    var essai by remember { mutableStateOf(0) }
    var infos by remember { mutableStateOf(false) }
    val etat by DecodeurStore.etat.collectAsState()
    LaunchedEffect(ville.cle, essai) { DecodeurStore.actualiser(contexte.applicationContext, ville) }
    val courant = etat.takeIf { it.cle == "${ville.cle}|${LocalDate.now()}" }
    Carton(Modifier.fillMaxWidth().padding(bottom = 8.dp), teinte = 3, transparent = true) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(lg.t(R.string.d_titre), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                IconButton({ infos = true }, Modifier.size(32.dp)) { Text("ⓘ", fontSize = 22.sp) }
            }
            val analyse = courant?.analyse
            val a = analyse
            if (a == null) {
                if (courant?.erreur == true) TextButton({ essai++ }) { Text(lg.t(R.string.climat_reessayer)) }
                else LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                val e = a.ecart
                val f = r.uTemp == com.example.meteo.data.UniteTemp.F
                val ecart = String.format(lg.locale, "%+.1f %s", if (f) e * 1.8 else e, if (f) "°F" else "°C")
                val titre = when {
                    abs(e) < 2 -> R.string.d_normal
                    e >= 5 -> R.string.d_tres_chaud
                    e > 0 -> R.string.d_chaud
                    e <= -5 -> R.string.d_tres_froid
                    else -> R.string.d_froid
                }
                val couleur = when {
                    abs(e) < 2 -> MaterialTheme.colorScheme.onSurface
                    e >= 5 -> Color(0xFFE53935)
                    e > 0 -> Color(0xFFE08A00)
                    else -> Color(0xFF1E88E5)
                }
                Text("$ecart · ${lg.t(titre)}", color = couleur, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(lg.t(R.string.d_phrase, r.tempTxt(a.maxi), r.tempTxt(a.normale)), fontSize = 14.sp)
                Text(when {
                    abs(e) >= 2 && a.serie >= 3 ->
                        lg.t(if (e > 0) R.string.d_serie_chaud else R.string.d_serie_froid, a.serie)
                    a.rangChaud >= 80 -> lg.t(R.string.d_rang_chaud, a.rangChaud)
                    a.rangFroid >= 80 -> lg.t(R.string.d_rang_froid, a.rangFroid)
                    else -> lg.t(R.string.d_courant)
                }, fontSize = 14.sp)
                w.previsions.firstOrNull()?.let { j ->
                    Questions(a, j.tMin, j.tMax, j.pluiePct, w.ventKmh, w.uvMax, ville.lat)
                }
            }
        }
    }
    if (infos) AlertDialog(
        onDismissRequest = { infos = false },
        title = { Text(lg.t(R.string.d_titre)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                lg.t(R.string.d_info).split("\n").filter { it.isNotBlank() }.forEach {
                    if (it.startsWith("# ")) Text(it.drop(2), Modifier.padding(top = 8.dp),
                        color = MaterialTheme.colorScheme.primary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    else Text(it, fontSize = 14.sp)
                }
            }
        },
        confirmButton = { TextButton({ infos = false }) { Text(lg.t(R.string.c_fermer)) } }
    )
}

@Composable
private fun Questions(a: Analyse, tmin: Double, tmax: Double, pluie: Int, vent: Double, uv: Double, lat: Double) {
    val lg = LocalLangue.current
    var choix by remember { mutableStateOf(-1) }
    val jour = LocalDate.now()
    fun morceaux(id: Int) = lg.t(id).split("|")
    listOf(R.string.d_q1, R.string.d_q2, R.string.d_q3).forEachIndexed { i, question ->
        OutlinedButton(onClick = { choix = if (choix == i) -1 else i }, modifier = Modifier.fillMaxWidth()) {
            Text("💬 " + lg.t(question))
        }
        if (choix == i) {
        val phrases = mutableListOf<String>()
        when (i) {
            0 -> {
                val n = Conseils.niveau(a.ecart)
                val variantes = morceaux(listOf(R.string.k_e0, R.string.k_e1, R.string.k_e2, R.string.k_e3, R.string.k_e4)[n])
                phrases += variantes[jour.dayOfYear % variantes.size]
                val signe = if (n < 2) 0 else if (n == 2) 1 else 2
                phrases += morceaux(R.string.k_saison)[Conseils.saison(jour.monthValue, lat) * 3 + signe]
                if (n != 2 && a.serie >= 3) phrases += morceaux(R.string.k_serie)[if (n < 2) 0 else 1]
            }
            1 -> {
                phrases += morceaux(R.string.k_habit)[Conseils.tranche(tmax)]
                phrases += morceaux(R.string.k_pluie)[Conseils.pluie(pluie)]
                if (Conseils.vent(vent) > 0) phrases += morceaux(R.string.k_vent)[Conseils.vent(vent) - 1]
                if (tmax - tmin >= 10) phrases += lg.t(R.string.k_matin)
            }
            else -> {
                phrases += morceaux(R.string.k_sortie)[Conseils.sortie(tmax, pluie, vent)]
                if (Conseils.pluie(pluie) > 0) phrases += morceaux(R.string.k_pluie)[Conseils.pluie(pluie)]
                if (Conseils.vent(vent) > 0) phrases += morceaux(R.string.k_vent)[Conseils.vent(vent) - 1]
                if (tmax >= 30) phrases += morceaux(R.string.k_temp)[0]
                if (tmax < 3) phrases += morceaux(R.string.k_temp)[1]
                if (uv >= 6) phrases += morceaux(R.string.k_temp)[2]
            }
        }
        Text(phrases.joinToString(" "), fontSize = 14.sp)
        }
    }
}
