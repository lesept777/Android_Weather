package com.example.meteo.climate

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.Locale

/** Historique ERA5-Land (maximales quotidiennes) via Open-Meteo, gardé dans un fichier par lieu. */
private val verrou = Mutex()

class ClimateDataManager(private val dossier: File) {

    suspend fun historique(lat: Double, lon: Double, progres: (Int) -> Unit): Map<LocalDate, Jour> =
        verrou.withLock { withContext(Dispatchers.IO) {
            dossier.mkdirs()
            val fichier = File(dossier, String.format(Locale.US, "%.2f_%.2f_v2.csv", lat, lon))
            // ancien cache sans les minimales
            File(dossier, String.format(Locale.US, "%.2f_%.2f.csv", lat, lon)).delete()
            val data = sortedMapOf<LocalDate, Jour>()
            if (fichier.exists()) {
                fichier.forEachLine { ligne ->
                    val champs = ligne.split(",")
                    val valeur = champs.getOrNull(1)?.toDoubleOrNull()
                    val mini = champs.getOrNull(2)?.toDoubleOrNull()
                    if (valeur != null && mini != null) data[LocalDate.parse(champs[0])] = Jour(valeur, mini)
                }
            }
            val hier = LocalDate.now().minusDays(1)
            var debut = if (data.isEmpty()) LocalDate.of(ClimateAnalysis.FIRST_YEAR, 1, 1)
                        else data.lastKey().plusDays(1)
            // ERA5-Land a quelques jours de retard : inutile de redemander avant une semaine
            if (data.isNotEmpty() && !debut.isBefore(hier.minusDays(6))) return@withContext data
            try {
                while (!debut.isAfter(hier)) {
                    progres(debut.year)
                    val fin = minOf(debut.plusYears(10).minusDays(1), hier)
                    val recu = telecharger(lat, lon, debut, fin)
                    data.putAll(recu)
                    // enregistré à chaque tranche : un échec ne fait pas tout recommencer
                    fichier.appendText(recu.entries.joinToString("") { "${it.key},${it.value.tmax},${it.value.tmin}\n" })
                    debut = fin.plusDays(1)
                }
            } catch (e: IOException) {
                // hors ligne : un historique presque complet reste utilisable
                if (data.isEmpty() || data.lastKey().isBefore(hier.minusDays(60))) throw e
            }
            data
        } }

    private suspend fun telecharger(
        lat: Double, lon: Double, debut: LocalDate, fin: LocalDate
    ): Map<LocalDate, Jour> {
        val url = URL(
            "https://archive-api.open-meteo.com/v1/archive?latitude=$lat&longitude=$lon" +
                "&start_date=$debut&end_date=$fin&daily=temperature_2m_max,temperature_2m_min" +
                "&models=era5_land&timezone=auto"
        )
        var essais = 0
        while (true) {
            val connexion = url.openConnection() as HttpURLConnection
            connexion.connectTimeout = 20_000
            connexion.readTimeout = 60_000
            try {
                val code = connexion.responseCode
                if (code == 200) {
                    val texte = connexion.inputStream.bufferedReader().use { it.readText() }
                    val jour = JSONObject(texte).getJSONObject("daily")
                    val dates = jour.getJSONArray("time")
                    val maxi = jour.getJSONArray("temperature_2m_max")
                    val mini = jour.getJSONArray("temperature_2m_min")
                    val resultat = LinkedHashMap<LocalDate, Jour>()
                    for (i in 0 until dates.length()) {
                        if (!maxi.isNull(i) && !mini.isNull(i)) resultat[LocalDate.parse(dates.getString(i))] =
                            Jour(maxi.getDouble(i), mini.getDouble(i))
                    }
                    return resultat
                }
                // 429 : quota par minute atteint, on attend
                if (code != 429 || ++essais > 3) throw IOException("HTTP $code")
            } finally {
                connexion.disconnect()
            }
            delay(65_000L)
        }
    }
}
