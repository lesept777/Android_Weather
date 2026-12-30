package com.example.meteo.climate

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** Analyse de la maximale du jour. rangChaud / rangFroid : % des journées comparables dépassées. */
class Analyse(val maxi: Double, val normale: Double, val serie: Int, val rangChaud: Int, val rangFroid: Int,
              /** Jours suivants (0 à 6) du même côté de la normale ; -1 si la prévision manque. */
              val suite: Int = -1) {
    /** Différence des valeurs arrondies, pour qu'elle corresponde à ce qui est affiché. */
    val ecart get() = (dixieme(maxi) - dixieme(normale)).toDouble()
}

/** Même arrondi au dixième que l'affichage des températures. */
fun dixieme(v: Double): BigDecimal = BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP)

object Decodeur {
    private fun autour(era: Map<LocalDate, Double>, jour: LocalDate, ans: IntRange) = ans.flatMap { an ->
        val centre = jour.withYear(an)
        (-7L..7L).mapNotNull { era[centre.plusDays(it)] }
    }

    /** [recentes] : maximales du modèle de prévision (passé récent et [jour]). null si données insuffisantes. */
    fun analyser(era: Map<LocalDate, Double>, recentes: Map<LocalDate, Double>, jour: LocalDate): Analyse? {
        val ecarts = recentes.filterKeys { it < jour }.mapNotNull { (d, t) -> era[d]?.let { t - it } }
        if (ecarts.size < 30) return null
        val biais = ecarts.average()
        fun corrigee(d: LocalDate) = recentes[d]?.minus(biais)
        fun normale(d: LocalDate) = autour(era, d, 1991..2020).takeIf { it.size >= 300 }?.average()
        val maxi = corrigee(jour) ?: return null
        val normale = normale(jour) ?: return null
        val chaud = maxi >= normale
        var serie = 0
        var d = jour
        while (true) {
            val t = corrigee(d) ?: break
            val n = normale(d) ?: break
            if ((t >= n) != chaud) break
            serie++
            d = d.minusDays(1)
        }
        var suite = 0
        while (suite < 6) {
            val suivant = jour.plusDays(suite + 1L)
            val t = corrigee(suivant)
            val n = normale(suivant)
            if (t == null || n == null) { suite = -1; break }
            if ((t >= n) != chaud) break
            suite++
        }
        val passe = autour(era, jour, 1950 until jour.year)
        if (passe.isEmpty()) return null
        // affichage : la prévision telle quelle, et la normale ramenée à son échelle (même écart)
        return Analyse(maxi + biais, normale + biais, serie,
            passe.count { it < maxi } * 100 / passe.size, passe.count { it > maxi } * 100 / passe.size, suite)
    }
}
