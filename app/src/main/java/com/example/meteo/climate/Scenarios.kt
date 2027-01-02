package com.example.meteo.climate

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot

/** Fichier préparé par tools/preparer_scenarios.py : lat;lon;scénario;modèle;6 valeurs de référence;6 futures. */
object Scenarios {
    val NIVEAUX = listOf("ssp126", "ssp245", "ssp585")    // bas, moyen, élevé

    /** Nom du fichier de la tuile de 10° (coin sud-ouest). */
    fun tuile(lat: Double, lon: Double): String {
        val la = floor(lat / 10).toInt() * 10
        val lo = floor(lon / 10).toInt().coerceIn(-18, 17) * 10
        return "tuile_${la}_$lo.csv.gz"
    }

    /** Une liste de 12 valeurs par modèle pour la maille la plus proche (25 km au plus). */
    fun lire(lignes: List<String>, lat: Double, lon: Double, scenario: String): List<List<Double>> {
        val k = cos(Math.toRadians(lat))
        val voisines = lignes.mapNotNull { ligne ->
            val c = ligne.split(";")
            if (c.size != 16 || c[2] != scenario) null
            else c to hypot(c[0].toDouble() - lat, (c[1].toDouble() - lon) * k) * 111
        }
        val proche = voisines.minByOrNull { it.second }?.takeIf { it.second <= 25 }?.first ?: return emptyList()
        return voisines.filter { it.first[0] == proche[0] && it.first[1] == proche[1] }
            .map { v -> v.first.drop(4).map { it.toDouble() } }
    }
}
