package com.example.meteo.data

import com.example.meteo.R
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
    val fuseau: String = "",         // fuseau de la ville, ex. "America/New_York"
    val aqi: Int? = null             // indice européen de qualité de l'air
)

/** Vrai entre le 1er novembre et le 30 avril (période où l'on affiche la neige). */
fun periodeNeige(date: LocalDate = LocalDate.now()): Boolean {
    val m = date.monthValue
    return m >= 11 || m <= 4
}

/** Description du code météo WMO dans la langue choisie. */
fun libelleMeteo(code: Int, l: Langue = Langue.FR): String = when (code) {
    0 -> l.t(R.string.clear_sky)
    1 -> l.t(R.string.mainly_clear)
    2 -> l.t(R.string.partly_cloudy)
    3 -> l.t(R.string.overcast)
    45, 48 -> l.t(R.string.fog)
    in 51..57 -> l.t(R.string.drizzle)
    in 61..67 -> l.t(R.string.rain_2)
    in 71..77 -> l.t(R.string.snow_2)
    in 80..82 -> l.t(R.string.rain_showers)
    85, 86 -> l.t(R.string.snow_showers)
    95, 96, 99 -> l.t(R.string.thunderstorm)
    else -> l.t(R.string.unknown_conditions)
}

/** Convertit un angle en points cardinaux (N, NE, E, SE, S, SO/SW, O/W, NO/NW). */
fun directionVent(degres: Int, l: Langue = Langue.FR): String {
    val points = l.t(R.string.compass_points).split(",")
    val i = (((degres % 360) + 360) % 360 + 22) / 45
    return points[i % 8]
}

/** Niveau de l'indice UV. */
fun niveauUv(uv: Double, l: Langue = Langue.FR): String = when {
    uv < 3 -> l.t(R.string.low)
    uv < 6 -> l.t(R.string.moderate)
    uv < 8 -> l.t(R.string.high)
    uv < 11 -> l.t(R.string.very_high)
    else -> l.t(R.string.extreme)
}

/** Qualité de l'air selon l'indice européen (0-20 bon … > 100 très mauvais). */
fun libelleAqi(i: Int, l: Langue = Langue.FR): String = when {
    i <= 20 -> l.t(R.string.good)
    i <= 40 -> l.t(R.string.fair)
    i <= 60 -> l.t(R.string.moderate_2)
    i <= 80 -> l.t(R.string.poor)
    i <= 100 -> l.t(R.string.very_poor)
    else -> l.t(R.string.extremely_poor)
}
