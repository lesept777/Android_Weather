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
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m," +
            "pressure_msl,weather_code,is_day,wind_speed_10m,wind_direction_10m" +
            "&hourly=precipitation_probability" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&forecast_days=2&timezone=auto"
        val json = JSONObject(URL(url).readText())

        val cur = json.getJSONObject("current")

        // Probabilité de pluie de l'heure courante
        val heureCourante = cur.getString("time").substring(0, 13) + ":00"
        val heures = json.getJSONObject("hourly").getJSONArray("time")
        val probas = json.getJSONObject("hourly").getJSONArray("precipitation_probability")
        var pluie = 0
        for (i in 0 until heures.length()) {
            if (heures.getString(i) <= heureCourante) pluie = probas.optInt(i, 0)
        }

        // Prévision du lendemain (indice 1 des tableaux « daily »)
        val daily = json.getJSONObject("daily")
        val demain = DayForecast(
            tMin = daily.getJSONArray("temperature_2m_min").getDouble(1),
            tMax = daily.getJSONArray("temperature_2m_max").getDouble(1),
            codeMeteo = daily.getJSONArray("weather_code").getInt(1),
            pluiePct = daily.getJSONArray("precipitation_probability_max").optInt(1, 0)
        )

        Weather(
            temperature = cur.getDouble("temperature_2m"),
            ressentie = cur.getDouble("apparent_temperature"),
            humiditePct = cur.getInt("relative_humidity_2m"),
            pressionHpa = cur.getDouble("pressure_msl"),
            pluiePct = pluie,
            ventKmh = cur.getDouble("wind_speed_10m"),
            ventDegres = cur.getDouble("wind_direction_10m").toInt(),
            codeMeteo = cur.getInt("weather_code"),
            estJour = cur.getInt("is_day") == 1,
            demain = demain
        )
    }
}
