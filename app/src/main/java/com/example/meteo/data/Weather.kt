package com.example.meteo.data

import java.time.LocalDate

/** Prévision d'une journée (utilisée pour « demain »). */
data class DayForecast(
    val tMin: Double,
    val tMax: Double,
    val codeMeteo: Int,
    val pluiePct: Int
) {
    val icone: String get() = iconeMeteo(codeMeteo, true)
    val libelle: String get() = libelleMeteo(codeMeteo)
}

/** Un point des graphiques sur 7 jours. */
data class DayPoint(
    val dateIso: String,     // ex. "2026-12-21"
    val tMin: Double,        // °C
    val tMax: Double,        // °C
    val pluiePct: Int,       // probabilité de pluie (heures sans neige), %
    val neigePct: Int,       // probabilité de neige (heures avec neige prévue), %
    val codeMeteo: Int       // code météo WMO du jour (pour l'icône)
)

/** Une heure de la prévision « heure par heure ». */
data class HourPoint(
    val heureIso: String,    // ex. "2026-12-20T14:00"
    val temperature: Double, // °C
    val pluiePct: Int,
    val codeMeteo: Int,
    val estJour: Boolean
) {
    val heure: String get() = heureIso.substring(11, 13) + " h"
    val icone: String get() = iconeMeteo(codeMeteo, estJour)
}

/** Les valeurs météo affichées. Ajoute ici de nouveaux champs. */
data class Weather(
    val temperature: Double,      // °C
    val ressentie: Double,        // °C
    val humiditePct: Int,         // %
    val pressionHpa: Double,      // hPa (niveau de la mer)
    val pluiePct: Int,            // probabilité de pluie, %
    val ventKmh: Double,          // vitesse du vent, km/h
    val ventDegres: Int,          // direction d'où vient le vent, en degrés
    val codeMeteo: Int,           // code WMO
    val estJour: Boolean,
    val demain: DayForecast,
    val previsions: List<DayPoint>,  // 7 jours, pour les graphiques
    val heures: List<HourPoint>,     // 24 prochaines heures
    val lever: String,               // lever du soleil, "HH:mm"
    val coucher: String,             // coucher du soleil, "HH:mm"
    val uvMax: Double,               // indice UV maximal du jour
    val aqi: Int? = null             // indice européen de qualité de l'air
) {
    val icone: String get() = iconeMeteo(codeMeteo, estJour)
    val libelle: String get() = libelleMeteo(codeMeteo)
    val ventDirection: String get() = directionVent(ventDegres)
}

/** Vrai entre le 1er novembre et le 30 avril (période où l'on affiche la neige). */
fun periodeNeige(date: LocalDate = LocalDate.now()): Boolean {
    val m = date.monthValue
    return m >= 11 || m <= 4
}

/** Icône (emoji) correspondant au code météo WMO. */
fun iconeMeteo(code: Int, jour: Boolean): String = when (code) {
    0 -> if (jour) "☀️" else "🌙"
    1, 2 -> if (jour) "🌤️" else "☁️"
    3 -> "☁️"
    45, 48 -> "🌫️"
    in 51..57 -> "🌦️"
    in 61..67, in 80..82 -> "🌧️"
    in 71..77, 85, 86 -> "❄️"
    95, 96, 99 -> "⛈️"
    else -> "🌡️"
}

/** Description en français du code météo WMO. */
fun libelleMeteo(code: Int): String = when (code) {
    0 -> "Ciel dégagé"
    1 -> "Plutôt dégagé"
    2 -> "Partiellement nuageux"
    3 -> "Couvert"
    45, 48 -> "Brouillard"
    in 51..57 -> "Bruine"
    in 61..67 -> "Pluie"
    in 71..77 -> "Neige"
    in 80..82 -> "Averses"
    85, 86 -> "Averses de neige"
    95, 96, 99 -> "Orage"
    else -> "Météo inconnue"
}

/** Convertit un angle en points cardinaux (N, NE, E, SE, S, SO, O, NO). */
fun directionVent(degres: Int): String {
    val points = listOf("N", "NE", "E", "SE", "S", "SO", "O", "NO")
    val i = (((degres % 360) + 360) % 360 + 22) / 45
    return points[i % 8]
}

/** Niveau de l'indice UV. */
fun niveauUv(uv: Double): String = when {
    uv < 3 -> "faible"
    uv < 6 -> "modéré"
    uv < 8 -> "élevé"
    uv < 11 -> "très élevé"
    else -> "extrême"
}

/** Qualité de l'air selon l'indice européen (0-20 bon … > 100 très mauvais). */
fun libelleAqi(i: Int): String = when {
    i <= 20 -> "bon"
    i <= 40 -> "correct"
    i <= 60 -> "moyen"
    i <= 80 -> "médiocre"
    i <= 100 -> "mauvais"
    else -> "très mauvais"
}
