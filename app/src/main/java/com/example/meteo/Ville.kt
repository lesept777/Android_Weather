package com.example.meteo

import org.json.JSONObject
import java.util.Locale

/** Une ville : nom affiché, coordonnées et un détail (région, pays). */
data class Ville(
    val nom: String,
    val lat: Double,
    val lon: Double,
    val detail: String = ""
) {
    /** Identifiant de la ville (coordonnées arrondies). */
    val cle: String get() = String.format(Locale.US, "%.3f,%.3f", lat, lon)

    fun toJson(): JSONObject = JSONObject()
        .put("nom", nom)
        .put("lat", lat)
        .put("lon", lon)
        .put("detail", detail)

    companion object {
        /** Ville utilisée au tout premier lancement. */
        val PAR_DEFAUT = Ville("Paris", 48.8566, 2.3522, "Île-de-France, France")

        fun fromJson(o: JSONObject) = Ville(
            o.getString("nom"),
            o.getDouble("lat"),
            o.getDouble("lon"),
            o.optString("detail", "")
        )
    }
}
