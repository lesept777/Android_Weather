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

/** Carte « Décodeur Climat » : phrases assemblées sur le téléphone, sans IA. */
@Composable
fun CarteDecodeur(ville: Ville, r: Reglages) {
    val lg = LocalLangue.current
    val contexte = LocalContext.current
    var essai by remember { mutableStateOf(0) }
    var erreur by remember { mutableStateOf(false) }
    var infos by remember { mutableStateOf(false) }
    val analyse by produceState<Analyse?>(null, ville.cle, LocalDate.now(), essai) {
        value = null
        erreur = false
        try {
            val recent = withContext(Dispatchers.IO) { recentes(ville) }
            val era = ClimatStore.quotidien(contexte, ville, false)
            value = withContext(Dispatchers.Default) {
                Decodeur.analyser(era.mapValues { it.value.tmax }, recent, recent.keys.maxOf { it })
            }
            erreur = value == null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            erreur = true
        }
    }
    Carton(Modifier.fillMaxWidth().padding(bottom = 8.dp), teinte = 3, transparent = true) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(lg.t(R.string.d_titre), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                IconButton({ infos = true }, Modifier.size(32.dp)) { Text("ⓘ", fontSize = 22.sp) }
            }
            val a = analyse
            if (a == null) {
                if (erreur) TextButton({ essai++ }) { Text(lg.t(R.string.climat_reessayer)) }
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
                Text(lg.t(R.string.d_local), fontSize = 11.sp)
            }
        }
    }
    if (infos) AlertDialog(
        onDismissRequest = { infos = false },
        text = { Text(lg.t(R.string.d_info), Modifier.verticalScroll(rememberScrollState()), fontSize = 14.sp) },
        confirmButton = { TextButton({ infos = false }) { Text(lg.t(R.string.c_fermer)) } }
    )
}
