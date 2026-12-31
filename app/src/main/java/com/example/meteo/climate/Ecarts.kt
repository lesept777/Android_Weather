package com.example.meteo.climate

import java.time.LocalDate

/** Jours consécutifs où la maximale dépasse la normale d'au moins le seuil choisi. */
class PeriodeDouce(val debut: LocalDate, val fin: LocalDate, val jours: Int, val ecartMoyen: Double,
              val pic: Double, val datePic: LocalDate)

class AnneeEcart(val an: Int, val periodes: List<PeriodeDouce>) {
    val total get() = periodes.sumOf { it.jours }
    val plusLongue get() = periodes.maxOfOrNull { it.jours } ?: 0
}

object Ecarts {
    /** Écart de chaque jour à la normale 1991-2020 de la même date (± 7 jours). */
    fun anomalies(maxi: Map<LocalDate, Double>): Map<LocalDate, Double> {
        val normales = HashMap<Int, Double?>()    // clé : mois × 100 + jour
        return maxi.keys.sorted().mapNotNull { d ->
            val normale = normales.getOrPut(d.monthValue * 100 + d.dayOfMonth) {
                (1991..2020).flatMap { an ->
                    val centre = d.withYear(an)
                    (-7L..7L).mapNotNull { maxi[centre.plusDays(it)] }
                }.takeIf { it.size >= 300 }?.average()
            }
            normale?.let { d to maxi.getValue(d) - it }
        }.toMap()
    }

    /** Périodes d'au moins [duree] jours ; un jour manquant ou sous le seuil les interrompt. */
    fun periodes(anomalies: Map<LocalDate, Double>, seuil: Double, duree: Int): List<PeriodeDouce> {
        val liste = mutableListOf<PeriodeDouce>()
        val serie = mutableListOf<LocalDate>()
        fun clore() {
            if (serie.size >= duree) {
                val pic = serie.maxByOrNull { anomalies.getValue(it) }!!
                liste.add(PeriodeDouce(serie.first(), serie.last(), serie.size,
                    serie.sumOf { anomalies.getValue(it) } / serie.size, anomalies.getValue(pic), pic))
            }
            serie.clear()
        }
        for (d in anomalies.keys.sorted()) {
            if (serie.isNotEmpty() && serie.last().plusDays(1) != d) clore()
            if (anomalies.getValue(d) >= seuil) serie.add(d) else clore()
        }
        clore()
        return liste
    }

    /** Années d'au moins 350 jours ; une période est comptée dans l'année où elle commence. */
    fun parAnnee(anomalies: Map<LocalDate, Double>, periodes: List<PeriodeDouce>, depuis: Int = 0): List<AnneeEcart> {
        val parDebut = periodes.groupBy { it.debut.year }
        return anomalies.keys.groupBy { it.year }.filter { it.key >= depuis && it.value.size >= 350 }.keys.sorted()
            .map { AnneeEcart(it, parDebut[it].orEmpty()) }
    }
}
