package com.example.meteo.climate

import java.io.File
import java.net.URL
import java.util.Locale

/** Surfaces brûlées par pays et par an (GWIS, satellite MODIS), lues à l'exécution. */
class Brulis(val an: Int, val total: Double, val foret: Double)

object SurfacesBrulees {
    private const val ADRESSE =
        "https://raw.githubusercontent.com/datasets/burned-area-by-country/main/data/burned-area-by-country.csv"

    /** Code ISO à 2 lettres d'après le nom du pays en français, anglais ou espagnol. */
    fun codePays(nom: String): String? = Locale.getISOCountries().firstOrNull { code ->
        listOf(Locale.FRENCH, Locale.ENGLISH, Locale("es")).any {
            Locale("", code).getDisplayCountry(it).equals(nom.trim(), ignoreCase = true)
        }
    }

    /** Colonnes lues depuis la fin : le nom du pays peut contenir des virgules. */
    fun lire(lignes: List<String>, iso3: String): List<Brulis> =
        lignes.filter { it.startsWith("$iso3,") }.map {
            val c = it.split(",")
            Brulis(c[c.size - 7].toInt(), c[c.size - 6].toDouble(), c[c.size - 5].toDouble())
        }.sortedBy { it.an }

    /** Fichier gardé 30 jours ; l'ancien sert si le réseau manque. Hors du fil principal. */
    fun charger(dossier: File, iso3: String): List<Brulis> {
        val f = File(dossier, "brulis.csv")
        if (!f.exists() || System.currentTimeMillis() - f.lastModified() > 30L * 86_400_000) {
            try {
                val c = URL(ADRESSE).openConnection()
                c.connectTimeout = 15_000
                c.readTimeout = 30_000
                val octets = c.getInputStream().use { it.readBytes() }
                dossier.mkdirs()
                f.writeBytes(octets)
            } catch (e: java.io.IOException) {
                if (!f.exists()) throw e
            }
        }
        return lire(f.readLines(), iso3)
    }
}
