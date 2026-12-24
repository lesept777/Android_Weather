package com.example.meteo.data

import com.example.meteo.Ville
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Accès à Open-Meteo (gratuit, sans clé d'API) : météo, qualité de l'air, recherche de villes. */
object WeatherRepository {

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        try {
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    /** Télécharge la réponse brute (JSON) de la météo. */
    suspend fun fetchBrut(lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
        get(
            "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,apparent_temperature,relative_humidity_2m," +
                "pressure_msl,weather_code,is_day,wind_speed_10m,wind_direction_10m" +
                "&hourly=temperature_2m,precipitation_probability,snowfall,weather_code,is_day" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min," +
                "precipitation_probability_max,sunrise,sunset,uv_index_max" +
                "&forecast_days=8&timezone=auto"
        )
    }

    /** Indice européen de qualité de l'air (null si indisponible). */
    suspend fun fetchAqi(lat: Double, lon: Double): Int? = withContext(Dispatchers.IO) {
        try {
            val json = JSONObject(
                get(
                    "https://air-quality-api.open-meteo.com/v1/air-quality" +
                        "?latitude=$lat&longitude=$lon&current=european_aqi"
                )
            )
            val cur = json.getJSONObject("current")
            if (cur.isNull("european_aqi")) null else cur.getDouble("european_aqi").toInt()
        } catch (e: Exception) {
            null
        }
    }

    /** Transforme la réponse brute en objet Weather. */
    fun parse(brut: String): Weather {
        val json = JSONObject(brut)
        val cur = json.getJSONObject("current")
        val hourly = json.getJSONObject("hourly")
        val heures = hourly.getJSONArray("time")
        val probas = hourly.getJSONArray("precipitation_probability")
        val neigeH = hourly.getJSONArray("snowfall")
        val tempH = hourly.getJSONArray("temperature_2m")
        val codesH = hourly.getJSONArray("weather_code")
        val jourH = hourly.getJSONArray("is_day")

        // Heure courante : probabilité de pluie et début de la prévision heure par heure
        val heureCourante = cur.getString("time").substring(0, 13) + ":00"
        var pluie = 0
        var debut = -1
        for (i in 0 until heures.length()) {
            val h = heures.getString(i)
            if (h <= heureCourante) pluie = probas.optInt(i, 0)
            if (debut < 0 && h >= heureCourante) debut = i
        }
        if (debut < 0) debut = 0
        val prochainesHeures = (debut until minOf(debut + 24, heures.length())).map { i ->
            HourPoint(
                heureIso = heures.getString(i),
                temperature = tempH.optDouble(i, 0.0),
                pluiePct = probas.optInt(i, 0),
                codeMeteo = codesH.optInt(i, 0),
                estJour = jourH.optInt(i, 1) == 1
            )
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
                neigePct = neigeMax,
                codeMeteo = codes.getInt(d)
            )
        }

        val demain = DayForecast(
            tMin = tMins.getDouble(1),
            tMax = tMaxs.getDouble(1),
            codeMeteo = codes.getInt(1),
            pluiePct = pluiesJour.optInt(1, 0)
        )

        fun heureDe(cle: String): String {
            val s = daily.getJSONArray(cle).optString(0, "")
            return if (s.length >= 16) s.substring(11, 16) else "—"
        }

        return Weather(
            fuseau = json.optString("timezone", ""),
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
            previsions = previsions,
            heures = prochainesHeures,
            lever = heureDe("sunrise"),
            coucher = heureDe("sunset"),
            uvMax = daily.getJSONArray("uv_index_max").optDouble(0, 0.0)
        )
    }

    /** Recherche de villes par nom (service de géocodage Open-Meteo). */
    suspend fun chercherVilles(nom: String, langue: Langue = Langue.FR): List<Ville> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(nom.trim(), "UTF-8")
        val json = JSONObject(
            get("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=8&language=${langue.name.lowercase()}&format=json")
        )
        val res = json.optJSONArray("results") ?: return@withContext emptyList<Ville>()
        (0 until res.length()).map { i ->
            val o = res.getJSONObject(i)
            val detail = listOf(o.optString("admin1", ""), o.optString("country", ""))
                .filter { it.isNotBlank() }
                .joinToString(", ")
            Ville(o.getString("name"), o.getDouble("latitude"), o.getDouble("longitude"), detail)
        }
    }
}
