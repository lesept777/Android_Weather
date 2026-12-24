package com.example.meteo.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.meteo.R
import com.example.meteo.data.PackIcones
import com.example.meteo.data.libelleMeteo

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

/** Image bitmap en deux tailles : la grande (> 64 dp) et la petite (listes, lignes). */
class Raster(val grand: Int, val petit: Int)

/** Meteocons (rempli) : icônes vectorielles en couleur. */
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

/** Erik Flowers (Weather Icons) : pictogrammes vectoriels à une couleur (teinte du thème). */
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

/** Jeu « réaliste » : Photo realistic weather icons v2, ApexXx-SenSei (CC BY-NC-ND 3.0), non modifiées. */
private val ICONES_REALISTES: Map<CleIcone, Raster> = mapOf(
    CleIcone.CLEAR_DAY to R.drawable.ic_re_day_clear,
    CleIcone.CLEAR_NIGHT to R.drawable.ic_re_night_clear,
    CleIcone.PARTLY_DAY to R.drawable.ic_re_partly_day,
    CleIcone.PARTLY_NIGHT to R.drawable.ic_re_partly_night,
    CleIcone.CLOUDY to R.drawable.ic_re_cloudy,
    CleIcone.FOG to R.drawable.ic_re_fog,
    CleIcone.DRIZZLE to R.drawable.ic_re_drizzle,
    CleIcone.RAIN to R.drawable.ic_re_rain,
    CleIcone.SLEET to R.drawable.ic_re_sleet,
    CleIcone.SNOW to R.drawable.ic_re_snow,
    CleIcone.SHOWERS_DAY to R.drawable.ic_re_showers_day,
    CleIcone.SHOWERS_NIGHT to R.drawable.ic_re_drizzle,
    CleIcone.SNOW_SHOWERS_DAY to R.drawable.ic_re_snow_day,
    CleIcone.SNOW_SHOWERS_NIGHT to R.drawable.ic_re_snow_night,
    CleIcone.THUNDER to R.drawable.ic_re_storm_day,
    CleIcone.THUNDER_RAIN to R.drawable.ic_re_storm_day,
    CleIcone.UNKNOWN to R.drawable.ic_re_na,
).mapValues { Raster(it.value, it.value) }

/** Variantes du jeu réaliste pour les situations sans clé jour / nuit distincte. */
private fun varianteRealiste(cle: CleIcone, jour: Boolean): Int? = when (cle) {
    CleIcone.FOG -> if (jour) R.drawable.ic_re_fog_day else R.drawable.ic_re_fog_night
    CleIcone.THUNDER, CleIcone.THUNDER_RAIN -> if (jour) null else R.drawable.ic_re_storm_night
    else -> null
}

/** Jeu « widget » (Magnific / macrovector) : images en couleur. Pas de brouillard dans ce jeu : nuages. */
private val ICONES_WIDGET: Map<CleIcone, Raster> = run {
    val soleil = Raster(R.drawable.ic_wd_sun_l, R.drawable.ic_wd_sun_s)
    val lune = Raster(R.drawable.ic_wd_moon_l, R.drawable.ic_wd_moon_s)
    val peuNuageux = Raster(R.drawable.ic_wd_partly_day_l, R.drawable.ic_wd_partly_day_s)
    val nuitNuageuse = Raster(R.drawable.ic_wd_partly_night_l, R.drawable.ic_wd_partly_night_s)
    val nuageux = Raster(R.drawable.ic_wd_cloudy_l, R.drawable.ic_wd_cloudy_s)
    val pluieLegere = Raster(R.drawable.ic_wd_rain_light_l, R.drawable.ic_wd_rain_light_s)
    val pluieForte = Raster(R.drawable.ic_wd_rain_heavy_l, R.drawable.ic_wd_rain_heavy_s)
    val parapluie = Raster(R.drawable.ic_wd_umbrella_l, R.drawable.ic_wd_umbrella_s)
    val neige = Raster(R.drawable.ic_wd_snow_l, R.drawable.ic_wd_snow_s)
    val orage = Raster(R.drawable.ic_wd_storm_l, R.drawable.ic_wd_storm_s)
    mapOf(
        CleIcone.CLEAR_DAY to soleil, CleIcone.CLEAR_NIGHT to lune,
        CleIcone.PARTLY_DAY to peuNuageux, CleIcone.PARTLY_NIGHT to nuitNuageuse,
        CleIcone.CLOUDY to nuageux, CleIcone.FOG to nuageux,
        CleIcone.DRIZZLE to pluieLegere, CleIcone.RAIN to pluieForte, CleIcone.SLEET to neige,
        CleIcone.SNOW to neige, CleIcone.SHOWERS_DAY to parapluie, CleIcone.SHOWERS_NIGHT to parapluie,
        CleIcone.SNOW_SHOWERS_DAY to neige, CleIcone.SNOW_SHOWERS_NIGHT to neige,
        CleIcone.THUNDER to orage, CleIcone.THUNDER_RAIN to orage, CleIcone.UNKNOWN to nuageux
    )
}

private val FOND_TUILE_REALISTE = Color(0xFF1D1D1F)

/**
 * Icône météo dans le jeu choisi par l'utilisateur.
 * Pour ajouter un jeu : ajouter les fichiers dans res/drawable (ou drawable-nodpi), une table ci-dessus,
 * une valeur dans PackIcones (data/Prefs.kt) et une puce dans ui/Dialogues.kt.
 */
@Composable
fun IconeMeteo(code: Int, jour: Boolean, taille: Dp, modifier: Modifier = Modifier) {
    val pack = LocalPackIcones.current
    val description = libelleMeteo(code, LocalLangue.current)
    val cle = cleIcone(code, jour)

    when (pack) {
        PackIcones.METEOCONS, PackIcones.ERIK_FLOWERS -> {
            val table = if (pack == PackIcones.ERIK_FLOWERS) ICONES_ERIK_FLOWERS else ICONES_METEOCONS
            Image(
                painter = painterResource(table.getValue(cle)),
                contentDescription = description,
                modifier = modifier.size(taille),
                colorFilter = if (pack == PackIcones.ERIK_FLOWERS) {
                    ColorFilter.tint(MaterialTheme.colorScheme.onSurface)
                } else {
                    null
                }
            )
        }
        PackIcones.REALISTE, PackIcones.WIDGET -> {
            val table = if (pack == PackIcones.REALISTE) ICONES_REALISTES else ICONES_WIDGET
            val raster = table.getValue(cle)
            val variante = if (pack == PackIcones.REALISTE) varianteRealiste(cle, jour) else null
            val id = variante ?: if (taille > 64.dp) raster.grand else raster.petit
            val base = modifier.size(taille)
            Image(
                painter = painterResource(id),
                contentDescription = description,
                modifier = if (pack == PackIcones.REALISTE) {
                    // ces icônes sont conçues pour un fond sombre : tuile arrondie
                    base.clip(RoundedCornerShape(taille / 6)).background(FOND_TUILE_REALISTE).padding(taille / 14)
                } else {
                    base
                }
            )
        }
    }
}
