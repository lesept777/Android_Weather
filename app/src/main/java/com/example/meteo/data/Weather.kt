package com.example.meteo.data

import java.time.LocalDate

/** Prévision d'une journée (utilisée pour « demain »). */
data class DayForecast(
    val tMin: Double,
    val tMax: Double,
    val codeMeteo: Int,
    val pluiePct: Int
)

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
    val heure: String get() = heureIso.substring(11, 16)   // « 14:00 »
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
)

/** Vrai entre le 1er novembre et le 30 avril (période où l'on affiche la neige). */
fun periodeNeige(date: LocalDate = LocalDate.now()): Boolean {
    val m = date.monthValue
    return m >= 11 || m <= 4
}

/** Description du code météo WMO dans la langue choisie. */
fun libelleMeteo(code: Int, l: Langue = Langue.FR): String = when (code) {
    0 -> l.t("Ciel dégagé", "Clear sky")
    1 -> l.t("Plutôt dégagé", "Mainly clear")
    2 -> l.t("Partiellement nuageux", "Partly cloudy")
    3 -> l.t("Couvert", "Overcast")
    45, 48 -> l.t("Brouillard", "Fog")
    in 51..57 -> l.t("Bruine", "Drizzle")
    in 61..67 -> l.t("Pluie", "Rain")
    in 71..77 -> l.t("Neige", "Snow")
    in 80..82 -> l.t("Averses", "Rain showers")
    85, 86 -> l.t("Averses de neige", "Snow showers")
    95, 96, 99 -> l.t("Orage", "Thunderstorm")
    else -> l.t("Météo inconnue", "Unknown conditions")
}

/** Convertit un angle en points cardinaux (N, NE, E, SE, S, SO/SW, O/W, NO/NW). */
fun directionVent(degres: Int, l: Langue = Langue.FR): String {
    val points = if (l == Langue.EN) {
        listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    } else {
        listOf("N", "NE", "E", "SE", "S", "SO", "O", "NO")
    }
    val i = (((degres % 360) + 360) % 360 + 22) / 45
    return points[i % 8]
}

/** Niveau de l'indice UV. */
fun niveauUv(uv: Double, l: Langue = Langue.FR): String = when {
    uv < 3 -> l.t("faible", "low")
    uv < 6 -> l.t("modéré", "moderate")
    uv < 8 -> l.t("élevé", "high")
    uv < 11 -> l.t("très élevé", "very high")
    else -> l.t("extrême", "extreme")
}

/** Qualité de l'air selon l'indice européen (0-20 bon … > 100 très mauvais). */
fun libelleAqi(i: Int, l: Langue = Langue.FR): String = when {
    i <= 20 -> l.t("bon", "good")
    i <= 40 -> l.t("correct", "fair")
    i <= 60 -> l.t("moyen", "moderate")
    i <= 80 -> l.t("médiocre", "poor")
    i <= 100 -> l.t("mauvais", "very poor")
    else -> l.t("très mauvais", "extremely poor")
}
