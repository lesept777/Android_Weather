package com.example.meteo.climate

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow

class Analogue(val nom: String, val ete: Double, val hiver: Double, val pluie: Double, val lat: Double)

object Analogues {
    /**
     * Ville (à plus de 150 km) dont le climat actuel est le plus proche des valeurs futures.
     * null si même la meilleure est trop différente.
     */
    fun chercher(lignes: List<String>, lat: Double, lon: Double, ete: Double, hiver: Double, pluie: Double,
                 memeHemisphere: Boolean = false): Analogue? =
        lignes.filter { it.isNotBlank() && !it.startsWith("#") }.mapNotNull { ligne ->
            val c = ligne.split(";")
            val loin = hypot(c[1].toDouble() - lat, (c[2].toDouble() - lon) * cos(Math.toRadians(lat))) * 111 > 150
            if (!loin) return@mapNotNull null
            if (memeHemisphere && (c[1].toDouble() < 0) != (lat < 0)) return@mapNotNull null
            val a = Analogue(c[0], c[3].toDouble(), c[4].toDouble(), c[5].toDouble(), c[1].toDouble())
            val distance = ((a.ete - ete) / 2).pow(2) + ((a.hiver - hiver) / 3).pow(2) +
                ((a.pluie - pluie) / (pluie.coerceAtLeast(100.0) * 0.3)).pow(2)
            a to distance
        }.minByOrNull { it.second }?.takeIf { it.second <= 4 }?.first
}
