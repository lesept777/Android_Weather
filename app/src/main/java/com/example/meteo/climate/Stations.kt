package com.example.meteo.climate

import com.example.meteo.BuildConfig
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.zip.GZIPInputStream
import kotlin.math.*

/** Températures mesurées par la station la plus proche (50 km au plus). */
object Stations {
    class Resultat(val libelle: String, val data: Map<LocalDate, Jour>, val pluie: Map<LocalDate, Double>)

    private val base = "https://raw.githubusercontent.com/${BuildConfig.DEPOT}/donnees/"

    /** Fichier local, retéléchargé après une semaine ; l'ancien sert si le réseau manque. */
    private fun fichier(dossier: File, nom: String): File {
        val f = File(dossier, "st2_$nom")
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

    /** Extrêmes annuels de chaque station de France. À appeler hors du fil principal. */
    fun extremes(dossier: File): List<StationExtreme> =
        fichier(dossier, "national_extremes.csv").readLines().map { ligne ->
            val c = ligne.split(";")
            StationExtreme(c[0], c[1], c[2].toDouble(), c[3].toDouble(), c[4].toDouble(), c[5].split(",").map { champ ->
                val a = champ.split(":")
                val date = { s: String -> if (s.isEmpty()) null else LocalDate.parse(s) }
                AnneeExtreme(a[0].toInt(), a[1].toDoubleOrNull(), date(a[2]), a[3].toDoubleOrNull(), date(a[4]),
                    a[5].split("|").mapNotNull { it.toIntOrNull() })
            })
        }

    /** Écarts quotidiens moyens d'un pays ("" pour la France). Hors du fil principal. */
    fun ecartsPays(dossier: File, suffixe: String): Map<LocalDate, Double> =
        fichier(dossier, "national_ecarts$suffixe.csv").readLines().associate {
            val c = it.split(",")
            LocalDate.parse(c[0]) to c[1].toDouble()
        }

    private fun distance(a: Double, b: Double, c: Double, d: Double): Double {
        val x = Math.toRadians(d - b) * cos(Math.toRadians((a + c) / 2))
        val y = Math.toRadians(c - a)
        return 6371 * sqrt(x * x + y * y)
    }

    /** Jours de canicule par an dans le pays (code ISO) ; null si le fichier manque. */
    /** [type] : « moy » (moyenne pondérée) ou « jours » (au moins une station). */
    fun national(dossier: File, pays: String, jour: Int, nuit: Int, type: String): Map<Int, Double>? =
        fichier(dossier, if (pays == "FR") "national3_$type.csv" else "national3_${type}_$pays.csv").readLines()
            .firstOrNull { it.startsWith("$jour;$nuit;") }
            ?.substringAfterLast(";")?.split(",")
            ?.associate { it.substringBefore(":").toInt() to it.substringAfter(":").toDouble() }

    /** Jours, épisodes et records du pays (au moins une station), par année. */
    fun blocNational(dossier: File, pays: String, jour: Int, nuit: Int): List<AnneeCanicule>? =
        fichier(dossier, if (pays == "FR") "national3_bloc.csv" else "national3_bloc_$pays.csv").readLines()
            .firstOrNull { it.startsWith("$jour;$nuit;") }
            ?.substringAfterLast(";")?.split(",")
            ?.map { champ ->
                val c = champ.split(":")
                AnneeCanicule(c[0].toInt(), c[1].toInt(), c[2].toInt(), c[3].toInt(), c[5].toDoubleOrNull(), 0.0,
                    c[4].ifEmpty { null }?.let { LocalDate.parse(it) },
                    c[6].ifEmpty { null }?.let { LocalDate.parse(it) })
            }

    /** À 50 km au plus : la plus proche parmi les séries les plus complètes (à 2 ans près). */
    private fun plusProche(dossier: File, index: String, lat: Double, lon: Double): Pair<List<String>, Double>? {
        val voisines = fichier(dossier, index).readLines()
            .map { it.split(";") }.filter { it.size >= 4 }
            .map { it to distance(lat, lon, it[2].toDouble(), it[3].toDouble()) }
            .filter { it.second <= 50 }
        fun annees(c: List<String>) = c.getOrNull(5)?.toIntOrNull() ?: 0
        val mieux = voisines.maxOfOrNull { annees(it.first) } ?: return null
        return voisines.filter { annees(it.first) >= mieux - 2 }.minByOrNull { it.second }
    }

    /**
     * Station à 50 km au plus, Météo-France en priorité ; null hors couverture.
     * Le libellé est « PAYS|nom (distance) ». À appeler hors du fil principal.
     */
    fun proche(dossier: File, lat: Double, lon: Double): Resultat? {
        val (champs, km) = runCatching { plusProche(dossier, "index.csv", lat, lon) }.getOrNull()
            ?: plusProche(dossier, "index_ghcn.csv", lat, lon)
            ?: return null
        val lignes = GZIPInputStream(fichier(dossier, champs[0] + ".csv.gz").inputStream())
            .bufferedReader().readLines().map { it.split(",") }
        val data = lignes.filter { it[1].isNotEmpty() && it[2].isNotEmpty() }.associate { LocalDate.parse(it[0]) to Jour(it[1].toDouble(), it[2].toDouble()) }
        // 4e colonne (pluie) absente des anciens fichiers
        val pluie = HashMap<LocalDate, Double>()
        lignes.forEach { l -> l.getOrNull(3)?.toDoubleOrNull()?.let { pluie[LocalDate.parse(l[0])] = it } }
        return Resultat("${champs.getOrElse(4) { "FR" }}|${champs[1]} (${km.roundToInt()} km)", data, pluie)
    }
}
