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

/** Maximales du modèle : 92 jours passés, aujourd'hui et 6 jours à venir ; renvoie aussi la date du jour. */
private fun recentes(ville: Ville): Pair<Map<LocalDate, Double>, LocalDate> {
    val c = URL("https://api.open-meteo.com/v1/forecast?latitude=${ville.lat}&longitude=${ville.lon}" +
        "&daily=temperature_2m_max&past_days=92&forecast_days=7&timezone=auto").openConnection()
    c.connectTimeout = 15_000
    c.readTimeout = 30_000
    val j = JSONObject(c.getInputStream().bufferedReader().use { it.readText() }).getJSONObject("daily")
    val dates = j.getJSONArray("time")
    val t = j.getJSONArray("temperature_2m_max")
    val valeurs = (0 until dates.length()).filter { !t.isNull(it) }
        .associate { LocalDate.parse(dates.getString(it)) to t.getDouble(it) }
    return valeurs to LocalDate.parse(dates.getString(dates.length() - 7))
}

class EtatDecodeur(val cle: String = "", val analyse: Analyse? = null, val erreur: Boolean = false)

/** Préparé au lancement, gardé sur le téléphone, puis revérifié à chaque affichage. */
object DecodeurStore {
    val etat = MutableStateFlow(EtatDecodeur())
    private val verrou = Mutex()
    private var historique: Pair<String, Map<LocalDate, Double>>? = null
    private var vu = "" to 0L

    suspend fun actualiser(contexte: Context, ville: Ville): Unit = verrou.withLock {
        val cle = "${ville.cle}|${LocalDate.now()}|2"
        val prefs = contexte.getSharedPreferences("decodeur", Context.MODE_PRIVATE)
        if (etat.value.cle != cle) {
            val v = prefs.getString(cle, null)?.split(";")
            etat.value = EtatDecodeur(cle, v?.let {
                Analyse(it[0].toDouble(), it[1].toDouble(), it[2].toInt(), it[3].toInt(), it[4].toInt(), it[5].toInt())
            })
        }
        // vérifié il y a moins d'une minute : inutile de recommencer
        if (vu.first == cle && System.currentTimeMillis() - vu.second < 60_000) return@withLock
        try {
            val (recent, jour) = withContext(Dispatchers.IO) { recentes(ville) }
            val era = historique?.takeIf { it.first == ville.cle }?.second
                ?: ClimatStore.quotidien(contexte, ville, false).mapValues { it.value.tmax }
                    .also { historique = ville.cle to it }
            val a = withContext(Dispatchers.Default) { Decodeur.analyser(era, recent, jour) }
                ?: throw IllegalStateException("données insuffisantes")
            val texte = "${a.maxi};${a.normale};${a.serie};${a.rangChaud};${a.rangFroid};${a.suite}"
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
    var ouvert by remember(ville.cle) { mutableStateOf(false) }
    val etat by DecodeurStore.etat.collectAsState()
    LaunchedEffect(ville.cle, essai) { DecodeurStore.actualiser(contexte.applicationContext, ville) }
    val courant = etat.takeIf { it.cle == "${ville.cle}|${LocalDate.now()}|2" }
    Carton(Modifier.fillMaxWidth().padding(bottom = 8.dp), teinte = 3, transparent = true) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(lg.t(R.string.d_titre), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                IconButton({ ouvert = !ouvert }, Modifier.size(32.dp)) { Text("💬", fontSize = 20.sp) }
                Spacer(Modifier.width(8.dp))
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
                val ecart = String.format(lg.locale, "%+.1f %s",
                    // arrondis dans l'unité affichée, puis soustraits
                    (dixieme(r.temperature(a.maxi)) - dixieme(r.temperature(a.normale))).toDouble(),
                    if (f) "°F" else "°C")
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
                if (abs(e) >= 2 && a.serie >= 3 && a.suite >= 0) Text(
                    if (a.suite >= 6) lg.t(R.string.d_continue)
                    else lg.t(R.string.d_fin, LocalDate.now().plusDays(a.suite + 1L)
                        .format(java.time.format.DateTimeFormatter.ofPattern("EEEE", lg.locale))),
                    fontSize = 14.sp)
                w.previsions.firstOrNull()?.takeIf { ouvert }?.let { j ->
                    Questions(a, j.tMin, j.tMax, j.pluiePct, w.ventKmh, w.uvMax, ville.lat)
                }
            }
        }
    }
    if (infos) DialogueInfo(lg.t(R.string.d_titre) + "\n" + lg.t(R.string.d_info)) { infos = false }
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
