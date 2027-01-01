package com.example.meteo.climate

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.Locale
import org.json.JSONObject

/** Pluie quotidienne ERA5-Land (Open-Meteo), gardée une semaine. Utilisée faute de station. */
fun pluieEra5(dossier: File, lat: Double, lon: Double): Map<LocalDate, Double> {
    val f = File(dossier, String.format(Locale.US, "pluie2_%.2f_%.2f.json", lat, lon))
    if (!f.exists() || System.currentTimeMillis() - f.lastModified() > 7 * 86_400_000L) {
        val debut = LocalDate.of(ClimateAnalysis.FIRST_YEAR, 1, 1)
        val c = URL(
            "https://archive-api.open-meteo.com/v1/archive?latitude=$lat&longitude=$lon" +
                "&start_date=$debut&end_date=${LocalDate.now().minusDays(6)}" +
                "&daily=precipitation_sum&models=era5_land&timezone=auto"
        ).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 60_000
        try {
            val texte = c.inputStream.bufferedReader().use { it.readText() }
            dossier.mkdirs()
            f.writeText(texte)
        } catch (e: java.io.IOException) {
            if (!f.exists()) throw e
        } finally {
            c.disconnect()
        }
    }
    val jour = JSONObject(f.readText()).getJSONObject("daily")
    val dates = jour.getJSONArray("time")
    val mm = jour.getJSONArray("precipitation_sum")
    val res = HashMap<LocalDate, Double>()
    for (i in 0 until dates.length()) if (!mm.isNull(i)) res[LocalDate.parse(dates.getString(i))] = mm.getDouble(i)
    return res
}
