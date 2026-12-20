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
            "&hourly=precipitation_probability,snowfall" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&forecast_days=7&timezone=auto"
        val json = JSONObject(URL(url).readText())

        val cur = json.getJSONObject("current")
        val hourly = json.getJSONObject("hourly")
        val heures = hourly.getJSONArray("time")
        val probas = hourly.getJSONArray("precipitation_probability")
        val neigeH = hourly.getJSONArray("snowfall")

        // Probabilité de pluie de l'heure courante
        val heureCourante = cur.getString("time").substring(0, 13) + ":00"
        var pluie = 0
        for (i in 0 until heures.length()) {
            if (heures.getString(i) <= heureCourante) pluie = probas.optInt(i, 0)
        }

        val daily = json.getJSONObject("daily")
        val dates = daily.getJSONArray("time")
        val tMins = daily.getJSONArray("temperature_2m_min")
        val tMaxs = daily.getJSONArray("temperature_2m_max")
        val codes = daily.getJSONArray("weather_code")
        val pluiesJour = daily.getJSONArray("precipitation_probability_max")

        // Open-Meteo ne fournit pas de « probabilité de neige » : on l'estime, pour chaque jour,
        // comme la plus forte probabilité de précipitation parmi les heures où de la neige est
        // prévue. La probabilité de pluie est celle des autres heures.
        val previsions = (0 until dates.length()).map { d ->
            var pluieMax = 0
            var neigeMax = 0
            for (h in 0 until 24) {
                val idx = d * 24 + h
                if (idx >= heures.length()) break
                val p = probas.optInt(idx, 0)
                if (neigeH.optDouble(idx, 0.0) > 0.0) neigeMax = maxOf(neigeMax, p)
                else pluieMax = maxOf(pluieMax, p)
            }
            DayPoint(
                dateIso = dates.getString(d),
                tMin = tMins.getDouble(d),
                tMax = tMaxs.getDouble(d),
                pluiePct = pluieMax,
                neigePct = neigeMax
            )
        }

        // Prévision du lendemain (indice 1 des tableaux « daily »)
        val demain = DayForecast(
            tMin = tMins.getDouble(1),
            tMax = tMaxs.getDouble(1),
            codeMeteo = codes.getInt(1),
            pluiePct = pluiesJour.optInt(1, 0)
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
            demain = demain,
            previsions = previsions
        )
    }
}
