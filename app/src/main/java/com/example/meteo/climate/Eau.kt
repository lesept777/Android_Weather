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

    val REFERENCE = 1991..2010

    /** {année: 12 cumuls mensuels en mm} ; null si le mois a plus de 2 jours manquants. */
    fun mensuel(pluie: Map<LocalDate, Double>): Map<Int, List<Double?>> {
        val mois = pluie.entries.groupBy { it.key.year * 100 + it.key.monthValue }
        return pluie.keys.map { it.year }.distinct().sorted().associateWith { an ->
            (1..12).map { m ->
                val jours = mois[an * 100 + m].orEmpty()
                if (jours.size >= LocalDate.of(an, m, 1).lengthOfMonth() - 2) jours.sumOf { it.value } else null
            }
        }
    }

    /** Moyenne de chaque mois sur la période de référence ; null avec moins de 15 années. */
    fun normale(mensuel: Map<Int, List<Double?>>): List<Double?> = (0..11).map { m ->
        val v = REFERENCE.mapNotNull { mensuel[it]?.get(m) }
        if (v.size >= 15) v.average() else null
    }

    /** Années complètes (au plus 5 jours manquants) depuis 1950, limitées aux [duree] dernières. */
    fun annuel(pluie: Map<LocalDate, Double>, seuil: Double, duree: Int = Int.MAX_VALUE, maxSec: Double = SEC, duree_min: Int = SERIE): List<AnneeEau> =
        pluie.keys.groupBy { it.year }.filter { (an, j) -> an >= ClimateAnalysis.FIRST_YEAR && j.size >= LocalDate.of(an, 12, 31).dayOfYear - 5 }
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
                fun clore() { if (serie >= duree_min) secheresse += serie }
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
