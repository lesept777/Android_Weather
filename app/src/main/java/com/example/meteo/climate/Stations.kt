package com.example.meteo.climate

import com.example.meteo.BuildConfig
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.zip.GZIPInputStream
import kotlin.math.*

/** Températures mesurées par la station Météo-France la plus proche (50 km au plus). */
object Stations {
    class Resultat(val libelle: String, val data: Map<LocalDate, Jour>)

    private val base = "https://raw.githubusercontent.com/${BuildConfig.DEPOT}/donnees/"

    /** Fichier local, retéléchargé après une semaine ; l'ancien sert si le réseau manque. */
    private fun fichier(dossier: File, nom: String): File {
        val f = File(dossier, "st_$nom")
        if (f.exists() && System.currentTimeMillis() - f.lastModified() < 7 * 86_400_000L) return f
        try {
            val c = URL(base + nom).openConnection() as HttpURLConnection
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            try {
                val octets = c.inputStream.use { it.readBytes() }
                dossier.mkdirs()
                f.writeBytes(octets)
            } finally {
                c.disconnect()
            }
        } catch (e: java.io.IOException) {
            if (!f.exists()) throw e
        }
        return f
    }

    private fun distance(a: Double, b: Double, c: Double, d: Double): Double {
        val x = Math.toRadians(d - b) * cos(Math.toRadians((a + c) / 2))
        val y = Math.toRadians(c - a)
        return 6371 * sqrt(x * x + y * y)
    }

    /** Jours de canicule par an en France pour ces seuils ; null si le fichier manque. */
    fun national(dossier: File, jour: Int, nuit: Int): Map<Int, Double>? =
        fichier(dossier, "national.csv").readLines()
            .firstOrNull { it.startsWith("$jour;$nuit;") }
            ?.substringAfterLast(";")?.split(",")
            ?.associate { it.substringBefore(":").toInt() to it.substringAfter(":").toDouble() }

    /** null hors couverture. À appeler hors du fil principal. */
    fun proche(dossier: File, lat: Double, lon: Double): Resultat? {
        val (champs, km) = fichier(dossier, "index.csv").readLines()
            .map { it.split(";") }.filter { it.size >= 4 }
            .map { it to distance(lat, lon, it[2].toDouble(), it[3].toDouble()) }
            .minByOrNull { it.second } ?: return null
        if (km > 50) return null
        val data = GZIPInputStream(fichier(dossier, champs[0] + ".csv.gz").inputStream())
            .bufferedReader().useLines { lignes ->
                lignes.map { it.split(",") }
                    .associate { LocalDate.parse(it[0]) to Jour(it[1].toDouble(), it[2].toDouble()) }
            }
        return Resultat("${champs[1]} (${km.roundToInt()} km)", data)
    }
}
