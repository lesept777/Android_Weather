package com.example.meteo.climate

/** Choix des morceaux de texte selon la situation du jour (aucune IA, aucun réseau). */
object Conseils {
    /** 0 bien plus froid, 1 plus frais, 2 normal, 3 plus chaud, 4 bien plus chaud. */
    fun niveau(ecart: Double) = when {
        ecart <= -5 -> 0
        ecart <= -2 -> 1
        ecart < 2 -> 2
        ecart < 5 -> 3
        else -> 4
    }
    /** 0 hiver, 1 printemps, 2 été, 3 automne (inversé dans l'hémisphère sud). */
    fun saison(mois: Int, lat: Double) = ((mois % 12) / 3 + if (lat < 0) 2 else 0) % 4
    fun tranche(tmax: Double) = listOf(0, 5, 10, 15, 20, 25, 30).count { tmax >= it }
    fun pluie(pct: Int) = if (pct < 30) 0 else if (pct < 60) 1 else 2
    fun vent(kmh: Double) = if (kmh < 20) 0 else if (kmh < 40) 1 else 2
    /** 0 favorable, 1 avec précautions, 2 peu favorable. */
    fun sortie(tmax: Double, pct: Int, kmh: Double) = when {
        pct >= 60 || kmh >= 40 || tmax >= 35 || tmax < -5 -> 2
        pct >= 30 || kmh >= 20 || tmax >= 30 || tmax < 3 -> 1
        else -> 0
    }
}
