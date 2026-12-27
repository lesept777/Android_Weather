package com.example.meteo.climate

import java.time.LocalDate

/** Fortes pluies et sécheresse météorologique d'une année. */
data class AnneeEau(
    val annee: Int, val joursForts: Int, val mmForts: Double, val maxJour: Double, val dateMax: LocalDate?,
    val joursSecs: Int, val joursSecheresse: Int, val plusLongue: Int, val debutLongue: LocalDate?,
)

object Eau {
    const val SEC = 1.0          // mm : valeur par défaut d’un jour sec (au plus)
    const val SERIE = 15         // jours secs d'affilée pour compter une sécheresse

    /** Les [duree] dernières années complètes (au plus 5 jours manquants). */
    fun annuel(pluie: Map<LocalDate, Double>, seuil: Double, duree: Int = 50, maxSec: Double = SEC): List<AnneeEau> =
        pluie.keys.groupBy { it.year }.filter { (an, j) -> j.size >= LocalDate.of(an, 12, 31).dayOfYear - 5 }
            .keys.sorted().takeLast(duree).map { an ->
                val jours = pluie.keys.filter { it.year == an }.sorted()
                val forts = jours.filter { pluie.getValue(it) >= seuil }
                val record = jours.maxByOrNull { pluie.getValue(it) }
                var secs = 0
                var secheresse = 0
                var serie = 0
                var max = 0
                var debut: LocalDate? = null
                var avant: LocalDate? = null
                fun clore() { if (serie >= SERIE) secheresse += serie }
                for (d in jours) {
                    val sec = pluie.getValue(d) <= maxSec + 1e-9
                    // un jour manquant interrompt la série
                    if (!sec || avant?.plusDays(1) != d) { clore(); serie = 0 }
                    if (sec) {
                        secs++
                        serie++
                        if (serie > max) { max = serie; debut = d.minusDays(serie - 1L) }
                    }
                    avant = d
                }
                clore()
                AnneeEau(an, forts.size, forts.sumOf { pluie.getValue(it) },
                    record?.let { pluie.getValue(it) } ?: 0.0, record, secs, secheresse, max, debut)
            }
}
