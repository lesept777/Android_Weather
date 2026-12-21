package com.example.meteo.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.example.meteo.R
import com.example.meteo.data.PackIcones
import com.example.meteo.data.iconeMeteo
import com.example.meteo.data.libelleMeteo

/** Jeu d'icônes choisi dans les réglages (fourni par MainActivity). */
val LocalPackIcones = staticCompositionLocalOf { PackIcones.METEOCONS }

/** Les « situations météo » dessinées par chaque jeu d'icônes. */
enum class CleIcone {
    CLEAR_DAY, CLEAR_NIGHT, PARTLY_DAY, PARTLY_NIGHT, CLOUDY, FOG, DRIZZLE, RAIN, SLEET, SNOW,
    SHOWERS_DAY, SHOWERS_NIGHT, SNOW_SHOWERS_DAY, SNOW_SHOWERS_NIGHT, THUNDER, THUNDER_RAIN, UNKNOWN
}

/** Code météo WMO (Open-Meteo) -> situation à dessiner. */
fun cleIcone(code: Int, jour: Boolean): CleIcone = when (code) {
    0 -> if (jour) CleIcone.CLEAR_DAY else CleIcone.CLEAR_NIGHT
    1, 2 -> if (jour) CleIcone.PARTLY_DAY else CleIcone.PARTLY_NIGHT
    3 -> CleIcone.CLOUDY
    45, 48 -> CleIcone.FOG
    51, 53, 55 -> CleIcone.DRIZZLE
    56, 57, 66, 67 -> CleIcone.SLEET
    61, 63, 65 -> CleIcone.RAIN
    71, 73, 75, 77 -> CleIcone.SNOW
    80, 81, 82 -> if (jour) CleIcone.SHOWERS_DAY else CleIcone.SHOWERS_NIGHT
    85, 86 -> if (jour) CleIcone.SNOW_SHOWERS_DAY else CleIcone.SNOW_SHOWERS_NIGHT
    95 -> CleIcone.THUNDER
    96, 99 -> CleIcone.THUNDER_RAIN
    else -> CleIcone.UNKNOWN
}

/** Meteocons (rempli), icônes en couleur. */
private val ICONES_METEOCONS: Map<CleIcone, Int> = mapOf(
    CleIcone.CLEAR_DAY to R.drawable.ic_mc_clear_day,
    CleIcone.CLEAR_NIGHT to R.drawable.ic_mc_clear_night,
    CleIcone.PARTLY_DAY to R.drawable.ic_mc_partly_cloudy_day,
    CleIcone.PARTLY_NIGHT to R.drawable.ic_mc_partly_cloudy_night,
    CleIcone.CLOUDY to R.drawable.ic_mc_overcast,
    CleIcone.FOG to R.drawable.ic_mc_fog,
    CleIcone.DRIZZLE to R.drawable.ic_mc_drizzle,
    CleIcone.RAIN to R.drawable.ic_mc_rain,
    CleIcone.SLEET to R.drawable.ic_mc_sleet,
    CleIcone.SNOW to R.drawable.ic_mc_snow,
    CleIcone.SHOWERS_DAY to R.drawable.ic_mc_partly_cloudy_day_rain,
    CleIcone.SHOWERS_NIGHT to R.drawable.ic_mc_partly_cloudy_night_rain,
    CleIcone.SNOW_SHOWERS_DAY to R.drawable.ic_mc_partly_cloudy_day_snow,
    CleIcone.SNOW_SHOWERS_NIGHT to R.drawable.ic_mc_partly_cloudy_night_snow,
    CleIcone.THUNDER to R.drawable.ic_mc_thunderstorms,
    CleIcone.THUNDER_RAIN to R.drawable.ic_mc_thunderstorms_rain,
    CleIcone.UNKNOWN to R.drawable.ic_mc_not_available
)

/** Erik Flowers (Weather Icons), pictogrammes à une couleur (teinte du thème). */
private val ICONES_ERIK_FLOWERS: Map<CleIcone, Int> = mapOf(
    CleIcone.CLEAR_DAY to R.drawable.ic_ef_day_sunny,
    CleIcone.CLEAR_NIGHT to R.drawable.ic_ef_night_clear,
    CleIcone.PARTLY_DAY to R.drawable.ic_ef_day_cloudy,
    CleIcone.PARTLY_NIGHT to R.drawable.ic_ef_night_alt_cloudy,
    CleIcone.CLOUDY to R.drawable.ic_ef_cloudy,
    CleIcone.FOG to R.drawable.ic_ef_fog,
    CleIcone.DRIZZLE to R.drawable.ic_ef_sprinkle,
    CleIcone.RAIN to R.drawable.ic_ef_rain,
    CleIcone.SLEET to R.drawable.ic_ef_sleet,
    CleIcone.SNOW to R.drawable.ic_ef_snow,
    CleIcone.SHOWERS_DAY to R.drawable.ic_ef_day_showers,
    CleIcone.SHOWERS_NIGHT to R.drawable.ic_ef_night_alt_showers,
    CleIcone.SNOW_SHOWERS_DAY to R.drawable.ic_ef_day_snow,
    CleIcone.SNOW_SHOWERS_NIGHT to R.drawable.ic_ef_night_alt_snow,
    CleIcone.THUNDER to R.drawable.ic_ef_thunderstorm,
    CleIcone.THUNDER_RAIN to R.drawable.ic_ef_storm_showers,
    CleIcone.UNKNOWN to R.drawable.ic_ef_na
)

/**
 * Icône météo dans le jeu choisi par l'utilisateur.
 * Pour ajouter un jeu : ajouter les fichiers dans res/drawable, une table ci-dessus,
 * une valeur dans PackIcones (data/Prefs.kt) et une puce dans ui/Dialogues.kt.
 */
@Composable
fun IconeMeteo(code: Int, jour: Boolean, taille: Dp, modifier: Modifier = Modifier) {
    val pack = LocalPackIcones.current
    if (pack == PackIcones.EMOJI) {
        Text(iconeMeteo(code, jour), fontSize = (taille.value * 0.9f).sp, modifier = modifier)
    } else {
        val table = if (pack == PackIcones.ERIK_FLOWERS) ICONES_ERIK_FLOWERS else ICONES_METEOCONS
        Image(
            painter = painterResource(table.getValue(cleIcone(code, jour))),
            contentDescription = libelleMeteo(code),
            modifier = modifier.size(taille),
            colorFilter = if (pack == PackIcones.ERIK_FLOWERS) {
                ColorFilter.tint(MaterialTheme.colorScheme.onSurface)
            } else {
                null
            }
        )
    }
}
