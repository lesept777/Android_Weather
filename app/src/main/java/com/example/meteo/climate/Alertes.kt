package com.example.meteo.climate

import java.time.LocalDate

class JourPrevu(val date: LocalDate, val code: Int, val tmax: Double, val tmin: Double,
                val pluie: Double, val neige: Double, val rafales: Double)

enum class TypeAlerte { TEMPETE, VENT, ORAGE, VERGLAS, NEIGE, PLUIE, CHALEUR, FROID }

/** [valeur] : rafale, cumul du jour le plus fort, ou température extrême selon le type. */
class Alerte(val type: TypeAlerte, val debut: LocalDate, val fin: LocalDate, val valeur: Double, val forte: Boolean) {
    val jours get() = (fin.toEpochDay() - debut.toEpochDay() + 1).toInt()
}

/** Seuils de température propres au lieu (valeurs par défaut sans historique). */
class Seuils(val chaud: Double = 35.0, val froid: Double = -5.0) {
    companion object {
        /** 2 % des jours les plus chauds et les plus froids de 1991-2020, soit environ 7 par an. */
        fun locaux(data: Map<LocalDate, Jour>): Seuils {
            val ref = data.filterKeys { it.year in 1991..2020 }.values
            if (ref.size < 3650) return Seuils()
            val maxi = ref.map { it.tmax }.sorted()
            val mini = ref.map { it.tmin }.sorted()
            // bornes : pas d'alerte « chaleur » sous 28 °C ni « froid » au-dessus de 0 °C
            return Seuils(maxi[maxi.size * 98 / 100].coerceAtLeast(28.0), mini[mini.size * 2 / 100].coerceAtMost(0.0))
        }
    }
}

/** Évènements notables dans les prévisions. Seuils indicatifs : ce n'est pas une vigilance officielle. */
object Alertes {
    fun chercher(jours: List<JourPrevu>, seuils: Seuils = Seuils()): List<Alerte> {
        fun serie(type: TypeAlerte, retenu: (JourPrevu) -> Boolean, mesure: (JourPrevu) -> Double,
                  forte: (List<JourPrevu>) -> Boolean, plusBas: Boolean = false): List<Alerte> {
            val groupes = mutableListOf<MutableList<JourPrevu>>()
            for (j in jours.filter(retenu)) {
                val dernier = groupes.lastOrNull()
                if (dernier != null && dernier.last().date.plusDays(1) == j.date) dernier.add(j)
                else groupes.add(mutableListOf(j))
            }
            return groupes.map { g ->
                val v = g.map(mesure)
                Alerte(type, g.first().date, g.last().date,
                    if (plusBas) v.minByOrNull { it }!! else v.maxByOrNull { it }!!, forte(g))
            }
        }
        return (serie(TypeAlerte.TEMPETE, { it.rafales >= 100 }, { it.rafales }, { true }) +
            serie(TypeAlerte.VENT, { it.rafales >= 80 && it.rafales < 100 }, { it.rafales }, { false }) +
            serie(TypeAlerte.ORAGE, { it.code >= 95 }, { it.pluie }, { g -> g.any { it.code >= 96 } }) +
            serie(TypeAlerte.VERGLAS, { it.code in listOf(56, 57, 66, 67) }, { it.tmin }, { true }, true) +
            serie(TypeAlerte.NEIGE, { it.neige >= 5 }, { it.neige }, { g -> g.any { it.neige >= 15 } }) +
            serie(TypeAlerte.PLUIE, { it.pluie >= 30 }, { it.pluie }, { g -> g.any { it.pluie >= 60 } }) +
            serie(TypeAlerte.CHALEUR, { it.tmax >= seuils.chaud }, { it.tmax }, { g -> g.size >= 3 }) +
            serie(TypeAlerte.FROID, { it.tmin <= seuils.froid }, { it.tmin },
                { g -> g.size >= 3 || g.any { it.tmin <= seuils.froid - 5 } }, true))
            .sortedWith(compareBy<Alerte> { it.debut.toEpochDay() }.thenBy { !it.forte })
    }
}
