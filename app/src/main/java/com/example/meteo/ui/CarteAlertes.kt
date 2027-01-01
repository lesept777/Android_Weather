package com.example.meteo.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meteo.R
import com.example.meteo.Ville
import com.example.meteo.climate.Alerte
import com.example.meteo.climate.Alertes
import com.example.meteo.climate.JourPrevu
import com.example.meteo.climate.TypeAlerte
import com.example.meteo.data.Reglages
import com.example.meteo.data.Weather
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import java.time.ZoneId
import java.time.OffsetDateTime
import java.net.URLEncoder
import com.example.meteo.climate.Vigilance
import com.example.meteo.climate.Seuils
import com.example.meteo.climate.Creneau
import com.example.meteo.climate.ClimatStore
import androidx.compose.ui.platform.LocalContext

private fun prevoir(ville: Ville): List<JourPrevu> {
    val c = URL("https://api.open-meteo.com/v1/forecast?latitude=${ville.lat}&longitude=${ville.lon}" +
        "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,snowfall_sum,wind_gusts_10m_max" +
        "&forecast_days=7&timezone=auto").openConnection()
    c.connectTimeout = 15_000
    c.readTimeout = 30_000
    val j = JSONObject(c.getInputStream().bufferedReader().use { it.readText() }).getJSONObject("daily")
    val dates = j.getJSONArray("time")
    fun v(nom: String, i: Int, defaut: Double) = j.getJSONArray(nom).let { if (it.isNull(i)) defaut else it.getDouble(i) }
    return (0 until dates.length()).map { i ->
        // une température manquante ne doit pas déclencher d'alerte
        JourPrevu(LocalDate.parse(dates.getString(i)), v("weather_code", i, 0.0).toInt(),
            v("temperature_2m_max", i, 15.0), v("temperature_2m_min", i, 10.0),
            v("precipitation_sum", i, 0.0), v("snowfall_sum", i, 0.0), v("wind_gusts_10m_max", i, 0.0))
    }
}

private fun lire(adresse: String): String {
    val c = URL(adresse).openConnection()
    c.connectTimeout = 15_000
    c.readTimeout = 30_000
    return c.getInputStream().bufferedReader().use { it.readText() }
}

/** Vigilance officielle du département, via le jeu public Opendatasoft ; null si indisponible. */
private fun vigilance(ville: Ville): List<Creneau>? {
    val communes = JSONArray(lire("https://geo.api.gouv.fr/communes?lat=${ville.lat}&lon=${ville.lon}&fields=codeDepartement"))
    if (communes.length() == 0) return null
    val dep = communes.getJSONObject(0).getString("codeDepartement")
    // « 10 » suit le numéro du département pour la zone littorale
    val filtre = URLEncoder.encode("domain_id=\"$dep\" or domain_id=\"${dep}10\"", "UTF-8")
    val reponse = JSONObject(lire("https://public.opendatasoft.com/api/explore/v2.1/catalog/datasets/" +
        "weatherref-france-vigilance-meteo-departement/records?limit=100&where=$filtre")).getJSONArray("results")
    val creneaux = (0 until reponse.length()).map { reponse.getJSONObject(it) }.mapNotNull { o ->
        runCatching {
            Creneau(o.getInt("phenomenon_id"), o.getInt("color_id"),
                OffsetDateTime.parse(o.getString("begin_time")), OffsetDateTime.parse(o.getString("end_time")))
        }.getOrNull()
    }
    return Vigilance.resumer(creneaux, OffsetDateTime.now())
}

private class Officielle(val liste: List<Creneau>?)

/** Affiché seulement si un évènement est prévu dans les 7 jours. */
@Composable
fun CarteAlertes(ville: Ville, r: Reglages, w: Weather) {
    val lg = LocalLangue.current
    val un = LocalUnites.current
    val contexte = LocalContext.current
    val enFrance = estEnFrance(ville)
    var infos by remember { mutableStateOf(false) }
    // null : pas encore reçue
    val officielle by produceState<Officielle?>(null, ville.cle, w) {
        value = if (!enFrance) Officielle(null) else try {
            Officielle(withContext(Dispatchers.IO) { vigilance(ville) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Officielle(null)
        }
    }
    val prevues by produceState(emptyList<Alerte>(), ville.cle, w) {
        value = try {
            val jours = withContext(Dispatchers.IO) { prevoir(ville) }
            value = Alertes.chercher(jours)    // seuils par défaut en attendant l'historique
            val historique = ClimatStore.quotidien(contexte, ville, false)
            withContext(Dispatchers.Default) { Alertes.chercher(jours, Seuils.locaux(historique)) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            value
        }
    }
    val vig = officielle?.liste
    // la vigilance officielle couvre aujourd'hui et demain : l'estimation ne prend que la suite
    val alertes = if (vig == null) prevues else prevues.filter { it.fin.isAfter(LocalDate.now().plusDays(1)) }
    val indisponible = enFrance && officielle != null && vig == null
    if (alertes.isEmpty() && vig.isNullOrEmpty() && !indisponible) return
    val format = DateTimeFormatter.ofPattern("EEE d MMM", lg.locale)
    Carton(Modifier.fillMaxWidth().padding(bottom = 8.dp), teinte = 1, transparent = true) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("⚠ " + lg.t(R.string.al_titre), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                IconButton({ infos = true }, Modifier.size(32.dp)) { Text("ⓘ", fontSize = 22.sp) }
            }
            if (indisponible) Text(lg.t(R.string.al_indispo), fontSize = 13.sp)
            if (!vig.isNullOrEmpty()) {
                Text(lg.t(R.string.al_officiel), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                val heure = DateTimeFormatter.ofPattern("EEE HH:mm", lg.locale).withZone(ZoneId.systemDefault())
                vig.forEach { c ->
                    val phenomene = listOf(R.string.al_p1, R.string.al_p2, R.string.al_p3, R.string.al_p4, R.string.al_p5,
                        R.string.al_p6, R.string.al_p7, R.string.al_p8, R.string.al_p9).getOrNull(c.phenomene - 1)
                    val niveau = listOf(R.string.al_jaune, R.string.al_orange, R.string.al_rouge).getOrNull(c.couleur - 2)
                    if (phenomene != null && niveau != null) Column {
                        Text("● ${lg.t(phenomene)} · ${lg.t(niveau)}", fontWeight = FontWeight.Bold, fontSize = 15.sp,
                            color = listOf(Color(0xFFC9A400), Color(0xFFEF6C00), Color(0xFFD32F2F))[c.couleur - 2])
                        Text("${heure.format(c.debut)} → ${heure.format(c.fin)}", fontSize = 13.sp)
                    }
                }
            }
            if (vig != null && alertes.isNotEmpty()) Text(lg.t(R.string.al_suite), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            alertes.forEach { a ->
                val nom = when (a.type) {
                    TypeAlerte.TEMPETE -> R.string.al_tempete
                    TypeAlerte.VENT -> R.string.al_vent
                    TypeAlerte.ORAGE -> R.string.al_orage
                    TypeAlerte.VERGLAS -> R.string.al_verglas
                    TypeAlerte.NEIGE -> R.string.al_neige
                    TypeAlerte.PLUIE -> R.string.al_pluie
                    TypeAlerte.CHALEUR -> if (a.jours >= 3) R.string.al_vague_chaud else R.string.al_chaud
                    TypeAlerte.FROID -> if (a.jours >= 3) R.string.al_vague_froid else R.string.al_froid
                }
                val valeur = when (a.type) {
                    TypeAlerte.TEMPETE, TypeAlerte.VENT -> r.ventTxt(a.valeur)
                    TypeAlerte.NEIGE -> if (un.imperial) String.format(lg.locale, "%.1f in", a.valeur / 2.54)
                        else String.format(lg.locale, "%.0f cm", a.valeur)
                    TypeAlerte.PLUIE -> un.pluieTxt(a.valeur, lg.locale)
                    TypeAlerte.CHALEUR, TypeAlerte.FROID -> un.temp(a.valeur, lg.locale, 0)
                    else -> null
                }
                val quand = if (a.jours == 1) a.debut.format(format)
                    else "${a.debut.format(format)} → ${a.fin.format(format)}"
                Column {
                    Text(lg.t(nom) + (valeur?.let { " · $it" } ?: ""), fontWeight = FontWeight.Bold, fontSize = 15.sp,
                        color = if (a.forte) Color(0xFFE53935) else Color(0xFFE08A00))
                    Text(quand, fontSize = 13.sp)
                }
            }
        }
    }
    if (infos) DialogueInfo(lg.t(R.string.al_info)) { infos = false }
}
