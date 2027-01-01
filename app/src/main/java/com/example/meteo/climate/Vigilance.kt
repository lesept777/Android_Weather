package com.example.meteo.climate

import java.time.OffsetDateTime

/** Un créneau de vigilance Météo-France. Couleurs : 1 vert, 2 jaune, 3 orange, 4 rouge. */
class Creneau(val phenomene: Int, val couleur: Int, val debut: OffsetDateTime, val fin: OffsetDateTime)

object Vigilance {
    /**
     * Pour chaque phénomène au moins jaune : sa couleur la plus forte à venir et la période couverte.
     * null si aucun créneau n'est encore valable (bulletin absent ou périmé).
     */
    fun resumer(creneaux: List<Creneau>, maintenant: OffsetDateTime): List<Creneau>? {
        val valables = creneaux.filter { it.fin.isAfter(maintenant) }
        if (valables.isEmpty()) return null
        return valables.filter { it.couleur >= 2 }.groupBy { it.phenomene }.map { (id, liste) ->
            val couleur = liste.maxOf { it.couleur }
            val pires = liste.filter { it.couleur == couleur }
            Creneau(id, couleur, pires.minByOrNull { it.debut.toEpochSecond() }!!.debut,
                pires.maxByOrNull { it.fin.toEpochSecond() }!!.fin)
        }.sortedByDescending { it.couleur }
    }
}
