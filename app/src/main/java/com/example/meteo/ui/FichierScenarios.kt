package com.example.meteo.ui

import android.content.Context
import com.example.meteo.BuildConfig
import java.io.File
import java.net.URL

/** Gardé 30 jours ; liste vide tant que « Scénarios climatiques » n'a pas été lancé. Hors du fil principal. */
internal fun chargerScenarios(contexte: Context): List<String> {
    val f = File(contexte.filesDir, "climat/scenarios_fr.csv")
    if (!f.exists() || System.currentTimeMillis() - f.lastModified() > 30L * 86_400_000) {
        try {
            val c = URL("https://raw.githubusercontent.com/${BuildConfig.DEPOT}/scenarios/scenarios_fr.csv").openConnection()
            c.connectTimeout = 15_000
            c.readTimeout = 60_000
            val octets = c.getInputStream().use { it.readBytes() }
            f.parentFile?.mkdirs()
            f.writeBytes(octets)
        } catch (e: java.io.IOException) {
            if (!f.exists()) return emptyList()
        }
    }
    return f.readLines()
}
