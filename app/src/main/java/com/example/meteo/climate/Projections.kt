package com.example.meteo.climate

import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/** Projections CMIP6 HighResMIP (proches du RCP8.5) servies par Open-Meteo. */
object Projections {
    val MODELES = listOf("MRI_AGCM3_2_S", "EC_Earth3P_HR", "MPI_ESM1_2_XR", "CMCC_CM2_VHR4")
    val PERIODES = listOf(1995 to 2014, 2030 to 2049)

    /** Indicateurs : max d'été, min d'hiver, jours > 30 °C, jours de gel, pluie annuelle, pluie d'été. */
    fun indicateurs(dates: List<String>, maxi: List<Double?>, mini: List<Double?>, pluie: List<Double?>, sud: Boolean): List<Double> {
        val ete = if (sud) setOf(12, 1, 2) else setOf(6, 7, 8)
        val hiver = if (sud) setOf(6, 7, 8) else setOf(12, 1, 2)
        val mois = dates.map { it.substring(5, 7).toInt() }
        val ans = dates.size / 365.25
        fun moyenne(v: List<Double?>, m: Set<Int>) = v.indices.filter { mois[it] in m }.mapNotNull { v[it] }.average()
        return listOf(
            moyenne(maxi, ete), moyenne(mini, hiver),
            maxi.count { it != null && it > 30 } / ans, mini.count { it != null && it <= 0 } / ans,
            pluie.filterNotNull().sum() / ans, pluie.indices.filter { mois[it] in ete }.mapNotNull { pluie[it] }.sum() / ans
        )
    }

    /** null si le serveur demande d'attendre (limite par minute). À appeler hors du fil principal. */
    fun telecharger(lat: Double, lon: Double, modele: String, periode: Pair<Int, Int>): List<Double>? {
        val c = URL("https://climate-api.open-meteo.com/v1/climate?latitude=$lat&longitude=$lon" +
            "&start_date=${periode.first}-01-01&end_date=${periode.second}-12-31&models=$modele" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_sum").openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 60_000
        if (c.responseCode == 429) return null
        val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() }).getJSONObject("daily")
        fun liste(nom: String) = j.getJSONArray(nom).let { a -> (0 until a.length()).map { if (a.isNull(it)) null else a.getDouble(it) } }
        val dates = j.getJSONArray("time").let { a -> (0 until a.length()).map { a.getString(it) } }
        return indicateurs(dates, liste("temperature_2m_max"), liste("temperature_2m_min"), liste("precipitation_sum"), lat < 0)
    }
}
