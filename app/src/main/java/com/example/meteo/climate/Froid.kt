package com.example.meteo.climate

import java.time.LocalDate

class AnneeExtreme(val an: Int, val tmin: Double?, val dateMin: LocalDate?,
                   val pluie: Double?, val datePluie: LocalDate?, val jours: List<Int>)

class StationExtreme(val dep: String, val nom: String, val lat: Double, val lon: Double,
                     val poids: Double, val annees: List<AnneeExtreme>)

class AnneeFroid(val an: Int, val jours: Double, val tmin: Double, val date: LocalDate?, val lieu: String? = null,
                 val serie: Int = 0, val debutSerie: LocalDate? = null, val dernier: LocalDate? = null)

object GrandFroid {
    /** Années civiles complètes (au moins 350 jours) des 50 dernières années. */
    fun local(data: Map<LocalDate, Jour>, seuil: Int): List<AnneeFroid> {
        val courante = LocalDate.now().year
        return data.keys.filter { it.year in courante - 50 until courante }.groupBy { it.year }
            .filter { it.value.size >= 350 }.toSortedMap().map { (an, dates) ->
                var n = 0
                var serie = 0
                var max = 0
                var debut: LocalDate? = null
                var avant: LocalDate? = null
                var dernier: LocalDate? = null
                for (d in dates.sorted()) {
                    val froid = data.getValue(d).tmin <= seuil
                    if (!froid || avant?.plusDays(1) != d) serie = 0
                    if (froid) {
                        n++
                        serie++
                        dernier = d
                        if (serie > max) { max = serie; debut = d.minusDays(serie - 1L) }
                    }
                    avant = d
                }
                val mini = dates.minByOrNull { data.getValue(it).tmin }!!
                AnneeFroid(an, n.toDouble(), data.getValue(mini).tmin, mini, null, max, debut, dernier)
            }
    }

    /** Moyenne par département pondérée par la population ; minimum et son lieu. */
    fun national(stations: List<StationExtreme>, seuil: Int): List<AnneeFroid> {
        val k = -seuil / 5
        return stations.flatMap { s -> s.annees.filter { it.tmin != null }.map { s to it } }
            .groupBy { it.second.an }.toSortedMap().map { (an, liste) ->
                val deps = liste.groupBy { it.first.dep }.values
                val masse = deps.sumOf { it.first().first.poids }
                val jours = deps.sumOf { g -> g.first().first.poids * g.map { it.second.jours[k] }.average() } / masse
                val (station, a) = liste.minByOrNull { it.second.tmin!! }!!
                AnneeFroid(an, jours, a.tmin!!, a.dateMin, "${station.nom} (${station.dep})")
            }
    }
}
