package com.example.meteo.data

/** Les valeurs météo affichées. Ajoute ici de nouveaux champs (vent, humidité...). */
data class Weather(
    val temperature: Double,   // °C
    val pressionHpa: Double,   // hPa (niveau de la mer)
    val pluiePct: Int,         // probabilité de pluie, %
    val codeMeteo: Int,        // code WMO
    val estJour: Boolean
) {
    /** Icône (emoji) correspondant au code météo WMO. */
    val icone: String
        get() = when (codeMeteo) {
            0 -> if (estJour) "☀️" else "🌙"
            1, 2 -> if (estJour) "🌤️" else "☁️"
            3 -> "☁️"
            45, 48 -> "🌫️"
            in 51..57 -> "🌦️"
            in 61..67, in 80..82 -> "🌧️"
            in 71..77, 85, 86 -> "❄️"
            95, 96, 99 -> "⛈️"
            else -> "🌡️"
        }
}
