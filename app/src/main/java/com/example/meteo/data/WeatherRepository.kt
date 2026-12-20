package com.example.meteo.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL

/** Récupère la météo depuis Open-Meteo (gratuit, sans clé d'API). */
object WeatherRepository {

    suspend fun fetch(lat: Double, lon: Double): Weather = withContext(Dispatchers.IO) {
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,pressure_msl,weather_code,is_day" +
            "&hourly=precipitation_probability" +
            "&forecast_days=1&timezone=auto"
        val json = JSONObject(URL(url).readText())

        val cur = json.getJSONObject("current")
        val heureCourante = cur.getString("time").substring(0, 13) + ":00"
        val heures = json.getJSONObject("hourly").getJSONArray("time")
        val probas = json.getJSONObject("hourly").getJSONArray("precipitation_probability")

        var pluie = 0
        for (i in 0 until heures.length()) {
            if (heures.getString(i) <= heureCourante) pluie = probas.optInt(i, 0)
        }

        Weather(
            temperature = cur.getDouble("temperature_2m"),
            pressionHpa = cur.getDouble("pressure_msl"),
            pluiePct = pluie,
            codeMeteo = cur.getInt("weather_code"),
            estJour = cur.getInt("is_day") == 1
        )
    }
}
