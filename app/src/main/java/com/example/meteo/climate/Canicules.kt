package com.example.meteo.climate

import java.time.LocalDate

/** Températures d'une journée (°C). */
data class Jour(val tmax: Double, val tmin: Double)

/** Bilan caniculaire d'une année complète. */
data class AnneeCanicule(
    val annee: Int, val jours: Int, val episodes: Int, val plusLongue: Int,
    val tmaxRecord: Double?, val cumul: Double,
    val debutLongue: LocalDate? = null, val dateRecord: LocalDate? = null,
)

/** Moyenne annuelle de jours de canicule sur une période. */
data class Periode(val debut: Int, val fin: Int, val jours: Double)

/** Jour de canicule : la maximale ET la minimale du jour atteignent les seuils. */
object Canicules {
    const val SEUIL_JOUR = 35.0
    const val SEUIL_NUIT = 20.0

    fun joursCaniculaires(data: Map<LocalDate, Jour>, seuilJour: Double = SEUIL_JOUR,
                          seuilNuit: Double = SEUIL_NUIT): Set<LocalDate> {
        return data.filterValues { it.tmax >= seuilJour - 1e-9 && it.tmin >= seuilNuit - 1e-9 }.keys
    }

    /** Années complètes (saison chaude complète) depuis 1950, limitées aux [duree] dernières. */
    fun annuel(data: Map<LocalDate, Jour>, duree: Int = Int.MAX_VALUE, seuilJour: Double = SEUIL_JOUR,
               seuilNuit: Double = SEUIL_NUIT): List<AnneeCanicule> {
        val marques = joursCaniculaires(data, seuilJour, seuilNuit).groupBy { it.year }
        // saison chaude presque complète : 145 jours sur 153 de mai à septembre
        return data.keys.filter { it.monthValue in 5..9 }.groupingBy { it.year }.eachCount()
            .filter { (an, n) -> n >= 145 && an >= ClimateAnalysis.FIRST_YEAR }
            .keys.sorted().takeLast(duree).map { an ->
                val jours = marques[an].orEmpty().sorted()
                var episodes = 0
                var longueur = 0
                var max = 0
                var debut: LocalDate? = null
                jours.forEachIndexed { i, d ->
                    if (i > 0 && jours[i - 1].plusDays(1) == d) longueur++
                    else { episodes++; longueur = 1 }
                    // à égalité, le premier épisode est gardé
                    if (longueur > max) {
                        max = longueur
                        debut = d.minusDays(longueur - 1L)
                    }
                }
                val chaud = jours.maxByOrNull { data.getValue(it).tmax }
                AnneeCanicule(an, jours.size, episodes, max,
                    jours.maxOfOrNull { data.getValue(it).tmax },
                    jours.sumOf { maxOf(0.0, data.getValue(it).tmax - seuilJour) }, debut, chaud)
            }
    }

    /** Groupes de [taille] années, alignés sur la dernière année ; un début incomplet est écarté. */
    fun parPeriodes(annees: List<AnneeCanicule>, taille: Int): List<Periode> =
        annees.drop(annees.size % taille).chunked(taille)
            .map { g -> Periode(g.first().annee, g.last().annee, g.map { it.jours }.average()) }
}
