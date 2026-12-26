package com.example.meteo.climate

import java.time.LocalDate

/** Températures d'une journée (°C). */
data class Jour(val tmax: Double, val tmin: Double)

/** Bilan caniculaire d'une année complète. */
data class AnneeCanicule(
    val annee: Int, val jours: Int, val episodes: Int, val plusLongue: Int,
    val tmaxRecord: Double?, val cumul: Double,
)

/** Moyenne annuelle de jours de canicule sur une période. */
data class Periode(val debut: Int, val fin: Int, val jours: Double)

/**
 * Canicule : moyennes sur 3 jours consécutifs des minimales ET des maximales
 * au moins égales aux seuils. Les 3 jours de la fenêtre sont comptés.
 */
object Canicules {
    const val SEUIL_JOUR = 35.0
    const val SEUIL_NUIT = 20.0

    fun joursCaniculaires(data: Map<LocalDate, Jour>, seuilJour: Double = SEUIL_JOUR,
                          seuilNuit: Double = SEUIL_NUIT): Set<LocalDate> {
        val marques = sortedSetOf<LocalDate>()
        for (d in data.keys) {
            val fenetre = (0L..2L).map { d.plusDays(it) }
            val jours = fenetre.mapNotNull { data[it] }
            // une journée manquante interrompt la fenêtre
            if (jours.size == 3 && jours.sumOf { it.tmax } >= 3 * seuilJour - 1e-9 &&
                jours.sumOf { it.tmin } >= 3 * seuilNuit - 1e-9
            ) marques.addAll(fenetre)
        }
        return marques
    }

    /** Les [duree] dernières années complètes (saison chaude complète). */
    fun annuel(data: Map<LocalDate, Jour>, duree: Int = 50, seuilJour: Double = SEUIL_JOUR,
               seuilNuit: Double = SEUIL_NUIT): List<AnneeCanicule> {
        val marques = joursCaniculaires(data, seuilJour, seuilNuit).groupBy { it.year }
        // saison chaude presque complète : 145 jours sur 153 de mai à septembre
        return data.keys.filter { it.monthValue in 5..9 }.groupingBy { it.year }.eachCount()
            .filter { (_, n) -> n >= 145 }
            .keys.sorted().takeLast(duree).map { an ->
                val jours = marques[an].orEmpty().sorted()
                var episodes = 0
                var longueur = 0
                var max = 0
                jours.forEachIndexed { i, d ->
                    if (i > 0 && jours[i - 1].plusDays(1) == d) longueur++
                    else { episodes++; longueur = 1 }
                    max = maxOf(max, longueur)
                }
                AnneeCanicule(an, jours.size, episodes, max,
                    jours.maxOfOrNull { data.getValue(it).tmax },
                    jours.sumOf { maxOf(0.0, data.getValue(it).tmax - seuilJour) })
            }
    }

    /** Groupes de [taille] années, alignés sur la dernière année ; un début incomplet est écarté. */
    fun parPeriodes(annees: List<AnneeCanicule>, taille: Int): List<Periode> =
        annees.drop(annees.size % taille).chunked(taille)
            .map { g -> Periode(g.first().annee, g.last().annee, g.map { it.jours }.average()) }
}
