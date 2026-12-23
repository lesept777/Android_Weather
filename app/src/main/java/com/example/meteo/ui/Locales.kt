package com.example.meteo.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.meteo.data.Langue
import com.example.meteo.data.PackIcones

/** Jeu d'icônes choisi dans les réglages (fourni par MainActivity). */
val LocalPackIcones = staticCompositionLocalOf { PackIcones.METEOCONS }

/** Langue choisie dans les réglages (fournie par MainActivity). Usage : `val lg = LocalLangue.current` puis `lg.t(R.string.cle_du_texte)`. */
val LocalLangue = staticCompositionLocalOf { Langue.FR }
