package com.example.meteo.ui

import android.content.Context
import com.example.meteo.BuildConfig
import com.example.meteo.climate.Scenarios
import java.io.File
import java.net.URL
import java.util.zip.GZIPInputStream

/** Fichier de la branche « scenarios », gardé 30 jours ; null s'il est introuvable. */
private fun fichier(contexte: Context, nom: String): File? {
    val f = File(contexte.filesDir, "climat/$nom")
    if (!f.exists() || System.currentTimeMillis() - f.lastModified() > 30L * 86_400_000) {
        try {
            val c = URL("https://raw.githubusercontent.com/${BuildConfig.DEPOT}/scenarios/$nom").openConnection()
            c.connectTimeout = 15_000
            c.readTimeout = 60_000
            val octets = c.getInputStream().use { it.readBytes() }
            f.parentFile?.mkdirs()
            f.writeBytes(octets)
        } catch (e: java.io.IOException) {
            if (!f.exists()) return null
        }
    }
    return f
}

/** Lignes de la tuile de 10° qui contient la ville ; en France, l'ancien fichier sert de secours. */
internal fun chargerScenarios(contexte: Context, lat: Double, lon: Double, enFrance: Boolean): List<String> {
    val tuile = fichier(contexte, "tuiles/${Scenarios.tuile(lat, lon)}")
    if (tuile != null) {
        try {
            return GZIPInputStream(tuile.inputStream()).bufferedReader().use { it.readLines() }
        } catch (e: java.io.IOException) {
            tuile.delete()    // fichier abîmé : il sera retéléchargé
        }
    }
    return if (enFrance) fichier(contexte, "scenarios_fr.csv")?.readLines().orEmpty() else emptyList()
}
