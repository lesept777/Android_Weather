package com.example.meteo.ui

import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

/** Unités impériales quand °F est choisi : °F, pouces de pluie, acres. */
class Unites(val imperial: Boolean) {
    fun temp(c: Double, locale: Locale, decimales: Int = 1) =
        String.format(locale, "%.${decimales}f %s", if (imperial) c * 1.8 + 32 else c, if (imperial) "°F" else "°C")

    /** Valeur de pluie dans l'unité affichée, pour les graphiques. */
    fun pluie(mm: Double) = if (imperial) mm / 25.4 else mm
    val unitePluie get() = if (imperial) "in" else "mm"
    fun pluieTxt(mm: Double, locale: Locale, decimales: Int = 0) =
        String.format(locale, "%.${if (imperial) 2 else decimales}f %s", pluie(mm), unitePluie)

    fun surface(ha: Double) = if (imperial) ha * 2.47105 else ha
    val uniteSurface get() = if (imperial) "ac" else "ha"
}

val LocalUnites = staticCompositionLocalOf { Unites(false) }
